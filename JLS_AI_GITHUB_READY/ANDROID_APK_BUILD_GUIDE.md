# JLS AI Android APK build kit

This is the Android-ready Capacitor project source for JLS AI. The APK itself is not included because the current build environment does not have the Android SDK/build-tools or an installed Gradle toolchain. Build the APK with Android Studio or the included GitHub Actions workflow.

## Build on Windows with Android Studio
1. Install Node.js 20+ and Android Studio.
2. In Android Studio, install Android SDK Platform 35 (or the platform recommended by your installed Android Gradle Plugin) and Android SDK Build-Tools; install JDK 17.
3. Extract this ZIP.
4. Double-click `BUILD_ANDROID_APK.bat` or open Command Prompt in the extracted `JLS_AI` folder and run:
   ```bat
   npm install
   npm run build
   npx cap add android
   npx cap sync android
   ```
5. In Android Studio, open the `JLS_AI/android` folder.
6. For local-network HTTP testing, add `android:usesCleartextTraffic="true"` to the `<application ...>` element in `android/app/src/main/AndroidManifest.xml`. For production, use HTTPS instead.
7. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
8. Android Studio creates the debug APK at:
   `android/app/build/outputs/apk/debug/app-debug.apk`

## Build automatically with GitHub Actions
1. Upload the extracted project to a GitHub repository.
2. Open the repository's **Actions** tab.
3. Run **Build JLS AI Android APK** using **Run workflow**.
4. Download the `JLS-AI-debug-APK` artifact from the completed workflow.

## Connect the Android app to your AI server
The Android app cannot use `localhost` to reach Ollama running on your computer. `localhost` on Android means the phone itself.
1. Keep the phone and computer on the same Wi-Fi.
2. Find the computer's LAN IPv4 address (Windows: run `ipconfig` and look for IPv4 Address).
3. Start Ollama on the computer and allow LAN access. For a local test, configure Ollama with `OLLAMA_HOST=0.0.0.0:11434` and `OLLAMA_ORIGINS=*`, then restart Ollama. Restrict access with a firewall and do not expose the service directly to the public internet.
4. Start the JLS web-search server on the computer with `npm run dev` (or run the server separately on port 3001).
5. In JLS AI Settings on the phone, set:
   - Ollama server URL: `http://COMPUTER-IP:11434`
   - Web search server URL: `http://COMPUTER-IP:3001`
6. Set the SerpAPI key in the computer-side `.env` file for Google search.

For secure use outside your home/office network, host the API services behind HTTPS and use those HTTPS addresses in JLS settings.

## Notes
- This is a debug APK build path. A Play Store release needs a signed release build and a private signing key.
- Android APK installation may require allowing installation from the browser or file manager.
- Image analysis requires a vision-capable Ollama model such as `qwen2.5vl:3b`.
- A real Android APK must be compiled using Android SDK/build-tools; renaming the ZIP to `.apk` will not work.
