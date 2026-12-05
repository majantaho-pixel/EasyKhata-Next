package com.majantaho.easykhata.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.majantaho.easykhata.next.data.KhataDatabase
import com.majantaho.easykhata.next.data.repository.SqliteKhataRepository
import com.majantaho.easykhata.next.domain.repository.KhataRepository
import com.majantaho.easykhata.next.domain.usecase.CustomerService
import com.majantaho.easykhata.next.domain.usecase.LedgerService

data class Customer(val id: Long, val name: String, val phone: String, val balance: Long)
data class Entry(val id: Long, val title: String, val amount: Long, val type: String, val date: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = SqliteKhataRepository(KhataDatabase(this))
        setContent { MaterialTheme { KhataApp(repository) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhataApp(repository: KhataRepository) {
    val customerService = remember(repository) { CustomerService(repository) }
    val ledgerService = remember(repository) { LedgerService(repository) }
    var refresh by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Customer?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showEntry by remember { mutableStateOf(false) }
    val customers = remember(refresh) { customerService.list().map { Customer(it.id, it.name, it.phone, it.balancePaisa / 100) } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selected?.name ?: "Easy Khata Next", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    if (selected != null) IconButton(onClick = { selected = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (selected == null) FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add customer")
            } else FloatingActionButton(onClick = { showEntry = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add ledger entry")
            }
        }
    ) { padding ->
        if (selected == null) {
            Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                Text("Customers", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                if (customers.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No customers yet. Tap + to add your first customer.")
                    }
                } else LazyColumn {
                    items(customers, key = { it.id }) { customer ->
                        ListItem(
                            headlineContent = { Text(customer.name, fontWeight = FontWeight.Medium) },
                            supportingContent = { Text(customer.phone.ifBlank { "No phone number" }) },
                            trailingContent = { Text("Rs ${customer.balance}", color = if (customer.balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) },
                            leadingContent = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier.clickable { selected = customer }
                        )
                        HorizontalDivider()
                    }
                }
            }
        } else {
            val current = customers.firstOrNull { it.id == selected!!.id } ?: selected!!
            val entries = remember(refresh, current.id) { ledgerService.history(current.id).map { Entry(it.id, it.title, it.amountPaisa / 100, it.type, it.createdAt) } }
            Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                Text("Account balance", style = MaterialTheme.typography.labelLarge)
                Text("Rs ${current.balance}", style = MaterialTheme.typography.headlineMedium, color = if (current.balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(20.dp))
                Text("Account history", style = MaterialTheme.typography.titleMedium)
                if (entries.isEmpty()) Text("No transactions recorded.")
                LazyColumn {
                    items(entries, key = { it.id }) { item ->
                        ListItem(
                            headlineContent = { Text(item.title) },
                            supportingContent = { Text("${item.date} • ${if (item.type == "GAVE" || item.type == "SALE") "Mainay Diye" else "Mainay Liye"}") },
                            trailingContent = { Text("Rs ${item.amount}") }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Customer name") }, singleLine = true)
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) { customerService.create(name.trim(), phone.trim()); refresh++; showAdd = false }
                }, enabled = name.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
    if (showEntry && selected != null) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("GAVE") }
        AlertDialog(
            onDismissRequest = { showEntry = false },
            title = { Text("New ledger entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Description") }, singleLine = true)
                    OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("Amount (Rs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = type == "GAVE", onClick = { type = "GAVE" }, label = { Text("Mainay Diye") })
                        Spacer(Modifier.width(8.dp))
                        FilterChip(selected = type == "RECEIVED", onClick = { type = "RECEIVED" }, label = { Text("Mainay Liye") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = amount.toLongOrNull()
                    if (value != null && value > 0) {
                        if (type == "GAVE") ledgerService.recordGiven(selected!!.id, title, Math.multiplyExact(value, 100L)) else ledgerService.recordReceived(selected!!.id, title, Math.multiplyExact(value, 100L))
                        refresh++; showEntry = false
                    }
                }, enabled = (amount.toLongOrNull() ?: 0) > 0) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEntry = false }) { Text("Cancel") } }
        )
    }
}
