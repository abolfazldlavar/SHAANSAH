# Google account sign-in setup

SHAANSAH now includes Firebase Authentication with Google Credential Manager. The sign-in flow is implemented in the app, but it cannot authenticate until the game owner configures a Firebase Android app.

## Required one-time project setup
1. Create a Firebase project and register Android package `com.aistudio.shaansah.kprsaz`.
2. Enable Google as a sign-in provider in Firebase Authentication.
3. Download the matching `google-services.json` and place it at `app/google-services.json`. Do not commit private service credentials or OAuth secrets into public repositories.
4. Add the Firebase-generated Web client ID to `app/src/main/res/values/strings.xml` as `google_web_client_id`, replacing the `YOUR_WEB_CLIENT_ID...` placeholder. Add matching values to language-specific resource folders if needed.
5. Add the SHA-1/SHA-256 signing certificate fingerprints for the debug and release signing keys in Firebase/Google Cloud OAuth settings.
6. Build and test Google sign-in on a real Android device.

## Current behavior and limits
- The Settings dialog exposes a Google sign-in action.
- Credential Manager obtains a Google ID token and Firebase Auth exchanges it for a Firebase user session.
- The UI reports missing Firebase configuration and missing OAuth client ID instead of pretending sign-in succeeded.
- Authentication is not cloud-save synchronization. Save-slot upload/download, cross-device sync and account linking for cloud progress are separate future work.
