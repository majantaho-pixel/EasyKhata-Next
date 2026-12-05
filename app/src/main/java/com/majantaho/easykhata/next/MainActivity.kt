package com.majantaho.easykhata.next

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.majantaho.easykhata.next.sharing.OfflineSharingBackup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.majantaho.easykhata.next.data.*
import com.majantaho.easykhata.next.data.repository.SqliteKhataRepository
import com.majantaho.easykhata.next.domain.repository.KhataRepository
import com.majantaho.easykhata.next.domain.usecase.*
import com.majantaho.easykhata.next.security.OwnerSecurity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Screen(val label: String) {
    HOME("Overview"), CUSTOMERS("Customers"), PRODUCTS("Products"),
    SALES("Sales"), RECEIPT("Receipt"), RETURNS("Returns"), REPORTS("Reports"), SETTINGS("Settings"), TOOLS("Tools"), CASHBOOK("Cashbook"), PURCHASES("Purchases"), REMINDERS("Reminders"), RECYCLE("Recycle bin")
}

private fun ownerScreens(): Set<Screen> = setOf(
    Screen.PRODUCTS, Screen.REPORTS, Screen.SETTINGS, Screen.TOOLS,
    Screen.CASHBOOK, Screen.PURCHASES, Screen.REMINDERS, Screen.RECYCLE
)

