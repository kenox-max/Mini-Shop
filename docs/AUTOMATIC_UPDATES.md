# Fen Shop — Automatic Android Updates Guide

This project uses **GitHub Actions** + **GitHub Releases** + **Firestore (`app_config/latest_release`)** to notify and update **every installed Fen Shop device** (`com.aistudio.minishop.kxrqtw`) automatically—no manual email invitations required. **Firebase App Distribution** stays enabled as an optional secondary channel for tester emails.

### One-Time Setup for Automatic All-User Updates
1. **Deploy updated `firestore.rules`** so installed apps can read public `app_config/latest_release` metadata (only admins and the CI service account can write it).
2. **Grant the CI service account Firestore write access**: In Google Cloud / Firebase Console → **IAM**, give the service account used in `FIREBASE_SERVICE_ACCOUNT_JSON` the **Cloud Datastore User** (`roles/datastore.user`) role.
3. **Ensure APK downloads are publicly reachable**: If `kenox-max/Mini-Shop` is a **public** GitHub repository, GitHub Releases download URLs work automatically for all users. If your source repo is **private**, set the GitHub Actions variable `APK_DOWNLOAD_URL` to a public HTTPS APK URL (e.g., Firebase Storage or a public releases-only repo).

Existing Firestore configuration (`ai-studio-android-minishop-ef908aa5-edc4-4adf-ac2d-13b7fdbbb514`), Room local database, and app architecture are untouched.

---

## 1. Required GitHub Repository Secrets

Go to **GitHub → `kenox-max/Mini-Shop` → Settings → Secrets and variables → Actions → New repository secret**, and add these **6** secrets:

| Secret Name | Where to Get It |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encode your existing `debug.keystore` file locally (single line, no line wraps). **Never commit this value.** |
| `STORE_PASSWORD` | Store password of the keystore above (for the existing Android `debug.keystore`, the standard default configured in `app/build.gradle.kts`). |
| `KEY_PASSWORD` | Key password of the keystore above (same as store password for the existing `debug.keystore`). |
| `GOOGLE_SERVICES_JSON_BASE64` | Base64-encode your updated `app/google-services.json` from Firebase Console (after adding the SHA fingerprints below). |
| `FIREBASE_APP_ID` | Firebase Console → **Project Settings → General → Your apps → Fen Shop (`com.aistudio.minishop.kxrqtw`) → App ID** (looks like `1:540606724291:android:aac2ccff61258e4fa1ca76`). |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Google Cloud / Firebase Console → **Project Settings → Service accounts** (or IAM → Service Accounts). Create a service account with the **Firebase App Distribution Admin** role (`roles/firebaseappdistro.admin`), create a JSON key, and paste the full JSON content. |

### Helper Commands to Base64-Encode Locally (Do Not Paste Output in Chat)

- **macOS / Linux:**
  ```sh
  base64 -w 0 debug.keystore            # Linux (macOS: base64 -i debug.keystore | tr -d '\n')
  base64 -w 0 app/google-services.json  # Linux (macOS: base64 -i app/google-services.json | tr -d '\n')
  ```
