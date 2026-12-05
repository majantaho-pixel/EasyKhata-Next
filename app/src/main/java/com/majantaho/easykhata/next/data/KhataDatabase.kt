package com.majantaho.easykhata.next.data

import com.majantaho.easykhata.next.domain.usecase.SaleQuantityCalculator

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CustomerRecord(val id: Long, val name: String, val phone: String, val balancePaisa: Long)
data class ProductRecord(val id: Long, val name: String, val ratePaisaPerKg: Long, val costPaisaPerKg: Long)
data class SaleLineInput(val productId: Long, val productName: String, val grams: Int, val ratePaisaPerKg: Long, val costPaisaPerKg: Long, val lineTotalPaisaOverride: Long? = null)
data class SaleRecord(val id: Long, val receiptNo: String, val customerId: Long?, val customerName: String, val totalPaisa: Long, val createdAt: String, val discountPaisa: Long = 0, val paidPaisa: Long = 0, val paymentMethod: String = "CASH")
data class SaleLineRecord(val id: Long, val productId: Long, val productName: String, val grams: Int, val ratePaisaPerKg: Long, val costPaisaPerKg: Long, val totalPaisa: Long, val returnedGrams: Int, val discountPaisa: Long = 0)
data class PaymentPart(val amountPaisa: Long, val method: String)
data class PaymentRecord(val id: Long, val saleId: Long?, val amountPaisa: Long, val method: String, val kind: String, val createdAt: String, val reversedPaymentId: Long?)
data class LedgerRecord(val id: Long, val title: String, val amountPaisa: Long, val type: String, val createdAt: String, val receiptNo: String?)
data class MonthlyReport(val grossPaisa: Long, val returnsPaisa: Long, val netSalesPaisa: Long, val grossCostPaisa: Long, val returnedCostPaisa: Long, val netCostPaisa: Long, val profitPaisa: Long)
data class CashbookRecord(val id: Long, val type: String, val title: String, val category: String, val amountPaisa: Long, val method: String, val createdAt: String)
data class PurchaseRecord(val id: Long, val supplier: String, val productName: String, val grams: Int, val totalPaisa: Long, val paidPaisa: Long, val method: String, val createdAt: String)
data class ReminderRecord(val id: Long, val customerId: Long?, val customerName: String, val title: String, val dueAt: String, val notes: String, val status: String)
data class RecycleRecord(val id: Long, val entityType: String, val entityId: Long, val label: String, val deletedAt: String)

