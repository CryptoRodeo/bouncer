# AGENTS.md

Context for working on Bouncer. Read this before changing code.

## What this is

Bouncer is a two-factor authenticator tool for the Light Phone III (LightOS). It shows TOTP and HOTP codes, adds accounts by QR code or by hand, and keeps an encrypted backup that LightOS can upload to the user's cloud storage.

Kotlin, Jetpack Compose, [Light's SDK](https://github.com/lightphone/light-sdk), Room and the Android Keystore. Tool id: `io.github.cryptorodeo.bouncer`.

## Layout

All code lives in `tool/`, under `src/main/kotlin/io/github/cryptorodeo/bouncer/`:

- `otp/`: plain Kotlin, no Android.
  - `Account` and `StoredAccount` (an account without its secret).
  - `OtpGenerator` (RFC 4226 / 6238).
  - `OtpAuthUri` (reads and writes `otpauth://` links).
  - `Base32`.
- `backup/`:
  - `BackupKey` (PBKDF2 key from the password).
  - `BackupFile` (encrypted file format).
  - `RestorePlan` (what a restore saves).

  These three are plain Kotlin. `BackupKeyStore` and `AutoBackup` use Android.
- `storage/`:
  - Room (`AccountEntity`, `AccountDao`, `AccountDatabase`).
  - `SecretCipher` (AES-GCM with a Keystore key).
  - `AccountRepository`.
- `ui/`:
  - One file per screen.
  - `BouncerScreen`, the shared frame.
  - `AccountInput`, which validates the manual-entry form and is plain Kotlin.
- `ToolEntryPoint.kt`: declares the Tool Manager folders `backup/` (backed up by LightOS) and `import/` (where users upload a backup to restore).

Tests are in `tool/src/test/`. They are JVM unit tests for the plain-Kotlin code.

## Building

The tool builds inside a clone of Light's SDK. Check out the SDK version named by `sdkVersion` in `gradle.properties`, and replace the SDK's `tool/` with a link to this repo's `tool/` (the README has the commands). Then, from the SDK folder, with JDK 17:

```bash
./gradlew :tool:testDebugUnitTest   # unit tests
./gradlew :tool:lint                # lint (RestrictedApi is an error)
./gradlew :tool:installDebug        # install on a phone or emulator
```

## Light SDK rules

- Use only dependencies on the SDK plugin's allowlist (`plugin/src/main/resources/com/thelightphone/plugin/allowed-dependencies.txt`).
- No reflection. The SDK's build check rejects it, including `javaClass`.
- Never edit `AndroidManifest.xml`, and don't set `applicationId`, `versionCode`, `versionName` or `namespace` in Gradle. All of it comes from `tool/lighttool.toml`.
- Light's build server reads only `gradle.properties`, `tool/lighttool.toml`, `tool/build.gradle.kts` and `tool/src/main/`.
- Committed `serverPackage` must be `com.lightos`. Testing on the LightOS emulator needs `com.thelightphone.sdk.emulator` locally, plus `systemProp.lightSdk.allowAltServerPackage=true` in `~/.gradle/gradle.properties`. Never commit the emulator value.
- Every release raises `versionCode` in `tool/lighttool.toml`.

## Rules the code must keep

- **All account changes go through `AccountRepository`.** Its write methods are `@Synchronized` and each ends with a backup write. A failed backup is recorded in `lastError` and never undoes or blocks the change.
- **Secrets are never shown or logged.** They stay out of the UI, logs, `toString()` and exception messages; `Account` and `AccountInput` override `toString()`. The edit form shows "unchanged" instead of the stored secret.
- **HOTP counters only go forward.** Only NEXT (`advanceCounter`) moves the counter. Viewing a code never does, and a restore never lowers it.
- **Restore never replaces a working account.**
  - If the phone already has the account and can read its secret, it is kept. Only an HOTP counter can be raised from the backup.
  - Only accounts whose secret can't be read (lost Keystore key) are replaced.
  - If backup is already on, the current backup password is kept. Otherwise the backup file's password is adopted.
- **Accounts match on issuer + account name, ignoring case.** Adding a duplicate by hand is refused. Re-scanning a QR code replaces the account.
- **Backup file format:** `"BNCR"` | version byte `1` | iterations (int32) | salt (16 bytes) | IV (12 bytes) | AES-256-GCM ciphertext.
  - The header is the GCM associated data.
  - The plaintext is one `otpauth://` link per line.
  - The key comes from PBKDF2-HMAC-SHA256 with 600,000 iterations. Decoding refuses more than 2,000,000.
  - Any format change needs a new version byte, and old versions must still restore.
- Turning backup on with no accounts writes no file, so an empty backup can't bury a real one in the cloud.

## SDK quirks

- `editText` delivers its result before its editor screen closes, and two editors in a row share one text field. Open a follow-up prompt from a `LaunchedEffect` on the calling screen, as `BackupScreen` does for "Confirm password".
- `editText` may show its editor as a separate screen, which takes the calling screen out of composition. Keep form state in the ViewModel or a screen property, not in `remember`.
- The initial screen gets no `onScreenShow` at launch, so load in `init` too.
- A `navigateTo` result callback fires only when the child returns a non-null result.

## Testing

- **Plain-Kotlin code:** test first. Use the RFC test vectors for codes, and round-trip tests for `otpauth://` links and the backup format.
- **Android-bound code (Room, Keystore, file sharing, screens):** check on the LightOS emulator (the SDK's `docs/system_app`).
  - On Android 14, the emulator app needs a privapp allowlist for `MEDIA_CONTENT_CONTROL` and `DELETE_PACKAGES`, or the system won't boot.
  - Drive the UI with `adb`: `uiautomator dump` exposes Compose text, `input text` types, and taps go on the editor's SUBMIT, not the Enter key.

## Code style

Concise and easy to read. Let names and small functions carry the meaning, and add a comment only where the intent isn't obvious. Match the surrounding code.