private fun screenLabel(screen: Screen, language: String): String {
    if (language != "ur") return screen.label
    return when (screen) {
        Screen.HOME -> "جائزہ"
        Screen.CUSTOMERS -> "گاہک"
        Screen.PRODUCTS -> "مصنوعات"
        Screen.SALES -> "فروخت"
        Screen.RETURNS -> "واپسی"
        Screen.REPORTS -> "رپورٹس"
        Screen.SETTINGS -> "ترتیبات"
        Screen.TOOLS -> "کاروباری ٹولز"
        Screen.CASHBOOK -> "کیش بک"
        Screen.PURCHASES -> "خریداری"
        Screen.REMINDERS -> "یاددہانیاں"
        Screen.RECYCLE -> "ری سائیکل بن"
        Screen.RECEIPT -> "رسید"
    }
}
private data class CartLine(val product: ProductRecord, val grams: Int, val totalPaisa: Long)
private fun money(paisa: Long): String = "Rs " + String.format(Locale.US, "%,.2f", paisa / 100.0)
private fun todayMonth(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
private fun receiptDate(value: String): String = runCatching {
    val parsed = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(value)
    if (parsed == null) value else SimpleDateFormat("d MMM yyyy · h:mm a", Locale.US).format(parsed)
}.getOrDefault(value)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = KhataDatabase(this)
        val repository = SqliteKhataRepository(database)
        setContent { MaterialTheme { EasyKhataApp(repository, database) { recreate() } } }
    }
    override fun onStop() {
        super.onStop()
        val dbFile = getDatabasePath("easykhata_next_local.db")
        val tree = OfflineSharingBackup.backupFolder(this)
        if (tree != null && dbFile.exists()) Thread { runCatching { OfflineSharingBackup.createBackup(this, dbFile).also { OfflineSharingBackup.copyBackupToFolder(this, it, tree) } } }.start()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EasyKhataApp(repository: KhataRepository, database: KhataDatabase, onRestart: () -> Unit) {
    val context = LocalContext.current
    var backupMessage by remember { mutableStateOf<String?>(null) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) runCatching { OfflineSharingBackup.saveBackupFolder(context, uri); backupMessage = "Backup folder selected" }.onFailure { backupMessage = it.message }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val dbFile = context.getDatabasePath("easykhata_next_local.db")
            val staged = OfflineSharingBackup.validateAndExtractBackup(context, uri)
            database.close()
            OfflineSharingBackup.backupFolder(context)?.let { tree -> if (dbFile.exists()) OfflineSharingBackup.createBackup(context, dbFile).also { OfflineSharingBackup.copyBackupToFolder(context, it, tree) } }
            OfflineSharingBackup.replaceDatabase(dbFile, staged)
            onRestart()
        }.onFailure { backupMessage = it.message ?: "Restore failed" }
    }
    LaunchedEffect(Unit) {
        OfflineSharingBackup.backupFolder(context)?.let { tree -> Thread { runCatching { val db = context.getDatabasePath("easykhata_next_local.db"); if (db.exists()) OfflineSharingBackup.createBackup(context, db).also { OfflineSharingBackup.copyBackupToFolder(context, it, tree) } } }.start() }
    }
    val customers = remember(repository) { CustomerService(repository) }
    val ledger = remember(repository) { LedgerService(repository) }
    val products = remember(repository) { ProductService(repository) }
    val sales = remember(repository) { SalesService(repository) }
    val reports = remember(repository) { ReportService(repository) }
    val settings = remember(repository) { SettingsService(repository) }
    val ownerSecurity = remember(settings) { OwnerSecurity(settings) }
    var ownerUnlocked by remember { mutableStateOf(false) }
    var appLanguage by remember { mutableStateOf(settings.get("language", "en")) }
    val businessTools = remember(repository) { BusinessToolsService(repository) }
    var showCashbookDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(Screen.HOME) }
    var selectedCustomer by remember { mutableStateOf<Long?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showLedgerDialog by remember { mutableStateOf(false) }
    var showSettlementDialog by remember { mutableStateOf(false) }
    var reversingPaymentId by remember { mutableStateOf<Long?>(null) }
    var editingProduct by remember { mutableStateOf<ProductRecord?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var showSaleDialog by remember { mutableStateOf(false) }
    var completedSale by remember { mutableStateOf<SaleRecord?>(null) }
    var completedSaleLines by remember { mutableStateOf<List<SaleLineRecord>>(emptyList()) }
    var receiptTab by remember { mutableIntStateOf(0) }
    var showChangePin by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val customerRows = remember(refresh) { customers.list() }
    val productRows = remember(refresh) { products.list() }
    val saleRows = remember(refresh) { sales.list() }
    val selected = customerRows.firstOrNull { it.id == selectedCustomer }
    val month = remember(refresh) { todayMonth() }
    val report = remember(refresh) { reports.monthly(month) }
    val receiptSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val sale = completedSale
        if (uri != null && sale != null) runCatching {
            val pdf = OfflineSharingBackup.createReceipt(context, sale, completedSaleLines, settings.get("business_name", "My Business"), if (receiptTab == 0) "SALES RECEIPT" else "INVOICE", settings.get("business_phone", ""))
            context.contentResolver.openOutputStream(uri)?.use { output -> pdf.inputStream().use { it.copyTo(output) } }
                ?: error("Could not open the selected PDF destination")
            backupMessage = "Receipt PDF saved successfully"
        }.onFailure { backupMessage = it.message ?: "Could not save receipt PDF" }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (appLanguage == "ur") LayoutDirection.Rtl else LayoutDirection.Ltr) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (screen == Screen.RECEIPT) "Sale darj ho gai" else selected?.name ?: if (appLanguage == "ur") "آسان کھاتہ" else "Easy Khata Next", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (selectedCustomer != null) IconButton(onClick = { selectedCustomer = null; screen = Screen.CUSTOMERS }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    } else if (screen == Screen.RECEIPT) IconButton(onClick = { screen = Screen.SALES; completedSale = null; completedSaleLines = emptyList() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back to sales")
                    }
                },
                actions = {
                    if (screen == Screen.CUSTOMERS && selectedCustomer == null)
                        IconButton(onClick = { showCustomerDialog = true }) { Icon(Icons.Default.PersonAdd, "Add customer") }
                    if (screen == Screen.PRODUCTS && ownerUnlocked)
                        IconButton(onClick = { editingProduct = null; showProductDialog = true }) { Icon(Icons.Default.Add, "Add product") }
                    if (screen == Screen.SALES)
                        IconButton(onClick = { showSaleDialog = true }) { Icon(Icons.Default.AddShoppingCart, "New sale") }
                }
            )
        },
        bottomBar = {
            if (screen != Screen.RECEIPT) NavigationBar {
                listOf(Screen.HOME, Screen.CUSTOMERS, Screen.PRODUCTS, Screen.SALES, Screen.RETURNS, Screen.REPORTS, Screen.TOOLS, Screen.SETTINGS).forEach { item ->
                    NavigationBarItem(
                        selected = screen == item && selectedCustomer == null,
                        onClick = { if (screen in ownerScreens() && item !in ownerScreens()) ownerUnlocked = false; screen = item; selectedCustomer = null },
                        icon = {
                            Icon(when (item) {
                                Screen.HOME -> Icons.Default.Dashboard
                                Screen.CUSTOMERS -> Icons.Default.People
                                Screen.PRODUCTS -> Icons.Default.Inventory2
                                Screen.SALES -> Icons.Default.ReceiptLong
                                Screen.RECEIPT -> Icons.Default.Receipt
                                Screen.RETURNS -> Icons.Default.AssignmentReturn
                                Screen.REPORTS -> Icons.Default.Analytics
                                Screen.SETTINGS -> Icons.Default.Settings
                                Screen.TOOLS -> Icons.Default.Build
                                Screen.CASHBOOK -> Icons.Default.AccountBalanceWallet
                                Screen.PURCHASES -> Icons.Default.ShoppingCart
                                Screen.REMINDERS -> Icons.Default.Notifications
                                Screen.RECYCLE -> Icons.Default.Delete
                            }, contentDescription = item.label)
                        },
                        label = { Text(screenLabel(item, appLanguage), maxLines = 1) }
                    )
                }
            }
        },
        floatingActionButton = {
            when {
                selectedCustomer != null -> FloatingActionButton(onClick = { showLedgerDialog = true }) { Icon(Icons.Default.Add, "Add ledger entry") }
                screen == Screen.CUSTOMERS -> FloatingActionButton(onClick = { showCustomerDialog = true }) { Icon(Icons.Default.PersonAdd, "Add customer") }
                screen == Screen.PRODUCTS && ownerUnlocked -> FloatingActionButton(onClick = { editingProduct = null; showProductDialog = true }) { Icon(Icons.Default.Add, "Add product") }
                screen == Screen.SALES -> FloatingActionButton(onClick = { showSaleDialog = true }) { Icon(Icons.Default.AddShoppingCart, "New sale") }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (screen in ownerScreens() && !ownerUnlocked) {
                OwnerAccessScreen(ownerSecurity, onUnlocked = { ownerUnlocked = true }, onCancel = { screen = Screen.HOME })
            } else if (selectedCustomer != null && selected != null) {
                CustomerAccount(selected, ledger.history(selected.id), sales.paymentHistory(selected.id), onAdd = { showLedgerDialog = true }, onSettle = { showSettlementDialog = true }, onReversePayment = { reversingPaymentId = it }, onShare = { runCatching { OfflineSharingBackup.createCustomerStatement(context, selected, ledger.history(selected.id), settings.get("business_name", "My Business")) }.onSuccess { OfflineSharingBackup.sharePdf(context, it, "Share customer statement") }.onFailure { backupMessage = it.message } })
            } else when (screen) {
                Screen.HOME -> OverviewScreen(customerRows.size, productRows.size, saleRows.size, report, onCustomers = { screen = Screen.CUSTOMERS }, onSale = { showSaleDialog = true })
                Screen.CUSTOMERS -> CustomersScreen(customerRows, onSelect = { selectedCustomer = it; screen = Screen.CUSTOMERS })
                Screen.PRODUCTS -> ProductsScreen(productRows, onEdit = { editingProduct = it; showProductDialog = true }, onArchive = {
                    runCatching { products.archive(it); refresh++ }.onFailure { message = it.message ?: "Could not archive product" }
                })
                Screen.SALES -> SalesScreen(saleRows, onOpen = { sale -> completedSale = sale; completedSaleLines = sales.lines(sale.id); receiptTab = 0; screen = Screen.RECEIPT }, onShare = { sale -> runCatching { OfflineSharingBackup.createReceipt(context, sale, sales.lines(sale.id), settings.get("business_name", "My Business")) }.onSuccess { OfflineSharingBackup.sharePdf(context, it, "Share receipt") }.onFailure { backupMessage = it.message } })
                Screen.RECEIPT -> completedSale?.let { sale -> ReceiptPreviewScreen(sale, completedSaleLines, settings.get("business_name", "My Business"), settings.get("business_phone", ""), receiptTab, onTabChange = { receiptTab = it }, onWhatsApp = { tab -> runCatching { OfflineSharingBackup.createReceipt(context, sale, completedSaleLines, settings.get("business_name", "My Business"), if (tab == 0) "SALES RECEIPT" else "INVOICE", settings.get("business_phone", "")) }.onSuccess { OfflineSharingBackup.sharePdf(context, it, "Share receipt on WhatsApp") }.onFailure { backupMessage = it.message } }, onPdfDownload = { tab -> receiptSaveLauncher.launch("${if (tab == 0) "Receipt" else "Invoice"}-${sale.receiptNo}.pdf") }, onDone = { completedSale = null; completedSaleLines = emptyList(); screen = Screen.SALES }) } ?: EmptyState("No receipt selected", "Create a sale to view its receipt.")
                Screen.RETURNS -> ReturnsScreen(saleRows, sales, onChanged = { refresh++ }, onError = { message = it })
                Screen.REPORTS -> ReportsScreen(report, month)
                Screen.TOOLS -> BusinessToolsMenu(appLanguage, onCashbook = { screen = Screen.CASHBOOK }, onPurchases = { screen = Screen.PURCHASES }, onReminders = { screen = Screen.REMINDERS }, onRecycle = { screen = Screen.RECYCLE })
                Screen.CASHBOOK -> CashbookScreen(businessTools.cashbook(), appLanguage, onAdd = { showCashbookDialog = true }, onDelete = { id -> runCatching { businessTools.trash("CASHBOOK", id); refresh++ }.onFailure { message = it.message } })
                Screen.PURCHASES -> PurchasesScreen(businessTools.purchases(), appLanguage, onAdd = { showPurchaseDialog = true }, onDelete = { id -> runCatching { businessTools.trash("PURCHASE", id); refresh++ }.onFailure { message = it.message } })
                Screen.REMINDERS -> RemindersScreen(businessTools.reminders(), appLanguage, onAdd = { showReminderDialog = true }, onDone = { id -> businessTools.completeReminder(id); refresh++ }, onDelete = { id -> businessTools.trash("REMINDER", id); refresh++ })
                Screen.RECYCLE -> RecycleScreen(businessTools.recycleBin(), appLanguage, onRestore = { id -> runCatching { businessTools.restore(id); refresh++ }.onFailure { message = it.message } })
                Screen.SETTINGS -> SettingsScreen(settings, appLanguage, onLanguageChange = { appLanguage = it; settings.put("language", it) }, onChooseFolder = { folderPicker.launch(null) }, onChangePin = { showChangePin = true }, onBackup = { runCatching { val tree = OfflineSharingBackup.backupFolder(context) ?: error("Choose a backup folder first"); OfflineSharingBackup.createBackup(context, context.getDatabasePath("easykhata_next_local.db")).also { OfflineSharingBackup.copyBackupToFolder(context, it, tree) } }.onSuccess { backupMessage = "Backup saved: " + it.name }.onFailure { backupMessage = it.message ?: "Backup failed" } }, onRestore = { restorePicker.launch(arrayOf("application/octet-stream", "application/zip", "*/*")) })
            }
        }
    }

    if (showCashbookDialog) CashbookDialog(onDismiss = { showCashbookDialog = false }, onSave = { type,title,category,amount,method -> runCatching { businessTools.addCashbook(type,title,category,MoneyParser.rupeesToPaisa(amount),method); refresh++; showCashbookDialog=false }.onFailure { message=it.message } })
    if (showPurchaseDialog) PurchaseDialog(onDismiss = { showPurchaseDialog=false }, onSave = { supplier,name,grams,total,paid,method,notes ->
        runCatching {
            businessTools.addPurchase(
                supplier, name, grams,
                MoneyParser.rupeesToPaisa(total),
                MoneyParser.rupeesToPaisa(paid),
                method, notes
            )
            refresh++
            showPurchaseDialog = false
        }.onFailure { message = it.message ?: "Could not save purchase" }
    })
    if (showReminderDialog) ReminderDialog(customerRows, onDismiss = { showReminderDialog=false }, onSave = { customerId,title,due,notes -> runCatching { businessTools.addReminder(customerId,title,due,notes); refresh++; showReminderDialog=false }.onFailure { message=it.message } })

    if (showChangePin) ChangeOwnerPinDialog(ownerSecurity, onDismiss = { showChangePin = false }, onChanged = { showChangePin = false; message = "Owner PIN changed successfully" })

    if (showCustomerDialog) CustomerDialog(
        onDismiss = { showCustomerDialog = false },
        onSave = { name, phone ->
            runCatching { customers.create(name, phone); refresh++; showCustomerDialog = false }
                .onFailure { message = it.message ?: "Could not save customer" }
        }
    )
    if (showLedgerDialog && selected != null) LedgerDialog(
        onDismiss = { showLedgerDialog = false },
        onSave = { title, amount, type ->
            runCatching {
                val paisa = MoneyParser.rupeesToPaisa(amount)
                if (type == "GAVE") ledger.recordGiven(selected.id, title, paisa)
                else ledger.recordReceived(selected.id, title, paisa)
                refresh++; showLedgerDialog = false
            }.onFailure { message = it.message ?: "Could not save entry" }
        }
    )
    if (reversingPaymentId != null) ReversePaymentDialog(
        onDismiss = { reversingPaymentId = null },
        onConfirm = { reason ->
            runCatching { sales.reversePayment(reversingPaymentId!!, reason); reversingPaymentId = null; refresh++ }
                .onFailure { message = it.message ?: "Could not reverse payment" }
        }
    )
    if (showSettlementDialog && selected != null) SettlementDialog(
        outstandingPaisa = selected.balancePaisa,
        onDismiss = { showSettlementDialog = false },
        onSave = { amount, method ->
            runCatching { ledger.settleBalance(selected.id, MoneyParser.rupeesToPaisa(amount), method); refresh++; showSettlementDialog = false }
                .onFailure { message = it.message ?: "Could not record settlement" }
        }
    )
    if (showProductDialog && ownerUnlocked) ProductDialog(
        existing = editingProduct,
        onDismiss = { showProductDialog = false },
        onSave = { name, rate, cost ->
            runCatching {
                products.save(editingProduct?.id, name, MoneyParser.rupeesToPaisa(rate), MoneyParser.rupeesToPaisa(cost))
                refresh++; showProductDialog = false
            }.onFailure { message = it.message ?: "Could not save product" }
        }
    )
    if (showSaleDialog) SaleDialog(
        customers = customerRows,
        products = productRows,
        onDismiss = { showSaleDialog = false },
        onAddProduct = { name, rate, cost ->
            products.save(null, name, MoneyParser.rupeesToPaisa(rate), MoneyParser.rupeesToPaisa(cost))
            refresh++
            products.list()
        },
        onComplete = { customerId, lines, notes, discountText, paidText, method, parts ->
            runCatching {
                val discount = if (discountText.isBlank()) 0L else MoneyParser.rupeesToPaisa(discountText)
                val paid = if (paidText.isBlank()) 0L else MoneyParser.rupeesToPaisa(paidText)
                val result = sales.create(SaleRequest(customerId, lines = lines, notes = notes, discountPaisa = discount, paidPaisa = paid, paymentMethod = if (parts.size > 1) "MULTIPLE" else parts.singleOrNull()?.method ?: method, paymentParts = parts))
                refresh++
                completedSale = result.sale
                completedSaleLines = result.lines
                receiptTab = 0
                showSaleDialog = false
                screen = Screen.RECEIPT
                message = null
            }.onFailure { message = it.message ?: "Could not complete sale" }
        }
    )
    backupMessage?.let { text -> AlertDialog(onDismissRequest = { backupMessage = null }, title = { Text("Backup and sharing") }, text = { Text(text ?: "") }, confirmButton = { TextButton(onClick = { backupMessage = null }) { Text("OK") } }) }
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, title = { Text("Easy Khata") }, text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
    }
}

