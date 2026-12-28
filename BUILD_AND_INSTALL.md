# Build & Install Instructions

## Option 1: Free Cloud Build via GitHub Actions (No PC SDK Required)
1. Create a free GitHub repository and push the contents of this project.
2. Open the **Actions** tab and run **Build JARVIS Android APK** (`.github/workflows/build-apk.yml`).
3. Download the generated `JARVIS-debug-apk` artifact and copy the `.apk` to your Android phone.
4. Enable "Install unknown apps" for your file manager and install the APK.

## Option 2: Local Build in Android Studio
1. Open this folder in Android Studio (Koala or newer) with JDK 17.
2. Allow Gradle sync to download dependencies.
3. Run **Build > Build Bundle(s) / APK(s) > Build APK(s)** or run:
   ```bash
   gradle testDebugUnitTest assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
