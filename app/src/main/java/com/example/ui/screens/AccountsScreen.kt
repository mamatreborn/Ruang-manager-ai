package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.crypto.QrCodeGenerator
import com.example.data.local.AiAccountEntity
import com.example.data.local.ProxyNodeEntity
import com.example.data.model.AccountStatus
import com.example.data.model.AuthMethod
import com.example.data.model.ServiceProvider
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.NoticeBanner
import com.example.ui.components.QrCodePreviewCard
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldHealthy
import com.example.ui.theme.RoseAlert

@Composable
fun AccountsScreen(
    accounts: List<AiAccountEntity>,
    activeAccount: AiAccountEntity?,
    proxies: List<ProxyNodeEntity>,
    onSelectAccount: (AiAccountEntity) -> Unit,
    onSaveAccount: (AiAccountEntity) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onSyncUsage: (AiAccountEntity) -> Unit,
    onOpenBrowser: (AiAccountEntity) -> Unit,
    onLoadSampleWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedProviderFilter by remember { mutableStateOf<ServiceProvider?>(null) }
    var editingAccount by remember { mutableStateOf<AiAccountEntity?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }

    val displayedAccounts = remember(accounts, selectedProviderFilter) {
        if (selectedProviderFilter == null) accounts
        else accounts.filter { it.provider == selectedProviderFilter }
    }

    val proxyMap = remember(proxies) { proxies.associateBy { it.id } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingAccount = null
                    showAccountDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_account_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Akun AI")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                WorkspaceHeroCard(
                    accountCount = accounts.size,
                    activeAccount = activeAccount,
                    activeProxyCount = proxies.count { it.isReachable },
                    onAddAccount = {
                        editingAccount = null
                        showAccountDialog = true
                    },
                    onOpenActiveBrowser = {
                        activeAccount?.let(onOpenBrowser)
                    }
                )
            }

            item {
                NoticeBanner(
                    text = "Isolasi sesi memisahkan cookie & profil per akun, namun setiap penyedia layanan AI tetap menerapkan kebijakan batas penggunaan masing-masing.",
                    icon = Icons.Filled.Lock
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedProviderFilter == null,
                            onClick = { selectedProviderFilter = null },
                            label = { Text("Semua (${accounts.size})") }
                        )
                    }
                    items(ServiceProvider.entries) { provider ->
                        val count = accounts.count { it.provider == provider }
                        FilterChip(
                            selected = selectedProviderFilter == provider,
                            onClick = {
                                selectedProviderFilter = if (selectedProviderFilter == provider) null else provider
                            },
                            label = { Text("${provider.displayName}${if (count > 0) " ($count)" else ""}") }
                        )
                    }
                }
            }

            if (displayedAccounts.isEmpty()) {
                item {
                    EmptyWorkspaceCard(
                        icon = Icons.Filled.ManageAccounts,
                        title = "Belum Ada Akun AI",
                        subtitle = "Tambahkan akun Muse, Hark, Cue, Xiaodou, ChatGPT/Dot, OpenAI API, CLI Lokal, atau Situs Kustom (Claude/Gemini).",
                        action = {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        editingAccount = null
                                        showAccountDialog = true
                                    },
                                    modifier = Modifier.testTag("empty_add_account_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tambah Akun")
                                }
                                OutlinedButton(
                                    onClick = onLoadSampleWorkspace,
                                    modifier = Modifier.testTag("load_sample_workspace_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Muat Contoh")
                                }
                            }
                        }
                    )
                }
            } else {
                items(displayedAccounts, key = { it.id }) { account ->
                    AccountItemCard(
                        account = account,
                        isActive = activeAccount?.id == account.id,
                        boundProxy = account.proxyId?.let { proxyMap[it] },
                        onSelect = { onSelectAccount(account) },
                        onSyncUsage = { onSyncUsage(account) },
                        onOpenBrowser = { onOpenBrowser(account) },
                        onEdit = {
                            editingAccount = account
                            showAccountDialog = true
                        },
                        onDelete = { onDeleteAccount(account.id) }
                    )
                }
            }
        }
    }

    if (showAccountDialog) {
        AccountEditorDialog(
            initial = editingAccount,
            proxies = proxies,
            onDismiss = { showAccountDialog = false },
            onConfirm = { saved ->
                onSaveAccount(saved)
                showAccountDialog = false
            }
        )
    }
}