@Composable
private fun OverviewScreen(customerCount: Int, productCount: Int, saleCount: Int, report: MonthlyReport, onCustomers: () -> Unit, onSale: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Business overview", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard("Customers", customerCount.toString(), Modifier.weight(1f), onCustomers)
            SummaryCard("Products", productCount.toString(), Modifier.weight(1f), {})
        } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryCard("Sales", saleCount.toString(), Modifier.weight(1f), onSale)
            SummaryCard("Net sales", money(report.netSalesPaisa), Modifier.weight(1f), {})
        } }
        item { Text("This month", style = MaterialTheme.typography.titleLarge) }
        item { ReportMetrics(report) }
        item { Button(onClick = onSale, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.AddShoppingCart, null); Spacer(Modifier.width(8.dp)); Text("Create a sale") } }
    }
}
@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
private fun CustomersScreen(rows: List<CustomerRecord>, onSelect: (Long) -> Unit) {
    if (rows.isEmpty()) EmptyState("No customers yet", "Add a customer to start maintaining accounts.")
    else LazyColumn {
        items(rows, key = { it.id }) { c ->
            ListItem(
                headlineContent = { Text(c.name, fontWeight = FontWeight.Medium) },
                supportingContent = { Text(c.phone.ifBlank { "No phone number" }) },
                trailingContent = { Text(money(c.balancePaisa), color = if (c.balancePaisa >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) },
                leadingContent = { Icon(Icons.Default.AccountCircle, null) },
                modifier = Modifier.clickable { onSelect(c.id) }
            )
            HorizontalDivider()
        }
    }
}
@Composable
private fun CustomerAccount(customer: CustomerRecord, entries: List<LedgerRecord>, payments: List<PaymentRecord>, onAdd: () -> Unit, onSettle: () -> Unit, onReversePayment: (Long) -> Unit, onShare: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("Current balance", style = MaterialTheme.typography.labelLarge)
                Text(money(customer.balancePaisa), style = MaterialTheme.typography.headlineMedium,
                    color = if (customer.balancePaisa >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Text(if (customer.balancePaisa >= 0) "Customer owes the business" else "Business owes the customer", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Account history", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onShare) { Icon(Icons.Default.Share, null); Text("Share PDF") }
            TextButton(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("Entry") }
            if (customer.balancePaisa > 0) TextButton(onClick = onSettle) { Text("Receive payment") }
        }
        if (payments.isNotEmpty()) {
            Text("Payment history", style = MaterialTheme.typography.titleMedium)
            val reversedIds = payments.mapNotNull { it.reversedPaymentId }.toSet()
            payments.forEach { payment ->
                ListItem(headlineContent = { Text("${payment.kind} • ${payment.method}") }, supportingContent = { Text(payment.createdAt + (payment.reversedPaymentId?.let { " • Reversal of #$it" } ?: "")) }, trailingContent = {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(money(payment.amountPaisa))
                        if (payment.kind != "REVERSAL" && payment.id !in reversedIds) TextButton(onClick = { onReversePayment(payment.id) }) { Text("Reverse") }
                    }
                })
            }
        }
        if (entries.isEmpty()) EmptyState("No transactions", "Transactions for this customer will appear here.")
        else LazyColumn {
            items(entries, key = { it.id }) { e ->
                ListItem(
                    headlineContent = { Text(e.title) },
                    supportingContent = { Text("${e.createdAt} • ${ledgerLabel(e.type)}") },
                    trailingContent = { Text(money(e.amountPaisa), fontWeight = FontWeight.SemiBold) }
                )
                HorizontalDivider()
            }
        }
    }
}
private fun ledgerLabel(type: String) = when (type) {
    "GAVE", "SALE" -> "Mainay Diye"
    "RETURN" -> "Sale return"
    else -> "Mainay Liye"
}
@Composable
private fun ProductsScreen(rows: List<ProductRecord>, onEdit: (ProductRecord) -> Unit, onArchive: (Long) -> Unit) {
    if (rows.isEmpty()) EmptyState("No products yet", "Add products with selling rates and private purchase costs.")
    else LazyColumn {
        items(rows, key = { it.id }) { p ->
            ListItem(
                headlineContent = { Text(p.name, fontWeight = FontWeight.Medium) },
                supportingContent = { Text("Sale: ${money(p.ratePaisaPerKg)}/kg • Purchase cost: private") },
                trailingContent = {
                    Row {
                        IconButton(onClick = { onEdit(p) }) { Icon(Icons.Default.Edit, "Edit") }
                        IconButton(onClick = { onArchive(p.id) }) { Icon(Icons.Default.Archive, "Archive") }
                    }
                }
            )
            HorizontalDivider()
        }
    }
}
@Composable
private fun SalesScreen(rows: List<SaleRecord>, onOpen: (SaleRecord) -> Unit, onShare: (SaleRecord) -> Unit) {
    if (rows.isEmpty()) EmptyState("No sales yet", "Create a sale to generate a receipt and update the customer's account.")
    else LazyColumn {
        items(rows, key = { it.id }) { s ->
            ListItem(
                modifier = Modifier.clickable { onOpen(s) },
                headlineContent = { Text(s.receiptNo, fontWeight = FontWeight.Medium) },
                supportingContent = { Text("${s.customerName} • ${s.createdAt}\nDiscount: ${money(s.discountPaisa)} • Received: ${money(s.paidPaisa)} • ${s.paymentMethod} • Due: ${money(s.totalPaisa - s.paidPaisa)}") },
                trailingContent = { Row(verticalAlignment = Alignment.CenterVertically) { Text(money(s.totalPaisa), fontWeight = FontWeight.SemiBold); IconButton(onClick = { onShare(s) }) { Icon(Icons.Default.Share, "Share receipt PDF") } } }
            )
            HorizontalDivider()
        }
    }
}
@Composable
private fun ReportsScreen(report: MonthlyReport, month: String) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Owner business report", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("Reporting period: $month") }
        item { ReportMetrics(report) }
        item { Text("Profit is calculated as net sales minus net product cost. Operating expenses are not included.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
@Composable
private fun ReportMetrics(r: MonthlyReport) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Metric("Gross sales", r.grossPaisa)
            Metric("Returns", -r.returnsPaisa)
            HorizontalDivider()
            Metric("Net sales", r.netSalesPaisa, true)
            HorizontalDivider()
            Metric("Gross product cost", r.grossCostPaisa)
            Metric("Returned product cost", -r.returnedCostPaisa)
            Metric("Net product cost", r.netCostPaisa)
            HorizontalDivider()
            Metric("Net product profit", r.profitPaisa, true)
        }
    }
}
@Composable
private fun Metric(label: String, value: Long, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
        Text(money(value), fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium)
    }
}
@Composable
private fun BusinessToolsMenu(language: String, onCashbook: () -> Unit, onPurchases: () -> Unit, onReminders: () -> Unit, onRecycle: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if(language=="ur") "کاروباری ٹولز" else "Business tools", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold)
        listOf(
            Triple(if(language=="ur") "کیش بک" else "Cashbook","Track income and expenses",onCashbook),
            Triple(if(language=="ur") "خریداری" else "Purchases","Record stock purchases and supplier payments",onPurchases),
            Triple(if(language=="ur") "یاددہانیاں" else "Reminders","Schedule customer follow-ups",onReminders),
            Triple(if(language=="ur") "ری سائیکل بن" else "Recycle bin","Restore archived records",onRecycle)
        ).forEach { (title,subtitle,action) ->
            Card(modifier=Modifier.fillMaxWidth().clickable(onClick=action)) {
                ListItem(headlineContent={Text(title)}, supportingContent={Text(subtitle)}, trailingContent={Icon(Icons.Default.ChevronRight,null)})
            }
        }
        Text(if(language=="ur") "یہ تمام ریکارڈ اسی فون کے مقامی ڈیٹا بیس میں محفوظ ہوتے ہیں۔" else "These records are stored in this device's local database.", style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CashbookScreen(rows: List<CashbookRecord>, language: String, onAdd: () -> Unit, onDelete: (Long) -> Unit) {
    val income=rows.filter{it.type=="INCOME"}.sumOf{it.amountPaisa}
    val expense=rows.filter{it.type=="EXPENSE"}.sumOf{it.amountPaisa}
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) { Text(if(language=="ur") "کیش بک" else "Cashbook",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f)); Button(onClick=onAdd){Text(if(language=="ur") "اندراج +" else "Add entry")} }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            SummaryCard(if(language=="ur") "آمدن" else "Income",money(income),Modifier.weight(1f), onClick = {})
            SummaryCard(if(language=="ur") "اخراجات" else "Expenses",money(expense),Modifier.weight(1f), onClick = {})
        }
        SummaryCard(if(language=="ur") "خالص کیش" else "Net cash movement",money(income-expense),Modifier.fillMaxWidth(), onClick = {})
        if(rows.isEmpty()) EmptyState("No cashbook entries","Record business income and expenses here.")
        else LazyColumn(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            items(rows,key={it.id}) { row ->
                ListItem(headlineContent={Text(row.title)}, supportingContent={Text("${row.category} • ${row.method} • ${row.createdAt}")}, trailingContent={
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text((if(row.type=="INCOME") "+" else "−")+money(row.amountPaisa),color=if(row.type=="INCOME") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        IconButton(onClick={onDelete(row.id)}){Icon(Icons.Default.Delete,"Move to recycle bin")}
                    }
                })
            }
        }
    }
}

