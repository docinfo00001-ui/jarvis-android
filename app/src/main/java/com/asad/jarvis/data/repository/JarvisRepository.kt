package com.asad.jarvis.data.repository

import com.asad.jarvis.data.db.AuditLogEntity
import com.asad.jarvis.data.db.JarvisDatabase
import com.asad.jarvis.data.db.MemoryEntryEntity
import com.asad.jarvis.data.db.NoteEntity
import com.asad.jarvis.data.db.TaskEntity
import org.json.JSONArray
import org.json.JSONObject

class JarvisRepository(private val db: JarvisDatabase) {

    suspend fun remember(category: String, key: String, content: String, tags: String = ""): Long {
        return db.memoryDao().insert(
            MemoryEntryEntity(category = category, key = key, content = content, tags = tags)
        )
    }

    suspend fun searchMemory(query: String): List<MemoryEntryEntity> = db.memoryDao().search(query)

    suspend fun recentMemory(limit: Int = 30): List<MemoryEntryEntity> = db.memoryDao().getRecent(limit)

    suspend fun clearAllMemory() = db.memoryDao().clearAll()

    suspend fun saveNote(title: String, body: String): Long {
        return db.noteDao().insert(NoteEntity(title = title, body = body))
    }

    suspend fun listNotes(): List<NoteEntity> = db.noteDao().getAll()

    suspend fun searchNotes(query: String): List<NoteEntity> = db.noteDao().search(query)

    suspend fun createTask(title: String, command: String, agentName: String): Long {
        return db.taskDao().insert(
            TaskEntity(
                title = title,
                command = command,
                agentName = agentName,
                status = "IN PROGRESS"
            )
        )
    }

    suspend fun updateTask(id: Long, status: String, checkpoint: String, resultSummary: String) {
        val current = db.taskDao().getRecent(100).firstOrNull { it.id == id } ?: return
        db.taskDao().update(
            current.copy(
                status = status,
                checkpoint = checkpoint,
                resultSummary = resultSummary,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getResumableTasks(): List<TaskEntity> = db.taskDao().getResumable()

    suspend fun getRecentTasks(limit: Int = 25): List<TaskEntity> = db.taskDao().getRecent(limit)

    suspend fun logAudit(action: String, target: String, outcome: String, requiresConfirmation: Boolean) {
        db.auditDao().insert(
            AuditLogEntity(
                action = action,
                target = target,
                outcome = outcome,
                requiresConfirmation = requiresConfirmation
            )
        )
    }

    suspend fun recentAuditLogs(limit: Int = 50): List<AuditLogEntity> = db.auditDao().getRecent(limit)

    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("exportedAt", System.currentTimeMillis())

        val memories = JSONArray()
        for (m in db.memoryDao().getRecent(500)) {
            memories.put(
                JSONObject()
                    .put("category", m.category)
                    .put("key", m.key)
                    .put("content", m.content)
                    .put("tags", m.tags)
                    .put("timestamp", m.timestamp)
            )
        }
        root.put("memories", memories)

        val notes = JSONArray()
        for (n in db.noteDao().getAll()) {
            notes.put(
                JSONObject()
                    .put("title", n.title)
                    .put("body", n.body)
                    .put("createdAt", n.createdAt)
            )
        }
        root.put("notes", notes)

        return root.toString(2)
    }
}
