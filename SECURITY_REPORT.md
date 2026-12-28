# Security & Privacy Overview

- **Secrets storage:** API keys and AI provider config use `EncryptedSharedPreferences` (AES-256-SIV keys / AES-256-GCM values).
- **Cleartext blocked:** `android:usesCleartextTraffic="false"` in `AndroidManifest.xml`; `OptionalAiClient` accepts only `https://` or loopback `http://127.0.0.1`.
- **Sensitive action gating:** Commands matching calls, SMS, emails, deletions, payments, or publishing trigger an explicit owner confirmation dialog and are logged to `audit_logs`.
- **Safe Intents:** Calls use `ACTION_DIAL` and SMS uses `ACTION_SENDTO` so the OS always displays the final confirmation step.
- **Emergency stop:** Halts the foreground service, hides the overlay, and blocks further command execution until reset.
- **Known gap:** Room SQLite database (`jarvis_local.db`) currently uses standard unencrypted Room storage; to add full at-rest DB encryption, integrate SQLCipher (`net.zetetic:sqlcipher-android`) when building with Gradle access.
