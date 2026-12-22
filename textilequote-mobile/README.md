# TextileQuote mobile (React Native)

Android app for the sales team: dashboard, quotations with the full approval and customer
workflow, a quotation builder whose totals are always calculated by the server, approvals,
customers, and the machine catalogue with camera/gallery photo upload. Issued PDFs open and are
shared through time-limited share links created by the backend.

## Design notes
- **Secure session.** Access and refresh tokens and the server address are stored with
  `react-native-keychain` (Android Keystore, `WHEN_UNLOCKED_THIS_DEVICE_ONLY`), never in plain
  storage. An expired access token is refreshed once; if that fails, the user signs in again.
- **No money arithmetic in the app.** All amounts come from the API as decimal strings and are
  only formatted for display (`src/utils/format.ts`). Edits are previewed through
  `POST /quotations/calculate`.
- **Permissions follow the server.** Buttons appear only when the quotation's `actions` (computed
  by the backend) allow them; the backend enforces every rule again.
- **Few native modules.** Navigation is a small in-app stack per tab (`src/nav/Navigator.tsx`);
  sharing uses React Native's built-in `Share` and `Linking`. Native modules: keychain, image
  picker, safe-area context.

## Running in development
```bash
npm install
npm start            # Metro
npm run android      # emulator or device
```
The sign-in screen asks for the server address. In debug builds it defaults to
`http://10.0.2.2:8080` (the host machine from the Android emulator).

## Release APK
```bash
cd android
./gradlew assembleRelease
# output: android/app/build/outputs/apk/release/app-release.apk
```
Release builds only allow **HTTPS** servers (cleartext traffic is disabled).

Signing: provide your upload key through environment variables or `~/.gradle/gradle.properties`
(never commit them):
```
TQ_UPLOAD_STORE_FILE=/secure/path/textilequote-upload.jks
TQ_UPLOAD_STORE_PASSWORD=...
TQ_UPLOAD_KEY_ALIAS=textilequote
TQ_UPLOAD_KEY_PASSWORD=...
```
Without them the release build is signed with the debug key: fine for installing and testing,
not for publishing on Google Play.

## Tests
```bash
npm test     # Jest: formatting, API client (envelope, refresh, errors), app start-up
npx tsc --noEmit
```
