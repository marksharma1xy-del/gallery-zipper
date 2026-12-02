package com.galleryzipper.app;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {

    private static final int REQ_PERM = 100;
    // Each ZIP part is kept under ~1.5 GB so it is always valid and easy to copy around.
    private static final long PART_LIMIT = 1_500_000_000L;
    private static final long MAX_SINGLE_FILE = 3_800_000_000L;
    private static final int MAX_ENTRIES = 50000;

    private static final int BLUE = Color.parseColor("#1565C0");
    private static final int GREEN = Color.parseColor("#2E7D32");
    private static final int GREY = Color.parseColor("#546E7A");
    private static final int RED = Color.parseColor("#C62828");

    private final Calendar fromCal = Calendar.getInstance();
    private final Calendar toCal = Calendar.getInstance();
    private final SimpleDateFormat labelFmt = new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault());
    private final SimpleDateFormat nameFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private Button fromBtn, toBtn, photoBtn, videoBtn, cancelBtn;
    private TextView status;
    private ProgressBar bar;

    private volatile boolean cancelled = false;
    private boolean running = false;
    private boolean pendingVideo = false;

    private static class Item {
        long id;
        String name;
        long when;
        long size;
    }

    // ------------------------------------------------------------------ UI

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        fromCal.add(Calendar.DAY_OF_MONTH, -7);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(36), dp(20), dp(24));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Gallery Zipper");
        title.setTextSize(28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(BLUE);
        root.addView(title, lp(0));

        TextView sub = new TextView(this);
        sub.setText("Pick a date range, then export every photo or every video from that range into a neat ZIP.");
        sub.setTextSize(15);
        root.addView(sub, lp(6));

        TextView fromLabel = new TextView(this);
        fromLabel.setText("FROM date");
        fromLabel.setTextSize(13);
        root.addView(fromLabel, lp(24));
        fromBtn = makeButton("", GREY);
        root.addView(fromBtn, lp(4));

        TextView toLabel = new TextView(this);
        toLabel.setText("TO date (included)");
        toLabel.setTextSize(13);
        root.addView(toLabel, lp(14));
        toBtn = makeButton("", GREY);
        root.addView(toBtn, lp(4));

        photoBtn = makeButton("Export PHOTOS to ZIP", BLUE);
        root.addView(photoBtn, lp(28));
        videoBtn = makeButton("Export VIDEOS to ZIP", GREEN);
        root.addView(videoBtn, lp(12));

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(View.GONE);
        root.addView(bar, lp(20));

        status = new TextView(this);
        status.setTextSize(15);
        root.addView(status, lp(10));

        cancelBtn = makeButton("Cancel", RED);
        cancelBtn.setVisibility(View.GONE);
        root.addView(cancelBtn, lp(12));

        TextView foot = new TextView(this);
        foot.setText("ZIP files are saved in:  Downloads > GalleryZipper\n"
                + "Inside each ZIP, files are sorted into one folder per day.");
        foot.setTextSize(13);
        root.addView(foot, lp(28));

        setContentView(scroll);
        updateLabels();

        fromBtn.setOnClickListener(v -> new DatePickerDialog(this, (view, y, m, d) -> {
            fromCal.set(y, m, d);
            if (fromCal.after(toCal)) toCal.setTime(fromCal.getTime());
            updateLabels();
        }, fromCal.get(Calendar.YEAR), fromCal.get(Calendar.MONTH), fromCal.get(Calendar.DAY_OF_MONTH)).show());

        toBtn.setOnClickListener(v -> new DatePickerDialog(this, (view, y, m, d) -> {
            toCal.set(y, m, d);
            if (toCal.before(fromCal)) fromCal.setTime(toCal.getTime());
            updateLabels();
        }, toCal.get(Calendar.YEAR), toCal.get(Calendar.MONTH), toCal.get(Calendar.DAY_OF_MONTH)).show());

        photoBtn.setOnClickListener(v -> onExportClicked(false));
        videoBtn.setOnClickListener(v -> onExportClicked(true));
        cancelBtn.setOnClickListener(v -> {
            cancelled = true;
            status.setText("Cancelling...");
        });
    }

    private void updateLabels() {
        fromBtn.setText(labelFmt.format(fromCal.getTime()));
        toBtn.setText(labelFmt.format(toCal.getTime()));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams lp(int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(topDp);
        return p;
    }

    private Button makeButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(12));
        b.setBackground(gd);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        return b;
    }

    private void setBusy(boolean busy) {
        View[] views = {fromBtn, toBtn, photoBtn, videoBtn};
        for (View v : views) {
            v.setEnabled(!busy);
            v.setAlpha(busy ? 0.5f : 1f);
        }
        cancelBtn.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (!busy) bar.setVisibility(View.GONE);
        if (busy) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    // --------------------------------------------------------- permissions

    private String[] neededPermissions(boolean video) {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{video ? Manifest.permission.READ_MEDIA_VIDEO
                    : Manifest.permission.READ_MEDIA_IMAGES};
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private void onExportClicked(boolean video) {
        if (running) return;
        String[] perms = neededPermissions(video);
        boolean ok = true;
        for (String p : perms) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) ok = false;
        }
        if (ok) {
            startExport(video);
        } else {
            pendingVideo = video;
            requestPermissions(perms, REQ_PERM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_PERM) return;
        boolean ok = results.length > 0;
        for (int r : results) {
            if (r != PackageManager.PERMISSION_GRANTED) ok = false;
        }
        if (ok) {
            startExport(pendingVideo);
        } else {
            status.setText("Permission was denied. Please allow access to photos and videos "
                    + "(choose \"Allow all\") and tap the button again.");
        }
    }

    // -------------------------------------------------------------- export

    private long startOfDay(Calendar c) {
        Calendar x = (Calendar) c.clone();
        x.set(Calendar.HOUR_OF_DAY, 0);
        x.set(Calendar.MINUTE, 0);
        x.set(Calendar.SECOND, 0);
        x.set(Calendar.MILLISECOND, 0);
        return x.getTimeInMillis();
    }

    private void startExport(final boolean video) {
        if (running) return;
        final long fromMs = startOfDay(fromCal);
        Calendar next = (Calendar) toCal.clone();
        next.add(Calendar.DAY_OF_MONTH, 1);
        final long toMs = startOfDay(next);
        if (toMs <= fromMs) {
            status.setText("The FROM date must not be after the TO date.");
            return;
        }
        final String baseName = "GalleryZipper_" + (video ? "Videos_" : "Photos_")
                + nameFmt.format(fromCal.getTime()) + "_to_" + nameFmt.format(toCal.getTime());

        running = true;
        cancelled = false;
        setBusy(true);
        bar.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        status.setText("Searching your gallery...");

        new Thread(() -> {
            try {
                doExport(video, fromMs, toMs, baseName);
            } catch (final Throwable e) {
                ui(() -> status.setText("Something went wrong: " + e.getMessage()));
            } finally {
                ui(() -> {
                    running = false;
                    setBusy(false);
                });
            }
        }).start();
    }

    private void ui(Runnable r) {
        runOnUiThread(r);
    }

    private void say(final String msg) {
        ui(() -> status.setText(msg));
    }

    private void doExport(boolean video, long fromMs, long toMs, String baseName) throws IOException {
        final String label = video ? "videos" : "photos";
        ContentResolver cr = getContentResolver();
        Uri collection = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;

        final String taken = MediaStore.MediaColumns.DATE_TAKEN;
        final String added = MediaStore.MediaColumns.DATE_ADDED;
        String selection = "(" + taken + " > 0 AND " + taken + " >= ? AND " + taken + " < ?) OR (("
                + taken + " IS NULL OR " + taken + " <= 0) AND " + added + " >= ? AND " + added + " < ?)";
        String[] args = {
                String.valueOf(fromMs), String.valueOf(toMs),
                String.valueOf(fromMs / 1000L), String.valueOf(toMs / 1000L)
        };
        String[] projection = {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                taken, added,
                MediaStore.MediaColumns.SIZE
        };

        List<Item> items = new ArrayList<>();
        try (Cursor c = cr.query(collection, projection, selection, args, added + " ASC")) {
            if (c != null) {
                while (c.moveToNext()) {
                    Item it = new Item();
                    it.id = c.getLong(0);
                    it.name = c.getString(1);
                    if (it.name == null || it.name.isEmpty()) it.name = "file_" + it.id;
                    long t = c.getLong(2);
                    long a = c.getLong(3);
                    it.when = t > 0 ? t : a * 1000L;
                    it.size = c.getLong(4);
                    items.add(it);
                }
            }
        }

        final int count = items.size();
        if (count == 0) {
            say("No " + label + " found in that date range.");
            return;
        }

        long total = 0;
        for (Item it : items) total += Math.max(0, it.size);
        boolean multi = total > PART_LIMIT * 9 / 10;

        PartWriter w = new PartWriter(cr, baseName, multi);
        Set<String> used = new HashSet<>();
        SimpleDateFormat folderFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        byte[] buf = new byte[128 * 1024];
        int skipped = 0;
        long lastUi = 0;

        try {
            for (int i = 0; i < count; i++) {
                if (cancelled) break;
                Item it = items.get(i);

                long now = System.currentTimeMillis();
                if (now - lastUi > 250 || i == count - 1) {
                    lastUi = now;
                    final int d = i + 1;
                    ui(() -> {
                        bar.setMax(count);
                        bar.setProgress(d);
                        status.setText("Zipping " + label + ": " + d + " of " + count);
                    });
                }

                if (it.size > MAX_SINGLE_FILE) {
                    skipped++;
                    continue;
                }

                InputStream in = null;
                try {
                    in = cr.openInputStream(ContentUris.withAppendedId(collection, it.id));
                } catch (Exception e) {
                    in = null;
                }
                if (in == null) {
                    skipped++;
                    continue;
                }

                try {
                    if (w.isOpen() && w.entries > 0
                            && (w.bytes + it.size > PART_LIMIT || w.entries >= MAX_ENTRIES)) {
                        w.close();
                    }
                    if (!w.isOpen()) w.open();

                    String entryName = uniqueName(used, folderFmt.format(new Date(it.when)), it.name);
                    ZipEntry ze = new ZipEntry(entryName);
                    ze.setTime(it.when);
                    w.zos.putNextEntry(ze);
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        w.zos.write(buf, 0, n);
                        w.bytes += n;
                        if (cancelled) break;
                    }
                    w.zos.closeEntry();
                    w.entries++;
                } finally {
                    try {
                        in.close();
                    } catch (IOException ignored) {
                    }
                }
            }

            if (cancelled) {
                w.abort();
                say("Cancelled.");
                return;
            }
            w.close();
        } catch (IOException | RuntimeException e) {
            w.abort();
            throw e;
        }

        int zipped = count - skipped;
        if (w.names.isEmpty()) {
            say("Nothing could be zipped (" + skipped + " " + label + " could not be read).");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Done! ").append(zipped).append(" ").append(label).append(" zipped.\n\n");
        sb.append("Saved in:  Downloads > GalleryZipper\n");
        for (String n : w.names) sb.append("  • ").append(n).append("\n");
        if (skipped > 0) {
            sb.append("\n").append(skipped).append(" file(s) were skipped (unreadable or too large).");
        }
        say(sb.toString());
    }

    private static String uniqueName(Set<String> used, String folder, String rawName) {
        String name = rawName.replace('/', '_').replace('\\', '_');
        String candidate = folder + "/" + name;
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int n = 1;
        while (!used.add(candidate)) {
            candidate = folder + "/" + stem + "_" + n + ext;
            n++;
        }
        return candidate;
    }

    // Writes one ZIP (or several parts if the export is huge) into Downloads/GalleryZipper.
    private static class PartWriter {
        final ContentResolver cr;
        final String base;
        final boolean multi;
        int partNo = 0;
        Uri uri;
        ZipOutputStream zos;
        long bytes;
        int entries;
        final List<String> names = new ArrayList<>();

        PartWriter(ContentResolver cr, String base, boolean multi) {
            this.cr = cr;
            this.base = base;
            this.multi = multi;
        }

        boolean isOpen() {
            return zos != null;
        }

        void open() throws IOException {
            partNo++;
            String name = (multi || partNo > 1) ? base + "_part" + partNo : base;
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name + ".zip");
            v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GalleryZipper");
            v.put(MediaStore.MediaColumns.IS_PENDING, 1);
            uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("Could not create the ZIP file in Downloads.");
            OutputStream os = cr.openOutputStream(uri);
            if (os == null) throw new IOException("Could not open the ZIP file for writing.");
            zos = new ZipOutputStream(new BufferedOutputStream(os, 256 * 1024));
            // Photos and videos are already compressed, so just store them (fast).
            zos.setLevel(Deflater.NO_COMPRESSION);
            bytes = 0;
            entries = 0;
            names.add(name + ".zip");
        }

        void close() throws IOException {
            if (zos == null) return;
            zos.close();
            zos = null;
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(uri, v, null, null);
            uri = null;
        }

        void abort() {
            try {
                if (zos != null) zos.close();
            } catch (Exception ignored) {
            }
            zos = null;
            if (uri != null) {
                try {
                    cr.delete(uri, null, null);
                } catch (Exception ignored) {
                }
                uri = null;
            }
        }
    }
}
