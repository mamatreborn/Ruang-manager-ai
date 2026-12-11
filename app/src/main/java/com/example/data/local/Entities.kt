package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.AccountStatus
import com.example.data.model.AuthMethod
import com.example.data.model.GroupMode
import com.example.data.model.NoteCategory
import com.example.data.model.ProxyProtocol
import com.example.data.model.ServiceProvider
import java.util.UUID

@Entity(tableName = "ai_accounts")
data class AiAccountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val provider: ServiceProvider,
    val authMethod: AuthMethod,
    val status: AccountStatus = AccountStatus.ACTIVE,
    val endpointOrUrl: String = provider.defaultUrl,
    val modelName: String = "",
    val apiKeyOrToken: String = "",
    val cookieData: String = "",
    val phoneOrIdentifier: String = "",
    val cliCommand: String = "",
    val rolesCsv: String = "",
    val quotaUsed: Int = 0,
    val quotaLimit: Int = 100,
    val creditsBalance: String = "",
    val proxyId: String? = null,
    val shortcutIndex: Int = 0, // 1..9 for Ctrl/Cmd + 1-9 Quick Switcher
    val sessionIsolatedProfile: String = "profile_${UUID.randomUUID().toString().take(6)}",
    val lastSyncedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "agent_groups")
data class AgentGroupEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String,
    val mode: GroupMode = GroupMode.PARALLEL,
    val channelsCsv: String = "umum,riset,produksi",
    val activeChannel: String = "umum",
    val sharedSkillsCsv: String = "Ringkas Terstruktur,Audit Kualitas",
    val sharedNotebookIdsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "group_members")
data class GroupMemberEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val accountId: String,
    val roleTitle: String, // e.g., Penulis Cerita, Editor, Penerjemah, Pemeriksa Kualitas
    val handle: String, // @penulis, @editor, etc.
    val systemPrompt: String,
    val stepOrder: Int = 0
)

@Entity(tableName = "group_messages")
data class GroupMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val groupId: String,
    val channel: String = "umum",
    val senderName: String,
    val senderHandle: String,
    val senderRole: String,
    val isUser: Boolean,
    val isPlaceholderResponse: Boolean = false,
    val content: String,
    val modeUsed: GroupMode? = null,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "proxy_nodes")
data class ProxyNodeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val poolName: String = "Pool Utama",
    val protocol: ProxyProtocol,
    val host: String,
    val port: Int,
    val credentialsOrUri: String = "",
    val latencyMs: Int = -1, // -1 = belum diuji, -2 = gagal
    val isReachable: Boolean = false,
    val isGlobalRelay: Boolean = false,
    val isTwoHopEntry: Boolean = false,
    val twoHopExitProxyId: String? = null,
    val autoRotateEnabled: Boolean = true,
    val lastCheckedAt: Long = 0L
)

@Entity(tableName = "notebook_entries")
data class NotebookEntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: NoteCategory = NoteCategory.PROJECT_INFO,
    val contentMarkdown: String,
    val allowAiReadWrite: Boolean = true,
    val tagsCsv: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "prompt_shortcuts")
data class PromptShortcutEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val commandTrigger: String, // e.g. /ringkas
    val promptBody: String,
    val createdAt: Long = System.currentTimeMillis()
)
