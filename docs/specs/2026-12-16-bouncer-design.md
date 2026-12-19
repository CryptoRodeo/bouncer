# Bouncer — design

A two-factor authenticator tool for the Light Phone III, submitted to Light's public Tool Library.

## Goal

Extend the SDK's example authenticator (`examples/authenticator`) with three features it lacks:

1. **HOTP** (counter-based codes) alongside TOTP.
2. **Manual entry** of accounts, for when there is no QR code.
3. **Encrypted backup and restore** that works with LightOS cloud backups.

FreeOTP-android is a behavioral reference only. No FreeOTP code is ported.

### Success criteria

- Codes match a reference authenticator for TOTP and HOTP accounts added by QR code and by hand.
- After setting a backup password, every account change produces an up-to-date encrypted backup file that LightOS backs up.
- Reinstalling the tool and restoring that file with the password brings back every account with the correct HOTP counters.
- The tool builds on Light's build server and passes lint and dependency validation.

### Non-goals

Account reordering, icons, search, Bluetooth sharing, importing FreeOTP backups, and an unencrypted export.

### Code style

Code should be concise and easy for a human to read: descriptive names, small focused files, flat control flow, and comments only where intent is not obvious. Follow the example's existing idioms.

## Repository

- A GitHub fork of `lightphone/light-sdk`, renamed `bouncer`, under the user's account. Remotes: `origin` is the fork and `upstream` is `lightphone/light-sdk`.
- SDK updates come in by merging an upstream **release tag** (`git fetch upstream --tags && git merge vX.Y.Z`), which also brings the matching `sdkVersion` in `gradle.properties`.
- The tool lives in `tool/`, replacing the sample. On merge conflicts in `tool/`, keep ours.
- `tool/lighttool.toml`:
  ```toml
  [tool]
  id = "io.github.cryptorodeo.bouncer"
  label = "Bouncer"
  versionCode = 1
  versionName = "1.0.0"
  permissions = ["android.permission.CAMERA"]
  capabilities = ["tool-manager-provider"]
  serverPackage = "com.lightos"
  ```
- `tool/build.gradle.kts` gains the example's Room/KSP/serialization plugins and `ksp(libs.androidx.room.compiler)`. No dependencies outside `allowed-dependencies.txt`.
- The example's code is copied into `tool/` under the package `io.github.cryptorodeo.bouncer` and then changed. There is no build dependency on the example module.

## Structure

```
otp/      Account, OtpType, OtpAlgorithm, OtpGenerator, Base32, OtpAuthUri
storage/  AccountEntity, AccountDao, AccountDatabase, AccountRepository, SecretCipher
backup/   BackupKey, BackupFile, BackupKeyStore, AutoBackup, Merge
ui/       one file per screen, plus AccountInput
ToolEntryPoint.kt
```

## Data model

