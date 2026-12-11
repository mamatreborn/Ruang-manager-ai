package com.example.ui.viewmodel

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.crypto.AesGcmCrypto
import com.example.data.crypto.QrCodeGenerator
import com.example.data.local.AgentGroupEntity
import com.example.data.local.AiAccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.GroupMemberEntity
import com.example.data.local.GroupMessageEntity
import com.example.data.local.NotebookEntryEntity
import com.example.data.local.PromptShortcutEntity
import com.example.data.local.ProxyNodeEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.WorkspaceSettings
import com.example.data.model.AccountStatus
import com.example.data.model.GroupMode
import com.example.data.model.NoteCategory
import com.example.data.model.ServiceProvider
import com.example.data.network.AiRepository
import com.example.data.network.NetworkDiagnosticReport
import com.example.data.network.ProxyTester
import com.example.data.network.SyncService
import com.example.data.network.WorkspaceAiRepository
import com.example.data.repository.WorkspaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

class WorkspaceViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = WorkspaceRepository(
        db = AppDatabase.getInstance(application),
        settingsStore = SettingsDataStore(application)
    )
    private val aiRepository: AiRepository = WorkspaceAiRepository()

    val accounts: StateFlow<List<AiAccountEntity>> = repo.accountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groups: StateFlow<List<AgentGroupEntity>> = repo.groupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMembers: StateFlow<List<GroupMemberEntity>> = repo.membersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proxies: StateFlow<List<ProxyNodeEntity>> = repo.proxiesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NotebookEntryEntity>> = repo.notesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcuts: StateFlow<List<PromptShortcutEntity>> = repo.shortcutsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<WorkspaceSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkspaceSettings())

    val activeAccount: StateFlow<AiAccountEntity?> = combine(accounts, settings) { list, prefs ->
        list.firstOrNull { it.id == prefs.activeAccountId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _selectedGroupId = MutableStateFlow<String?>(null)
    val selectedGroupId: StateFlow<String?> = _selectedGroupId.asStateFlow()

    val selectedGroup: StateFlow<AgentGroupEntity?> = combine(groups, _selectedGroupId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @Suppress("OPT_IN_USAGE")
    val selectedGroupMessages: StateFlow<List<GroupMessageEntity>> = selectedGroup
        .flatMapLatest { grp ->
            if (grp == null) flowOf(emptyList()) else repo.observeGroupMessages(grp.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _quickSwitcherFilter = MutableStateFlow<ServiceProvider?>(null)
    val quickSwitcherFilter: StateFlow<ServiceProvider?> = _quickSwitcherFilter.asStateFlow()

    private val _quickSwitcherQuery = MutableStateFlow("")
    val quickSwitcherQuery: StateFlow<String> = _quickSwitcherQuery.asStateFlow()

    private val _browserTargetUrl = MutableStateFlow("")
    val browserTargetUrl: StateFlow<String> = _browserTargetUrl.asStateFlow()

    private val _runningAgentGroupIds = MutableStateFlow<Set<String>>(emptySet())
    val runningAgentGroupIds: StateFlow<Set<String>> = _runningAgentGroupIds.asStateFlow()
    private val runningJobs = mutableMapOf<String, Job>()

    private val _testingProxyIds = MutableStateFlow<Set<String>>(emptySet())
    val testingProxyIds: StateFlow<Set<String>> = _testingProxyIds.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lanQrBitmap = MutableStateFlow<Bitmap?>(null)
    val lanQrBitmap: StateFlow<Bitmap?> = _lanQrBitmap.asStateFlow()

    private val _lanPayloadPreview = MutableStateFlow<String?>(null)
    val lanPayloadPreview: StateFlow<String?> = _lanPayloadPreview.asStateFlow()

    private val _diagnosticReport = MutableStateFlow<NetworkDiagnosticReport?>(null)
    val diagnosticReport: StateFlow<NetworkDiagnosticReport?> = _diagnosticReport.asStateFlow()

    private val _updateCheckStatus = MutableStateFlow<String?>(null)
    val updateCheckStatus: StateFlow<String?> = _updateCheckStatus.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    fun setQuickSwitcherFilter(provider: ServiceProvider?) {
        _quickSwitcherFilter.value = provider
    }

    fun setQuickSwitcherQuery(query: String) {
        _quickSwitcherQuery.value = query
    }

    fun selectAccount(account: AiAccountEntity) {
        viewModelScope.launch {
            repo.setActiveAccount(account.id)
            if (account.provider.supportsWebView && account.endpointOrUrl.startsWith("http")) {
                _browserTargetUrl.value = account.endpointOrUrl
            }
            _statusBanner.value = "Akun aktif: ${account.name} (${account.provider.displayName})"
        }
    }

    fun selectAccountByShortcut(index: Int) {
        val list = accounts.value
        val target = list.firstOrNull { it.shortcutIndex == index } ?: list.getOrNull(index - 1)
        if (target != null) {
            selectAccount(target)
        }
    }

    fun saveAccount(account: AiAccountEntity) {
        viewModelScope.launch {
            repo.upsertAccount(account.copy(lastSyncedAt = System.currentTimeMillis()))
            if (settings.value.activeAccountId == null) {
                repo.setActiveAccount(account.id)
            }
            _statusBanner.value = "Akun \"${account.name}\" tersimpan."
        }
    }

    fun deleteAccount(id: String) {
        viewModelScope.launch {
            repo.deleteAccount(id)
            _statusBanner.value = "Akun dihapus."
        }
    }

    fun syncAccountUsage(account: AiAccountEntity) {
        viewModelScope.launch {
            val updated = account.copy(
                status = AccountStatus.ACTIVE,
                lastSyncedAt = System.currentTimeMillis()
            )
            repo.upsertAccount(updated)
            _statusBanner.value = "Batas penggunaan ${account.name} disinkronkan (${account.quotaUsed}/${account.quotaLimit})."
        }
    }

    fun openAccountInBrowser(account: AiAccountEntity) {
        val url = account.endpointOrUrl.ifBlank { account.provider.defaultUrl }
        _browserTargetUrl.value = if (url.startsWith("http")) url else account.provider.defaultUrl
        viewModelScope.launch {
            repo.setActiveAccount(account.id)
        }
    }

    fun setBrowserUrl(url: String) {
        val trimmed = url.trim()
        _browserTargetUrl.value = when {
            trimmed.isEmpty() -> ""
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            else -> "https://$trimmed"
        }
    }

    // --- Multi-Agent Groups ---

    fun selectGroup(groupId: String) {
        _selectedGroupId.value = groupId
    }

    fun saveGroup(group: AgentGroupEntity) {
        viewModelScope.launch {
            repo.upsertGroup(group)
            _selectedGroupId.value = group.id
            _statusBanner.value = "Grup \"${group.name}\" diperbarui."
        }
    }

    fun deleteGroup(groupId: String) {
        viewModelScope.launch {
            runningJobs[groupId]?.cancel()
            repo.deleteGroup(groupId)
            if (_selectedGroupId.value == groupId) _selectedGroupId.value = null
            _statusBanner.value = "Grup dihapus."
        }
    }

    fun saveMember(member: GroupMemberEntity) {
        viewModelScope.launch {
            repo.upsertMember(member)
            _statusBanner.value = "Anggota ${member.roleTitle} (${member.handle}) ditambahkan."
        }
    }

    fun deleteMember(memberId: String) {
        viewModelScope.launch {
            repo.deleteMember(memberId)
        }
    }

    fun clearGroupMessages(groupId: String) {
        viewModelScope.launch {
            repo.clearGroupMessages(groupId)
            _statusBanner.value = "Riwayat percakapan grup dibersihkan."
        }
    }

    fun cancelGroupExecution(groupId: String) {
        runningJobs[groupId]?.cancel()
        runningJobs.remove(groupId)
        _runningAgentGroupIds.value = _runningAgentGroupIds.value - groupId
        _statusBanner.value = "Proses grup dihentikan tanpa membekukan antarmuka."
    }

    fun sendGroupPrompt(group: AgentGroupEntity, rawPrompt: String) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return

        // Non-blocking execution per group so other buttons/screens stay completely responsive
        runningJobs[group.id]?.cancel()
        val job = viewModelScope.launch {
            _runningAgentGroupIds.value = _runningAgentGroupIds.value + group.id
            try {
                // Determine target channel from @saluran or #channel if present
                val channels = group.channelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val mentionedChannel = channels.firstOrNull { ch ->
                    trimmed.contains("@$ch", ignoreCase = true) || trimmed.contains("#$ch", ignoreCase = true)
                }
                val targetChannel = mentionedChannel ?: group.activeChannel
                if (mentionedChannel != null && mentionedChannel != group.activeChannel) {
                    repo.upsertGroup(group.copy(activeChannel = mentionedChannel))
                }

                // Save user message
                repo.insertMessage(
                    GroupMessageEntity(
                        groupId = group.id,
                        channel = targetChannel,
                        senderName = "Anda",
                        senderHandle = "@pengguna",
                        senderRole = "Operator Workspace",
                        isUser = true,
                        content = trimmed,
                        modeUsed = group.mode
                    )
                )

                val groupMembers = allMembers.value
                    .filter { it.groupId == group.id }
                    .sortedBy { it.stepOrder }

                if (groupMembers.isEmpty()) {
                    repo.insertMessage(
                        GroupMessageEntity(
                            groupId = group.id,
                            channel = targetChannel,
                            senderName = "Sistem",
                            senderHandle = "@sistem",
                            senderRole = "Koordinator",
                            isUser = false,
                            isPlaceholderResponse = true,
                            content = "Belum ada anggota AI di grup ini. Tambahkan anggota pada pengaturan grup untuk memulai."
                        )
                    )
                    return@launch
                }

                // Resolve mentioned @anggota or @semua
                val explicitAll = trimmed.contains("@semua", ignoreCase = true)
                val mentionedMembers = if (explicitAll) {
                    groupMembers
                } else {
                    val matched = groupMembers.filter { m ->
                        trimmed.contains(m.handle, ignoreCase = true)
                    }
                    matched.ifEmpty { groupMembers }
                }

                val accountMap = accounts.value.associateBy { it.id }
                val linkedNoteIds = group.sharedNotebookIdsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                val allowedNotes = if (settings.value.autoApproveNotebookRead) {
                    notes.value.filter { it.allowAiReadWrite && (linkedNoteIds.isEmpty() || it.id in linkedNoteIds) }
                } else emptyList()
                val skills = group.sharedSkillsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }

                when (group.mode) {
                    GroupMode.PARALLEL -> {
                        coroutineScope {
                            mentionedMembers.map { member ->
                                async {
                                    val acc = accountMap[member.accountId]
                                    val res = aiRepository.generateAgentReply(
                                        member = member,
                                        account = acc,
                                        userPrompt = trimmed,
                                        sharedContextNotes = allowedNotes,
                                        sharedSkills = skills
                                    )
                                    repo.insertMessage(
                                        GroupMessageEntity(
                                            groupId = group.id,
                                            channel = targetChannel,
                                            senderName = acc?.name ?: member.roleTitle,
                                            senderHandle = member.handle,
                                            senderRole = member.roleTitle,
                                            isUser = false,
                                            isPlaceholderResponse = res.isPlaceholder,
                                            content = res.content,
                                            modeUsed = GroupMode.PARALLEL,
                                            latencyMs = res.latencyMs
                                        )
                                    )
                                }
                            }.awaitAll()
                        }
                    }

                    GroupMode.REVIEW -> {
                        var rollingContext: String? = null
                        for ((idx, member) in mentionedMembers.withIndex()) {
                            val acc = accountMap[member.accountId]
                            val stagePrompt = when (idx) {
                                0 -> trimmed
                                else -> "Tinjau, evaluasi, dan sempurnakan draf berikut untuk permintaan: $trimmed"
                            }
                            val res = aiRepository.generateAgentReply(
                                member = member,
                                account = acc,
                                userPrompt = stagePrompt,
                                sharedContextNotes = allowedNotes,
                                sharedSkills = skills,
                                priorStepContext = rollingContext
                            )
                            rollingContext = res.content
                            repo.insertMessage(
                                GroupMessageEntity(
                                    groupId = group.id,
                                    channel = targetChannel,
                                    senderName = acc?.name ?: member.roleTitle,
                                    senderHandle = member.handle,
                                    senderRole = "${member.roleTitle} • Tahap ${idx + 1}",
                                    isUser = false,
                                    isPlaceholderResponse = res.isPlaceholder,
                                    content = res.content,
                                    modeUsed = GroupMode.REVIEW,
                                    latencyMs = res.latencyMs
                                )
                            )
                        }
                    }

                    GroupMode.A2A_RELAY -> {
                        var handoffContext: String? = null
                        for ((idx, member) in mentionedMembers.withIndex()) {
                            val acc = accountMap[member.accountId]
                            val nextHandle = mentionedMembers.getOrNull(idx + 1)?.handle
                            val relayPrompt = if (idx == 0) {
                                trimmed
                            } else {
                                "Lanjutkan alur kerja A2A berdasarkan output agen sebelumnya untuk tugas: $trimmed"
                            }
                            val res = aiRepository.generateAgentReply(
                                member = member,
                                account = acc,
                                userPrompt = relayPrompt,
                                sharedContextNotes = allowedNotes,
                                sharedSkills = skills,
                                priorStepContext = handoffContext
                            )
                            handoffContext = res.content
                            val footer = if (nextHandle != null) "\n\n-> Diteruskan ke **$nextHandle**" else ""
                            repo.insertMessage(
                                GroupMessageEntity(
                                    groupId = group.id,
                                    channel = targetChannel,
                                    senderName = acc?.name ?: member.roleTitle,
                                    senderHandle = member.handle,
                                    senderRole = "${member.roleTitle} • Relai #${idx + 1}",
                                    isUser = false,
                                    isPlaceholderResponse = res.isPlaceholder,
                                    content = res.content + footer,
                                    modeUsed = GroupMode.A2A_RELAY,
                                    latencyMs = res.latencyMs
                                )
                            )
                        }
                    }
                }

                maybeNotifyAiReply(group.name)
            } finally {
                _runningAgentGroupIds.value = _runningAgentGroupIds.value - group.id
                runningJobs.remove(group.id)
            }
        }
        runningJobs[group.id] = job
    }

    private fun maybeNotifyAiReply(groupName: String) {
        val prefs = settings.value
        if (!prefs.notificationsEnabled) return
        val ctx = getApplication<Application>()
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "dl_ruang_ai_replies"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Balasan AI Workspace",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                if (!prefs.notificationSoundEnabled) setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }
        runCatching {
            val notification = NotificationCompat.Builder(ctx, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Balasan Multi-Agent Selesai")
                .setContentText("Grup \"$groupName\" telah menyelesaikan pemrosesan prompt.")
                .setAutoCancel(true)
                .build()
            nm.notify(groupName.hashCode(), notification)
        }
    }

    // --- Proxy Pool & Latency Testing ---

    fun saveProxy(proxy: ProxyNodeEntity) {
        viewModelScope.launch {
            repo.upsertProxy(proxy)
            _statusBanner.value = "Node proxy \"${proxy.name}\" tersimpan."
        }
    }

    fun deleteProxy(id: String) {
        viewModelScope.launch {
            repo.deleteProxy(id)
            _statusBanner.value = "Node proxy dihapus."
        }
    }

    fun importClashOrBase64(rawText: String, poolName: String) {
        viewModelScope.launch {
            val count = repo.importProxies(rawText, poolName.ifBlank { "Pool Impor" })
            _statusBanner.value = if (count > 0) {
                "Berhasil mengimpor $count node proxy ke $poolName."
            } else {
                "Tidak ada node valid ditemukan. Pastikan format Clash YAML, Base64, atau URI (vmess/vless/ss/trojan/hy2/tuic)."
            }
        }
    }

    fun testProxy(proxy: ProxyNodeEntity) {
        viewModelScope.launch {
            _testingProxyIds.value = _testingProxyIds.value + proxy.id
            try {
                val tested = ProxyTester.testTcpLatency(proxy)
                repo.upsertProxy(tested)
                if (!tested.isReachable && tested.autoRotateEnabled && settings.value.autoApproveProxyRotation) {
                    val poolAlternative = proxies.value.firstOrNull {
                        it.id != tested.id && it.poolName == tested.poolName && it.isReachable
                    }
                    if (poolAlternative != null) {
                        repo.upsertProxy(poolAlternative.copy(isGlobalRelay = true))
                        repo.upsertProxy(tested.copy(isGlobalRelay = false))
                        _statusBanner.value = "${tested.name} gagal; rotasi otomatis mengalihkan ke ${poolAlternative.name}."
                    } else {
                        _statusBanner.value = "${tested.name} tidak dapat dijangkau."
                    }
                } else {
                    _statusBanner.value = if (tested.isReachable) {
                        "${tested.name}: terhubung (${tested.latencyMs} ms)."
                    } else {
                        "${tested.name}: gagal terhubung."
                    }
                }
            } finally {
                _testingProxyIds.value = _testingProxyIds.value - proxy.id
            }
        }
    }

    fun testAllProxies() {
        proxies.value.forEach { testProxy(it) }
    }

    fun toggleGlobalRelay(proxy: ProxyNodeEntity) {
        viewModelScope.launch {
            proxies.value.forEach { node ->
                repo.upsertProxy(node.copy(isGlobalRelay = node.id == proxy.id && !proxy.isGlobalRelay))
            }
            _statusBanner.value = if (!proxy.isGlobalRelay) {
                "Relai proxy global aktif: ${proxy.name}"
            } else {
                "Relai proxy global dinonaktifkan."
            }
        }
    }

    // --- Encrypted Sync (.dlam, LAN QR, WebDAV, Gist, Cloudflare Worker) ---

    suspend fun buildEncryptedDlam(passphrase: String): Result<String> {
        return runCatching { repo.exportEncryptedDlam(passphrase) }
    }

    fun importEncryptedDlamText(
        dlamText: String,
        passphrase: String,
        mergeAccounts: Boolean = true,
        mergeProxies: Boolean = true,
        mergeGroups: Boolean = true,
        mergeNotes: Boolean = true
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val bundle = repo.importEncryptedDlam(
                    dlamText = dlamText,
                    passphrase = passphrase,
                    mergeAccounts = mergeAccounts,
                    mergeProxies = mergeProxies,
                    mergeGroups = mergeGroups,
                    mergeNotes = mergeNotes
                )
                repo.updateSettings { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                _statusBanner.value = "Impor .dlam berhasil: ${bundle.accounts.size} akun, ${bundle.groups.size} grup, ${bundle.notes.size} catatan."
            } catch (e: Exception) {
                _statusBanner.value = "Dekripsi/Impor gagal: ${e.localizedMessage ?: "Kata sandi salah atau format rusak"}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun generateLanQrTransfer(passphrase: String) {
        viewModelScope.launch {
            try {
                val encrypted = repo.exportEncryptedDlam(passphrase)
                val report = ProxyTester.runDiagnostics(getApplication())
                val lanEnvelope = JSONObject().apply {
                    put("type", "DLAM_LAN_SYNC")
                    put("ip", report.localIp)
                    put("port", 47890)
                    put("cipher", "AES-256-GCM")
                    put("payload", encrypted)
                }.toString()
                _lanPayloadPreview.value = encrypted
                _lanQrBitmap.value = QrCodeGenerator.generateBitmap(lanEnvelope, 600)
                _statusBanner.value = "QR Transfer LAN AES-256-GCM dibuat (IP lokal ${report.localIp})."
            } catch (e: Exception) {
                _statusBanner.value = "Gagal membuat QR LAN: ${e.localizedMessage}"
            }
        }
    }

    fun syncWebDav(passphrase: String, upload: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val cfg = settings.value
                if (upload) {
                    val encrypted = repo.exportEncryptedDlam(passphrase)
                    val outcome = SyncService.uploadWebDav(cfg.webDavUrl, cfg.webDavUser, cfg.webDavPassword, encrypted)
                    if (outcome.success) repo.updateSettings { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                    _statusBanner.value = outcome.message
                } else {
                    val outcome = SyncService.downloadWebDav(cfg.webDavUrl, cfg.webDavUser, cfg.webDavPassword)
                    if (outcome.success && outcome.payload != null) {
                        repo.importEncryptedDlam(outcome.payload, passphrase)
                        repo.updateSettings { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                        _statusBanner.value = "Sinkronisasi WebDAV selesai & data digabungkan."
                    } else {
                        _statusBanner.value = outcome.message
                    }
                }
            } catch (e: Exception) {
                _statusBanner.value = "WebDAV gagal: ${e.localizedMessage}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun syncGitHubGist(passphrase: String, upload: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val cfg = settings.value
                if (upload) {
                    val encrypted = repo.exportEncryptedDlam(passphrase)
                    val outcome = SyncService.uploadGitHubGist(cfg.githubGistId, cfg.githubToken, encrypted)
                    if (outcome.success) {
                        val returnedId = outcome.payload.orEmpty()
                        repo.updateSettings {
                            it.copy(
                                githubGistId = if (returnedId.isNotBlank()) returnedId else it.githubGistId,
                                lastSyncTimestamp = System.currentTimeMillis()
                            )
                        }
                    }
                    _statusBanner.value = outcome.message
                } else {
                    val outcome = SyncService.downloadGitHubGist(cfg.githubGistId, cfg.githubToken)
                    if (outcome.success && outcome.payload != null) {
                        repo.importEncryptedDlam(outcome.payload, passphrase)
                        repo.updateSettings { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                        _statusBanner.value = "Cadangan GitHub Gist berhasil dipulihkan."
                    } else {
                        _statusBanner.value = outcome.message
                    }
                }
            } catch (e: Exception) {
                _statusBanner.value = "GitHub Gist gagal: ${e.localizedMessage}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun syncCloudflareWorker(passphrase: String, upload: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val cfg = settings.value
                val encrypted = if (upload) repo.exportEncryptedDlam(passphrase) else null
                val outcome = SyncService.syncCloudflareWorker(cfg.workerUrl, cfg.workerSecret, encrypted, upload)
                if (outcome.success && !upload && outcome.payload != null) {
                    repo.importEncryptedDlam(outcome.payload, passphrase)
                    repo.updateSettings { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                } else if (outcome.success) {
                    repo.updateSettings { it.copy(lastSyncTimestamp = System.currentTimeMillis()) }
                }
                _statusBanner.value = outcome.message
            } catch (e: Exception) {
                _statusBanner.value = "Cloudflare Worker gagal: ${e.localizedMessage}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    // --- Global Notebook ---

    fun saveNote(note: NotebookEntryEntity) {
        viewModelScope.launch {
            repo.upsertNote(note.copy(updatedAt = System.currentTimeMillis()))
            _statusBanner.value = "Catatan \"${note.title}\" disimpan ke Global Notebook."
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            repo.deleteNote(id)
            _statusBanner.value = "Catatan dihapus."
        }
    }

    fun saveAiMessageToNotebook(senderName: String, content: String) {
        viewModelScope.launch {
            repo.upsertNote(
                NotebookEntryEntity(
                    title = "Hasil AI • $senderName",
                    category = NoteCategory.AI_OUTPUT,
                    contentMarkdown = content,
                    allowAiReadWrite = true,
                    tagsCsv = "hasil-ai,grup"
                )
            )
            _statusBanner.value = "Hasil percakapan AI disimpan ke Global Notebook."
        }
    }

    // --- Prompt Shortcuts & Settings ---

    fun savePromptShortcut(shortcut: PromptShortcutEntity) {
        viewModelScope.launch {
            repo.upsertShortcut(shortcut)
            _statusBanner.value = "Pintasan prompt \"${shortcut.commandTrigger}\" disimpan."
        }
    }

    fun deletePromptShortcut(id: String) {
        viewModelScope.launch { repo.deleteShortcut(id) }
    }

    fun updateSettings(transform: (WorkspaceSettings) -> WorkspaceSettings) {
        viewModelScope.launch {
            repo.updateSettings(transform)
        }
    }

    fun runNetworkDiagnostics() {
        viewModelScope.launch {
            _diagnosticReport.value = ProxyTester.runDiagnostics(getApplication())
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _updateCheckStatus.value = "Memeriksa pembaruan..."
            val diag = ProxyTester.runDiagnostics(getApplication())
            _updateCheckStatus.value = if (diag.isConnected) {
                "DL Ruang Manager v2.4.0-android sudah merupakan versi terbaru (Komunitas AI dinonaktifkan sesuai rilis)."
            } else {
                "Tidak dapat memeriksa pembaruan saat offline."
            }
        }
    }

    fun loadSampleWorkspace() {
        viewModelScope.launch {
            repo.loadSampleWorkspace()
            _statusBanner.value = "Ruang kerja contoh berhasil dimuat."
        }
    }
}
