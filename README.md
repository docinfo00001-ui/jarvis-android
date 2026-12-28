# JARVIS — Autonomous Android AI Assistant (Owner: Asad)

Target profile: Android 13 (API 33/34), 4 GB RAM, 64 GB storage (Redmi Note 11 class).

## Status Summary
- Source architecture & Kotlin modules: **COMPLETE** (uncompiled)
- Compiled release/debug APK: **BLOCKED** (no Android SDK, `javac`, `gradle`, or outbound network in the build sandbox)
- Physical device acceptance tests (A–S): **NOT VERIFIED**

## Architecture
- `service/`: `JarvisForegroundService`, `BootReceiver`, `JarvisAccessibilityService`, `JarvisNotificationListenerService`, `FloatingOverlayManager`
- `agents/`: `JarvisOrchestrator` (18-role router, sensitive-action gate, task checkpoints) + `OptionalAiClient` (free-first OpenAI-compatible/Ollama HTTPS hook)
- `actions/`: `AndroidActionEngine` (safe Android Intents: app launch, web/YouTube search, `ACTION_DIAL`, `ACTION_SENDTO`, alarm, calendar, camera, clipboard)
- `data/`: Room DB (`MemoryEntryEntity`, `TaskEntity`, `NoteEntity`, `AuditLogEntity`), `JarvisRepository`, `SecurityManager` (`EncryptedSharedPreferences`)
- `ui/`: Lightweight Material 3 XML + ViewBinding `MainActivity`

## Honest Android 13 / MIUI Limitations
- Android 13 forbids silent background microphone capture with screen off unless a user-initiated microphone foreground service is active; wake-word listening must remain opt-in and transparent.
- Phone calls (`ACTION_DIAL`) and SMS (`ACTION_SENDTO`) open the system UI for owner confirmation rather than sending silently.
- Xiaomi MIUI aggressive battery management requires manually enabling Autostart and setting Battery Saver to "No restrictions".
- Direct execution of arbitrary Python/NumPy/Pandas requires an external authorized backend (such as Termux or a remote server).
