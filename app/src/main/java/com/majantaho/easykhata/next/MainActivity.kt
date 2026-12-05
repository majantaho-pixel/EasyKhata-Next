package com.majantaho.easykhata.next

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Customer(val id: Long, val name: String, val phone: String, val balance: Long)
data class Entry(val id: Long, val title: String, val amount: Long, val type: String, val date: String)

class KhataDb(context: Context) : SQLiteOpenHelper(context, "easykhata_next.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL DEFAULT '', balance INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE ledger(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_id INTEGER NOT NULL, title TEXT NOT NULL, amount INTEGER NOT NULL, type TEXT NOT NULL, date TEXT NOT NULL, FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, rate_per_kg REAL NOT NULL, purchase_cost_per_kg REAL NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE sales(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_id INTEGER NOT NULL, total_paisa INTEGER NOT NULL, created_at TEXT NOT NULL, FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE sale_items(id INTEGER PRIMARY KEY AUTOINCREMENT, sale_id INTEGER NOT NULL, product_name TEXT NOT NULL, grams INTEGER NOT NULL, unit_rate REAL NOT NULL, line_total_paisa INTEGER NOT NULL, private_cost_paisa INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(sale_id) REFERENCES sales(id))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun customers(): List<Customer> {
        val out = mutableListOf<Customer>()
        readableDatabase.rawQuery("SELECT id,name,phone,balance FROM customers ORDER BY name", null).use { c ->
            while (c.moveToNext()) out += Customer(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3))
        }
        return out
    }
    fun addCustomer(name: String, phone: String) {
        writableDatabase.insertOrThrow("customers", null, ContentValues().apply { put("name", name); put("phone", phone) })
    }
    fun entries(customerId: Long): List<Entry> {
        val out = mutableListOf<Entry>()
        readableDatabase.rawQuery("SELECT id,title,amount,type,date FROM ledger WHERE customer_id=? ORDER BY id DESC", arrayOf(customerId.toString())).use { c ->
            while (c.moveToNext()) out += Entry(c.getLong(0), c.getString(1), c.getLong(2), c.getString(3), c.getString(4))
        }
        return out
    }
    fun addLedger(customerId: Long, title: String, amount: Long, type: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            db.insertOrThrow("ledger", null, ContentValues().apply {
                put("customer_id", customerId); put("title", title); put("amount", amount); put("type", type); put("date", now)
            })
            val delta = if (type == "GAVE") amount else -amount
            db.execSQL("UPDATE customers SET balance=balance+? WHERE id=?", arrayOf(delta, customerId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = KhataDb(this)
        setContent { MaterialTheme { KhataApp(db) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhataApp(db: KhataDb) {
    var refresh by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Customer?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showEntry by remember { mutableStateOf(false) }
    val customers = remember(refresh) { db.customers() }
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
            val entries = remember(refresh, current.id) { db.entries(current.id) }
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
                            supportingContent = { Text("${item.date} • ${if (item.type == "GAVE") "Mainay Diye" else "Mainay Liye"}") },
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
                    if (name.isNotBlank()) { db.addCustomer(name.trim(), phone.trim()); refresh++; showAdd = false }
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
                        db.addLedger(selected!!.id, title.ifBlank { if (type == "GAVE") "Amount given" else "Amount received" }, value, type)
                        refresh++; showEntry = false
                    }
                }, enabled = (amount.toLongOrNull() ?: 0) > 0) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEntry = false }) { Text("Cancel") } }
        )
    }
}
