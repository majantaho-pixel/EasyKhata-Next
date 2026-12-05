package com.majantaho.easykhata.next.domain.usecase

import com.majantaho.easykhata.next.data.*
import com.majantaho.easykhata.next.domain.repository.KhataRepository
import java.math.BigDecimal
import java.math.RoundingMode

/** Central application rules. All money crossing this layer is integer paisa. */
class CustomerService(private val repository: KhataRepository) {
    fun list(): List<CustomerRecord> = repository.customers()
    fun create(name: String, phone: String = ""): Long {
        require(name.isNotBlank()) { "Customer name is required" }
        require(name.trim().length <= 120) { "Customer name is too long" }
        require(phone.length <= 32) { "Phone number is too long" }
        return repository.addCustomer(name.trim(), phone.trim())
    }
}

class LedgerService(private val repository: KhataRepository) {
    fun history(customerId: Long): List<LedgerRecord> {
        require(customerId > 0)
        return repository.ledger(customerId)
    }
    /** Positive balance means the customer owes the business. */
    fun recordGiven(customerId: Long, title: String, amountPaisa: Long) =
        repository.addLedger(customerId, title.ifBlank { "Amount given" }, amountPaisa, "GAVE")
    fun recordReceived(customerId: Long, title: String, amountPaisa: Long) =
        repository.addLedger(customerId, title.ifBlank { "Amount received" }, amountPaisa, "RECEIVED")
    fun settleBalance(customerId: Long, amountPaisa: Long, method: String) = repository.settleBalance(customerId, amountPaisa, method)
    fun paymentHistory(customerId: Long): List<PaymentRecord> = repository.paymentsForCustomer(customerId)
    fun reversePayment(paymentId: Long, reason: String) = repository.reversePayment(paymentId, reason)
}

class ProductService(private val repository: KhataRepository) {
    fun list(): List<ProductRecord> = repository.products()
    fun save(id: Long? = null, name: String, sellingRatePaisaPerKg: Long, privateCostPaisaPerKg: Long) {
        require(name.isNotBlank()) { "Product name is required" }
        require(sellingRatePaisaPerKg > 0) { "Selling rate must be greater than zero" }
        require(privateCostPaisaPerKg >= 0) { "Purchase cost cannot be negative" }
        repository.saveProduct(id, name.trim(), sellingRatePaisaPerKg, privateCostPaisaPerKg)
    }
    fun archive(productId: Long) {
        require(productId > 0)
        repository.deactivateProduct(productId)
    }
}

/**
 * Exact sale quantity conversions. Amounts and rates are integer paisa;
 * grams are rounded HALF_UP to the nearest whole gram.
 */
object SaleQuantityCalculator {
    fun amountToGrams(amountPaisa: Long, ratePaisaPerKg: Long): Int {
        require(amountPaisa > 0 && ratePaisaPerKg > 0) { "Amount and rate must be positive" }
        return BigDecimal.valueOf(amountPaisa).multiply(BigDecimal.valueOf(1000))
            .divide(BigDecimal.valueOf(ratePaisaPerKg), 0, RoundingMode.HALF_UP).intValueExact()
    }

    fun gramsToAmount(grams: Int, ratePaisaPerKg: Long): Long {
        require(grams > 0 && ratePaisaPerKg > 0) { "Weight and rate must be positive" }
        return BigDecimal.valueOf(ratePaisaPerKg).multiply(BigDecimal.valueOf(grams.toLong()))
            .divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP).longValueExact()
    }
}

enum class SaleQuantityMode { WEIGHT_GRAMS, AMOUNT_PAISA }
data class SaleLineRequest(val productId: Long, val quantityMode: SaleQuantityMode, val quantity: Long)
data class SaleRequest(
    val customerId: Long?,
    val walkInCustomerName: String = "Walk-in customer",
    val lines: List<SaleLineRequest>,
    val notes: String = "",
    val discountPaisa: Long = 0,
    val paidPaisa: Long = 0,
    val paymentMethod: String = "CASH",
    val paymentParts: List<PaymentPart> = emptyList()
)
data class SaleResult(val sale: SaleRecord, val lines: List<SaleLineRecord>, val amountPaisa: Long)

