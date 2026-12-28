package com.asad.jarvis.actions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import com.asad.jarvis.data.repository.JarvisRepository
import com.asad.jarvis.data.security.SecurityManager

data class ActionResult(
    val status: String, // COMPLETE, INCOMPLETE, BLOCKED, NOT VERIFIED
    val message: String
)

class AndroidActionEngine(
    private val context: Context,
    private val security: SecurityManager,
    private val repository: JarvisRepository
) {
    private val knownApps = mapOf(
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "gmail" to "com.google.android.gm",
        "github" to "com.github.android",
        "chatgpt" to "com.openai.chatgpt",
        "drive" to "com.google.android.apps.docs",
        "maps" to "com.google.android.apps.maps",
        "whatsapp" to "com.whatsapp",
        "telegram" to "org.telegram.messenger",
        "facebook" to "com.facebook.katana",
        "termux" to "com.termux",
        "pydroid" to "ru.iiec.pydroid3",
        "settings" to "com.android.settings"
    )

    suspend fun launchApp(appNameOrPackage: String): ActionResult {
        val target = appNameOrPackage.trim().lowercase()
        val pkg = knownApps[target] ?: target
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
        return if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            repository.logAudit("LAUNCH_APP", pkg, "COMPLETE", false)
            ActionResult("COMPLETE", "Opened $appNameOrPackage ($pkg).")
        } else {
            repository.logAudit("LAUNCH_APP", pkg, "BLOCKED", false)
            ActionResult("BLOCKED", "App '$appNameOrPackage' is not installed or has no launchable activity.")
        }
    }

    suspend fun searchWeb(query: String): ActionResult {
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        return openUrl(url)
    }

    suspend fun searchYouTube(query: String): ActionResult {
        val url = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
        return openUrl(url)
    }

    suspend fun openUrl(url: String): ActionResult {
        val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            repository.logAudit("OPEN_URL", safeUrl, "COMPLETE", false)
            ActionResult("COMPLETE", "Opened $safeUrl")
        } catch (e: Exception) {
            repository.logAudit("OPEN_URL", safeUrl, "BLOCKED", false)
            ActionResult("BLOCKED", "Could not open URL: ${e.message}")
        }
    }

    // Safe dial preparation (never places a hidden call; opens dialer for owner confirmation)
    suspend fun prepareCall(phoneNumber: String): ActionResult {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        repository.logAudit("PREPARE_CALL", cleaned, "COMPLETE", true)
        return ActionResult("COMPLETE", "Dialer opened with $cleaned. Confirm on screen to place the call.")
    }

    // Safe SMS preparation (opens messaging app with draft; owner taps Send)
    suspend fun prepareSms(phoneNumber: String, body: String): ActionResult {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${phoneNumber.trim()}")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        repository.logAudit("PREPARE_SMS", phoneNumber, "COMPLETE", true)
        return ActionResult("COMPLETE", "SMS draft prepared for $phoneNumber. Review and tap Send to confirm.")
    }

    suspend fun setAlarm(hour: Int, minute: Int, label: String): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            repository.logAudit("SET_ALARM", "$hour:$minute $label", "COMPLETE", false)
            ActionResult("COMPLETE", "Alarm request sent for %02d:%02d (%s).".format(hour, minute, label))
        } catch (e: Exception) {
            ActionResult("BLOCKED", "No alarm app available: ${e.message}")
        }
    }

    suspend fun openCalendarEventDraft(title: String, description: String): ActionResult {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            repository.logAudit("CREATE_EVENT", title, "COMPLETE", false)
            ActionResult("COMPLETE", "Calendar event draft opened for '$title'.")
        } catch (e: Exception) {
            ActionResult("BLOCKED", "Could not open Calendar: ${e.message}")
        }
    }

    suspend fun openCamera(): ActionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            repository.logAudit("OPEN_CAMERA", "camera", "COMPLETE", false)
            ActionResult("COMPLETE", "Camera opened.")
        } catch (e: Exception) {
            ActionResult("BLOCKED", "Could not open Camera: ${e.message}")
        }
    }

    suspend fun copyToClipboard(label: String, text: String): ActionResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        repository.logAudit("CLIPBOARD_COPY", label, "COMPLETE", false)
        return ActionResult("COMPLETE", "Copied '$label' to clipboard.")
    }

    fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openAccessibilitySettings() {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openNotificationListenerSettings() {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