@Composable
private fun WorkspaceHeroCard(
    accountCount: Int,
    activeAccount: AiAccountEntity?,
    activeProxyCount: Int,
    onAddAccount: () -> Unit,
    onOpenActiveBrowser: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_workspace_hero_1796987147205),
                contentDescription = "Latar ruang kerja DL Ruang Manager",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xCC090E1A),
                                Color(0xE80F172A)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "DL Ruang Manager",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Personal AI Agent Workspace",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Surface(
                        color = Color(0x3322D3EE),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0x6622D3EE))
                    ) {
                        Text(
                            text = "$accountCount Akun • $activeProxyCount Proxy Aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF67E8F9),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (activeAccount != null) {
                    Text(
                        text = "Sesi aktif: ${activeAccount.name} (${activeAccount.provider.displayName})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Kelola 8 layanan AI dengan sesi terisolasi dalam satu ruang kerja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onAddAccount,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("hero_add_account_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Akun", style = MaterialTheme.typography.labelLarge)
                    }
                    if (activeAccount?.provider?.supportsWebView == true) {
                        FilledTonalButton(
                            onClick = onOpenActiveBrowser,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("hero_open_browser_btn")
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka di Browser", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountItemCard(
    account: AiAccountEntity,
    isActive: Boolean,
    boundProxy: ProxyNodeEntity?,
    onSelect: () -> Unit,
    onSyncUsage: () -> Unit,
    onOpenBrowser: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (account.status) {
        AccountStatus.ACTIVE -> EmeraldHealthy
        AccountStatus.RATE_LIMITED -> AmberWarn
        AccountStatus.EXPIRED, AccountStatus.OFFLINE -> RoseAlert
    }
    val quotaProgress = if (account.quotaLimit > 0) {
        (account.quotaUsed.toFloat() / account.quotaLimit.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("account_card_${account.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                account.provider == ServiceProvider.LOCAL_CLI -> Icons.Filled.Terminal
                                account.provider == ServiceProvider.OPENAI_API -> Icons.Filled.VpnKey
                                else -> Icons.Filled.Public
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (account.shortcutIndex in 1..9) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "⌘${account.shortcutIndex}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${account.provider.displayName} • ${account.authMethod.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = account.status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor
                            )
                        }
                    }
                }
            }

            // Provider specific metadata
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Profil Sesi: ${account.sessionIsolatedProfile}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Kuota: ${account.quotaUsed}/${account.quotaLimit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { quotaProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (account.creditsBalance.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = account.creditsBalance,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (boundProxy != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Proxy: ${boundProxy.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (account.rolesCsv.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Peran: ${account.rolesCsv}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onSelect,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        if (isActive) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Aktif")
                        } else {
                            Text("Gunakan")
                        }
                    }
                    if (account.provider.supportsWebView) {
                        OutlinedButton(
                            onClick = onOpenBrowser,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Browser")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onSyncUsage) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Sinkronkan batas penggunaan")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Ubah akun")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus akun",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountEditorDialog(
    initial: AiAccountEntity?,
    proxies: List<ProxyNodeEntity>,
    onDismiss: () -> Unit,
    onConfirm: (AiAccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var provider by remember { mutableStateOf(initial?.provider ?: ServiceProvider.OPENAI_API) }
    var authMethod by remember { mutableStateOf(initial?.authMethod ?: AuthMethod.API_KEY) }
    var endpointOrUrl by remember { mutableStateOf(initial?.endpointOrUrl ?: provider.defaultUrl) }
    var modelName by remember { mutableStateOf(initial?.modelName ?: "") }
    var apiKeyOrToken by remember { mutableStateOf(initial?.apiKeyOrToken ?: "") }
    var cookieData by remember { mutableStateOf(initial?.cookieData ?: "") }
    var phoneOrIdentifier by remember { mutableStateOf(initial?.phoneOrIdentifier ?: "") }
    var cliCommand by remember { mutableStateOf(initial?.cliCommand ?: "") }
    var rolesCsv by remember { mutableStateOf(initial?.rolesCsv ?: "") }
    var creditsBalance by remember { mutableStateOf(initial?.creditsBalance ?: "") }
    var quotaLimitText by remember { mutableStateOf((initial?.quotaLimit ?: 100).toString()) }
    var selectedProxyId by remember { mutableStateOf(initial?.proxyId) }
    var shortcutIndex by remember { mutableIntStateOf(initial?.shortcutIndex ?: 0) }
    var providerExpanded by remember { mutableStateOf(false) }
    var proxyExpanded by remember { mutableStateOf(false) }

    val qrSessionPreview = remember(provider, authMethod, name) {
        if (provider == ServiceProvider.XIAODOU && authMethod == AuthMethod.QR_CODE) {
            QrCodeGenerator.generateBitmap("doubao://qr-login?session=${name.ifBlank { "dlrm" }}", 420)
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Tambah Akun AI Baru" else "Ubah Akun AI")
        },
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
                    label = { Text("Nama Akun") },
                    placeholder = { Text("Mis. ChatGPT Utama / Claude Studio") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_name_input")
                )

                ExposedDropdownMenuBox(
                    expanded = providerExpanded,
                    onExpandedChange = { providerExpanded = !providerExpanded }
                ) {
                    OutlinedTextField(
                        value = provider.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Layanan AI") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = providerExpanded,
                        onDismissRequest = { providerExpanded = false }
                    ) {
                        ServiceProvider.entries.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(item.displayName, style = MaterialTheme.typography.bodyMedium)
                                        Text(item.integrationLabel, style = MaterialTheme.typography.labelSmall)
                                    }
                                },
                                onClick = {
                                    provider = item
                                    if (initial == null) {
                                        endpointOrUrl = item.defaultUrl
                                        authMethod = when (item) {
                                            ServiceProvider.OPENAI_API -> AuthMethod.API_KEY
                                            ServiceProvider.CHATGPT_DOT -> AuthMethod.OAUTH
                                            ServiceProvider.XIAODOU -> AuthMethod.SMS
                                            ServiceProvider.LOCAL_CLI -> AuthMethod.CLI_BRIDGE
                                            ServiceProvider.CUSTOM_SITE -> AuthMethod.WEB_ISOLATED
                                            else -> AuthMethod.SESSION_TOKEN
                                        }
                                    }
                                    providerExpanded = false
                                }
                            )
                        }
                    }
                }

                // Auth method selector (tailored per provider, especially Xiaodou SMS/QR/Cookie)
                Text("Metode Autentikasi", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val methods = when (provider) {
                        ServiceProvider.XIAODOU -> listOf(AuthMethod.SMS, AuthMethod.QR_CODE, AuthMethod.COOKIE)
                        ServiceProvider.CHATGPT_DOT -> listOf(AuthMethod.OAUTH, AuthMethod.COOKIE, AuthMethod.SESSION_TOKEN)
                        ServiceProvider.OPENAI_API -> listOf(AuthMethod.API_KEY)
                        ServiceProvider.LOCAL_CLI -> listOf(AuthMethod.CLI_BRIDGE)
                        ServiceProvider.CUSTOM_SITE -> listOf(AuthMethod.WEB_ISOLATED, AuthMethod.COOKIE)
                        else -> listOf(AuthMethod.SESSION_TOKEN, AuthMethod.COOKIE, AuthMethod.OAUTH)
                    }
                    items(methods) { method ->
                        FilterChip(
                            selected = authMethod == method,
                            onClick = { authMethod = method },
                            label = { Text(method.label) }
                        )
                    }
                }

                if (qrSessionPreview != null) {
                    QrCodePreviewCard(
                        bitmap = qrSessionPreview,
                        title = "QR Login Xiaodou (Doubao)",
                        caption = "Pindai QR ini melalui aplikasi Doubao untuk menautkan sesi terisolasi."
                    )
                }

                OutlinedTextField(
                    value = endpointOrUrl,
                    onValueChange = { endpointOrUrl = it },
                    label = {
                        Text(if (provider == ServiceProvider.OPENAI_API) "Base URL API" else "URL Situs / Endpoint")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (provider == ServiceProvider.OPENAI_API) {
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("Model ID (mis. gpt-4o-mini)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (authMethod == AuthMethod.SMS) {
                    OutlinedTextField(
                        value = phoneOrIdentifier,
                        onValueChange = { phoneOrIdentifier = it },
                        label = { Text("Nomor HP / ID SMS") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (authMethod == AuthMethod.COOKIE) {
                    OutlinedTextField(
                        value = cookieData,
                        onValueChange = { cookieData = it },
                        label = { Text("Cookie Sesi (Sensitif)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (authMethod != AuthMethod.QR_CODE) {
                    OutlinedTextField(
                        value = apiKeyOrToken,
                        onValueChange = { apiKeyOrToken = it },
                        label = {
                            Text(
                                when (authMethod) {
                                    AuthMethod.API_KEY -> "API Key"
                                    AuthMethod.OAUTH -> "Token OAuth"
                                    else -> "Token Sesi"
                                }
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (provider == ServiceProvider.LOCAL_CLI) {
                    OutlinedTextField(
                        value = cliCommand,
                        onValueChange = { cliCommand = it },
                        label = { Text("Perintah CLI (mis. ollama run llama3)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (provider == ServiceProvider.CUE) {
                    OutlinedTextField(
                        value = rolesCsv,
                        onValueChange = { rolesCsv = it },
                        label = { Text("Daftar Peran Cue (pisahkan koma)") },
                        placeholder = { Text("Analis,Editor,Kritikus") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (provider == ServiceProvider.CHATGPT_DOT) {
                    OutlinedTextField(
                        value = creditsBalance,
                        onValueChange = { creditsBalance = it },
                        label = { Text("Info Credits / Saldo") },
                        placeholder = { Text("Mis. $20.00 Credits") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quotaLimitText,
                        onValueChange = { quotaLimitText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Batas Kuota") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = if (shortcutIndex == 0) "" else shortcutIndex.toString(),
                        onValueChange = { v ->
                            val parsed = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                            shortcutIndex = parsed.coerceIn(0, 9)
                        },
                        label = { Text("Pintasan (1-9)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Proxy Binding Dropdown
                ExposedDropdownMenuBox(
                    expanded = proxyExpanded,
                    onExpandedChange = { proxyExpanded = !proxyExpanded }
                ) {
                    val selectedProxyName = proxies.firstOrNull { it.id == selectedProxyId }?.name
                        ?: "Koneksi Langsung (Tanpa Proxy)"
                    OutlinedTextField(
                        value = selectedProxyName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Proxy Khusus Akun") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = proxyExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = proxyExpanded,
                        onDismissRequest = { proxyExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Koneksi Langsung (Tanpa Proxy)") },
                            onClick = {
                                selectedProxyId = null
                                proxyExpanded = false
                            }
                        )
                        proxies.forEach { proxy ->
                            DropdownMenuItem(
                                text = { Text("${proxy.name} (${proxy.protocol.label} • ${proxy.host}:${proxy.port})") },
                                onClick = {
                                    selectedProxyId = proxy.id
                                    proxyExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = name.trim().ifBlank { "${provider.shortCode} Akun" }
                    val entity = (initial ?: AiAccountEntity(
                        name = finalName,
                        provider = provider,
                        authMethod = authMethod
                    )).copy(
                        name = finalName,
                        provider = provider,
                        authMethod = authMethod,
                        endpointOrUrl = endpointOrUrl.trim(),
                        modelName = modelName.trim(),
                        apiKeyOrToken = apiKeyOrToken.trim(),
                        cookieData = cookieData.trim(),
                        phoneOrIdentifier = phoneOrIdentifier.trim(),
                        cliCommand = cliCommand.trim(),
                        rolesCsv = rolesCsv.trim(),
                        creditsBalance = creditsBalance.trim(),
                        quotaLimit = quotaLimitText.toIntOrNull()?.coerceAtLeast(1) ?: 100,
                        proxyId = selectedProxyId,
                        shortcutIndex = shortcutIndex
                    )
                    onConfirm(entity)
                },
                modifier = Modifier.testTag("save_account_button")
            ) {
                Text("Simpan Akun")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
