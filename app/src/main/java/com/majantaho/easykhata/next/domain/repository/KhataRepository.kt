package com.majantaho.easykhata.next.domain.repository

import com.majantaho.easykhata.next.data.*

/** Persistence contract consumed by application services, not by Android UI. */
interface KhataRepository {
    fun customers(): List<CustomerRecord>
    fun addCustomer(name: String, phone: String): Long
    fun products(): List<ProductRecord>
    fun saveProduct(id: Long?, name: String, ratePaisaPerKg: Long, costPaisaPerKg: Long)
    fun deactivateProduct(id: Long)
    fun addLedger(customerId: Long, title: String, amountPaisa: Long, type: String)
    fun ledger(customerId: Long): List<LedgerRecord>
    fun createSale(customerId: Long?, customerName: String, lines: List<SaleLineInput>, notes: String, discountPaisa: Long = 0, paidPaisa: Long = 0, paymentMethod: String = "CASH", paymentParts: List<PaymentPart> = emptyList()): SaleRecord
    fun sales(): List<SaleRecord>
    fun saleLines(saleId: Long): List<SaleLineRecord>
    fun settleBalance(customerId: Long, amountPaisa: Long, method: String)
    fun reversePayment(paymentId: Long, reason: String)
    fun paymentsForCustomer(customerId: Long): List<PaymentRecord>
    fun addReturn(saleItemId: Long, grams: Int, reason: String)
    fun amountToGrams(amountPaisa: Long, ratePaisaPerKg: Long): Int
    fun gramsToAmount(grams: Int, ratePaisaPerKg: Long): Long
    fun report(month: String): MonthlyReport
    fun setting(key: String, fallback: String): String
    fun setSetting(key: String, value: String)
}
