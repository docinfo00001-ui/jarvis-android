package com.asad.jarvis.agents

import android.content.Context
import com.asad.jarvis.actions.AndroidActionEngine
import com.asad.jarvis.data.repository.JarvisRepository
import com.asad.jarvis.data.security.SecurityManager

enum class AgentRole(val displayName: String) {
    MAIN("Main Assistant Agent"),
    RESEARCH("Research Agent"),
    WEB("Web Browsing Agent"),
    CODING("Coding Agent"),
    PYTHON("Python Agent"),
    DATA_ANALYSIS("Data Analysis Agent"),
    MATH("Mathematics Agent"),
    AUTOMATION("Android Automation Agent"),
    FILE_MGMT("File Management Agent"),
    COMMUNICATION("Communication Agent"),
    SECURITY("Security Agent"),
    MEMORY("Memory Agent"),
    PLANNING("Planning Agent"),
    DEBUGGING("Debugging Agent"),
    LEARNING("Learning Agent"),
    PROJECT_MGMT("Project Management Agent"),
    CREATIVE("Creative Agent"),
    TRANSLATION("Translation Agent")
}

data class AgentResponse(
    val agent: AgentRole,
    val status: String, // COMPLETE, IN PROGRESS, INCOMPLETE, BLOCKED, NOT VERIFIED
    val text: String,
    val requiresConfirmation: Boolean = false,
    val pendingCommand: String? = null
)

