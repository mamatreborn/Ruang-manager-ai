package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AgentGroupEntity
import com.example.data.local.AiAccountEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.GroupMessageEntity
import com.example.data.local.NotebookEntryEntity
import com.example.data.local.PromptShortcutEntity
import com.example.data.model.GroupMode
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.MarkdownText
import com.example.ui.components.NoticeBanner

@Composable
fun MultiAgentScreen(
    groups: List<AgentGroupEntity>,
    selectedGroup: AgentGroupEntity?,
    allMembers: List<GroupMemberEntity>,
    messages: List<GroupMessageEntity>,
    accounts: List<AiAccountEntity>,
    notes: List<NotebookEntryEntity>,
    shortcuts: List<PromptShortcutEntity>,
    runningGroupIds: Set<String>,
    onSelectGroup: (String) -> Unit,
    onSaveGroup: (AgentGroupEntity) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onSaveMember: (GroupMemberEntity) -> Unit,
    onDeleteMember: (String) -> Unit,
    onSendPrompt: (AgentGroupEntity, String) -> Unit,
    onCancelExecution: (String) -> Unit,
    onClearMessages: (String) -> Unit,
    onSaveMessageToNotebook: (String, String) -> Unit,
    onLoadSampleWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    var promptInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showGroupEditor by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<AgentGroupEntity?>(null) }
    var showMemberManager by remember { mutableStateOf(false) }

    val groupMembers = remember(allMembers, selectedGroup) {
        if (selectedGroup == null) emptyList()
        else allMembers.filter { it.groupId == selectedGroup.id }.sortedBy { it.stepOrder }
    }

    val filteredMessages = remember(messages, selectedGroup, searchQuery) {
        val ch = selectedGroup?.activeChannel
        messages.filter { msg ->
            val matchChannel = ch == null || msg.channel == ch
            val matchQuery = searchQuery.isBlank() ||
                msg.content.contains(searchQuery, ignoreCase = true) ||
                msg.senderName.contains(searchQuery, ignoreCase = true) ||
                msg.senderRole.contains(searchQuery, ignoreCase = true)
            matchChannel && matchQuery
        }
    }

    val isCurrentGroupRunning = selectedGroup != null && selectedGroup.id in runningGroupIds

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // Group Selector Row
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Grup Multi-AI", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { showSearchBar = !showSearchBar },
                            modifier = Modifier.testTag("toggle_chat_search_btn")
                        ) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "Cari percakapan"
                            )
                        }
                        if (selectedGroup != null) {
                            IconButton(
                                onClick = { showMemberManager = true },
                                modifier = Modifier.testTag("manage_members_btn")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Atur Anggota & Konteks")
                            }
                            IconButton(onClick = {
                                editingGroup = selectedGroup
                                showGroupEditor = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Ubah Grup")
                            }
                            IconButton(onClick = { onClearMessages(selectedGroup.id) }) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Bersihkan Chat")
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                editingGroup = null
                                showGroupEditor = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("create_group_btn")
                        ) {
                            Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Grup")
                        }
                    }
                }

                if (groups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(groups, key = { it.id }) { grp ->
                            FilterChip(
                                selected = selectedGroup?.id == grp.id,
                                onClick = { onSelectGroup(grp.id) },
                                label = {
                                    Text("${grp.name} (${allMembers.count { it.groupId == grp.id }})")
                                }
                            )
                        }
                    }
                }

                if (showSearchBar) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari pesan, agen, atau peran dalam percakapan...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_search_input")
                    )
                }
            }
        }

        if (selectedGroup == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                EmptyWorkspaceCard(
                    icon = Icons.Filled.Groups,
                    title = "Belum Ada Grup Multi-Agent",
                    subtitle = "Gabungkan beberapa akun AI dalam satu grup untuk bekerja bersama dalam Mode Paralel, Mode Tinjauan, atau Relai A2A.",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    editingGroup = null
                                    showGroupEditor = true
                                }
                            ) {
                                Text("Buat Grup AI")
                            }
                            OutlinedButton(onClick = onLoadSampleWorkspace) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Muat Tim Contoh")
                            }
                        }
                    }
                )
            }
        } else {
            // Mode Switcher & Channels
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GroupMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = selectedGroup.mode == mode,
                            onClick = { onSaveGroup(selectedGroup.copy(mode = mode)) },
                            shape = SegmentedButtonDefaults.itemShape(index, GroupMode.entries.size),
                            modifier = Modifier.testTag("group_mode_${mode.name}")
                        ) {
                            Text(
                                text = mode.label.removePrefix("Mode "),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Channel Pills & Shared Context indicator
                val channels = remember(selectedGroup.channelsCsv) {
                    selectedGroup.channelsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        .ifEmpty { listOf("umum") }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(channels) { ch ->
                        FilterChip(
                            selected = selectedGroup.activeChannel == ch,
                            onClick = { onSaveGroup(selectedGroup.copy(activeChannel = ch)) },
                            label = { Text("#$ch") }
                        )
                    }
                    if (selectedGroup.sharedSkillsCsv.isNotBlank()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "Skill: ${selectedGroup.sharedSkillsCsv}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                NoticeBanner(
                    text = stringResource(R.string.notice_firebase_placeholder)
                )
            }

            // Messages list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredMessages.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${selectedGroup.mode.label} • #${selectedGroup.activeChannel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = selectedGroup.mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (groupMembers.isNotEmpty()) {
                                    Text(
                                        text = "Anggota (${groupMembers.size}): " +
                                            groupMembers.joinToString(" -> ") { "${it.roleTitle} (${it.handle})" },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(filteredMessages, key = { it.id }) { msg ->
                        GroupMessageCard(
                            message = msg,
                            onSaveToNotebook = {
                                onSaveMessageToNotebook(msg.senderName, msg.content)
                            }
                        )
                    }
                }
            }

            // Active non-blocking status bar
            if (isCurrentGroupRunning) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Agen sedang bekerja (${selectedGroup.mode.label})...",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        TextButton(onClick = { onCancelExecution(selectedGroup.id) }) {
                            Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hentikan")
                        }
                    }
                }
            }

            // Mentions (@anggota, @saluran, @semua) & Prompt Shortcuts strip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            AssistChip(
                                onClick = { promptInput = "$promptInput@semua ".trimStart() },
                                label = { Text("@semua") }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = {
                                    val firstCh = selectedGroup.channelsCsv.split(",").firstOrNull()?.trim() ?: "umum"
                                    promptInput = "$promptInput@$firstCh ".trimStart()
                                },
                                label = { Text("@saluran") }
                            )
                        }
                        items(groupMembers, key = { it.id }) { m ->
                            AssistChip(
                                onClick = { promptInput = "$promptInput${m.handle} ".trimStart() },
                                label = { Text(m.handle) }
                            )
                        }
                        items(shortcuts, key = { it.id }) { sc ->
                            AssistChip(
                                onClick = {
                                    promptInput = if (promptInput.isBlank()) sc.promptBody
                                    else "$promptInput\n${sc.promptBody}"
                                },
                                label = { Text(sc.commandTrigger) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            placeholder = {
                                Text("Ketik perintah, @anggota, @semua, atau @saluran...")
                            },
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("group_prompt_input")
                        )
                        Button(
                            onClick = {
                                val text = promptInput
                                promptInput = ""
                                onSendPrompt(selectedGroup, text)
                            },
                            enabled = promptInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier.testTag("send_group_prompt_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim Prompt")
                        }
                    }
                }
            }
        }
    }

    if (showGroupEditor) {
        GroupEditorDialog(
            initial = editingGroup,
            notes = notes,
            onDismiss = { showGroupEditor = false },
            onDelete = if (editingGroup != null) {
                {
                    onDeleteGroup(editingGroup!!.id)
                    showGroupEditor = false
                }
            } else null,
            onConfirm = { saved ->
                onSaveGroup(saved)
                showGroupEditor = false
            }
        )
    }

    if (showMemberManager && selectedGroup != null) {
        MemberManagerDialog(
            group = selectedGroup,
            members = groupMembers,
            accounts = accounts,
            onDismiss = { showMemberManager = false },
            onSaveMember = onSaveMember,
            onDeleteMember = onDeleteMember
        )
    }
}

