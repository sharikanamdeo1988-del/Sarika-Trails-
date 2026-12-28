# Release & APK Signing Guide

## Debug APK (Local)

```bash
./gradlew :app:assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

## Generating a Signed Release APK

1. Generate an upload keystore:
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Base64-encode the keystore:
   ```bash
   base64 -w 0 my-upload-key.jks > keystore.b64
   ```
3. Add these secrets in GitHub **Settings → Secrets and variables → Actions**:
   - `RELEASE_KEYSTORE_BASE64`: contents of `keystore.b64`
   - `STORE_PASSWORD`: your keystore password
   - `KEY_PASSWORD`: your key password
4. Push a commit to `main` or a version tag (`v1.0.0`). GitHub Actions runs **Unit Tests**, **Lint**, builds the signed **Release APK** (`FreeAIHub-release.apk`), and publishes it under **Releases**.
5. Never commit `.jks`, `.keystore`, or password files to Git.
