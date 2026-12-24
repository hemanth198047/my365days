# Mobile app
Expo (React Native) app for Android and iOS in `mobile/`. It talks to the same API as the web app.

## Run while developing
1. Start the backend (`scripts/start.sh dev`) on a computer on the same network as the phone.
2. `cd mobile && npm install && npm start`, then open the QR code in Expo Go, or press `a` / `i` for an emulator or simulator.
3. On the sign-in screen enter the server address, for example `http://192.168.1.20:8080`. Plain http is accepted only for local network addresses.

Set `EXPO_PUBLIC_API_URL` to pre-fill the address.

## Store builds
Needs your own accounts and signing keys; none are in this repository.
- Change `ios.bundleIdentifier` and `android.package` in `app.json` to identifiers you own, and replace the placeholder icons in `assets/`.
- Build with `npx eas-cli@latest build -p android` or `-p ios`. iOS needs an Apple Developer membership; Play needs a developer account.
- Production builds must use an `https://` server.

## Checked so far
Type-check and Metro bundling for both platforms. The app has **not** been run on a device or emulator, and no store build has been made.

## Not in the mobile app yet
Registration, calendar and plan editing, coach, family setup, money, study and other areas. Use the web app for these.
