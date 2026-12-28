package com.asad.jarvis.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.asad.jarvis.JarvisApplication
import com.asad.jarvis.databinding.ActivityMainBinding
import com.asad.jarvis.service.FloatingOverlayManager
import com.asad.jarvis.service.JarvisAccessibilityService
import com.asad.jarvis.service.JarvisForegroundService
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var app: JarvisApplication
    private lateinit var overlay: FloatingOverlayManager
    private val transcript = StringBuilder()

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            binding.etCommand.setText(spoken)
            runCommand(spoken)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        app = application as JarvisApplication
        overlay = FloatingOverlayManager(this)

        transcript.append("JARVIS ready (owner: Asad). Free-first offline core active.\n")
        transcript.append("Try: 'open YouTube', 'search Android 13', 'note buy milk', 'remember my goal', 'recall', 'calculate 24 * 7', or 'audit log'.\n")
        binding.tvOutput.text = transcript.toString()

        wireControls()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun wireControls() {
        binding.btnSend.setOnClickListener {
            val cmd = binding.etCommand.text.toString().trim()
            if (cmd.isNotEmpty()) {
                binding.etCommand.text?.clear()
                runCommand(cmd)
            }
        }

        binding.etCommand.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                binding.btnSend.performClick()
                true
            } else false
        }

        binding.btnVoice.setOnClickListener { startVoiceInput() }

        binding.btnToggleService.setOnClickListener {
            app.securityManager.resetEmergencyStop()
            val svcIntent = Intent(this, JarvisForegroundService::class.java)
            if (JarvisForegroundService.isRunning) {
                app.securityManager.serviceEnabled = false
                stopService(svcIntent)
                appendLog("Background service stopped.")
            } else {
                app.securityManager.serviceEnabled = true
                ContextCompat.startForegroundService(this, svcIntent)
                appendLog("Background service started.")
            }
            refreshStatus()
        }

        binding.btnEmergencyStop.setOnClickListener {
            app.securityManager.triggerEmergencyStop()
            overlay.hide()
            stopService(Intent(this, JarvisForegroundService::class.java))
            app.securityManager.serviceEnabled = false
            appendLog("[SECURITY] Emergency stop engaged. Active services halted.")
            refreshStatus()
        }

        binding.btnToggleOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                app.actionEngine.openOverlaySettings()
                Toast.makeText(this, "Grant 'Display over other apps' first.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (overlay.isShowing) {
                overlay.hide()
                appendLog("Floating overlay hidden.")
            } else {
                overlay.show()
                appendLog("Floating overlay enabled.")
            }
        }

        binding.btnPermissions.setOnClickListener { showPermissionsDialog() }
        binding.btnMemory.setOnClickListener { showMemoryDialog() }
        binding.btnSettings.setOnClickListener { showAiSettingsDialog() }
    }

    private fun startVoiceInput() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command for JARVIS")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: Exception) {
            appendLog("Speech recognizer not available on this device.")
        }
    }

    private fun runCommand(cmd: String, confirmed: Boolean = false) {
        appendLog("\n> $cmd")
        lifecycleScope.launch {
            val reply = app.orchestrator.handleCommand(cmd, confirmed)
            appendLog("[${reply.status}] ${reply.text}")
            if (reply.requiresConfirmation && reply.pendingCommand != null) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Confirm Sensitive Action")
                    .setMessage(reply.text)
                    .setPositiveButton("Confirm") { _, _ -> runCommand(reply.pendingCommand, true) }
                    .setNegativeButton("Cancel") { _, _ -> appendLog("Action cancelled by owner.") }
                    .show()
            }
            refreshStatus()
        }
    }

    private fun showPermissionsDialog() {
        val items = arrayOf(
            "Request Mic & Notifications",
            "Overlay Permission (Draw over apps)",
            "Accessibility Service (App UI control)",
            "Notification Listener",
            "Battery Optimization Settings"
        )
        AlertDialog.Builder(this)
            .setTitle("JARVIS Setup")
            .setItems(items) { _, idx ->
                when (idx) {
                    0 -> {
                        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permissionLauncher.launch(perms.toTypedArray())
                    }
                    1 -> app.actionEngine.openOverlaySettings()
                    2 -> app.actionEngine.openAccessibilitySettings()
                    3 -> app.actionEngine.openNotificationListenerSettings()
                    4 -> app.actionEngine.openBatteryOptimizationSettings()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showMemoryDialog() {
        lifecycleScope.launch {
            val entries = app.repository.recentMemory(15)
            val msg = if (entries.isEmpty()) "Memory is empty."
            else entries.joinToString("\n") { "[${it.category}] ${it.content.take(90)}" }
            AlertDialog.Builder(this@MainActivity)
                .setTitle("Recent Local Memory")
                .setMessage(msg)
                .setPositiveButton("Export JSON") { _, _ ->
                    lifecycleScope.launch {
                        val json = app.repository.exportBackupJson()
                        app.actionEngine.copyToClipboard("JARVIS Backup JSON", json)
                        appendLog("Memory & notes backup JSON copied to clipboard.")
                    }
                }
                .setNeutralButton("Clear All") { _, _ ->
                    lifecycleScope.launch {
                        app.repository.clearAllMemory()
                        appendLog("Local memory cleared by owner.")
                    }
                }
                .setNegativeButton("Close", null)
                .show()
        }
    }

    private fun showAiSettingsDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etUrl = EditText(this).apply {
            hint = "OpenAI-compatible HTTPS URL (optional)"
            setText(app.securityManager.aiEndpointUrl)
        }
        val etModel = EditText(this).apply {
            hint = "Model name (e.g. llama3)"
            setText(app.securityManager.aiModelName)
        }
        val etKey = EditText(this).apply {
            hint = "API key (optional, stored encrypted)"
            setText(app.securityManager.aiApiKey)
        }
        box.addView(etUrl)
        box.addView(etModel)
        box.addView(etKey)

        AlertDialog.Builder(this)
            .setTitle("Free-First AI Provider")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                app.securityManager.aiEndpointUrl = etUrl.text.toString()
                app.securityManager.aiModelName = etModel.text.toString()
                app.securityManager.aiApiKey = etKey.text.toString()
                appendLog("AI provider settings saved in encrypted storage.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refreshStatus() {
        val svc = if (JarvisForegroundService.isRunning) "RUNNING" else "STOPPED"
        val acc = if (JarvisAccessibilityService.instance != null) "ON" else "OFF"
        val ai = if (app.securityManager.aiEndpointUrl.isNotBlank()) "AI: Custom" else "AI: Offline"
        binding.tvStatus.text = "Service: $svc | Access: $acc | $ai"
        binding.btnToggleService.text = if (JarvisForegroundService.isRunning) "Stop Service" else "Start Service"
        lifecycleScope.launch {
            val count = app.repository.getResumableTasks().size
            binding.tvContext.text = "Active app: ${app.securityManager.lastForegroundApp} | Pending tasks: $count"
        }
    }

    private fun appendLog(line: String) {
        transcript.append(line).append("\n")
        binding.tvOutput.text = transcript.toString()
        binding.scrollOutput.post { binding.scrollOutput.fullScroll(ScrollView.FOCUS_DOWN) }
    }
}
