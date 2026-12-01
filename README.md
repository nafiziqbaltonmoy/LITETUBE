# LiteTube

A tiny YouTube-style video app for old Android tablets (Android 5.0+).
No external libraries, so the APK is only a few hundred KB.

It shows trending videos, lets you search, and plays videos (360p/720p where available)
using a public [Invidious](https://invidious.io) server as the backend.

## Build the APK on GitHub (no Android Studio needed)

1. Create a new GitHub repository and upload everything from this folder
   (keep the `.github` folder - it contains the build script).
   Easiest: unzip, then drag all files into the "Add file -> Upload files" page.
2. Open the **Actions** tab. The "Build APK" workflow runs automatically on push
   (or press **Run workflow**).
3. When it finishes (about 3-5 minutes), open the run and download the
   **LiteTube-apk** artifact. Unzip it to get `app-debug.apk`.
4. Copy the APK to the tablet, allow "Install from unknown sources", and install.

## If videos don't load

Public Invidious servers come and go, and many block automated apps.
In the app: Menu -> Settings -> type another server address
(see https://docs.invidious.io/instances/) or your own.

## Notes

- "Compatibility mode" (on by default) skips SSL certificate checks. Android 5 does not
  trust the newer certificate authorities most sites use, so without it connections fail.
  It also routes video through a small local proxy inside the app so the old player can
  play https streams. Turn it off in Settings if your tablet has been updated.
- Only combined video+audio streams are used (up to 720p), which is what old
  hardware can decode smoothly.
