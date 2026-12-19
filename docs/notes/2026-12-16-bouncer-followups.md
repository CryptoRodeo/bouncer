# Bouncer follow-ups

Open items from the 2026-12-16 build (see the spec and plan in docs/). None block merging; the first three block publishing.

## Emulator checklist results (2026-12-17, LightOS emulator, driven over adb)

Passed: Import/Backup folders exist on a fresh install; turning backup on with no accounts writes no file; manual TOTP add (lowercase, spaced secret) matches RFC 6238; first account writes a 163-byte `BNCR` v1 / 600,000-iteration backup with no plaintext names or secrets; manual HOTP at counter 5 matches RFC 4226, NEXT advances to 6 and survives a restart, viewing never advances it; invalid secret and case-insensitive duplicate are refused; editing only the issuer keeps the secret; wrong restore password shows "Wrong password or damaged file." and keeps the import file; restore on a fresh install adopts the file's password and deletes the import file; restore with backup already on keeps the current password, keeps readable accounts, raises the HOTP counter and adds new accounts ("Restored 1 account. Kept 2 already on this phone."); mismatched and short passwords are refused; remove and turn-off work.

Found and fixed: the backup password confirm prompt was closed instantly or pre-filled with the first entry (SDK `TextEditorScreen` completes before closing, and back-to-back editors share one text field). BackupScreen now opens the confirm prompt from a `LaunchedEffect` once it is shown again. Worth reporting both SDK behaviours upstream to Light.

Not covered over adb: scanning a real QR code with the camera (parsing is unit-tested); uploading through the Tool Manager in a browser and LightOS cloud upload ("Run Backup Now"), which need the browser/OAuth flow in docs/backups.

## Before publishing

1. Try the QR scan and the Tool Manager upload / cloud backup by hand on the emulator (see above).
2. Run Light's builder container locally (in the SDK repo: builder/README.md) or accept the first dashboard build as the check.
3. Upgrade to the newest SDK release when convenient (0.4.7 is out; Bouncer is tested on 0.4.6).

## Known minor issues (reviewed, deferred)

- **Task 2:** Base32.normalize strips only space/'='; tabs/newlines/hyphens rejected (spec-compliant)
- **Task 2:** Base32.isValid accepts 2-char secrets (1 byte) — weak but valid per spec
- **Task 2:** OtpGenerator relies on callers validating (period=0 / empty secret throw) — all write paths validate via Account.validationError
- **Task 2:** OtpAlgorithm.fromName has no direct test (exercised by Task 3 tests)
- **Task 3:** host failing to parse shows "Unsupported code type: null"
- **Task 3:** parseQuery drops params without '=' and last duplicate wins (untested)
- **Task 3:** no test for issuer-param vs path-prefix mismatch branch
- **Task 3:** catch in OtpAuthUri.decode is unreachable (java.net.URI pre-validates escapes) — candidate to remove for simplicity
- **Task 4:** coverage gaps — padded '====' secret via validate, whitespace/overflow numbers, typed secret precedence over keptSecret
- **Task 4:** DEFAULT_PERIOD = 30 duplicates Account's default
- **Task 5:** no minimum iteration count; a restore from a low-iteration file carries that weak key forward (needs the password to craft; tests rely on 1,000 iterations)
- **Task 5:** AAD protection not isolated by tests (every header field already changes key/IV)
- **Task 5:** one unparseable decrypted line fails the whole restore with "Wrong password or damaged file."
- **Task 5:** aesKey / password chars never zeroed (String password makes this moot)
- **Task 5:** no file-size cap in decode (caller's concern, Task 7/11)
- **Task 6:** merge uses Unicode ignoreCase while SQLite NOCASE folds ASCII only — non-ASCII case variants could duplicate (counter only ever raised, harmless)
- **Task 6:** coverage gaps — HOTP case-insensitive match, equal counters, non-matching label, multi-account lists, HOTP->TOTP direction
- **Task 7:** merge (Unicode ignoreCase) vs DAO NOCASE (ASCII) mismatch can duplicate non-ASCII case variants on restore (see Task 6 minor)
- **Task 7:** update() on a vanished id throws from checkNotNull instead of a Result failure
- **Task 7:** restore not wrapped in a Room transaction (partial restore possible; re-run safe)
- **Task 7:** lastError shows raw exception text (MissingKeyException message misleading for backups; I/O paths)
- **Task 7:** BackupKeyStore.save doesn't fsync temp file; stale .tmp on failed rename
- **Task 7:** AccountEntity data class with ByteArray field (reference equals)
- **Task 7:** repository.backup is public, so callers can still bypass turnOffBackup (Task 11 must use repository.turnOffBackup())
- **Task 8:** password mask leaks secret length ("•".repeat(len))
- **Task 8:** TOTP ticker delay(1000) drifts vs second boundary (countdown can skip a second)
- **Task 8:** issuer/label rendering duplicated in CodeDisplay and AccountListRow; CodeDisplay not a ColumnScope extension
- **Task 9:** double-tap CONFIRM on remove can goBack twice (pops an extra screen)
- **Task 9:** two different QR strings in quick succession can add twice
- **Task 9:** CodeScreen shows "Loading…" forever if the account vanished; first load runs twice (init + onScreenShow)
- **Task 10:** edit-mode load can overwrite fields typed before it finishes; keptSecret not @Volatile
- **Task 10:** double-tap SAVE can goBack twice (same pattern as Task 9 CONFIRM)
- **Task 10:** edit-mode repository.get not guarded; exists+add not atomic (single-user UI)
- **Task 11:** non-BackupException errors (I/O, Keystore, SQLite) and lastError shown as raw text
- **Task 11:** runCatching also catches Error (e.g. OOM on a huge import file); acceptable at UI boundary
- **Task 11:** a failed deleteImport after a successful restore reports an error
- **Task 11:** menu label "Turn on backup" vs spec's "Set password" (brief-mandated, cosmetic)
- **Task 11:** readStatus() runs outside runCatching in work(); a throw there would leave working=true
- **Task 12:** R8 repeats non-fatal 'error occurred when parsing kotlin metadata' (Kotlin 2.3 newer than SDK's pinned R8; SDK toolchain, not tool code)
- **Task 12:** README build line mentions emulator without the serverPackage swap / -DlightSdk.allowAltServerPackage note
- **Final:** duplicate entries inside one backup over-count "restored"; non-ASCII case mismatch plan vs NOCASE (pre-existing); deleting the last account with backup on writes an empty backup