- `Account(issuer, label, secret, type: OtpType, algorithm, digits, period, counter: Long)`. `OtpType` is `TOTP` or `HOTP`. TOTP ignores `counter`; HOTP ignores `period`.
- `AccountEntity` mirrors `Account`, but the secret is stored as `encryptedSecret` (AES-GCM, key in the Android Keystore, as in the example's `TotpSecretCipher`, now `SecretCipher`). Room schema version 1. No migration is needed because the package id is new.
- `OtpGenerator.hotp(secret, counter, digits, algorithm)` implements RFC 4226. `OtpGenerator.totp(...)` computes the counter from the time and calls `hotp`.
- `OtpAuthUri.parse(String): Result<Account>` accepts `totp` and `hotp` (with `counter`, default 0). `OtpAuthUri.format(Account): String` is its inverse.
- `AccountRepository` operations: `list`, `get`, `add` (replaces an existing account with the same issuer + label, as the example does), `update`, `delete`, `advanceCounter(id)`, `decryptSecret(id)`. Every change calls `autoBackup.write(allAccounts)`.

## Screens

```
Home ── tap account ──► Code ── EDIT ──► Account form (edit)
 │                        └── REMOVE ──► Confirm remove
 ├── ADD ──► Add choice ──► Scan QR ──► Code
 │                     └──► Account form (add) ──► Code
 └── BACKUP ──► Backup
```

All screens use the SDK pattern: `LightTopBar` with a back button, content, then `LightBottomBar`. Text entry goes through `editText(...)`.

- **Home**: account list (alphabetical, as in the example). Bottom bar: `ADD`, `BACKUP`.
- **Add choice**: rows "Scan QR code" and "Enter manually".
- **Scan QR**: the example's screen, unchanged apart from renames.
- **Code**:
  - TOTP: code with a countdown, as in the example.
  - HOTP: the current code and counter, plus a `NEXT` button that calls `advanceCounter` and shows the new code. Opening the screen never changes the counter.
  - Bottom bar: `EDIT`, `REMOVE`.
- **Account form** (add and edit, with a `LightViewModel`):
  - Fields: issuer, account name, secret (`password = true`), and a type row that switches between TOTP and HOTP when tapped.
  - An "Advanced" row opens a sub-screen for algorithm (SHA1/SHA256/SHA512), digits, and period (TOTP) or counter (HOTP). Defaults: SHA1, 6, 30, 0.
  - When editing, the secret field shows "unchanged" and replaces the secret only if a new one is entered. Stored secrets are never displayed.
  - Adding an account by hand whose issuer + name already exists is refused ("An account with this issuer and name already exists. Edit it instead."), so a typo can't overwrite a stored secret. Re-scanning a QR code still replaces the existing account, as in the example. Editing an account to a name another account already uses is refused the same way.
  - `SAVE` calls `AccountInput.validate(): Result<Account>`. Rules: the secret is non-empty valid Base32, digits are 6–8, period > 0, counter ≥ 0.
- **Confirm remove**: the example's screen.
- **Backup** (with a `LightViewModel`):
  - Shows whether backup is on, plus the last failure if there is one.
  - Actions: Set password / Change password / Turn off backups, and "Restore from import" (shown only when `import/` contains a `.bouncer` file).
  - Shows the steps for restoring on a new phone.

## Backup and restore

### Tool Manager folders

`ToolEntryPoint.getToolManagerManifest()` declares two `ClientLeafNode`s:

- `backup/` with `canBeBackedUp = true`. It holds `accounts.bouncer`.
- `import/` (not backed up). Its header text says: "Upload a Bouncer backup here, then open Bouncer > Backup > Restore."

### Key

- Setting a password: enter it twice (masked), at least 8 characters, with a warning that it cannot be recovered.
- The key comes from PBKDF2-HMAC-SHA256 with a random 16-byte salt and 600,000 iterations, giving a 256-bit AES key. It runs on `Dispatchers.Default` while the screen shows "Working…".
- `BackupKeyStore` stores the `BackupKey` (salt, iterations, AES key), encrypted by `SecretCipher`, in `files/backup_key.bin`, which is private and outside `files/shared`.
- Changing the password generates a new salt and key, then writes a backup immediately.
- Turning backups off deletes `backup_key.bin` and `backup/accounts.bouncer`. The UI notes that copies already in the cloud remain.

### File format (`BackupFile`)

```
"BNCR" | version: u8 = 1 | iterations: i32 | salt: 16 bytes | iv: 12 bytes | AES-256-GCM ciphertext
```

- The header (everything before the ciphertext) is passed to GCM as associated data, so tampering with it is detected.
- The plaintext is UTF-8 with one `OtpAuthUri.format(account)` line per account.
- Each write uses a fresh random IV and is written through `LightFileShare.writeBytes` (atomic temp file plus move), which also updates the modified time that LightOS backups go by.

### Automatic backup (`AutoBackup`)

- `write(accounts)` does nothing when no key is set.
- On failure the account change still succeeds. The failure message is stored and shown on the Backup screen until the next successful write.

### Restore

1. On a new phone, before turning on backup, the user downloads `accounts.bouncer` from the newest dated folder in their cloud backup that still has their accounts and uploads it to `import/` with the Tool Manager. (Turning on backup writes nothing while the phone has no accounts, so it can't bury the real backup with an empty one.)
2. Backup → "Restore from import" → enter password.
3. The tool derives the key from the file's salt and iterations and decrypts. A GCM authentication failure or a bad header shows "Wrong password or damaged file", and an unknown version shows "This backup needs a newer version of Bouncer".
4. `planRestore(existing, restored, unreadableIds)` is a pure function that matches on issuer + label (ignoring case). New accounts are added. A match whose secret the phone can still read is kept untouched, since it may have been re-enrolled after the backup; the only change is that an HOTP counter is raised if the backup's is higher. A match whose secret can't be read (Keystore key lost) is replaced by the backup's copy, keeping the higher HOTP counter.
5. On success the tool shows "Restored N accounts." (adding "Kept M already on this phone." when some were kept) and deletes the import file. If no backup key was set, the restore-derived key becomes the backup key. If one was set, it is kept. Either way a backup is written.

## Error handling

- **User input errors** (invalid fields, unsupported or malformed QR code, mismatched passwords, wrong restore password): a `LightFullscreenModal` with a plain message, and no state change.
- **Backup write failure**: as described under Automatic backup.
- **Keystore key missing**: the Code screen shows "This account can't be read on this phone — restore it from backup." instead of crashing.
- Other unexpected errors are not caught.

## Testing

JVM unit tests (`kotlin.test`):

- `OtpGenerator`: RFC 4226 HOTP vectors, RFC 6238 TOTP vectors (SHA1/SHA256/SHA512), and the example's existing tests.
- `OtpAuthUri`: parse/format round-trip for TOTP and HOTP; rejects a missing secret, invalid digits or period, and an unknown type.
- `AccountInput.validate`: each rule.
- `BackupFile`: round-trip; wrong password fails; a changed header byte fails; an unknown version is rejected. Tests use a low iteration count.
- `planRestore`: adds new accounts, keeps readable matches (raising a lower HOTP counter), replaces unreadable matches, and never lowers an HOTP counter.

Manual checklist in the LightOS emulator:

1. Add TOTP and HOTP accounts by QR code and by hand; codes match a reference authenticator.
2. HOTP `NEXT` advances the counter, and the counter survives restarting the tool.
3. Set a backup password, then Run Backup Now; `accounts.bouncer` appears in the emulator's backup folder.
4. Reinstall the tool, upload the file to `import/`, and restore; all accounts return with the correct counters.

Before submitting: `./gradlew :tool:testDebugUnitTest :tool:lint`, dependency validation passing, and one local `builder` container run.