@Composable
private fun GroupMessageCard(
    message: GroupMessageEntity,
    onSaveToNotebook: () -> Unit
) {
    val isUser = message.isUser
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = message.senderHandle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = buildString {
                            append(message.senderRole)
                            append(" • #${message.channel}")
                            if (message.latencyMs > 0) append(" • ${message.latencyMs}ms")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isUser) {
                    IconButton(
                        onClick = onSaveToNotebook,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = "Simpan hasil AI ke Global Notebook",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            MarkdownText(markdown = message.content)
        }
    }
}

@Composable
private fun GroupEditorDialog(
    initial: AgentGroupEntity?,
    notes: List<NotebookEntryEntity>,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    onConfirm: (AgentGroupEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var mode by remember { mutableStateOf(initial?.mode ?: GroupMode.PARALLEL) }
    var channelsCsv by remember { mutableStateOf(initial?.channelsCsv ?: "umum,riset,produksi") }
    var skillsCsv by remember { mutableStateOf(initial?.sharedSkillsCsv ?: "Ringkas Terstruktur,Audit Kualitas") }
    val initialNoteIds = remember(initial) {
        initial?.sharedNotebookIdsCsv?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet()
            ?: emptySet()
    }
    var selectedNoteIds by remember { mutableStateOf(initialNoteIds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Buat Grup Multi-AI" else "Ubah Grup Multi-AI") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Grup") },
                    placeholder = { Text("Mis. Tim Produksi Konten") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Alur Kerja") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Mode Kolaborasi Default", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GroupMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label.removePrefix("Mode ")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = channelsCsv,
                    onValueChange = { channelsCsv = it },
                    label = { Text("Saluran Grup (pisahkan koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = skillsCsv,
                    onValueChange = { skillsCsv = it },
                    label = { Text("Skill Bersama") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (notes.isNotEmpty()) {
                    Text("Konteks Global Notebook Bersama", style = MaterialTheme.typography.labelMedium)
                    notes.filter { it.allowAiReadWrite }.forEach { note ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedNoteIds = if (note.id in selectedNoteIds) {
                                        selectedNoteIds - note.id
                                    } else {
                                        selectedNoteIds + note.id
                                    }
                                }
                        ) {
                            Checkbox(
                                checked = note.id in selectedNoteIds,
                                onCheckedChange = { checked ->
                                    selectedNoteIds = if (checked) selectedNoteIds + note.id else selectedNoteIds - note.id
                                }
                            )
                            Text(note.title, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
                Button(onClick = {
                    val entity = (initial ?: AgentGroupEntity(
                        name = name.ifBlank { "Grup AI Baru" },
                        description = description
                    )).copy(
                        name = name.trim().ifBlank { "Grup AI Baru" },
                        description = description.trim(),
                        mode = mode,
                        channelsCsv = channelsCsv.trim().ifBlank { "umum" },
                        sharedSkillsCsv = skillsCsv.trim(),
                        sharedNotebookIdsCsv = selectedNoteIds.joinToString(",")
                    )
                    onConfirm(entity)
                }) {
                    Text("Simpan")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberManagerDialog(
    group: AgentGroupEntity,
    members: List<GroupMemberEntity>,
    accounts: List<AiAccountEntity>,
    onDismiss: () -> Unit,
    onSaveMember: (GroupMemberEntity) -> Unit,
    onDeleteMember: (String) -> Unit
) {
    var roleTitle by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var systemPrompt by remember { mutableStateOf("") }
    var selectedAccount by remember { mutableStateOf(accounts.firstOrNull()) }
    var accountDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Anggota Grup • ${group.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (members.isNotEmpty()) {
                    Text("Urutan Agen (${members.size})", style = MaterialTheme.typography.labelMedium)
                    members.forEach { m ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${m.stepOrder}. ${m.roleTitle} (${m.handle})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    val accName = accounts.firstOrNull { it.id == m.accountId }?.name ?: "Agen Umum"
                                    Text("Akun: $accName", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onDeleteMember(m.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Hapus anggota", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Text("Tambah Anggota AI Baru", style = MaterialTheme.typography.titleSmall)

                ExposedDropdownMenuBox(
                    expanded = accountDropdownExpanded,
                    onExpandedChange = { accountDropdownExpanded = !accountDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedAccount?.let { "${it.name} (${it.provider.shortCode})" } ?: "Agen Default",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Akun AI") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountDropdownExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = accountDropdownExpanded,
                        onDismissRequest = { accountDropdownExpanded = false }
                    ) {
                        accounts.forEach { acc ->
                            DropdownMenuItem(
                                text = { Text("${acc.name} (${acc.provider.displayName})") },
                                onClick = {
                                    selectedAccount = acc
                                    accountDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = roleTitle,
                    onValueChange = { roleTitle = it },
                    label = { Text("Peran (mis. AI Editor)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Handle Mention (mis. @editor)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("Instruksi Sistem Peran") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val finalRole = roleTitle.trim().ifBlank { "AI Asisten" }
                        val rawHandle = handle.trim().ifBlank { "@${finalRole.lowercase().replace(" ", "")}" }
                        val finalHandle = if (rawHandle.startsWith("@")) rawHandle else "@$rawHandle"
                        onSaveMember(
                            GroupMemberEntity(
                                groupId = group.id,
                                accountId = selectedAccount?.id ?: "",
                                roleTitle = finalRole,
                                handle = finalHandle,
                                systemPrompt = systemPrompt.trim(),
                                stepOrder = members.size + 1
                            )
                        )
                        roleTitle = ""
                        handle = ""
                        systemPrompt = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambahkan ke Grup")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        }
    )
}
