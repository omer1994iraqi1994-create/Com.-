package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.StoreSettingsEntity
import com.example.data.local.UserAccountEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ManagerOverrideDialog
import com.example.ui.components.StatusChip
import com.example.ui.components.StoreLogoAvatar
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccessContainer
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: StoreSettingsEntity,
    users: List<UserAccountEntity>,
    currentUser: UserAccountEntity?,
    strings: AppStrings,
    onSaveSettings: (StoreSettingsEntity) -> Unit,
    onSaveUser: (UserAccountEntity) -> Unit,
    onDeleteUser: (UserAccountEntity) -> Unit,
    onExportBackupJson: suspend () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onLoadDemoData: () -> Unit,
    onClearAllData: () -> Unit,
    onLockApp: () -> Unit,
    onVerifyManagerPin: (String) -> Boolean,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var managerOverrideGranted by remember { mutableStateOf(false) }
    var showOverrideDialog by remember { mutableStateOf(false) }

    val canManage = currentUser?.role == "MANAGER" || currentUser?.canManageSettings == true || managerOverrideGranted
    if (!canManage) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStateView(
                icon = Icons.Default.Lock,
                title = strings.permissionDenied,
                subtitle = if (strings.isArabic) "الإعدادات الحساسة مخصصة للمدير فقط" else "Sensitive settings require Manager permission"
            )
            Button(onClick = { showOverrideDialog = true }) {
                Text(strings.unlockWithManagerPin)
            }
        }
        if (showOverrideDialog) {
            ManagerOverrideDialog(
                strings = strings,
                onVerifyPin = onVerifyManagerPin,
                onDismiss = { showOverrideDialog = false },
                onSuccess = {
                    managerOverrideGranted = true
                    showOverrideDialog = false
                }
            )
        }
        return
    }

    var storeName by remember(settings.storeName) { mutableStateOf(settings.storeName) }
    var printerHeader by remember(settings.printerHeader) { mutableStateOf(settings.printerHeader) }
    var printerFooter by remember(settings.printerFooter) { mutableStateOf(settings.printerFooter) }
    var editingUser by remember { mutableStateOf<UserAccountEntity?>(null) }
    var showUserDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            onSaveSettings(settings.copy(logoUri = uri.toString()))
        }
    }

    val backupExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                onNotify(if (strings.isArabic) "تم حفظ النسخة الاحتياطية بنجاح" else "Backup exported successfully")
            }
        }
    }

    val backupImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) onRestoreBackupJson(text)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.settings, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Store Identity & Logo
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (strings.isArabic) "هوية المتجر والشعار" else "Store Branding", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StoreLogoAvatar(logoUri = settings.logoUri, size = 60.dp)
                        OutlinedButton(onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Text(if (strings.isArabic) "تغيير شعار المحل" else "Change Store Logo")
                        }
                    }
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text(if (strings.isArabic) "اسم السوبر ماركت" else "Store Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (storeName.isNotBlank()) {
                                onSaveSettings(settings.copy(storeName = storeName.trim(), printerHeader = printerHeader.trim(), printerFooter = printerFooter.trim()))
                                onNotify(if (strings.isArabic) "تم حفظ إعدادات المتجر" else "Store settings saved")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("save_store_settings")
                    ) { Text(strings.save) }
                }
            }
        }

        // Currency & Language & Theme
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (strings.isArabic) "العملة واللغة والمظهر" else "Currency, Language & Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Text(if (strings.isArabic) "العملة" else "Currency", style = MaterialTheme.typography.labelLarge)
                    val currencies = listOf(
                        Triple("IQD", "د.ع", if (strings.isArabic) "دينار عراقي (IQD)" else "IQD (د.ع)"),
                        Triple("USD", "$", "USD ($)"),
                        Triple("SAR", "ر.س", "SAR (ر.س)"),
                        Triple("AED", "د.إ", "AED (د.إ)")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(currencies) { (code, sym, label) ->
                            FilterChip(
                                selected = settings.currencyCode == code,
                                onClick = { onSaveSettings(settings.copy(currencyCode = code, currencySymbol = sym)) },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text(if (strings.isArabic) "اللغة (RTL / LTR)" else "Language", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.language == "AR",
                            onClick = { onSaveSettings(settings.copy(language = "AR")) },
                            label = { Text("العربية (RTL)") }
                        )
                        FilterChip(
                            selected = settings.language == "EN",
                            onClick = { onSaveSettings(settings.copy(language = "EN")) },
                            label = { Text("English (LTR)") }
                        )
                    }

                    Text(if (strings.isArabic) "المظهر (الوضع الليلي / النهاري)" else "Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "SYSTEM" to (if (strings.isArabic) "تلقائي" else "System"),
                            "LIGHT" to (if (strings.isArabic) "نهاري" else "Light"),
                            "DARK" to (if (strings.isArabic) "ليلي" else "Dark")
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.darkMode == mode,
                                onClick = { onSaveSettings(settings.copy(darkMode = mode)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Invoice & Printing Settings
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (strings.isArabic) "إعدادات الفاتورة والطباعة" else "Receipt & Printing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MM58" to "58mm", "MM80" to "80mm", "A4" to "A4").forEach { (size, label) ->
                            FilterChip(
                                selected = settings.invoicePaperSize == size,
                                onClick = { onSaveSettings(settings.copy(invoicePaperSize = size)) },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = printerHeader,
                        onValueChange = { printerHeader = it },
                        label = { Text(if (strings.isArabic) "ترويسة الفاتورة" else "Receipt Header") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = printerFooter,
                        onValueChange = { printerFooter = it },
                        label = { Text(if (strings.isArabic) "تذييل الفاتورة" else "Receipt Footer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (strings.isArabic) "فتح نافذة الطباعة تلقائياً" else "Auto-open Print Preview")
                        Switch(
                            checked = settings.autoPrint,
                            onCheckedChange = { onSaveSettings(settings.copy(autoPrint = it)) }
                        )
                    }
                }
            }
        }

        // Security & Users Management
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (strings.isArabic) "المستخدمون والحماية" else "Users & Security", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(onClick = {
                            editingUser = null
                            showUserDialog = true
                        }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = "Add User", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (strings.isArabic) "قفل التطبيق برقم PIN عند التشغيل" else "Require PIN on App Launch")
                        Switch(
                            checked = settings.requirePinLock,
                            onCheckedChange = { onSaveSettings(settings.copy(requirePinLock = it)) }
                        )
                    }
                    OutlinedButton(onClick = onLockApp, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (strings.isArabic) "قفل التطبيق وتبديل المستخدم الآن" else "Lock App / Switch Account Now")
                    }
                    HorizontalDivider()
                    users.forEach { u ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editingUser = u
                                    showUserDialog = true
                                }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(u.displayName, fontWeight = FontWeight.Bold)
                                    Text("PIN: ${u.pinCode} • ${if (u.role == "MANAGER") strings.manager else strings.cashierRole}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusChip(
                                text = if (u.role == "MANAGER") strings.manager else strings.cashierRole,
                                containerColor = StatusSuccessContainer,
                                contentColor = EmeraldPrimary
                            )
                        }
                    }
                }
            }
        }

        // Backup & Restore + Demo Data
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (strings.isArabic) "النسخ الاحتياطي والاستعادة" else "Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { backupExporter.launch("SuperMarketPro_Backup_${System.currentTimeMillis()}.json") },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.weight(1f).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isArabic) "نسخ احتياطي" else "Backup")
                        }
                        OutlinedButton(
                            onClick = { backupImporter.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isArabic) "استعادة" else "Restore")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onLoadDemoData, modifier = Modifier.weight(1f)) {
                            Text(if (strings.isArabic) "تحميل بيانات تجريبية" else "Load Demo Data")
                        }
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "تصفير البيانات" else "Clear Data")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showUserDialog) {
        var displayName by remember { mutableStateOf(editingUser?.displayName ?: "") }
        var role by remember { mutableStateOf(editingUser?.role ?: "CASHIER") }
        var pin by remember { mutableStateOf(editingUser?.pinCode ?: "1111") }
        var canReports by remember { mutableStateOf(editingUser?.canViewReports ?: false) }
        var canSettings by remember { mutableStateOf(editingUser?.canManageSettings ?: false) }

        AlertDialog(
            onDismissRequest = { showUserDialog = false },
            title = { Text(if (editingUser == null) (if (strings.isArabic) "إضافة مستخدم" else "Add User") else (if (strings.isArabic) "تعديل المستخدم" else "Edit User")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text(if (strings.isArabic) "الاسم" else "Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 12) pin = it },
                        label = { Text("PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = role == "MANAGER", onClick = {
                            role = "MANAGER"; canReports = true; canSettings = true
                        }, label = { Text(strings.manager) })
                        FilterChip(selected = role == "CASHIER", onClick = {
                            role = "CASHIER"; canReports = false; canSettings = false
                        }, label = { Text(strings.cashierRole) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canReports, onCheckedChange = { canReports = it })
                        Text(if (strings.isArabic) "صلاحية عرض التقارير" else "Can View Reports")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = canSettings, onCheckedChange = { canSettings = it })
                        Text(if (strings.isArabic) "صلاحية الإعدادات" else "Can Manage Settings")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (displayName.isNotBlank() && pin.isNotBlank()) {
                        onSaveUser(
                            UserAccountEntity(
                                id = editingUser?.id ?: 0L,
                                username = editingUser?.username ?: displayName.trim().lowercase(),
                                displayName = displayName.trim(),
                                role = role,
                                pinCode = pin.trim(),
                                canViewReports = canReports,
                                canManageInventory = true,
                                canManageSettings = canSettings,
                                active = true
                            )
                        )
                        showUserDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                Row {
                    if (editingUser != null && users.size > 1) {
                        TextButton(onClick = {
                            onDeleteUser(editingUser!!)
                            showUserDialog = false
                        }) { Text(strings.delete, color = StatusDanger) }
                    }
                    TextButton(onClick = { showUserDialog = false }) { Text(strings.cancel) }
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(if (strings.isArabic) "تأكيد مسح البيانات" else "Confirm Clear Data") },
            text = { Text(if (strings.isArabic) "سيتم حذف جميع المنتجات والفواتير والديون والمصروفات. يفضل أخذ نسخة احتياطية أولاً." else "All products, sales, debts, and expenses will be erased.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    onClick = {
                        onClearAllData()
                        showClearConfirm = false
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}
