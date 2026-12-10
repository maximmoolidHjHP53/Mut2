# Mut2 authentication setup

Do these steps once. Keep the keystore file out of the repo.

## 1. Create the release keystore (Termux)

    keytool -genkeypair -v -keystore ~/mut2-release.jks -alias mut2 -keyalg RSA -keysize 2048 -validity 10000
    base64 -w 0 ~/mut2-release.jks > ~/mut2-keystore.b64

Back up `mut2-release.jks` somewhere safe. If you lose it, you cannot publish updates under the same Google sign-in.

## 2. Get the SHA-1 fingerprint

    keytool -list -v -keystore ~/mut2-release.jks -alias mut2

Copy the `SHA1:` value.

## 3. Google Cloud Console

Project → APIs & Services → OAuth consent screen: configure it.

Credentials → Create OAuth client ID:

- **Android**: package name `com.mut2`, SHA-1 from step 2.
- **Web application**: copy the **Client ID** and **Client secret**.

Debug builds from CI are signed with the debug key, which has a different SHA-1. To test Google sign-in on those builds, also add an Android client with the debug SHA-1:

    keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android

## 4. Supabase

Authentication → Providers → Google: enable it and paste the Web **Client ID** and **Client secret**.

Authentication → Providers → Email: enabled. Decide whether email confirmation is required. The app handles both.

## 5. GitHub Secrets

Repo → Settings → Secrets and variables → Actions:

| Secret | Value |
| --- | --- |
| `SUPABASE_URL` | `https://<project-ref>.supabase.co` |
| `SUPABASE_PUBLISHABLE_KEY` | your publishable key |
| `GOOGLE_WEB_CLIENT_ID` | the Web client ID from step 3 |
| `KEYSTORE_BASE64` | contents of `~/mut2-keystore.b64` (for the signing batch) |
| `KEYSTORE_PASSWORD` | keystore password (for the signing batch) |
| `KEY_ALIAS` | `mut2` (for the signing batch) |
| `KEY_PASSWORD` | key password (for the signing batch) |

The CI workflow reads the first three now. The keystore secrets are used once release signing is added.

## 6. Local Termux build

Add the Web client ID to `~/.gradle/gradle.properties`:

    GOOGLE_WEB_CLIENT_ID=<your web client id>.apps.googleusercontent.com

## 7. Database

Apply the migration with the Supabase CLI. Run it against a staging project first if you have one:

    supabase db push

`0004_mut2_auth_and_feed_patch.sql` adds columns, a new-user trigger, and RLS on `profiles`. Check the app's current reads of `profiles` before applying, because RLS will restrict them to signed-in users.
