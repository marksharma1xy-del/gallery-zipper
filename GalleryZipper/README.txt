GALLERY ZIPPER - HOW TO GET THE APK (no coding needed)
=======================================================

This folder is the full app. You do NOT edit anything. You upload it to
GitHub (free) and GitHub builds the APK for you in about 5 minutes.
Do this on a PC.


PART 1 - BUILD THE APK
----------------------
1. Go to https://github.com and log in (or "Sign up" - it is free).

2. Top right, click the "+" icon, then "New repository".

3. Repository name:  GalleryZipper
   Choose "Public". Leave everything else alone.
   Click the green "Create repository" button.

4. On the next page, click the blue link "uploading an existing file".

5. Open this unzipped GalleryZipper folder on your PC.
   Press Ctrl+A to select EVERYTHING inside it (including the
   ".github" folder), and DRAG it all into the GitHub page.
   Wait until the upload finishes (all files listed).

6. Scroll down, click the green "Commit changes" button.

7. Click the "Actions" tab (top of the repo page).
   - If it asks "I understand my workflows, go ahead and enable them",
     click that button.
   - You will see a build called "Build APK" running (yellow circle).
   - Wait ~3 to 6 minutes until it turns into a GREEN tick.

8. Go back to the repo main page (click "GalleryZipper" at top).
   On the right side click "Releases" -> "Gallery Zipper build 1".
   Under "Assets" click  GalleryZipper.apk  to download it.


PART 2 - INSTALL ON YOUR PHONE
------------------------------
9.  Send GalleryZipper.apk to your phone (USB cable, Telegram,
    Google Drive, etc.).

10. Tap the APK on the phone. If Android says "install unknown apps",
    tap Settings and switch ON "Allow from this source", then go back.

11. If Play Protect warns about an unknown app, tap "Install anyway"
    (it warns because the app is homemade, not from Play Store).

12. Open "Gallery Zipper".


PART 3 - USE IT
---------------
13. Tap the FROM date and pick the start day.
14. Tap the TO date and pick the last day (that day is included).
15. Tap "Export PHOTOS to ZIP" or "Export VIDEOS to ZIP".
16. First time only: Android asks for permission to photos/videos.
    Tap "Allow" (or "Allow all"). Do NOT choose "Select photos".
17. Keep the app open and the screen on until it says "Done!".
18. Your ZIP is in:  Downloads > GalleryZipper
    Inside the ZIP, files are sorted into one folder per day.


GOOD TO KNOW
------------
- Works on Android 10 and newer.
- Very big exports (over ~1.5 GB) are split automatically into
  _part1, _part2 ... ZIPs so they always open properly.
- Same file names are never overwritten; the app renames duplicates.
- The date used is the date the photo/video was taken. If a file has
  no taken-date, the date it was added to the phone is used.


IF STEP 7 SHOWS NO "Build APK" (the .github folder did not upload)
------------------------------------------------------------------
a. On the repo page click "Add file" -> "Create new file".
b. In the name box type exactly:  .github/workflows/build.yml
   (typing the slashes makes the folders)
c. Open the file "build.yml" from this folder in Notepad, copy ALL of
   it, paste into the big GitHub box.
d. Click "Commit changes". The build then starts by itself.


IF THE BUILD TURNS RED (X)
--------------------------
Click the failed run, copy the red error text, and send it to Claude.
I will fix the code and give you a new zip.
