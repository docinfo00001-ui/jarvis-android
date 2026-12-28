package com.asad.jarvis.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "memory_entries")
data class MemoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // PROFILE, CONVERSATION, LONG_TERM, SHORT_TERM, PROJECT, TASK, APP_CONTEXT, CODING, RESEARCH, WORKFLOW, DECISION, ERROR
    val key: String,
    val content: String,
    val tags: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val command: String,
    val agentName: String,
    val status: String, // COMPLETE, IN PROGRESS, INCOMPLETE, BLOCKED, NOT VERIFIED
    val checkpoint: String = "",
    val resultSummary: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,
    val target: String,
    val outcome: String,
    val requiresConfirmation: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