class SalesService(private val repository: KhataRepository) {
    fun create(request: SaleRequest): SaleResult {
        require(request.lines.isNotEmpty()) { "At least one sale item is required" }
        require(request.lines.size <= 100) { "A sale cannot contain more than 100 lines" }
        val productsById = repository.products().associateBy { it.id }
        val saleLines = request.lines.map { line ->
            require(line.productId > 0) { "Invalid product" }
            val product = productsById[line.productId]
                ?: throw IllegalArgumentException("A selected product is no longer available")
            val grams = when (line.quantityMode) {
                SaleQuantityMode.WEIGHT_GRAMS -> {
                    require(line.quantity in 1..2_000_000) { "Weight must be between 1g and 2,000,000g" }
                    line.quantity.toInt()
                }
                SaleQuantityMode.AMOUNT_PAISA -> {
                    require(line.quantity > 0) { "Sale amount must be greater than zero" }
                    repository.amountToGrams(line.quantity, product.ratePaisaPerKg)
                }
            }
            require(grams > 0) { "Entered amount is too small to calculate a saleable weight" }
            SaleLineInput(product.id, product.name, grams, product.ratePaisaPerKg, product.costPaisaPerKg, if (line.quantityMode == SaleQuantityMode.AMOUNT_PAISA) line.quantity else null)
        }
        val customer = request.customerId?.let { id ->
            repository.customers().firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("Selected customer does not exist")
        }
        val name = customer?.name ?: request.walkInCustomerName.ifBlank { "Walk-in customer" }
        val sale = repository.createSale(request.customerId, name, saleLines, request.notes.trim(), request.discountPaisa, request.paidPaisa, request.paymentMethod, request.paymentParts)
        return SaleResult(sale, repository.saleLines(sale.id), sale.totalPaisa)
    }

    fun list(): List<SaleRecord> = repository.sales()
    fun lines(saleId: Long): List<SaleLineRecord> {
        require(saleId > 0)
        return repository.saleLines(saleId)
    }
    fun paymentHistory(customerId: Long): List<PaymentRecord> = repository.paymentsForCustomer(customerId)
    fun reversePayment(paymentId: Long, reason: String) = repository.reversePayment(paymentId, reason)
    fun recordReturn(saleItemId: Long, grams: Int, reason: String = "") {
        require(saleItemId > 0 && grams > 0)
        repository.addReturn(saleItemId, grams, reason.trim())
    }
    fun calculateAmount(grams: Int, ratePaisaPerKg: Long) = repository.gramsToAmount(grams, ratePaisaPerKg)
    fun calculateWeight(amountPaisa: Long, ratePaisaPerKg: Long) = repository.amountToGrams(amountPaisa, ratePaisaPerKg)
}

class BusinessToolsService(private val repository: KhataRepository) {
    fun cashbook() = repository.cashbook()
    fun addCashbook(type: String, title: String, category: String, amountPaisa: Long, method: String) = repository.addCashbook(type,title,category,amountPaisa,method)
    fun purchases() = repository.purchases()
    fun addPurchase(supplier: String, productName: String, grams: Int, totalPaisa: Long, paidPaisa: Long, method: String, notes: String) = repository.addPurchase(supplier,productName,grams,totalPaisa,paidPaisa,method,notes)
    fun reminders() = repository.reminders()
    fun addReminder(customerId: Long?, title: String, dueAt: String, notes: String) = repository.addReminder(customerId,title,dueAt,notes)
    fun completeReminder(id: Long) = repository.completeReminder(id)
    fun trash(type: String, id: Long) = repository.trash(type,id)
    fun recycleBin() = repository.recycleBin()
    fun restore(id: Long) = repository.restoreTrash(id)
}

class ReportService(private val repository: KhataRepository) {
    fun monthly(month: String): MonthlyReport {
        require(Regex("^\\d{4}-(0[1-9]|1[0-2])$").matches(month)) { "Month must use YYYY-MM format" }
        return repository.report(month)
    }
}

class SettingsService(private val repository: KhataRepository) {
    fun get(key: String, fallback: String = ""): String {
        require(key.isNotBlank())
        return repository.setting(key, fallback)
    }
    fun put(key: String, value: String) {
        require(key.isNotBlank())
        repository.setSetting(key, value)
    }
}

/** Parse rupees without floating-point arithmetic. */
object MoneyParser {
    fun rupeesToPaisa(value: String): Long {
        val amount = BigDecimal(value.trim())
        require(amount >= BigDecimal.ZERO) { "Amount cannot be negative" }
        return amount.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
    }
    fun paisaToRupees(amountPaisa: Long): String {
        require(amountPaisa >= 0)
        return BigDecimal.valueOf(amountPaisa, 2).setScale(2, RoundingMode.UNNECESSARY).toPlainString()
    }
}
