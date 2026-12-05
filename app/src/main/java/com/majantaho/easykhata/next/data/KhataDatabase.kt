package com.majantaho.easykhata.next.data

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
data class SaleLineInput(val productId: Long, val productName: String, val grams: Int, val ratePaisaPerKg: Long, val costPaisaPerKg: Long)
data class SaleRecord(val id: Long, val receiptNo: String, val customerId: Long?, val customerName: String, val totalPaisa: Long, val createdAt: String, val discountPaisa: Long = 0, val paidPaisa: Long = 0, val paymentMethod: String = "CASH")
data class SaleLineRecord(val id: Long, val productId: Long, val productName: String, val grams: Int, val ratePaisaPerKg: Long, val costPaisaPerKg: Long, val totalPaisa: Long, val returnedGrams: Int)
data class LedgerRecord(val id: Long, val title: String, val amountPaisa: Long, val type: String, val createdAt: String, val receiptNo: String?)
data class MonthlyReport(val grossPaisa: Long, val returnsPaisa: Long, val netSalesPaisa: Long, val grossCostPaisa: Long, val returnedCostPaisa: Long, val netCostPaisa: Long, val profitPaisa: Long)

class KhataDatabase(context: Context) : SQLiteOpenHelper(context, "easykhata_next_local.db", null, 2) {
    override fun onConfigure(db: SQLiteDatabase) { db.setForeignKeyConstraintsEnabled(true) }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,phone TEXT NOT NULL DEFAULT '',balance_paisa INTEGER NOT NULL DEFAULT 0,created_at TEXT NOT NULL)")
        db.execSQL("CREATE TABLE ledger(id INTEGER PRIMARY KEY AUTOINCREMENT,customer_id INTEGER NOT NULL,title TEXT NOT NULL,amount_paisa INTEGER NOT NULL,type TEXT NOT NULL,created_at TEXT NOT NULL,receipt_no TEXT,FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL UNIQUE,rate_paisa_per_kg INTEGER NOT NULL CHECK(rate_paisa_per_kg>0),cost_paisa_per_kg INTEGER NOT NULL DEFAULT 0 CHECK(cost_paisa_per_kg>=0),active INTEGER NOT NULL DEFAULT 1,created_at TEXT NOT NULL)")
        db.execSQL("CREATE TABLE sales(id INTEGER PRIMARY KEY AUTOINCREMENT,receipt_no TEXT NOT NULL UNIQUE,customer_id INTEGER,customer_name_snapshot TEXT NOT NULL,total_paisa INTEGER NOT NULL,discount_paisa INTEGER NOT NULL DEFAULT 0,paid_paisa INTEGER NOT NULL DEFAULT 0,payment_method TEXT NOT NULL DEFAULT 'CASH',status TEXT NOT NULL DEFAULT 'COMPLETED',created_at TEXT NOT NULL,notes TEXT NOT NULL DEFAULT '',FOREIGN KEY(customer_id) REFERENCES customers(id))")
        db.execSQL("CREATE TABLE sale_items(id INTEGER PRIMARY KEY AUTOINCREMENT,sale_id INTEGER NOT NULL,product_id INTEGER,product_name TEXT NOT NULL,grams INTEGER NOT NULL CHECK(grams>0),rate_paisa_per_kg INTEGER NOT NULL,cost_paisa_per_kg INTEGER NOT NULL,line_total_paisa INTEGER NOT NULL,returned_grams INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(sale_id) REFERENCES sales(id) ON DELETE CASCADE,FOREIGN KEY(product_id) REFERENCES products(id))")
        db.execSQL("CREATE TABLE sale_returns(id INTEGER PRIMARY KEY AUTOINCREMENT,sale_item_id INTEGER NOT NULL,grams INTEGER NOT NULL,amount_paisa INTEGER NOT NULL,cost_paisa INTEGER NOT NULL,created_at TEXT NOT NULL,reason TEXT NOT NULL DEFAULT '',FOREIGN KEY(sale_item_id) REFERENCES sale_items(id))")
        db.execSQL("CREATE TABLE app_settings(key TEXT PRIMARY KEY,value TEXT NOT NULL)")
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

    fun amountToGrams(amountPaisa: Long, ratePaisaPerKg: Long): Int {
        require(amountPaisa > 0 && ratePaisaPerKg > 0)
        return BigDecimal.valueOf(amountPaisa).multiply(BigDecimal.valueOf(1000))
            .divide(BigDecimal.valueOf(ratePaisaPerKg),0,RoundingMode.HALF_UP).intValueExact()
    }

    fun gramsToAmount(grams: Int, ratePaisaPerKg: Long): Long {
        require(grams > 0 && ratePaisaPerKg > 0)
        return moneyForGrams(ratePaisaPerKg,grams)
    }

    fun createSale(customerId: Long?, customerName: String, lines: List<SaleLineInput>, notes: String, discountPaisa: Long = 0, paidPaisa: Long = 0, paymentMethod: String = "CASH"): SaleRecord {
        require(lines.isNotEmpty() && lines.all { it.grams > 0 && it.ratePaisaPerKg > 0 && it.costPaisaPerKg >= 0 })
        val db=writableDatabase
        db.beginTransaction()
        try {
            val gross=lines.sumOf { moneyForGrams(it.ratePaisaPerKg,it.grams) }
            require(discountPaisa in 0 until gross) { "Discount must be lower than the bill subtotal" }
            val total = gross - discountPaisa
            require(paidPaisa in 0..total) { "Paid amount cannot exceed the discounted total" }
            require(paymentMethod in setOf("CASH", "BANK", "EASYPAISA", "JAZZCASH", "OTHER")) { "Unsupported payment method" }
            val outstanding = total - paidPaisa
            val stamp=now()
            val datePart=SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(Date())
            val receipt="BILL-$datePart-${java.util.UUID.randomUUID().toString().take(6)}"
            val saleId=db.insertOrThrow("sales",null,ContentValues().apply {
                put("receipt_no",receipt); if(customerId==null) putNull("customer_id") else put("customer_id",customerId)
                put("customer_name_snapshot",customerName); put("total_paisa",total); put("discount_paisa",discountPaisa); put("paid_paisa",paidPaisa); put("payment_method",paymentMethod); put("created_at",stamp); put("notes",notes)
            })
            lines.forEach { line ->
                db.insertOrThrow("sale_items",null,ContentValues().apply {
                    put("sale_id",saleId); put("product_id",line.productId); put("product_name",line.productName)
                    put("grams",line.grams); put("rate_paisa_per_kg",line.ratePaisaPerKg); put("cost_paisa_per_kg",line.costPaisaPerKg)
                    put("line_total_paisa",moneyForGrams(line.ratePaisaPerKg,line.grams))
                })
            }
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
        readableDatabase.rawQuery("SELECT id,COALESCE(product_id,0),product_name,grams,rate_paisa_per_kg,cost_paisa_per_kg,line_total_paisa,returned_grams FROM sale_items WHERE sale_id=? ORDER BY id",arrayOf(saleId.toString())).use {
            while(it.moveToNext()) rows += SaleLineRecord(it.getLong(0),it.getLong(1),it.getString(2),it.getInt(3),it.getLong(4),it.getLong(5),it.getLong(6),it.getInt(7))
        }
        return rows
    }

    fun addReturn(saleItemId: Long, grams: Int, reason: String) {
        require(grams>0)
        val db=writableDatabase
        db.beginTransaction()
        try {
            val row=db.rawQuery("SELECT grams,returned_grams,rate_paisa_per_kg,cost_paisa_per_kg,s.sale_id,s.customer_id FROM sale_items i JOIN sales s ON s.id=i.sale_id WHERE i.id=?",arrayOf(saleItemId.toString()))
            var original=0; var returned=0; var rate=0L; var cost=0L; var saleId=0L; var customerId:Long?
            row.use { if(!it.moveToFirst()) throw IllegalArgumentException("Sale item not found")
                original=it.getInt(0); returned=it.getInt(1); rate=it.getLong(2); cost=it.getLong(3); saleId=it.getLong(4); customerId=if(it.isNull(5)) null else it.getLong(5)
            }
            require(grams<=original-returned) { "Return quantity exceeds remaining sold quantity" }
            val amount=moneyForGrams(rate,grams); val costAmount=moneyForGrams(cost,grams)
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

    fun setting(key: String, fallback: String): String = readableDatabase.rawQuery("SELECT value FROM app_settings WHERE key=?",arrayOf(key)).use { if(it.moveToFirst()) it.getString(0) else fallback }
    fun setSetting(key: String,value: String) { writableDatabase.insertWithOnConflict("app_settings",null,ContentValues().apply { put("key",key); put("value",value) },SQLiteDatabase.CONFLICT_REPLACE) }
}
