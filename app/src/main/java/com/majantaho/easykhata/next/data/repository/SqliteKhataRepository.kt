package com.majantaho.easykhata.next.data.repository

import com.majantaho.easykhata.next.data.*
import com.majantaho.easykhata.next.domain.repository.KhataRepository

/** SQLite adapter; this is the only application layer coupled to KhataDatabase. */
class SqliteKhataRepository(private val database: KhataDatabase) : KhataRepository {
    override fun customers() = database.customers()
    override fun addCustomer(name: String, phone: String) = database.addCustomer(name, phone)
    override fun products() = database.products()
    override fun saveProduct(id: Long?, name: String, ratePaisaPerKg: Long, costPaisaPerKg: Long) =
        database.saveProduct(id, name, ratePaisaPerKg, costPaisaPerKg)
    override fun deactivateProduct(id: Long) = database.trash("PRODUCT", id)
    override fun cashbook() = database.cashbook()
    override fun addCashbook(type: String, title: String, category: String, amountPaisa: Long, method: String) = database.addCashbook(type,title,category,amountPaisa,method)
    override fun purchases() = database.purchases()
    override fun addPurchase(supplier: String, productName: String, grams: Int, totalPaisa: Long, paidPaisa: Long, method: String, notes: String) = database.addPurchase(supplier,productName,grams,totalPaisa,paidPaisa,method,notes)
    override fun reminders() = database.reminders()
    override fun addReminder(customerId: Long?, title: String, dueAt: String, notes: String) = database.addReminder(customerId,title,dueAt,notes)
    override fun completeReminder(id: Long) = database.completeReminder(id)
    override fun trash(type: String, id: Long) = database.trash(type,id)
    override fun recycleBin() = database.recycleBin()
    override fun restoreTrash(id: Long) = database.restoreTrash(id)
    override fun addLedger(customerId: Long, title: String, amountPaisa: Long, type: String) =
        database.addLedger(customerId, title, amountPaisa, type)
    override fun ledger(customerId: Long) = database.ledger(customerId)
    override fun createSale(customerId: Long?, customerName: String, lines: List<SaleLineInput>, notes: String, discountPaisa: Long, paidPaisa: Long, paymentMethod: String, paymentParts: List<PaymentPart>) =
        database.createSale(customerId, customerName, lines, notes, discountPaisa, paidPaisa, paymentMethod, paymentParts)
    override fun sales() = database.sales()
    override fun saleLines(saleId: Long) = database.saleLines(saleId)
    override fun addReturn(saleItemId: Long, grams: Int, reason: String) = database.addReturn(saleItemId, grams, reason)
    override fun settleBalance(customerId: Long, amountPaisa: Long, method: String) = database.settleBalance(customerId, amountPaisa, method)
    override fun reversePayment(paymentId: Long, reason: String) = database.reversePayment(paymentId, reason)
    override fun paymentsForCustomer(customerId: Long) = database.paymentsForCustomer(customerId)
    override fun amountToGrams(amountPaisa: Long, ratePaisaPerKg: Long) = database.amountToGrams(amountPaisa, ratePaisaPerKg)
    override fun gramsToAmount(grams: Int, ratePaisaPerKg: Long) = database.gramsToAmount(grams, ratePaisaPerKg)
    override fun report(month: String) = database.report(month)
    override fun setting(key: String, fallback: String) = database.setting(key, fallback)
    override fun setSetting(key: String, value: String) = database.setSetting(key, value)
}
