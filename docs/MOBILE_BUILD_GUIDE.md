# Mobile app
Expo (React Native) app for Android and iOS in `mobile/`. It talks to the same API as the web app.

## Run while developing
1. Start the backend (`scripts/start.sh dev`) on a computer on the same network as the phone.
2. `cd mobile && npm install && npm start`, then open the QR code in Expo Go, or press `a` / `i` for an emulator or simulator.
3. On the sign-in screen enter the server address, for example `http://192.168.1.20:8080`. Plain http is accepted only for local network addresses. You can create an account in the app.

Set `EXPO_PUBLIC_API_URL` to pre-fill the address.

## Store builds
Needs your own accounts and signing keys; none are in this repository.
- Change `ios.bundleIdentifier` and `android.package` in `app.json` to identifiers you own, and replace the placeholder icons in `assets/`.
- Run `npx eas-cli@latest init` once. It adds `extra.eas.projectId` to `app.json`, which push notifications need. The server also needs `EXPO_PUSH_ENABLED=true`.
- `eas.json` defines `development`, `preview` (an installable Android APK) and `production` profiles.
- Build with `npx eas-cli@latest build -p android` or `-p ios`. iOS needs an Apple Developer membership; Play needs a developer account.
- Production builds must use an `https://` server.

## Checked so far
Type-check and Metro bundling for both platforms. The app has **not** been run on a device or emulator, and no store build has been made.

## Web app only
Plan approval and goal editing, replanning, focus timer, calendar month and year views, routines and templates, family setup and budget, finance targets and charts, AI sharing choices, imports and connections, plan purchase. Dates and times are typed rather than picked.

## In-app purchases
`expo-iap` contains native code, so purchases need a development or store build (`eas build`), not Expo Go. Create subscription products in App Store Connect and Play Console with the ids listed in `STORE_PRODUCTS`. This has not been run.