class KhataDatabase(context: Context) : SQLiteOpenHelper(context, "easykhata_next_local.db", null, 4) {
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,phone TEXT NOT NULL DEFAULT '',balance_paisa INTEGER NOT NULL DEFAULT 0,created_at TEXT NOT NULL)")
        db.execSQL("CREATE TABLE ledger(id INTEGER PRIMARY KEY AUTOINCREMENT,customer_id INTEGER NOT NULL,title TEXT NOT NULL,amount_paisa INTEGER NOT NULL,type TEXT NOT NULL,created_at TEXT NOT NULL,receipt_no TEXT,FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE,rate_paisa_per_kg INTEGER NOT NULL CHECK(rate_paisa_per_kg>0),cost_paisa_per_kg INTEGER NOT NULL DEFAULT 0 CHECK(cost_paisa_per_kg>=0),active INTEGER NOT NULL DEFAULT 1,created_at TEXT NOT NULL)")
        db.execSQL("CREATE TABLE sales(id INTEGER PRIMARY KEY AUTOINCREMENT,receipt_no TEXT NOT NULL UNIQUE,customer_id INTEGER,customer_name_snapshot TEXT NOT NULL,total_paisa INTEGER NOT NULL,discount_paisa INTEGER NOT NULL DEFAULT 0,paid_paisa INTEGER NOT NULL DEFAULT 0,payment_method TEXT NOT NULL DEFAULT 'CASH',status TEXT NOT NULL DEFAULT 'COMPLETED',created_at TEXT NOT NULL,notes TEXT NOT NULL DEFAULT '',FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE sale_items(id INTEGER PRIMARY KEY AUTOINCREMENT,sale_id INTEGER NOT NULL,product_id INTEGER,product_name TEXT NOT NULL,grams INTEGER NOT NULL CHECK(grams>0),rate_paisa_per_kg INTEGER NOT NULL,cost_paisa_per_kg INTEGER NOT NULL,line_total_paisa INTEGER NOT NULL,returned_grams INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(sale_id) REFERENCES sales(id) ON DELETE CASCADE,FOREIGN KEY(product_id) REFERENCES products(id))")
        db.execSQL("CREATE TABLE sale_returns(id INTEGER PRIMARY KEY AUTOINCREMENT,sale_item_id INTEGER NOT NULL,grams INTEGER NOT NULL,amount_paisa INTEGER NOT NULL,cost_paisa INTEGER NOT NULL,created_at TEXT NOT NULL,reason TEXT NOT NULL DEFAULT '',FOREIGN KEY(sale_item_id) REFERENCES sale_items(id))")
        db.execSQL("ALTER TABLE sale_items ADD COLUMN discount_paisa INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE payment_transactions(id INTEGER PRIMARY KEY AUTOINCREMENT,sale_id INTEGER,customer_id INTEGER,amount_paisa INTEGER NOT NULL CHECK(amount_paisa>0),method TEXT NOT NULL,kind TEXT NOT NULL,created_at TEXT NOT NULL,reverses_payment_id INTEGER UNIQUE,FOREIGN KEY(sale_id) REFERENCES sales(id),FOREIGN KEY(customer_id) REFERENCES customers(id),FOREIGN KEY(reverses_payment_id) REFERENCES payment_transactions(id))")
        db.execSQL("CREATE INDEX idx_payments_customer ON payment_transactions(customer_id,created_at)")
        db.execSQL("CREATE TABLE app_settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE purchases(id INTEGER PRIMARY KEY AUTOINCREMENT,supplier TEXT NOT NULL,product_name TEXT NOT NULL,grams INTEGER NOT NULL CHECK(grams>0),total_paisa INTEGER NOT NULL CHECK(total_paisa>0),paid_paisa INTEGER NOT NULL DEFAULT 0 CHECK(paid_paisa>=0 AND paid_paisa<=total_paisa),payment_method TEXT NOT NULL,created_at TEXT NOT NULL,notes TEXT NOT NULL DEFAULT '',deleted_at TEXT)")
        db.execSQL("CREATE TABLE cashbook_entries(id INTEGER PRIMARY KEY AUTOINCREMENT,type TEXT NOT NULL CHECK(type IN ('INCOME','EXPENSE')),title TEXT NOT NULL,category TEXT NOT NULL,amount_paisa INTEGER NOT NULL CHECK(amount_paisa>0),method TEXT NOT NULL,created_at TEXT NOT NULL,purchase_id INTEGER UNIQUE,deleted_at TEXT,FOREIGN KEY(purchase_id) REFERENCES purchases(id))")
        db.execSQL("CREATE TABLE reminders(id INTEGER PRIMARY KEY AUTOINCREMENT,customer_id INTEGER,title TEXT NOT NULL,due_at TEXT NOT NULL,notes TEXT NOT NULL DEFAULT '',status TEXT NOT NULL DEFAULT 'OPEN',created_at TEXT NOT NULL,deleted_at TEXT,FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE recycle_bin(id INTEGER PRIMARY KEY AUTOINCREMENT,entity_type TEXT NOT NULL,entity_id INTEGER NOT NULL,label TEXT NOT NULL,deleted_at TEXT NOT NULL,UNIQUE(entity_type,entity_id))")
        db.execSQL("CREATE INDEX idx_cashbook_date ON cashbook_entries(created_at)")
        db.execSQL("CREATE INDEX idx_reminders_due ON reminders(due_at,status)")
        db.execSQL("CREATE INDEX idx_ledger_customer ON ledger(customer_id,created_at)")
        db.execSQL("CREATE INDEX idx_sales_date ON sales(created_at)")
        db.execSQL("CREATE INDEX idx_sale_items_sale ON sale_items(sale_id)")
    }

    // This is a new, pre-release local database. A distinct filename prevents
    // collisions with the earlier scaffold schema; future changes must use explicit migrations.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        var version = oldVersion
        if (version < 2) {
            db.execSQL("ALTER TABLE sales ADD COLUMN discount_paisa INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE sales ADD COLUMN paid_paisa INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE sales ADD COLUMN payment_method TEXT NOT NULL DEFAULT 'CASH'")
            version = 2
        }
        if (version < 3) {
            db.execSQL("ALTER TABLE sale_items ADD COLUMN discount_paisa INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE TABLE payment_transactions(id INTEGER PRIMARY KEY AUTOINCREMENT,sale_id INTEGER,customer_id INTEGER,amount_paisa INTEGER NOT NULL CHECK(amount_paisa>0),method TEXT NOT NULL,kind TEXT NOT NULL,created_at TEXT NOT NULL,reverses_payment_id INTEGER UNIQUE,FOREIGN KEY(sale_id) REFERENCES sales(id),FOREIGN KEY(customer_id) REFERENCES customers(id),FOREIGN KEY(reverses_payment_id) REFERENCES payment_transactions(id))")
            db.execSQL("CREATE INDEX idx_payments_customer ON payment_transactions(customer_id,created_at)")
            db.execSQL("INSERT INTO payment_transactions(sale_id,customer_id,amount_paisa,method,kind,created_at) SELECT id,customer_id,paid_paisa,payment_method,'SALE_PAYMENT',created_at FROM sales WHERE paid_paisa>0")
            version = 3
        }
        if (version < 4) {
        db.execSQL("CREATE TABLE purchases(id INTEGER PRIMARY KEY AUTOINCREMENT,supplier TEXT NOT NULL,product_name TEXT NOT NULL,grams INTEGER NOT NULL CHECK(grams>0),total_paisa INTEGER NOT NULL CHECK(total_paisa>0),paid_paisa INTEGER NOT NULL DEFAULT 0 CHECK(paid_paisa>=0 AND paid_paisa<=total_paisa),payment_method TEXT NOT NULL,created_at TEXT NOT NULL,notes TEXT NOT NULL DEFAULT '',deleted_at TEXT)")
        db.execSQL("CREATE TABLE cashbook_entries(id INTEGER PRIMARY KEY AUTOINCREMENT,type TEXT NOT NULL CHECK(type IN ('INCOME','EXPENSE')),title TEXT NOT NULL,category TEXT NOT NULL,amount_paisa INTEGER NOT NULL CHECK(amount_paisa>0),method TEXT NOT NULL,created_at TEXT NOT NULL,purchase_id INTEGER UNIQUE,deleted_at TEXT,FOREIGN KEY(purchase_id) REFERENCES purchases(id))")
        db.execSQL("CREATE TABLE reminders(id INTEGER PRIMARY KEY AUTOINCREMENT,customer_id INTEGER,title TEXT NOT NULL,due_at TEXT NOT NULL,notes TEXT NOT NULL DEFAULT '',status TEXT NOT NULL DEFAULT 'OPEN',created_at TEXT NOT NULL,deleted_at TEXT,FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE recycle_bin(id INTEGER PRIMARY KEY AUTOINCREMENT,entity_type TEXT NOT NULL,entity_id INTEGER NOT NULL,label TEXT NOT NULL,deleted_at TEXT NOT NULL,UNIQUE(entity_type,entity_id))")
        db.execSQL("CREATE INDEX idx_cashbook_date ON cashbook_entries(created_at)")
        db.execSQL("CREATE INDEX idx_reminders_due ON reminders(due_at,status)")
            version = 4
        }
        if (version != newVersion) throw IllegalStateException("Missing database migration from $version to $newVersion")
    }

    private fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    private fun moneyForGrams(rate: Long, grams: Int): Long =
        BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(grams.toLong()))
            .divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP).longValueExact()

    fun customers(): List<CustomerRecord> {
        val rows = mutableListOf<CustomerRecord>()
        readableDatabase.rawQuery("SELECT id,name,phone,balance_paisa FROM customers ORDER BY name COLLATE NOCASE", null).use {
            while (it.moveToNext()) rows += CustomerRecord(it.getLong(0),it.getString(1),it.getString(2),it.getLong(3))
        }
        return rows
    }

    fun addCustomer(name: String, phone: String): Long {
        require(name.isNotBlank())
        return writableDatabase.insertOrThrow("customers",null,ContentValues().apply {
            put("name",name.trim()); put("phone",phone.trim()); put("created_at",now())
        })
    }

    fun products(): List<ProductRecord> {
        val rows = mutableListOf<ProductRecord>()
        readableDatabase.rawQuery("SELECT id,name,rate_paisa_per_kg,cost_paisa_per_kg FROM products WHERE active=1 ORDER BY name COLLATE NOCASE",null).use {
            while(it.moveToNext()) rows += ProductRecord(it.getLong(0),it.getString(1),it.getLong(2),it.getLong(3))
        }
        return rows
    }

    fun saveProduct(id: Long?, name: String, ratePaisaPerKg: Long, costPaisaPerKg: Long) {
        require(name.isNotBlank() && ratePaisaPerKg > 0 && costPaisaPerKg >= 0)
        val values=ContentValues().apply { put("name",name.trim()); put("rate_paisa_per_kg",ratePaisaPerKg); put("cost_paisa_per_kg",costPaisaPerKg); put("active",1); put("created_at",now()) }
        if(id==null) writableDatabase.insertOrThrow("products",null,values)
        else writableDatabase.update("products",values,"id=?",arrayOf(id.toString()))
    }

    fun deactivateProduct(id: Long) { writableDatabase.execSQL("UPDATE products SET active=0 WHERE id=?",arrayOf(id)) }

    fun amountToGrams(amountPaisa: Long, ratePaisaPerKg: Long): Int =
        SaleQuantityCalculator.amountToGrams(amountPaisa, ratePaisaPerKg)

    fun gramsToAmount(grams: Int, ratePaisaPerKg: Long): Long =
        SaleQuantityCalculator.gramsToAmount(grams, ratePaisaPerKg)

    fun createSale(customerId: Long?, customerName: String, lines: List<SaleLineInput>, notes: String, discountPaisa: Long = 0, paidPaisa: Long = 0, paymentMethod: String = "CASH", paymentParts: List<PaymentPart> = emptyList()): SaleRecord {
        require(lines.isNotEmpty() && lines.all { it.grams > 0 && it.ratePaisaPerKg > 0 && it.costPaisaPerKg >= 0 && (it.lineTotalPaisaOverride == null || it.lineTotalPaisaOverride > 0) })
        val db=writableDatabase
        db.beginTransaction()
        try {
            val gross=lines.sumOf { it.lineTotalPaisaOverride ?: moneyForGrams(it.ratePaisaPerKg,it.grams) }
            require(discountPaisa in 0 until gross) { "Discount must be lower than the bill subtotal" }
            val total = gross - discountPaisa
            require(paidPaisa in 0..total) { "Paid amount cannot exceed the discounted total" }
            require(gross > 0) { "Sale total must be at least one paisa" }
            require(paymentMethod in setOf("CASH", "BANK", "EASYPAISA", "JAZZCASH", "OTHER", "MULTIPLE")) { "Unsupported payment method" }
            val parts = if (paymentParts.isEmpty() && paidPaisa > 0) listOf(PaymentPart(paidPaisa, paymentMethod)) else paymentParts
            require(parts.all { it.amountPaisa > 0 && it.method in setOf("CASH", "BANK", "EASYPAISA", "JAZZCASH", "OTHER") }) { "Invalid payment allocation" }
            require(parts.sumOf { it.amountPaisa } == paidPaisa) { "Payment allocations must equal amount received" }
            val outstanding = total - paidPaisa
            val stamp=now()
            val datePart=SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(Date())
            val receipt="BILL-$datePart-${java.util.UUID.randomUUID().toString().take(6)}"
            val saleId=db.insertOrThrow("sales",null,ContentValues().apply {
                put("receipt_no",receipt); if(customerId==null) putNull("customer_id") else put("customer_id",customerId)
                put("customer_name_snapshot",customerName); put("total_paisa",total); put("discount_paisa",discountPaisa); put("paid_paisa",paidPaisa); put("payment_method",paymentMethod); put("created_at",stamp); put("notes",notes)
            })
            var discountAllocated = 0L
            lines.forEachIndexed { index, line ->
                val lineGross = line.lineTotalPaisaOverride ?: moneyForGrams(line.ratePaisaPerKg,line.grams)
                val lineDiscount = if (index == lines.lastIndex) discountPaisa - discountAllocated else
                    BigDecimal.valueOf(discountPaisa).multiply(BigDecimal.valueOf(lineGross)).divide(BigDecimal.valueOf(gross),0,RoundingMode.HALF_UP).longValueExact().coerceAtMost(discountPaisa-discountAllocated)
                discountAllocated += lineDiscount
                db.insertOrThrow("sale_items",null,ContentValues().apply {
                    put("sale_id",saleId); put("product_id",line.productId); put("product_name",line.productName)
                    put("grams",line.grams); put("rate_paisa_per_kg",line.ratePaisaPerKg); put("cost_paisa_per_kg",line.costPaisaPerKg)
                    put("line_total_paisa",lineGross); put("discount_paisa",lineDiscount)
                })
            }
            parts.forEach { part -> db.insertOrThrow("payment_transactions",null,ContentValues().apply {
                put("sale_id",saleId); if(customerId==null) putNull("customer_id") else put("customer_id",customerId)
                put("amount_paisa",part.amountPaisa); put("method",part.method); put("kind","SALE_PAYMENT"); put("created_at",stamp)
            }) }
            if(customerId!=null) {
                if (outstanding > 0) db.insertOrThrow("ledger",null,ContentValues().apply {
                    put("customer_id",customerId); put("title","Sale $receipt"); put("amount_paisa",outstanding)
                    put("type","SALE"); put("created_at",stamp); put("receipt_no",receipt)
                })
                if (paidPaisa > 0) db.insertOrThrow("ledger",null,ContentValues().apply {
                    put("customer_id",customerId); put("title","Payment for $receipt ($paymentMethod)"); put("amount_paisa",paidPaisa)
                    put("type","RECEIVED"); put("created_at",stamp); put("receipt_no",receipt)
                })
                db.execSQL("UPDATE customers SET balance_paisa=balance_paisa+? WHERE id=?",arrayOf(outstanding,customerId))
            }
            db.setTransactionSuccessful()
            return SaleRecord(saleId,receipt,customerId,customerName,total,stamp,discountPaisa,paidPaisa,paymentMethod)
        } finally { db.endTransaction() }
    }

    fun sales(): List<SaleRecord> {
        val rows=mutableListOf<SaleRecord>()
        readableDatabase.rawQuery("SELECT id,receipt_no,customer_id,customer_name_snapshot,total_paisa,created_at,discount_paisa,paid_paisa,payment_method FROM sales ORDER BY id DESC",null).use {
            while(it.moveToNext()) rows += SaleRecord(it.getLong(0),it.getString(1),if(it.isNull(2)) null else it.getLong(2),it.getString(3),it.getLong(4),it.getString(5),it.getLong(6),it.getLong(7),it.getString(8))
        }
        return rows
    }

    fun saleLines(saleId: Long): List<SaleLineRecord> {
        val rows=mutableListOf<SaleLineRecord>()
        readableDatabase.rawQuery("SELECT id,COALESCE(product_id,0),product_name,grams,rate_paisa_per_kg,cost_paisa_per_kg,line_total_paisa,returned_grams,discount_paisa FROM sale_items WHERE sale_id=? ORDER BY id",arrayOf(saleId.toString())).use {
            while(it.moveToNext()) rows += SaleLineRecord(it.getLong(0),it.getLong(1),it.getString(2),it.getInt(3),it.getLong(4),it.getLong(5),it.getLong(6),it.getInt(7),it.getLong(8))
        }
        return rows
    }

    fun addReturn(saleItemId: Long, grams: Int, reason: String) {
        require(grams>0)
        val db=writableDatabase
        db.beginTransaction()
        try {
            val row=db.rawQuery("SELECT grams,returned_grams,rate_paisa_per_kg,cost_paisa_per_kg,s.sale_id,s.customer_id,discount_paisa,line_total_paisa FROM sale_items i JOIN sales s ON s.id=i.sale_id WHERE i.id=?",arrayOf(saleItemId.toString()))
            var original=0; var returned=0; var rate=0L; var cost=0L; var saleId=0L; var customerId:Long?; var lineDiscount=0L; var lineGross=0L
            row.use { if(!it.moveToFirst()) throw IllegalArgumentException("Sale item not found")
                original=it.getInt(0); returned=it.getInt(1); rate=it.getLong(2); cost=it.getLong(3); saleId=it.getLong(4); customerId=if(it.isNull(5)) null else it.getLong(5); lineDiscount=it.getLong(6); lineGross=it.getLong(7)
            }
            require(grams<=original-returned) { "Return quantity exceeds remaining sold quantity" }
            val netLine = lineGross-lineDiscount
            val cumulativeAfter = BigDecimal.valueOf(netLine).multiply(BigDecimal.valueOf(returned.toLong()+grams)).divide(BigDecimal.valueOf(original.toLong()),0,RoundingMode.HALF_UP).longValueExact()
            val cumulativeBefore = BigDecimal.valueOf(netLine).multiply(BigDecimal.valueOf(returned.toLong())).divide(BigDecimal.valueOf(original.toLong()),0,RoundingMode.HALF_UP).longValueExact()
            val amount = cumulativeAfter-cumulativeBefore
            val costAmount=moneyForGrams(cost,grams)
            db.insertOrThrow("sale_returns",null,ContentValues().apply {
                put("sale_item_id",saleItemId); put("grams",grams); put("amount_paisa",amount); put("cost_paisa",costAmount); put("created_at",now()); put("reason",reason)
            })
            db.execSQL("UPDATE sale_items SET returned_grams=returned_grams+? WHERE id=?",arrayOf(grams,saleItemId))
            if(customerId!=null) {
                db.insertOrThrow("ledger",null,ContentValues().apply {
                    put("customer_id",customerId); put("title","Return against sale #$saleId"); put("amount_paisa",amount); put("type","RETURN"); put("created_at",now())
                })
                db.execSQL("UPDATE customers SET balance_paisa=balance_paisa-? WHERE id=?",arrayOf(amount,customerId))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun settleBalance(customerId: Long, amountPaisa: Long, method: String) {
        require(amountPaisa > 0 && method in setOf("CASH","BANK","EASYPAISA","JAZZCASH","OTHER"))
        val db=writableDatabase; db.beginTransaction()
        try {
            val balance=db.rawQuery("SELECT balance_paisa FROM customers WHERE id=?",arrayOf(customerId.toString())).use { if(!it.moveToFirst()) throw IllegalArgumentException("Customer not found"); it.getLong(0) }
            require(balance > 0 && amountPaisa <= balance) { "Settlement exceeds outstanding balance" }
            val stamp=now()
            db.insertOrThrow("payment_transactions",null,ContentValues().apply { put("customer_id",customerId); put("amount_paisa",amountPaisa); put("method",method); put("kind","BALANCE_SETTLEMENT"); put("created_at",stamp) })
            db.insertOrThrow("ledger",null,ContentValues().apply { put("customer_id",customerId); put("title","Balance settlement ($method)"); put("amount_paisa",amountPaisa); put("type","RECEIVED"); put("created_at",stamp) })
            db.execSQL("UPDATE customers SET balance_paisa=balance_paisa-? WHERE id=?",arrayOf(amountPaisa,customerId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun reversePayment(paymentId: Long, reason: String) {
        require(reason.isNotBlank())
        val db=writableDatabase; db.beginTransaction()
        try {
            var customerId:Long?=null; var amount=0L; var kind=""; var saleId:Long?=null
            db.rawQuery("SELECT customer_id,amount_paisa,kind,sale_id FROM payment_transactions WHERE id=? AND kind IN ('SALE_PAYMENT','BALANCE_SETTLEMENT')",arrayOf(paymentId.toString())).use {
                if(!it.moveToFirst()) throw IllegalArgumentException("Payment not found or not reversible")
                customerId=if(it.isNull(0)) null else it.getLong(0); amount=it.getLong(1); kind=it.getString(2); saleId=if(it.isNull(3)) null else it.getLong(3)
            }
            if(saleId!=null) {
                val hasReturns=db.rawQuery("SELECT 1 FROM sale_returns r JOIN sale_items i ON i.id=r.sale_item_id WHERE i.sale_id=? LIMIT 1",arrayOf(saleId.toString())).use { it.moveToFirst() }
                require(!hasReturns) { "Reverse or reconcile sale returns before reversing this payment" }
            }
            val reversed=db.rawQuery("SELECT 1 FROM payment_transactions WHERE reverses_payment_id=?",arrayOf(paymentId.toString())).use { it.moveToFirst() }
            require(!reversed) { "Payment has already been reversed" }
            val stamp=now()
            db.insertOrThrow("payment_transactions",null,ContentValues().apply { if(customerId==null) putNull("customer_id") else put("customer_id",customerId); put("amount_paisa",amount); put("method","REVERSAL"); put("kind","REVERSAL"); put("created_at",stamp); put("reverses_payment_id",paymentId) })
            if(customerId!=null) {
                db.insertOrThrow("ledger",null,ContentValues().apply { put("customer_id",customerId); put("title","Payment reversed: $reason"); put("amount_paisa",amount); put("type","GAVE"); put("created_at",stamp) })
                db.execSQL("UPDATE customers SET balance_paisa=balance_paisa+? WHERE id=?",arrayOf(amount,customerId))
            }
            if(kind=="SALE_PAYMENT") db.execSQL("UPDATE sales SET paid_paisa=MAX(0,paid_paisa-?) WHERE id=(SELECT sale_id FROM payment_transactions WHERE id=?)",arrayOf(amount,paymentId))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun paymentsForCustomer(customerId: Long): List<PaymentRecord> {
        val rows=mutableListOf<PaymentRecord>()
        readableDatabase.rawQuery("SELECT id,sale_id,amount_paisa,method,kind,created_at,reverses_payment_id FROM payment_transactions WHERE customer_id=? ORDER BY id DESC",arrayOf(customerId.toString())).use {
            while(it.moveToNext()) rows += PaymentRecord(it.getLong(0),if(it.isNull(1)) null else it.getLong(1),it.getLong(2),it.getString(3),it.getString(4),it.getString(5),if(it.isNull(6)) null else it.getLong(6))
        }
        return rows
    }

    /**
     * Manual account entry. Positive customer balance means the customer owes the owner.
     * GAVE increases that balance; RECEIVED decreases it.
     */
    fun addLedger(customerId: Long, title: String, amountPaisa: Long, type: String) {
        require(title.isNotBlank() && amountPaisa > 0)
        require(type == "GAVE" || type == "RECEIVED") { "Unsupported manual ledger type" }
        val db = writableDatabase
        db.beginTransaction()
        try {
            val exists = db.rawQuery("SELECT 1 FROM customers WHERE id=?", arrayOf(customerId.toString())).use { it.moveToFirst() }
            require(exists) { "Customer not found" }
            val stamp = now()
            db.insertOrThrow("ledger", null, ContentValues().apply {
                put("customer_id", customerId)
                put("title", title.trim())
                put("amount_paisa", amountPaisa)
                put("type", type)
                put("created_at", stamp)
            })
            val delta = if (type == "GAVE") amountPaisa else -amountPaisa
            db.execSQL("UPDATE customers SET balance_paisa=balance_paisa+? WHERE id=?", arrayOf(delta, customerId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun ledger(customerId: Long): List<LedgerRecord> {
        val rows=mutableListOf<LedgerRecord>()
        readableDatabase.rawQuery("SELECT id,title,amount_paisa,type,created_at,receipt_no FROM ledger WHERE customer_id=? ORDER BY id DESC",arrayOf(customerId.toString())).use {
            while(it.moveToNext()) rows += LedgerRecord(it.getLong(0),it.getString(1),it.getLong(2),it.getString(3),it.getString(4),if(it.isNull(5)) null else it.getString(5))
        }
        return rows
    }

    fun report(month: String): MonthlyReport {
        val db=readableDatabase
        val gross=db.rawQuery("SELECT COALESCE(SUM(total_paisa),0) FROM sales WHERE substr(created_at,1,7)=? AND status='COMPLETED'",arrayOf(month)).use { it.moveToFirst(); it.getLong(0) }
        val returned=db.rawQuery("SELECT COALESCE(SUM(r.amount_paisa),0) FROM sale_returns r JOIN sale_items i ON i.id=r.sale_item_id JOIN sales s ON s.id=i.sale_id WHERE substr(r.created_at,1,7)=?",arrayOf(month)).use { it.moveToFirst(); it.getLong(0) }
        val grossCost=db.rawQuery("SELECT COALESCE(SUM(i.grams*i.cost_paisa_per_kg/1000),0) FROM sale_items i JOIN sales s ON s.id=i.sale_id WHERE substr(s.created_at,1,7)=?",arrayOf(month)).use { it.moveToFirst(); it.getLong(0) }
        val reversedCost=db.rawQuery("SELECT COALESCE(SUM(r.cost_paisa),0) FROM sale_returns r WHERE substr(r.created_at,1,7)=?",arrayOf(month)).use { it.moveToFirst(); it.getLong(0) }
        val netCost=grossCost-reversedCost
        return MonthlyReport(gross,returned,gross-returned,grossCost,reversedCost,netCost,gross-returned-netCost)
    }


    fun addCashbook(type: String, title: String, category: String, amountPaisa: Long, method: String) {
        require(type in setOf("INCOME","EXPENSE") && title.isNotBlank() && amountPaisa > 0)
        require(method in setOf("CASH","BANK","EASYPAISA","JAZZCASH","OTHER"))
        writableDatabase.insertOrThrow("cashbook_entries",null,ContentValues().apply {
            put("type",type); put("title",title.trim()); put("category",category.trim()); put("amount_paisa",amountPaisa); put("method",method); put("created_at",now())
        })
    }
    fun cashbook(): List<CashbookRecord> {
        val rows=mutableListOf<CashbookRecord>()
        readableDatabase.rawQuery("SELECT id,type,title,category,amount_paisa,method,created_at FROM cashbook_entries WHERE deleted_at IS NULL ORDER BY id DESC",null).use {
            while(it.moveToNext()) rows += CashbookRecord(it.getLong(0),it.getString(1),it.getString(2),it.getString(3),it.getLong(4),it.getString(5),it.getString(6))
        }; return rows
    }
    fun addPurchase(supplier: String, productName: String, grams: Int, totalPaisa: Long, paidPaisa: Long, method: String, notes: String) {
        require(productName.isNotBlank() && grams > 0 && totalPaisa > 0 && paidPaisa in 0..totalPaisa)
        require(method in setOf("CASH","BANK","EASYPAISA","JAZZCASH","OTHER"))
        val db=writableDatabase; db.beginTransaction()
        try {
            val stamp=now()
            val id=db.insertOrThrow("purchases",null,ContentValues().apply { put("supplier",supplier.trim()); put("product_name",productName.trim()); put("grams",grams); put("total_paisa",totalPaisa); put("paid_paisa",paidPaisa); put("payment_method",method); put("created_at",stamp); put("notes",notes.trim()) })
            if(paidPaisa>0) db.insertOrThrow("cashbook_entries",null,ContentValues().apply { put("type","EXPENSE"); put("title","Purchase: $productName"); put("category","Stock purchase"); put("amount_paisa",paidPaisa); put("method",method); put("created_at",stamp); put("purchase_id",id) })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun purchases(): List<PurchaseRecord> {
        val rows=mutableListOf<PurchaseRecord>()
        readableDatabase.rawQuery("SELECT id,supplier,product_name,grams,total_paisa,paid_paisa,payment_method,created_at FROM purchases WHERE deleted_at IS NULL ORDER BY id DESC",null).use {
            while(it.moveToNext()) rows += PurchaseRecord(it.getLong(0),it.getString(1),it.getString(2),it.getInt(3),it.getLong(4),it.getLong(5),it.getString(6),it.getString(7))
        }; return rows
    }
    fun addReminder(customerId: Long?, title: String, dueAt: String, notes: String) {
        require(title.isNotBlank() && dueAt.isNotBlank())
        writableDatabase.insertOrThrow("reminders",null,ContentValues().apply { if(customerId==null) putNull("customer_id") else put("customer_id",customerId); put("title",title.trim()); put("due_at",dueAt.trim()); put("notes",notes.trim()); put("created_at",now()) })
    }
    fun reminders(): List<ReminderRecord> {
        val rows=mutableListOf<ReminderRecord>()
        readableDatabase.rawQuery("SELECT r.id,r.customer_id,COALESCE(c.name,''),r.title,r.due_at,r.notes,r.status FROM reminders r LEFT JOIN customers c ON c.id=r.customer_id WHERE r.deleted_at IS NULL ORDER BY CASE r.status WHEN 'OPEN' THEN 0 ELSE 1 END,r.due_at",null).use {
            while(it.moveToNext()) rows += ReminderRecord(it.getLong(0),if(it.isNull(1)) null else it.getLong(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),it.getString(6))
        }; return rows
    }
    fun completeReminder(id: Long) { writableDatabase.execSQL("UPDATE reminders SET status='DONE' WHERE id=? AND deleted_at IS NULL",arrayOf(id)) }
    fun trash(type: String, id: Long) {
        require(type in setOf("PRODUCT","PURCHASE","CASHBOOK","REMINDER"))
        val db=writableDatabase; db.beginTransaction()
        try {
            val table=when(type){"PRODUCT"->"products";"PURCHASE"->"purchases";"CASHBOOK"->"cashbook_entries";else->"reminders"}
            val labelColumn=when(type){"PRODUCT"->"name";"PURCHASE"->"product_name";"CASHBOOK"->"title";else->"title"}
            val label=db.rawQuery("SELECT $labelColumn FROM $table WHERE id=?",arrayOf(id.toString())).use { if(!it.moveToFirst()) throw IllegalArgumentException("Record not found"); it.getString(0) }
            val stamp=now()
            if(type=="PRODUCT") db.execSQL("UPDATE products SET active=0 WHERE id=?",arrayOf(id)) else {
                db.execSQL("UPDATE $table SET deleted_at=? WHERE id=?",arrayOf(stamp,id))
                if(type=="PURCHASE") db.execSQL("UPDATE cashbook_entries SET deleted_at=? WHERE purchase_id=?",arrayOf(stamp,id))
            }
            db.insertWithOnConflict("recycle_bin",null,ContentValues().apply { put("entity_type",type); put("entity_id",id); put("label",label); put("deleted_at",stamp) },SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun recycleBin(): List<RecycleRecord> {
        val rows=mutableListOf<RecycleRecord>()
        readableDatabase.rawQuery("SELECT id,entity_type,entity_id,label,deleted_at FROM recycle_bin ORDER BY id DESC",null).use {
            while(it.moveToNext()) rows += RecycleRecord(it.getLong(0),it.getString(1),it.getLong(2),it.getString(3),it.getString(4))
        }; return rows
    }
    fun restoreTrash(id: Long) {
        val db=writableDatabase; db.beginTransaction()
        try {
            var type=""; var entityId=0L
            db.rawQuery("SELECT entity_type,entity_id FROM recycle_bin WHERE id=?",arrayOf(id.toString())).use { if(!it.moveToFirst()) throw IllegalArgumentException("Recycle-bin item not found"); type=it.getString(0); entityId=it.getLong(1) }
            when(type) {
                "PRODUCT" -> db.execSQL("UPDATE products SET active=1 WHERE id=?",arrayOf(entityId))
                "PURCHASE" -> { db.execSQL("UPDATE purchases SET deleted_at=NULL WHERE id=?",arrayOf(entityId)); db.execSQL("UPDATE cashbook_entries SET deleted_at=NULL WHERE purchase_id=? AND id NOT IN (SELECT entity_id FROM recycle_bin WHERE entity_type='CASHBOOK')",arrayOf(entityId)) }
                "CASHBOOK" -> db.execSQL("UPDATE cashbook_entries SET deleted_at=NULL WHERE id=?",arrayOf(entityId))
                "REMINDER" -> db.execSQL("UPDATE reminders SET deleted_at=NULL WHERE id=?",arrayOf(entityId))
                else -> throw IllegalArgumentException("Unsupported recycle-bin item")
            }
            db.delete("recycle_bin","id=?",arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    fun setting(key: String, fallback: String): String = readableDatabase.rawQuery("SELECT value FROM app_settings WHERE key=?",arrayOf(key)).use { if(it.moveToFirst()) it.getString(0) else fallback }
    fun setSetting(key: String,value: String) { writableDatabase.insertWithOnConflict("app_settings",null,ContentValues().apply { put("key",key); put("value",value) },SQLiteDatabase.CONFLICT_REPLACE) }
}