@Composable
private fun PurchasesScreen(rows: List<PurchaseRecord>, language: String, onAdd: () -> Unit, onDelete: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){Text(if(language=="ur") "خریداری" else "Purchases",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Button(onClick=onAdd){Text(if(language=="ur") "نئی خرید +" else "New purchase")}}
        if(rows.isEmpty()) EmptyState("No purchases","Record supplier and stock purchases here.")
        else LazyColumn {
            items(rows,key={it.id}) { row ->
                ListItem(headlineContent={Text(row.productName)}, supportingContent={Text("${row.supplier.ifBlank{"Supplier not set"}} • ${row.grams} g • ${row.createdAt} • Paid ${money(row.paidPaisa)}")}, trailingContent={
                    Column(horizontalAlignment=Alignment.End){Text(money(row.totalPaisa));IconButton(onClick={onDelete(row.id)}){Icon(Icons.Default.Delete,"Move to recycle bin")}}
                })
            }
        }
    }
}

@Composable
private fun RemindersScreen(rows: List<ReminderRecord>, language: String, onAdd: () -> Unit, onDone: (Long) -> Unit, onDelete: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){Text(if(language=="ur") "یاددہانیاں" else "Reminders",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Button(onClick=onAdd){Text(if(language=="ur") "نئی یاددہانی +" else "New reminder")}}
        if(rows.isEmpty()) EmptyState("No reminders","Create a follow-up reminder for a customer.")
        else LazyColumn {
            items(rows,key={it.id}) { row ->
                ListItem(headlineContent={Text(row.title)},supportingContent={Text(listOf(row.customerName,row.dueAt,row.notes).filter{it.isNotBlank()}.joinToString(" • "))},trailingContent={
                    Column(horizontalAlignment=Alignment.End){
                        Text(row.status)
                        if(row.status=="OPEN") TextButton(onClick={onDone(row.id)}){Text("Done")}
                        IconButton(onClick={onDelete(row.id)}){Icon(Icons.Default.Delete,"Move to recycle bin")}
                    }
                })
            }
        }
    }
}

