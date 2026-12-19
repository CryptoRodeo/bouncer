# Bouncer

Two-factor codes for the Light Phone III.

Bouncer is an authenticator tool for LightOS. When a website or app asks for a sign-in code, Bouncer shows it. Your accounts stay on your phone, and an encrypted backup keeps them safe if you lose it.

<p>
  <img src="docs/screenshots/bouncer-accounts.png" alt="Bouncer's account list" width="250">
  <img src="docs/screenshots/bouncer-code.png" alt="A sign-in code with its countdown" width="250">
  <img src="docs/screenshots/bouncer-backup.png" alt="The Backup screen" width="250">
</p>

## What it does

- **Shows sign-in codes** for the time-based codes (TOTP) most services use, and for counter-based codes (HOTP).
- **Adds accounts two ways:** scan the QR code a service shows you, or type in its setup key.
- **Backs up automatically.** Set a backup password once, and Bouncer keeps an encrypted copy of your accounts up to date after every change.
- **Restores safely.** Restoring adds missing accounts and never replaces one that already works on your phone.
- **Stays private.** Bouncer never connects to the internet and collects nothing. The only permission it asks for is the camera, for scanning QR codes. Light's SDK adds a few standard ones, such as internet access, that Bouncer doesn't use.

## Using Bouncer

**Add an account:** tap **ADD**, then **Scan QR code** or **Enter manually**.

**Get a code:** tap the account. Time-based codes refresh on their own. Counter-based codes change only when you tap **NEXT**.

**Turn on backup:**

1. Tap **BACKUP**, then **Turn on backup**, and choose a password of at least 8 characters. It can't be recovered, so keep it somewhere safe.
2. In LightOS, open **Settings > Backups > Sources** and switch on Bouncer.

**Restore on a new phone** (do this before turning on backup):

1. In your cloud storage, open the newest Bouncer backup folder that still has your accounts and download `accounts.bouncer`.
2. Upload it to Bouncer's **Import** folder with the Tool Manager.
3. In Bouncer, tap **BACKUP**, then **Restore from import**, and enter your backup password.

## How your accounts are protected

- On the phone, each account's secret is encrypted with a key kept in the Android Keystore.
- The backup file is encrypted with AES-256-GCM, using a key made from your backup password (PBKDF2-HMAC-SHA256, 600,000 rounds). It can't be read without that password.

## Building from source

Light builds Bouncer from this repository on its own servers. To build it yourself, you also need a copy of [Light's SDK](https://github.com/lightphone/light-sdk), JDK 17 and the Android SDK.

1. Clone this repository and the SDK side by side, using the SDK version in `gradle.properties`:

   ```bash
   git clone https://github.com/CryptoRodeo/bouncer.git
   git clone --branch v0.4.7 https://github.com/lightphone/light-sdk.git
   ```

2. Replace the SDK's sample tool with a link to Bouncer:

   ```bash
   cd light-sdk
   rm -rf tool && ln -s ../bouncer/tool tool
   ```

3. Build from the SDK folder (or open it in Android Studio):

   ```bash
   ./gradlew :tool:testDebugUnitTest   # run the tests
   ./gradlew :tool:installDebug        # install on a connected phone or emulator
   ```

To test on the LightOS emulator, follow the SDK's [emulator guide](https://github.com/lightphone/light-sdk/tree/main/docs/system_app) and set `serverPackage` in `tool/lighttool.toml` as it describes. Switch it back to `com.lightos` before committing.

Working on the code? Start with [`AGENTS.md`](AGENTS.md).