class JarvisOrchestrator(
    private val context: Context,
    private val repository: JarvisRepository,
    private val security: SecurityManager,
    private val actionEngine: AndroidActionEngine
) {
    private val aiClient = OptionalAiClient(security)

    fun selectAgent(command: String): AgentRole {
        val lower = command.lowercase()
        return when {
            lower.contains("open ") || lower.contains("launch ") || lower.contains("camera") ||
                lower.contains("alarm") || lower.contains("calendar") || lower.contains("scroll") -> AgentRole.AUTOMATION
            lower.contains("call ") || lower.contains("sms") || lower.contains("message") ||
                lower.contains("whatsapp") || lower.contains("email") -> AgentRole.COMMUNICATION
            lower.contains("remember") || lower.contains("recall") || lower.contains("memory") ||
                lower.contains("note") -> AgentRole.MEMORY
            lower.contains("python") || lower.contains("pandas") || lower.contains("numpy") ||
                lower.contains("matplotlib") -> AgentRole.PYTHON
            lower.contains("debug") || lower.contains("error") || lower.contains("stacktrace") ||
                lower.contains("bug") -> AgentRole.DEBUGGING
            lower.contains("code") || lower.contains("kotlin") || lower.contains("java") ||
                lower.contains("android") || lower.contains("script") || lower.contains("github") -> AgentRole.CODING
            lower.contains("csv") || lower.contains("excel") || lower.contains("dataset") ||
                lower.contains("analyz") -> AgentRole.DATA_ANALYSIS
            lower.contains("calculate") || lower.contains("solve") || lower.contains("equation") -> AgentRole.MATH
            lower.contains("translate") -> AgentRole.TRANSLATION
            lower.contains("security") || lower.contains("permission") || lower.contains("audit") -> AgentRole.SECURITY
            lower.contains("plan") || lower.contains("roadmap") || lower.contains("step") -> AgentRole.PLANNING
            lower.contains("research") || lower.contains("compare") || lower.contains("report") -> AgentRole.RESEARCH
            lower.contains("search ") || lower.contains("browse") || lower.contains("youtube") -> AgentRole.WEB
            lower.contains("file") || lower.contains("document") || lower.contains("folder") -> AgentRole.FILE_MGMT
            lower.contains("project") || lower.contains("milestone") -> AgentRole.PROJECT_MGMT
            lower.contains("learn") || lower.contains("teach") || lower.contains("explain") -> AgentRole.LEARNING
            lower.contains("story") || lower.contains("poem") || lower.contains("write ") -> AgentRole.CREATIVE
            else -> AgentRole.MAIN
        }
    }

    suspend fun handleCommand(rawCommand: String, confirmed: Boolean = false): AgentResponse {
        val command = rawCommand.trim()
        if (command.isEmpty()) {
            return AgentResponse(AgentRole.MAIN, "INCOMPLETE", "Please enter or speak a command.")
        }

        if (security.emergencyStopActive.get()) {
            return AgentResponse(
                AgentRole.SECURITY,
                "BLOCKED",
                "Emergency stop is active. Tap 'Start Service' or reset stop before running new tasks."
            )
        }

        val lower = command.lowercase()
        val agent = selectAgent(command)

        // Sensitive action gate
        if (!confirmed && security.isSensitiveAction(lower)) {
            repository.logAudit("SENSITIVE_GATE", command.take(80), "BLOCKED", true)
            return AgentResponse(
                agent = AgentRole.SECURITY,
                status = "BLOCKED",
                text = "Owner confirmation required for: "$command". Confirm to proceed.",
                requiresConfirmation = true,
                pendingCommand = command
            )
        }

        val taskId = repository.createTask(
            title = command.take(48),
            command = command,
            agentName = agent.displayName
        )

        repository.remember("CONVERSATION", "user", command, agent.name)

        val response = executeWithAgent(agent, command, lower)
        repository.updateTask(
            id = taskId,
            status = response.status,
            checkpoint = "final",
            resultSummary = response.text.take(240)
        )
        repository.remember("CONVERSATION", agent.displayName, response.text.take(400), response.status)
        return response
    }

    private suspend fun executeWithAgent(agent: AgentRole, command: String, lower: String): AgentResponse {
        // Direct device actions (work 100% offline)
        if (lower.startsWith("open youtube and search for ")) {
            val q = command.substringAfter("search for ", "").trim()
            val r = actionEngine.searchYouTube(q)
            return AgentResponse(AgentRole.WEB, r.status, r.message)
        }

        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            val target = command.substringAfter(" ").trim()
            if (target.contains("camera")) {
                val r = actionEngine.openCamera()
                return AgentResponse(AgentRole.AUTOMATION, r.status, r.message)
            }
            if (target.startsWith("http") || target.contains(".com") || target.contains(".org")) {
                val r = actionEngine.openUrl(target)
                return AgentResponse(AgentRole.WEB, r.status, r.message)
            }
            val r = actionEngine.launchApp(target)
            return AgentResponse(AgentRole.AUTOMATION, r.status, r.message)
        }

        if (lower.startsWith("search youtube ")) {
            val r = actionEngine.searchYouTube(command.substringAfter("youtube ").trim())
            return AgentResponse(AgentRole.WEB, r.status, r.message)
        }

        if (lower.startsWith("search ")) {
            val r = actionEngine.searchWeb(command.substringAfter("search ").trim())
            return AgentResponse(AgentRole.WEB, r.status, r.message)
        }

        if (lower.startsWith("note ") || lower.startsWith("create note ")) {
            val body = command.substringAfter("note ").trim()
            val title = body.take(36).ifBlank { "Quick Note" }
            repository.saveNote(title, body)
            return AgentResponse(AgentRole.MEMORY, "COMPLETE", "Saved note: "$title".")
        }

        if (lower.contains("read notes") || lower == "notes" || lower == "list notes") {
            val notes = repository.listNotes()
            val text = if (notes.isEmpty()) {
                "No saved notes yet."
            } else {
                notes.take(10).joinToString("\n") { "- ${it.title}: ${it.body}" }
            }
            return AgentResponse(AgentRole.MEMORY, "COMPLETE", text)
        }

        if (lower.startsWith("remember ")) {
            val fact = command.substringAfter("remember ").trim()
            repository.remember("LONG_TERM", "owner_fact", fact)
            return AgentResponse(AgentRole.MEMORY, "COMPLETE", "Remembered in local storage: "$fact".")
        }

        if (lower.startsWith("recall ") || lower.contains("what do you remember")) {
            val q = if (lower.startsWith("recall ")) command.substringAfter("recall ").trim() else ""
            val matches = if (q.isBlank()) repository.recentMemory(10) else repository.searchMemory(q)
            val text = if (matches.isEmpty()) {
                "No matching memories found."
            } else {
                matches.take(8).joinToString("\n") { "[${it.category}] ${it.content}" }
            }
            return AgentResponse(AgentRole.MEMORY, "COMPLETE", text)
        }

        if (lower.startsWith("call ")) {
            val target = command.substringAfter("call ").trim()
            val r = actionEngine.prepareCall(target)
            return AgentResponse(AgentRole.COMMUNICATION, r.status, r.message)
        }

        if (lower.startsWith("send sms ") || lower.startsWith("send message ")) {
            val parts = command.substringAfter(" ").substringAfter(" ").split(":", limit = 2)
            val phone = parts.getOrNull(0)?.trim().orEmpty()
            val msg = parts.getOrNull(1)?.trim().orEmpty()
            val r = actionEngine.prepareSms(phone, msg)
            return AgentResponse(AgentRole.COMMUNICATION, r.status, r.message)
        }

        if (lower.contains("audit log") || lower.contains("security status")) {
            val logs = repository.recentAuditLogs(8)
            val crash = security.getLastCrashSummary()?.let { "Last crash recorded (view in Settings)." } ?: "No crashes recorded."
            val summary = if (logs.isEmpty()) "No audit events yet." else logs.joinToString("\n") {
                "${it.action} -> ${it.outcome} (${it.target.take(32)})"
            }
            return AgentResponse(AgentRole.SECURITY, "COMPLETE", "$crash\n$summary")
        }

        if (lower.startsWith("calculate ")) {
            val expr = command.substringAfter("calculate ").trim()
            return AgentResponse(AgentRole.MATH, "COMPLETE", evaluateSimpleMath(expr))
        }

        // Optional user-configured AI provider (free-first: Ollama, OpenRouter free, etc.)
        val llmReply = aiClient.chat(
            systemPrompt = "You are JARVIS, an autonomous Android personal assistant for owner Asad. Active role: ${agent.displayName}. Active foreground app: ${security.lastForegroundApp}. Be concise, accurate, and never fabricate facts.",
            userPrompt = command
        )
        if (llmReply != null) {
            return AgentResponse(agent, "COMPLETE", "[${agent.displayName}] $llmReply")
        }

        // Offline fallback with clear status & actionable next step
        return AgentResponse(
            agent = agent,
            status = "INCOMPLETE",
            text = "[${agent.displayName}] Offline mode active (no AI endpoint configured). I saved this task in your local queue. Configure a free OpenAI-compatible/Ollama endpoint in AI Settings for open-ended reasoning, or use direct commands like: 'open YouTube', 'search Android 13', 'note ...', 'remember ...', 'recall ...', 'call <number>', 'calculate 12 * 8'."
        )
    }

    internal fun evaluateSimpleMath(expr: String): String {
        val clean = expr.replace(" ", "")
        val match = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").find(clean)
            ?: return "Supported offline math format: 'calculate A + B', '-', '*', or '/'."
        val a = match.groupValues[1].toDouble()
        val op = match.groupValues[2]
        val b = match.groupValues[3].toDouble()
        val result = when (op) {
            "+" -> a + b
            "-" -> a - b
            "*" -> a * b
            "/" -> if (b == 0.0) return "Cannot divide by zero." else a / b
            else -> return "Unsupported operator."
        }
        return "$a $op $b = $result"
    }
}