@Composable
private fun RecycleScreen(rows: List<RecycleRecord>, language: String, onRestore: (Long) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(if(language=="ur") "ری سائیکل بن" else "Recycle bin",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text(if(language=="ur") "ریکارڈ مستقل حذف نہیں ہوتے؛ انہیں واپس بحال کیا جا سکتا ہے۔" else "Archived records remain recoverable and are not permanently deleted.",style=MaterialTheme.typography.bodySmall)
        if(rows.isEmpty()) EmptyState("Recycle bin is empty","Archived products, purchases, cashbook entries and reminders will appear here.")
        else LazyColumn {
            items(rows,key={it.id}) { row ->
                ListItem(headlineContent={Text(row.label)},supportingContent={Text("${row.entityType} • ${row.deletedAt}")},trailingContent={TextButton(onClick={onRestore(row.id)}){Text(if(language=="ur") "بحال کریں" else "Restore")}})
            }
        }
    }
}

@Composable
private fun CashbookDialog(onDismiss: () -> Unit, onSave: (String,String,String,String,String) -> Unit) {
    var type by remember{mutableStateOf("INCOME")}; var title by remember{mutableStateOf("")}; var category by remember{mutableStateOf("")}; var amount by remember{mutableStateOf("")}; var method by remember{mutableStateOf("CASH")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Cashbook entry")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row { FilterChip(type=="INCOME",{type="INCOME"},label={Text("Income")}); Spacer(Modifier.width(8.dp)); FilterChip(type=="EXPENSE",{type="EXPENSE"},label={Text("Expense")}) }
        OutlinedTextField(title,{title=it},label={Text("Description")},singleLine=true)
        OutlinedTextField(category,{category=it},label={Text("Category")},singleLine=true)
        OutlinedTextField(amount,{amount=it.filter{c->c.isDigit()||c=='.'}},label={Text("Amount (Rs)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
        Row { listOf("CASH","BANK","EASYPAISA","JAZZCASH").forEach{m->FilterChip(method==m,{method=m},label={Text(m)})} }
    }},confirmButton={TextButton(onClick={onSave(type,title,category,amount,method)},enabled=title.isNotBlank()&&runCatching{MoneyParser.rupeesToPaisa(amount)>0}.getOrDefault(false)){Text("Save")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}

@Composable
private fun PurchaseDialog(onDismiss: () -> Unit, onSave: (String,String,Int,String,String,String,String) -> Unit) {
    var supplier by remember{mutableStateOf("")}; var product by remember{mutableStateOf("")}; var grams by remember{mutableStateOf("")}; var total by remember{mutableStateOf("")}; var paid by remember{mutableStateOf("")}; var method by remember{mutableStateOf("CASH")}; var notes by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Record purchase")},text={Column(verticalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.heightIn(max=520.dp)){
        OutlinedTextField(supplier,{supplier=it},label={Text("Supplier")},singleLine=true)
        OutlinedTextField(product,{product=it},label={Text("Product / stock item")},singleLine=true)
        OutlinedTextField(grams,{grams=it.filter(Char::isDigit)},label={Text("Quantity (grams)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)
        OutlinedTextField(total,{total=it.filter{c->c.isDigit()||c=='.'}},label={Text("Purchase total (Rs)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
        OutlinedTextField(paid,{paid=it.filter{c->c.isDigit()||c=='.'}},label={Text("Paid now (Rs)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true)
        Row { listOf("CASH","BANK","EASYPAISA","JAZZCASH").forEach{m->FilterChip(method==m,{method=m},label={Text(m)})} }
        OutlinedTextField(notes,{notes=it},label={Text("Notes")},singleLine=true)
    }},confirmButton={TextButton(onClick={onSave(supplier,product,grams.toInt(),total,paid.ifBlank{ "0" },method,notes)},enabled=product.isNotBlank()&&grams.toIntOrNull()?.let{it>0}==true&&runCatching{MoneyParser.rupeesToPaisa(total)>0&&MoneyParser.rupeesToPaisa(paid.ifBlank{"0"})<=MoneyParser.rupeesToPaisa(total)}.getOrDefault(false)){Text("Save purchase")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDialog(customers: List<CustomerRecord>, onDismiss: () -> Unit, onSave: (Long?,String,String,String) -> Unit) {
    var customerId by remember{mutableStateOf<Long?>(null)}; var expanded by remember{mutableStateOf(false)}; var title by remember{mutableStateOf("")}; var due by remember{mutableStateOf("")}; var notes by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=onDismiss,title={Text("New reminder")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=it}){
            OutlinedTextField(value=customers.firstOrNull{it.id==customerId}?.name?:"No customer linked",onValueChange={},readOnly=true,label={Text("Customer (optional)")},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)},modifier=Modifier.menuAnchor().fillMaxWidth())
            ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                DropdownMenuItem(text={Text("No customer linked")},onClick={customerId=null;expanded=false})
                customers.forEach{c->DropdownMenuItem(text={Text(c.name)},onClick={customerId=c.id;expanded=false})}
            }
        }
        OutlinedTextField(title,{title=it},label={Text("Reminder title")},singleLine=true)
        OutlinedTextField(due,{due=it},label={Text("Due date/time (YYYY-MM-DD HH:mm)")},singleLine=true)
        OutlinedTextField(notes,{notes=it},label={Text("Notes")},singleLine=true)
    }},confirmButton={TextButton(onClick={onSave(customerId,title,due,notes)},enabled=title.isNotBlank()&&due.matches(Regex("\\d{4}-\\d{2}-\\d{2}.*"))){Text("Save")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}

@Composable
private fun SettingsScreen(settings: SettingsService, language: String, onLanguageChange: (String) -> Unit, onChooseFolder: () -> Unit, onChangePin: () -> Unit, onBackup: () -> Unit, onRestore: () -> Unit) {
    var businessName by remember { mutableStateOf(settings.get("business_name", "My Business")) }
    var businessPhone by remember { mutableStateOf(settings.get("business_phone", "")) }
    var currency by remember { mutableStateOf(settings.get("currency", "PKR")) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (language=="ur") "مالک کی ترتیبات" else "Owner settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(if (language=="ur") "زبان / Language" else "Language", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = language=="en", onClick = { onLanguageChange("en") }, label = { Text("English") })
            FilterChip(selected = language=="ur", onClick = { onLanguageChange("ur") }, label = { Text("اردو") })
        }
        OutlinedButton(onClick = onChangePin, modifier = Modifier.fillMaxWidth()) { Text(if(language=="ur") "مالک کا پن تبدیل کریں" else "Change owner PIN") }
        OutlinedTextField(businessName, { businessName = it }, label = { Text(if(language=="ur") "کاروبار کا نام" else "Business name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(businessPhone, { businessPhone = it }, label = { Text(if(language=="ur") "کاروباری فون نمبر" else "Business phone number") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        OutlinedTextField(currency, { currency = it }, label = { Text(if(language=="ur") "کرنسی کوڈ" else "Currency code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(onClick = { settings.put("business_name", businessName.trim()); settings.put("business_phone", businessPhone.trim()); settings.put("currency", currency.trim()) }) { Text(if(language=="ur") "ترتیبات محفوظ کریں" else "Save settings") }
        HorizontalDivider()
        Text(if(language=="ur") "محفوظ مقام: فون کا مقامی ڈیٹا بیس" else "Storage: local device database", fontWeight = FontWeight.SemiBold)
        Text(if(language=="ur") "آف لائن بیک اپ فولڈر" else "Offline backup folder", fontWeight = FontWeight.SemiBold)
        Text(if(language=="ur") "Documents فولڈر منتخب کریں۔ ایپ EasyKhata Next/Backups خود بنائے گی۔" else "Select the Documents folder. The app creates EasyKhata Next/Backups automatically.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) { Text(if(language=="ur") "بیک اپ فولڈر منتخب کریں" else "Choose backup folder") }
        Button(onClick = onBackup, modifier = Modifier.fillMaxWidth()) { Text(if(language=="ur") "ابھی بیک اپ بنائیں" else "Back up now") }
        OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) { Text(if(language=="ur") "بیک اپ فائل سے بحال کریں" else "Restore from backup file") }
        Text("Automatic backup is attempted on app launch and when the app moves to the background, if folder access remains available.", style = MaterialTheme.typography.bodySmall)
    }
}
@Composable
private fun OwnerAccessScreen(security: OwnerSecurity, onUnlocked: () -> Unit, onCancel: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val configured = security.isConfigured()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Lock, null, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(if (configured) "Owner verification" else "Create owner PIN", style = MaterialTheme.typography.headlineSmall)
        Text(if (configured) "Enter your owner PIN to access products, private costs, reports and settings." else "Set a 6–12 digit PIN. It protects owner-only screens on this device.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(12) }, label = { Text(if (configured) "Owner PIN" else "New PIN") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
        if (!configured) OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(12) }, label = { Text("Confirm PIN") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            runCatching {
                if (configured) {
                    if (!security.verifyPin(pin)) error = if (security.remainingLockSeconds() > 0) "Too many attempts. Wait ${security.remainingLockSeconds()} seconds." else "Incorrect PIN"
                    else onUnlocked()
                } else {
                    security.setInitialPin(pin, confirm)
                    onUnlocked()
                }
            }.onFailure { error = it.message ?: "Verification failed" }
        }, enabled = pin.length >= 6 && (configured || confirm.length >= 6), modifier = Modifier.fillMaxWidth()) { Text(if (configured) "Unlock owner area" else "Create PIN and continue") }
        TextButton(onClick = onCancel) { Text("Back to overview") }
    }
}

@Composable
private fun ChangeOwnerPinDialog(security: OwnerSecurity, onDismiss: () -> Unit, onChanged: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Change owner PIN") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(current, { current = it.filter(Char::isDigit).take(12) }, label = { Text("Current PIN") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            OutlinedTextField(next, { next = it.filter(Char::isDigit).take(12) }, label = { Text("New PIN (6–12 digits)") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            OutlinedTextField(confirm, { confirm = it.filter(Char::isDigit).take(12) }, label = { Text("Confirm new PIN") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(onClick = { runCatching { security.changePin(current, next, confirm); onChanged() }.onFailure { error = it.message ?: "Could not change PIN" } }, enabled = current.length >= 6 && next.length >= 6 && confirm.length >= 6) { Text("Update PIN") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun EmptyState(title: String, description: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Inbox, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CustomerDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add customer") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Customer name") }, singleLine = true)
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
        } },
        confirmButton = { TextButton(onClick = { onSave(name.trim(), phone.trim()) }, enabled = name.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
@Composable
private fun ReversePaymentDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Reverse payment") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("This restores the amount to the customer's balance. It does not physically refund cash.")
            OutlinedTextField(reason, { reason = it }, label = { Text("Reason (required)") }, singleLine = true)
        } },
        confirmButton = { TextButton(onClick = { onConfirm(reason.trim()) }, enabled = reason.isNotBlank()) { Text("Confirm reversal") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
@Composable
private fun SettlementDialog(outstandingPaisa: Long, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("CASH") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Receive outstanding balance") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Outstanding: ${money(outstandingPaisa)}")
            OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Received amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("CASH","BANK","EASYPAISA","JAZZCASH").forEach { m -> FilterChip(method == m, { method = m }, label = { Text(m) }) }
            }
        } },
        confirmButton = { TextButton(onClick = { onSave(amount, method) }, enabled = runCatching { MoneyParser.rupeesToPaisa(amount) in 1..outstandingPaisa }.getOrDefault(false)) { Text("Record payment") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun LedgerDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }; var type by remember { mutableStateOf("GAVE") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("New account entry") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Description") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(type == "GAVE", { type = "GAVE" }, label = { Text("Mainay Diye") })
                FilterChip(type == "RECEIVED", { type = "RECEIVED" }, label = { Text("Mainay Liye") })
            }
        } },
        confirmButton = { TextButton(onClick = { onSave(title, amount, type) }, enabled = amount.toBigDecimalOrNull()?.let { it > java.math.BigDecimal.ZERO } == true) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
@Composable
private fun ProductDialog(existing: ProductRecord?, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var rate by remember(existing) { mutableStateOf(existing?.let { MoneyParser.paisaToRupees(it.ratePaisaPerKg) } ?: "") }
    var cost by remember(existing) { mutableStateOf(existing?.let { MoneyParser.paisaToRupees(it.costPaisaPerKg) } ?: "") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Add product" else "Edit product") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Product name") }, singleLine = true)
            OutlinedTextField(rate, { rate = it }, label = { Text("Selling rate per kg (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            OutlinedTextField(cost, { cost = it }, label = { Text("Private purchase cost per kg (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
        } },
        confirmButton = { TextButton(onClick = { onSave(name, rate, cost.ifBlank { "0" }) }, enabled = name.isNotBlank() && rate.toBigDecimalOrNull()?.let { it > java.math.BigDecimal.ZERO } == true && (cost.ifBlank { "0" }).toBigDecimalOrNull()?.let { it >= java.math.BigDecimal.ZERO } == true) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
@Composable
private fun ReceiptPreviewScreen(
    sale: SaleRecord,
    lines: List<SaleLineRecord>,
    businessName: String,
    businessPhone: String,
    selectedTab: Int,
    onTabChange: (Int) -> Unit,
    onWhatsApp: (Int) -> Unit,
    onPdfDownload: (Int) -> Unit,
    onDone: () -> Unit
) {
    val subtotal = lines.sumOf { it.totalPaisa }
    val due = (sale.totalPaisa - sale.paidPaisa).coerceAtLeast(0L)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { onTabChange(0) }, text = { Text("Receipt") })
            Tab(selected = selectedTab == 1, onClick = { onTabChange(1) }, text = { Text("Invoice") })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 14.dp)) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(businessName.ifBlank { "Easy Khata" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
                        if (businessPhone.isNotBlank()) Text(businessPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (selectedTab == 0) "RECEIPT" else "INVOICE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (selectedTab == 0) "Receipt" else "Invoice")
                            Text("INV-${sale.id}", fontWeight = FontWeight.SemiBold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(receiptDate(sale.createdAt))
                            Text(if (sale.paidPaisa == 0L) "Udhaar" else if (sale.paidPaisa < sale.totalPaisa) "Partial" else sale.paymentMethod, fontWeight = FontWeight.Medium)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Customer")
                            Text(sale.customerName, fontWeight = FontWeight.SemiBold)
                        }
                        Text("Receipt ID: ${sale.receiptNo}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Item", Modifier.weight(1.6f), fontWeight = FontWeight.SemiBold)
                            Text("Weight", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text("Amount", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                        lines.forEach { line ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(line.productName, Modifier.weight(1.6f))
                                Text("${line.grams} g", Modifier.weight(1f))
                                Text(money(line.totalPaisa), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Jama raqam"); Text(money(subtotal)) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Discount"); Text(money(sale.discountPaisa)) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("TOTAL", fontWeight = FontWeight.Bold)
                            Text(money(sale.totalPaisa), fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Received"); Text(money(sale.paidPaisa)) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Balance Due"); Text(money(due), fontWeight = FontWeight.SemiBold) }
                        Text("Khareedari ka shukriya", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Powered by EasyKhata", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Button(onClick = { onWhatsApp(selectedTab) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFF25D366))) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("WhatsApp par share karein")
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onPdfDownload(selectedTab) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("PDF download")
            }
            Button(onClick = onDone, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Done")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaleDialog(
    customers: List<CustomerRecord>,
    products: List<ProductRecord>,
    onDismiss: () -> Unit,
    onAddProduct: (String, String, String) -> List<ProductRecord>,
    onComplete: (Long?, List<SaleLineRequest>, String, String, String, String, List<PaymentPart>) -> Unit
) {
    var stage by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(SaleQuantityMode.AMOUNT_PAISA) }
    var selectedProductId by remember { mutableStateOf(products.firstOrNull()?.id) }
    var quantity by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var showAddProduct by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newRate by remember { mutableStateOf("") }
    var newCost by remember { mutableStateOf("") }
    var customerId by remember { mutableStateOf<Long?>(null) }
    var customerMenu by remember { mutableStateOf(false) }
    var payment by remember { mutableStateOf("CASH") }
    var discount by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val catalog = remember(products) { products.toMutableStateList() }
    val cart = remember { mutableStateListOf<SaleLineRequest>() }
    val product = catalog.firstOrNull { it.id == selectedProductId }
    fun grams(line: SaleLineRequest): Int = if (line.quantityMode == SaleQuantityMode.WEIGHT_GRAMS) line.quantity.toInt() else {
        val p = catalog.firstOrNull { it.id == line.productId }
        if (p == null) 0 else runCatching { SaleQuantityCalculator.amountToGrams(line.quantity, p.ratePaisaPerKg) }.getOrDefault(0)
    }
    fun lineAmount(line: SaleLineRequest): Long = if (line.quantityMode == SaleQuantityMode.AMOUNT_PAISA) line.quantity else {
        val p = catalog.firstOrNull { it.id == line.productId }
        if (p == null) 0L else runCatching { SaleQuantityCalculator.gramsToAmount(line.quantity.toInt(), p.ratePaisaPerKg) }.getOrDefault(0L)
    }
    val subtotal = cart.sumOf { lineAmount(it) }
    val discountPaisa = runCatching { if (discount.isBlank()) 0L else MoneyParser.rupeesToPaisa(discount) }.getOrDefault(0L)
    val total = (subtotal - discountPaisa).coerceAtLeast(0L)
    val paidPaisa = runCatching { if (payment == "UDHAAR") 0L else if (paid.isBlank()) total else MoneyParser.rupeesToPaisa(paid) }.getOrDefault(-1L)
    val valid = product != null && quantity.isNotBlank() && runCatching {
        if (mode == SaleQuantityMode.AMOUNT_PAISA) MoneyParser.rupeesToPaisa(quantity) > 0 else (quantity.toIntOrNull() ?: 0) > 0
    }.getOrDefault(false)
    val filtered = catalog.filter { it.name.contains(search, true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (stage == 1) { stage = 0; error = null } else onDismiss() }) { Icon(Icons.Default.ArrowBack, "Back") }
                    Column {
                        Text(if (stage == 0) "Sale darj karein" else "Sale confirm karein", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (stage == 0) "Items select karein" else "Dekhein aur darj karein", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (stage == 0) {
                    TabRow(selectedTabIndex = tab) {
                        Tab(tab == 0, { tab = 0 }, text = { Text("Foree Amal") })
                        Tab(tab == 1, { tab = 1 }, text = { Text("Mere Items") })
                    }
                    if (tab == 0) {
                        Column(Modifier.weight(1f).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            ExposedDropdownMenuBox(expanded = customerMenu, onExpandedChange = { customerMenu = it }) {
                                OutlinedTextField(product?.name ?: "Select item", {}, readOnly = true, label = { Text("Item") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(customerMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                                ExposedDropdownMenu(customerMenu, { customerMenu = false }) {
                                    catalog.forEach { p -> DropdownMenuItem(text = { Text(p.name + " · " + money(p.ratePaisaPerKg) + "/kg") }, onClick = { selectedProductId = p.id; customerMenu = false }) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(mode == SaleQuantityMode.AMOUNT_PAISA, { mode = SaleQuantityMode.AMOUNT_PAISA; quantity = "" }, label = { Text("Raqam (Rs)") })
                                FilterChip(mode == SaleQuantityMode.WEIGHT_GRAMS, { mode = SaleQuantityMode.WEIGHT_GRAMS; quantity = "" }, label = { Text("Wazan (g)") })
                            }
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (mode == SaleQuantityMode.AMOUNT_PAISA) "DAALNI WALI RAQAM" else "DAALNA WALA WAZAN", style = MaterialTheme.typography.labelMedium)
                                    Text(if (quantity.isBlank()) if (mode == SaleQuantityMode.AMOUNT_PAISA) "Rs 0" else "0 g" else if (mode == SaleQuantityMode.AMOUNT_PAISA) "Rs " + quantity else quantity + " g", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                    if (valid && product != null) {
                                        val g = if (mode == SaleQuantityMode.AMOUNT_PAISA) runCatching { SaleQuantityCalculator.amountToGrams(MoneyParser.rupeesToPaisa(quantity), product.ratePaisaPerKg) }.getOrDefault(0) else quantity.toIntOrNull() ?: 0
                                        val a = if (mode == SaleQuantityMode.AMOUNT_PAISA) runCatching { MoneyParser.rupeesToPaisa(quantity) }.getOrDefault(0L) else runCatching { SaleQuantityCalculator.gramsToAmount(g, product.ratePaisaPerKg) }.getOrDefault(0L)
                                        Text(g.toString() + " g  •  " + money(a), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            val keys = listOf("1","2","3","4","5","6","7","8","9",if (mode == SaleQuantityMode.AMOUNT_PAISA) "." else "00","0","⌫")
                            keys.chunked(3).forEach { rowKeys ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowKeys.forEach { key ->
                                        OutlinedButton(onClick = {
                                            quantity = when (key) {
                                                "⌫" -> quantity.dropLast(1)
                                                "." -> if (!quantity.contains(".")) if (quantity.isBlank()) "0." else quantity + "." else quantity
                                                else -> if (quantity.length < 10) quantity + key else quantity
                                            }
                                        }, modifier = Modifier.weight(1f).height(48.dp)) { Text(key, style = MaterialTheme.typography.titleLarge) }
                                    }
                                }
                            }
                            Button(onClick = {
                                val q = if (mode == SaleQuantityMode.AMOUNT_PAISA) runCatching { MoneyParser.rupeesToPaisa(quantity) }.getOrNull() else quantity.toLongOrNull()
                                if (product != null && q != null && q > 0) { cart.add(SaleLineRequest(product.id, mode, q)); quantity = ""; error = null }
                            }, enabled = valid, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add Item") }
                        }
                    } else {
                        Column(Modifier.weight(1f).fillMaxWidth()) {
                            Card(Modifier.fillMaxWidth().padding(14.dp).clickable { showAddProduct = true }, colors = CardDefaults.cardColors(containerColor = Color.Black)) {
                                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Add, null, tint = Color.White)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) { Text("Naya item add karein", color = Color.White, fontWeight = FontWeight.Bold); Text("Apne catalog mein add karein", color = Color.LightGray) }
                                    Icon(Icons.Default.ChevronRight, null, tint = Color.White)
                                }
                            }
                            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 14.dp), singleLine = true, placeholder = { Text("Items talash karein...") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                            Text("AAPKA CATALOG (" + filtered.size + ")", Modifier.padding(16.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (filtered.isEmpty()) EmptyState("No catalogue items", "Add a new item to your catalogue.")
                            else LazyColumn(Modifier.weight(1f)) {
                                items(filtered, key = { it.id }) { p ->
                                    val count = cart.filter { it.productId == p.id && it.quantityMode == SaleQuantityMode.WEIGHT_GRAMS }.sumOf { it.quantity / 1000L }.toInt()
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(Modifier.size(46.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Inventory2, null) }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) { Text(p.name, fontWeight = FontWeight.SemiBold); Text(money(p.ratePaisaPerKg) + " · per kg", style = MaterialTheme.typography.bodySmall) }
                                        if (count == 0) OutlinedButton(onClick = { cart.add(SaleLineRequest(p.id, SaleQuantityMode.WEIGHT_GRAMS, 1000L)) }) { Text("+ Add karein") }
                                        else Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = {
                                                val i = cart.indexOfLast { it.productId == p.id && it.quantityMode == SaleQuantityMode.WEIGHT_GRAMS }
                                                if (i >= 0) { val q = cart[i].quantity - 1000L; if (q <= 0) cart.removeAt(i) else cart[i] = cart[i].copy(quantity = q) }
                                            }) { Icon(Icons.Default.Remove, "Decrease") }
                                            Text(count.toString(), fontWeight = FontWeight.Bold)
                                            IconButton(onClick = { cart.add(SaleLineRequest(p.id, SaleQuantityMode.WEIGHT_GRAMS, 1000L)) }) { Icon(Icons.Default.Add, "Increase") }
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("TOTAL · " + cart.size + " ITEMS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(money(subtotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = { stage = 1; payment = "CASH"; paid = (subtotal / 100.0).toString(); error = null }, enabled = cart.isNotEmpty()) { Text("Next  →") }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("ITEMS · " + cart.size, style = MaterialTheme.typography.labelMedium)
                                    cart.forEach { line ->
                                        val p = catalog.firstOrNull { it.id == line.productId }
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) { Text(p?.name ?: "Item", fontWeight = FontWeight.SemiBold); Text(grams(line).toString() + " g", style = MaterialTheme.typography.bodySmall) }
                                            Text(money(lineAmount(line)), fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    HorizontalDivider()
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Subtotal"); Text(money(subtotal)) }
                                }
                            }
                        }
                        item {
                            Text("PAYMENT KA TAREEQA", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf("CASH","UDHAAR").forEach { m ->
                                    val active = payment == m
                                    Card(Modifier.weight(1f).clickable { payment = m; paid = if (m == "CASH") (total / 100.0).toString() else "0" }, colors = CardDefaults.cardColors(containerColor = if (active) Color.Black else MaterialTheme.colorScheme.surface)) {
                                        Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(if (m == "CASH") Icons.Default.AccountBalanceWallet else Icons.Default.Person, null, tint = if (active) Color.White else MaterialTheme.colorScheme.onSurface)
                                            Text(if (m == "CASH") "Nagad" else "Udhaar", color = if (active) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                            Text(if (m == "CASH") "Cashbook mein add ho ga" else "Khate mein add ho ga", color = if (active) Color.LightGray else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                        if (payment == "UDHAAR" || (payment == "CASH" && paidPaisa in 0 until total)) item {
                            ExposedDropdownMenuBox(customerMenu, { customerMenu = !customerMenu }) {
                                OutlinedTextField(customers.firstOrNull { it.id == customerId }?.let { it.name + " · " + it.phone } ?: "Customer select karein", {}, readOnly = true, label = { Text(if (payment == "UDHAAR") "CUSTOMER" else "CUSTOMER FOR REMAINING BALANCE") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(customerMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                                ExposedDropdownMenu(customerMenu, { customerMenu = false }) {
                                    customers.forEach { c -> DropdownMenuItem(text = { Column { Text(c.name); Text(c.phone, style = MaterialTheme.typography.bodySmall) } }, onClick = { customerId = c.id; customerMenu = false }) }
                                }
                            }
                        }
                        if (payment == "CASH") item {
                            OutlinedTextField(paid, { paid = it.filter { ch -> ch.isDigit() || ch == '.' } }, Modifier.fillMaxWidth(), label = { Text("Amount received now (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                        }
                        item {
                            OutlinedTextField(discount, { discount = it.filter { ch -> ch.isDigit() || ch == '.' } }, Modifier.fillMaxWidth(), label = { Text("Discount ki raqam (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Note likhein...") }, minLines = 2)
                        }
                        item {
                            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            Text("Unpaid amount is added to the selected customer's balance. Purchase cost and profit remain private.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("KULL RAQAM", style = MaterialTheme.typography.labelMedium); Text(money(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                        Button(onClick = {
                            val problem = when {
                                cart.isEmpty() -> "Add at least one item."
                                discountPaisa < 0 || discountPaisa >= subtotal -> "Discount must be less than subtotal."
                                payment == "UDHAAR" && customerId == null -> "Select a customer for Udhaar."
                                payment == "CASH" && (paidPaisa < 0 || paidPaisa > total) -> "Received amount cannot exceed total."
                                payment == "CASH" && paidPaisa < total && customerId == null -> "Select a customer to record the remaining balance."
                                else -> null
                            }
                            if (problem != null) error = problem else {
                                val parts = if (payment == "CASH" && paidPaisa > 0) listOf(PaymentPart(paidPaisa, "CASH")) else emptyList()
                                onComplete(customerId, cart.toList(), note, discount, if (payment == "CASH") paid.ifBlank { (total / 100.0).toString() } else "0", payment, parts)
                            }
                        }, enabled = cart.isNotEmpty() && discountPaisa in 0 until subtotal && (payment != "UDHAAR" || customerId != null) && (payment != "CASH" || (paidPaisa in 0..total && (paidPaisa == total || customerId != null)))) { Text("Sale confirm karein ✓") }
                    }
                }
            }
        }
    }
    if (showAddProduct) {
        AlertDialog(onDismissRequest = { showAddProduct = false }, title = { Text("Naya item add karein") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newName, { newName = it }, label = { Text("Item name") }, singleLine = true)
                OutlinedTextField(newRate, { newRate = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Selling rate per kg (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(newCost, { newCost = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Private purchase cost per kg (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Text("Purchase cost is private and is never printed on the customer receipt.", style = MaterialTheme.typography.bodySmall)
            } },
            confirmButton = { TextButton(onClick = {
                runCatching { onAddProduct(newName, newRate, newCost) }
                    .onSuccess { updated ->
                        catalog.clear(); catalog.addAll(updated)
                        catalog.lastOrNull { it.name.equals(newName.trim(), true) }?.let { selectedProductId = it.id }
                        newName = ""; newRate = ""; newCost = ""; showAddProduct = false; tab = 0
                    }
                    .onFailure { error = it.message ?: "Could not add catalogue item" }
            }, enabled = newName.isNotBlank() && runCatching { MoneyParser.rupeesToPaisa(newRate) > 0 && MoneyParser.rupeesToPaisa(newCost) >= 0 }.getOrDefault(false)) { Text("Add item") } },
            dismissButton = { TextButton(onClick = { showAddProduct = false }) { Text("Cancel") } }
        )
    }
}

private fun SalesServiceAmountPreview(amount: String, ratePaisaPerKg: Long): Int =
    SaleQuantityCalculator.amountToGrams(MoneyParser.rupeesToPaisa(amount), ratePaisaPerKg)
