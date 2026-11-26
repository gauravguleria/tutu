# Tutu voice app

Say the wake word, then a command. The app works with two categories, and you choose which app each uses in Settings:

- **Phone:** "call Dingli" finds the contact and calls.
- **Maps (Google app):** "open map, navigate to Dehradun" starts navigation.

Music is not set up yet; saying a music command just replies that it isn't set up.

Each category has an on/off switch. If a category is off, its commands do nothing. The wake word is also a setting, so the phone and car can use different words.

**Status:** source written, not yet compiled or tested on a phone. The openWakeWord pipeline in `WakeWordEngine.kt` was written from openWakeWord's published design and needs testing.

## One-time setup

1. **Wake-word models.** Download `melspectrogram.onnx` and `embedding_model.onnx` from the openWakeWord project and put them in `app/src/main/assets/models/`. These are shared by every wake word.
2. **Your wake word.** Train "tutu" with openWakeWord's training notebook (no account needed), producing `tutu.onnx`. Put it in `app/src/main/assets/models/`, or import it in the app's Settings later.
3. **Gradle wrapper.** Open the folder in Android Studio once so it creates the Gradle wrapper files.
4. **Signing key (once, keep it safe):**
   ```
   keytool -genkeypair -v -keystore release.jks -alias tutu -keyalg RSA -keysize 2048 -validity 10000
   ```
   Every release must use the same key, or the phone refuses the update.
5. **Local config.** Create `local.properties` in the project root (not committed):
   ```
   GITHUB_REPO=your-username/tutu-voice
   ```
6. **GitHub.** Push the project and make the repo public, so the app can read releases without a login. Add these repository secrets:
   - `KEYSTORE_BASE64` (`base64 -w0 release.jks`)
   - `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`tutu`), `KEY_PASSWORD`

## Releasing a new version

```
git tag v1.0.1
git push --tags
```
GitHub builds the APK and attaches it to a release. In the app, tap **Check for update**.

## First run on the phone

- Tap **Settings** and choose which apps to use for each category.
- Tap **Start listening** and grant the permissions.
- On OnePlus, set the app's battery to **Unrestricted** (Settings → Apps → Tutu → Battery). Otherwise the phone may stop listening in the background.

## Known limits

- Background calls and map launches may be blocked by Android's background rules. If that happens, tell me and we'll add a notification-based fallback.
- Only apps that handle the standard action for a category show up in Settings. Other apps are added one at a time.
- Battery figures are estimates. Android doesn't give apps the exact per-app number; use Settings → Battery for that.
