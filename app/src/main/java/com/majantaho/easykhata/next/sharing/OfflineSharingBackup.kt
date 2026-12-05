package com.majantaho.easykhata.next.sharing

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.majantaho.easykhata.next.data.*
import java.io.*
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import android.graphics.Paint
import android.graphics.pdf.PdfDocument

/** Offline PDF sharing and integrity-checked local backups. Customer documents never expose cost or margin. */
object OfflineSharingBackup {
    private const val PREFS = "offline_backup_preferences"
    private const val TREE_URI = "backup_tree_uri"
    private const val DB_NAME = "easykhata_next_local.db"

    fun saveBackupFolder(context: Context, uri: Uri) {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(TREE_URI, uri.toString()).apply()
    }
    fun backupFolder(context: Context): Uri? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(TREE_URI, null)?.let(Uri::parse)

    fun createBackup(context: Context, databaseFile: File): File {
        require(databaseFile.exists()) { "Local database does not exist yet" }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
        val output = File(context.cacheDir, "EasyKhata-Backup-$stamp.ekbackup")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(output))).use { zip ->
            zip.putNextEntry(ZipEntry("database/$DB_NAME"))
            FileInputStream(databaseFile).use { it.copyTo(zip) }; zip.closeEntry()
            val manifest = "format=easykhata-next-backup\nversion=1\ncreated=$stamp\ndatabase=$DB_NAME\nsha256=${sha256(databaseFile)}\n"
            zip.putNextEntry(ZipEntry("manifest.properties")); zip.write(manifest.toByteArray(Charsets.UTF_8)); zip.closeEntry()
        }
        return output
    }

    fun copyBackupToFolder(context: Context, backup: File, treeUri: Uri): String {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: error("Backup folder permission is unavailable")
        require(root.canWrite()) { "Selected backup folder is not writable" }
        val appFolder = root.findFile("EasyKhata Next")?.takeIf { it.isDirectory } ?: root.createDirectory("EasyKhata Next") ?: error("Cannot create EasyKhata Next folder")
        val folder = appFolder.findFile("Backups")?.takeIf { it.isDirectory } ?: appFolder.createDirectory("Backups") ?: error("Cannot create Backups folder")
        val target = folder.createFile("application/octet-stream", backup.name) ?: error("Cannot create backup file")
        context.contentResolver.openOutputStream(target.uri, "w")!!.use { out -> backup.inputStream().use { it.copyTo(out) } }
        folder.listFiles().filter { it.isFile && it.name?.endsWith(".ekbackup") == true }
            .sortedByDescending { it.lastModified() }.drop(8).forEach { it.delete() }
        return target.name ?: backup.name
    }

    fun validateAndExtractBackup(context: Context, archiveUri: Uri): File {
        val staged = File(context.cacheDir, "restore-$DB_NAME")
        var manifest = ""; var found = false; var extractedBytes = 0L
        ZipInputStream(BufferedInputStream(context.contentResolver.openInputStream(archiveUri)!!)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when (entry.name) {
                    "manifest.properties" -> manifest = zip.readBytes().toString(Charsets.UTF_8)
                    "database/$DB_NAME" -> {
                        FileOutputStream(staged).use { out ->
                            val buffer = ByteArray(8192)
                            while (true) { val count = zip.read(buffer); if (count < 0) break; extractedBytes += count; require(extractedBytes <= 200L * 1024L * 1024L) { "Backup database exceeds the 200 MB safety limit" }; out.write(buffer, 0, count) }
                        }
                        found = true
                    }
                }
                zip.closeEntry()
            }
        }
        require(found && manifest.contains("format=easykhata-next-backup") && manifest.contains("version=1")) { "Unsupported backup archive" }
        val expected = Regex("(?m)^sha256=([a-fA-F0-9]{64})$").find(manifest)?.groupValues?.get(1) ?: error("Backup checksum is missing")
        require(sha256(staged).equals(expected, true)) { "Backup integrity check failed" }
        val integrity = SQLiteDatabase.openDatabase(staged.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA integrity_check", null).use { cursor -> cursor.moveToFirst() && cursor.getString(0) == "ok" }
        }
        require(integrity) { "The backup database failed SQLite integrity validation" }
        return staged
    }

    fun replaceDatabase(databaseFile: File, stagedDatabase: File) {
        require(stagedDatabase.exists() && stagedDatabase.length() > 0) { "Restored database is empty" }
        val safety = File(databaseFile.parentFile, "$DB_NAME.pre-restore")
        if (databaseFile.exists()) databaseFile.copyTo(safety, overwrite = true)
        File(databaseFile.parentFile, "$DB_NAME-wal").delete()
        File(databaseFile.parentFile, "$DB_NAME-shm").delete()
        stagedDatabase.copyTo(databaseFile, overwrite = true)
    }

    fun createCustomerStatement(context: Context, customer: CustomerRecord, entries: List<LedgerRecord>, businessName: String): File {
        val lines = mutableListOf(businessName.ifBlank { "Easy Khata" }, "CUSTOMER ACCOUNT STATEMENT",
            "Customer: ${customer.name}", "Phone: ${customer.phone}", "Current balance: ${rupees(customer.balancePaisa)}",
            "Generated: ${Date()}", "", "DATE | DESCRIPTION | TYPE | AMOUNT")
        entries.forEach { lines += "${it.createdAt} | ${it.title} | ${it.type} | ${rupees(it.amountPaisa)}" }
        lines += ""; lines += "Offline point-in-time statement. This is not a live account URL."
        return writePdf(context, "Statement-${safe(customer.name)}", lines)
    }

    fun createReceipt(context: Context, sale: SaleRecord, items: List<SaleLineRecord>, businessName: String, documentTitle: String = "SALES RECEIPT", businessPhone: String = ""): File {
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; isFakeBoldText = true }
        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; isFakeBoldText = true }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = android.graphics.Color.DKGRAY }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1f; color = android.graphics.Color.LTGRAY }
        var y = 52f
        canvas.drawText(businessName.ifBlank { "Easy Khata" }.take(42), 36f, y, title); y += 26f
        if (businessPhone.isNotBlank()) { canvas.drawText(businessPhone.take(36), 36f, y, muted); y += 18f }
        canvas.drawText(documentTitle.take(32), 36f, y, heading); y += 24f
        canvas.drawLine(36f, y, 559f, y, rule); y += 22f
        canvas.drawText("Receipt No: ${sale.receiptNo}", 36f, y, body)
        canvas.drawText("Date: ${sale.createdAt.take(24)}", 330f, y, body); y += 20f
        canvas.drawText("Customer: ${sale.customerName.take(48)}", 36f, y, body); y += 24f
        canvas.drawLine(36f, y, 559f, y, rule); y += 20f
        canvas.drawText("ITEM", 36f, y, heading)
        canvas.drawText("WEIGHT", 330f, y, heading)
        canvas.drawText("AMOUNT", 470f, y, heading); y += 18f
        items.forEach { item ->
            val name = item.productName.take(38)
            canvas.drawText(name, 36f, y, body)
            canvas.drawText("${item.grams} g", 330f, y, body)
            canvas.drawText(rupees(item.totalPaisa), 470f, y, body)
            y += 19f
        }
        y += 6f
        canvas.drawLine(36f, y, 559f, y, rule); y += 22f
        val subtotal = items.sumOf { it.totalPaisa }
        val totals = listOf(
            "SUBTOTAL" to subtotal,
            "DISCOUNT" to sale.discountPaisa,
            "TOTAL" to sale.totalPaisa,
            "RECEIVED" to sale.paidPaisa,
            "BALANCE DUE" to (sale.totalPaisa - sale.paidPaisa).coerceAtLeast(0L)
        )
        totals.forEachIndexed { index, pair ->
            val paint = if (index == 2 || index == 4) heading else body
            canvas.drawText(pair.first, 340f, y, paint)
            canvas.drawText(rupees(pair.second), 470f, y, paint)
            y += 21f
        }
        y += 16f
        canvas.drawLine(36f, y, 559f, y, rule); y += 22f
        canvas.drawText("Thank you for your business", 36f, y, muted)
        pdf.finishPage(page)
        val file = File(context.cacheDir, "${safe(documentTitle)}-${safe(sale.receiptNo)}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    private fun writePdf(context: Context, name: String, lines: List<String>): File {
        val pdf = PdfDocument()
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; isFakeBoldText = true }
        var pageNo = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
        var canvas = page.canvas; var y = 48f
        lines.forEachIndexed { index, line ->
            if (y > 800f) { pdf.finishPage(page); pageNo++; page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create()); canvas = page.canvas; y = 48f }
            val p = if (index < 2) heading else body
            line.chunked(92).forEach { canvas.drawText(it, 36f, y, p); y += if (p === heading) 26f else 17f }
        }
        pdf.finishPage(page)
        val file = File(context.cacheDir, "$name.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }; pdf.close()
        return file
    }

    fun sharePdf(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply { type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        context.startActivity(Intent.createChooser(send, title))
    }
    fun shareStatementText(context: Context, customer: CustomerRecord, entries: List<LedgerRecord>) {
        val text = buildString {
            appendLine("Customer account: ${customer.name}"); appendLine("Balance: ${rupees(customer.balancePaisa)}")
            appendLine("Generated: ${Date()}")
            entries.forEach { appendLine("${it.createdAt} | ${it.title} | ${it.type} | ${rupees(it.amountPaisa)}") }
            appendLine("Offline snapshot; not a live account link.")
        }
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        context.startActivity(Intent.createChooser(send, "Share customer statement"))
    }
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buffer = ByteArray(8192); while (true) { val n=input.read(buffer); if(n<0) break; digest.update(buffer,0,n) } }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    private fun safe(value: String) = value.replace(Regex("[^A-Za-z0-9_-]"), "_").take(48)
    private fun rupees(paisa: Long) = "Rs " + String.format(Locale.US, "%,.2f", paisa / 100.0)
}
