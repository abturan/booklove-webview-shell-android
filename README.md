# BookLove Android WebView

Single-screen Capacitor shell for Android. Defaults to `https://www.book.love` and can be overridden via `WEB_START_URL` or `START_URL`.

## Run
```bash
cd webview-android
WEB_START_URL=https://www.book.love/ npm run android
WEB_START_URL=https://www.book.love/ npm run android:live
```

## Features
- Start URL override + cleartext toggle (http vs https)
- `allowNavigation: ['book.love', '*.book.love']` (external links open in the system browser)
- UA append: `BookLoveApp/1.0`
- Push Notifications (Capacitor plugin; requires `google-services.json` in `android/app`)
- BookLoveIAP bridge for Play Billing (returns purchase token + orderId)
- Meta App Events SDK + native bridge plugin (`BookLoveMetaAds`)
- WebView debugging enabled in debug builds

## Icons & Splash
- Place `resources/icon.png` (1024x1024) and `resources/splash.png` (2732x2732 recommended)
- Generate with `npx @capacitor/assets generate`

## Notes
- App ID: `com.book.booklove`
- Add `google-services.json` for FCM before running the push plugin

## Meta SDK setup (Android)
1. Open `android/app/src/main/res/values/strings.xml`.
2. Replace:
   - `CHANGE_ME_FACEBOOK_APP_ID`
   - `CHANGE_ME_FACEBOOK_CLIENT_TOKEN`
3. Sync/run once:
   ```bash
   npm run android
   ```
4. In Meta Events Manager, select Android app data source and verify app events under **Test Events**.