- **Windows PowerShell:**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("debug.keystore")) | Set-Clipboard
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("app\google-services.json")) | Set-Clipboard
  ```

### Optional GitHub Repository Variables (Settings → Variables → Actions)

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `VERSION_CODE_BASE` | `1` | Offset added to `github.run_number` so `versionCode = VERSION_CODE_BASE + github.run_number`. |
| `APP_VERSION_BASE` | `1.0` | Prefix for automatic `versionName` (produces `1.0.<versionCode>`). |
| `FIREBASE_TESTER_GROUP` | `fen-shop-testers` | Firebase App Distribution tester group alias that receives builds. |
| `EXPECTED_CERT_SHA1` | Current `debug.keystore` SHA-1 | Override only when migrating to a production signing key. |
| `EXPECTED_CERT_SHA256` | Current `debug.keystore` SHA-256 | Override only when migrating to a production signing key. |

---

## 2. Firebase App Distribution Setup

1. Open **Firebase Console → Project `gen-lang-client-0868578748` → Release & Monitor → App Distribution**.
2. Click **Get started** if not yet enabled.
3. Open **Testers & Groups → Add group** and create a group with alias: `fen-shop-testers` (or set `FIREBASE_TESTER_GROUP` in GitHub Variables to match your group alias).
4. Add tester Google account emails (including shop owner emails who need in-app updates).
5. Testers receive an email invitation; they must accept it once and install/sign in with that Google account when prompted by **Check for Updates**.

---

## 3. Firebase SHA-1 / SHA-256 Registration (Google Sign-In!)

The existing `app/google-services.json` lists 3 SHA-1 hashes, and **none of them match** the current `debug.keystore` certificate:

- **SHA-1:** `D4:7A:5D:76:2A:26:F9:E1:F6:BE:29:B0:73:A9:ED:2C:1C:31:42:B2`
- **SHA-256:** `2D:13:27:45:3C:6F:BD:D5:EA:D8:65:D0:B6:B1:36:F5:09:FE:50:B2:17:19:35:CC:12:8F:EA:59:17:90:8C:16`

Register both fingerprints:

1. Firebase Console → **Project Settings → General → Your apps → `com.aistudio.minishop.kxrqtw`**.
2. Click **Add fingerprint** and add the **SHA-1** above.
3. Click **Add fingerprint** again and add the **SHA-256** above.
4. Download the updated `google-services.json`.
5. Base64-encode the updated file and store it in the `GOOGLE_SERVICES_JSON_BASE64` GitHub Secret.

Without registering this SHA-1, **Google Sign-In** will fail on APKs signed with this certificate.

---

## 4. App Check Verification

`AppCheckInit.kt` uses:
- **Debug builds (`BuildConfig.DEBUG == true`):** `DebugAppCheckProviderFactory`
- **Release builds (`BuildConfig.DEBUG == false`):** `RecaptchaAppCheckProviderFactory` using `recaptcha_site_key` from `app/src/main/res/values/firebase_applet_config.xml`.

Make sure `app/src/main/res/values/firebase_applet_config.xml` stays in the repository so release CI builds configure App Check properly. Do **not** switch release builds to Play Integrity while distributing sideloaded APKs outside Google Play.

---

## 5. Untracking Sensitive Files from Git (Without Deleting Local Copies)

If any sensitive file is already tracked in Git, run:

```sh
git rm --cached debug.keystore debug.keystore.base64
# Optional if you want google-services.json restored solely from GitHub Secrets:
# git rm --cached app/google-services.json
git commit -m "chore: stop tracking signing keystore files"
```

---

## 6. Version Management & Failed-Run Recovery

- Every new workflow run automatically computes `versionCode = VERSION_CODE_BASE + github.run_number` (with default base `1`, run #1 produces `versionCode = 2`, strictly higher than the existing `1`).
- Concurrency protection (`cancel-in-progress: false`) guarantees runs never collide on the same `versionCode`.
- **If a run fails before upload:** Simply push a fix or trigger **Run workflow** manually (`workflow_dispatch`). GitHub increments `run_number`, so the next successful build gets a strictly higher `versionCode`.
- **If you ever need to jump past a previously uploaded `versionCode` (e.g., after re-running an older workflow or uploading manually):** Increase the `VERSION_CODE_BASE` repository variable in GitHub so `VERSION_CODE_BASE + github.run_number` exceeds the highest `versionCode` in Firebase App Distribution.

---

## 7. Temporary Signing Compatibility & Future Production Key Migration

Because existing Fen Shop installations were signed with `debug.keystore`, this workflow **temporarily preserves that exact certificate** so users can update in place without uninstalling. Because `app/build.gradle.kts` `signingConfigs.release` uses `keyAlias = "upload"`, the workflow renames `androiddebugkey` → `upload` *only on the temporary runner copy* of the keystore — leaving the private key, certificate, and `app/build.gradle.kts` unchanged.

### Recommended Future Migration to a Dedicated Release Key

Using a debug keystore for long-term distribution is insecure because default debug credentials are publicly known. When ready to migrate:

1. **Have all shop owners enable/confirm Google Drive Encrypted Backup** (Settings → Google Drive Auto-Backup) and export a local `.msbak` backup. Local Room data is wiped if Android requires uninstalling due to a signature change; Firestore cloud data stays safe.
2. Generate a dedicated upload keystore locally (never commit it):
   ```sh
   keytool -genkeypair -v -keystore fen-shop-release.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
3. Store the new keystore Base64 and strong random passwords in `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD`.
4. Add the new keystore's **SHA-1** and **SHA-256** fingerprints in Firebase Console and refresh `GOOGLE_SERVICES_JSON_BASE64`.
5. Set `EXPECTED_CERT_SHA1` and `EXPECTED_CERT_SHA256` GitHub Variables to the new fingerprints.
6. Note: if you ever publish to **Google Play Store**, move `implementation(libs.firebase.appdistribution)` to a dedicated non-Play build variant (keeping only `firebase-appdistribution-api` for Play Store builds) to comply with Google Play self-update policies.
7. Trigger a release build, perform **one** uninstall + reinstall onto the new key, restore backup if needed, and all future updates will install in place permanently.
