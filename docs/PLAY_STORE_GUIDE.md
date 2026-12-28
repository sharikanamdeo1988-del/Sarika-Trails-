# Publishing to Google Play Store

1. **Create a signed Android App Bundle (AAB):**
   ```bash
   ./gradlew :app:bundleRelease
   ```
2. **Update version info** in `app/build.gradle.kts` (`versionCode` and `versionName`) before each release.
3. **Prepare Play Store assets:**
   - 512×512 app icon (PNG)
   - 1024×500 feature graphic
   - 2–8 phone screenshots
   - Privacy policy URL explaining that Free AI Hub stores bookmarks locally on device with no ads or tracking
4. **Upload AAB** in Google Play Console under **Release → Testing → Internal testing**, verify on a real device, and promote to **Production**.
