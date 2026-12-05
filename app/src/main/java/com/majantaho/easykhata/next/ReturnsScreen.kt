package com.majantaho.easykhata.next

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.majantaho.easykhata.next.data.SaleLineRecord
import com.majantaho.easykhata.next.data.SaleRecord
import com.majantaho.easykhata.next.domain.usecase.MoneyParser
import com.majantaho.easykhata.next.domain.usecase.SalesService
import java.util.Locale

@Composable
internal fun ReturnsScreen(
    salesRows: List<SaleRecord>,
    sales: SalesService,
    onChanged: () -> Unit,
    onError: (String) -> Unit
) {
    var selected by remember { mutableStateOf<Pair<SaleRecord, SaleLineRecord>?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Sales returns", style = MaterialTheme.typography.headlineSmall) }
        if (salesRows.isEmpty()) item { Text("No sales available for return.") }
        items(salesRows, key = { it.id }) { sale ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(sale.receiptNo, style = MaterialTheme.typography.titleMedium)
                    Text("${sale.customerName} • ${sale.createdAt}")
                    Text("Net bill: Rs ${String.format(Locale.US, "%,.2f", sale.totalPaisa / 100.0)}")
                    if (sale.discountPaisa > 0) {
                        Text("Returns for discounted bills are temporarily disabled until discount allocation is added to the refund calculation.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    val lines = sales.lines(sale.id)
                    lines.forEach { line ->
                        val remaining = line.grams - line.returnedGrams
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(line.productName, style = MaterialTheme.typography.bodyMedium)
                                Text("Sold ${line.grams} g • Returned ${line.returnedGrams} g • Remaining ${remaining} g", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(enabled = remaining > 0 && sale.discountPaisa == 0L, onClick = { selected = sale to line }) { Text("Return") }
                        }
                    }
                }
            }
        }
    }
    selected?.let { pair ->
        ReturnDialog(
            line = pair.second,
            onDismiss = { selected = null },
            onSubmit = { grams, reason ->
                runCatching {
                    sales.recordReturn(pair.second.id, grams, reason)
                    selected = null
                    onChanged()
                }.onFailure { onError(it.message ?: "Could not record return") }
            }
        )
    }
}

@Composable
private fun ReturnDialog(
    line: SaleLineRecord,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    var grams by remember(line.id) { mutableStateOf("") }
    var reason by remember(line.id) { mutableStateOf("") }
    val remaining = line.grams - line.returnedGrams
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Return ${line.productName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remaining eligible quantity: $remaining g")
                OutlinedTextField(
                    value = grams,
                    onValueChange = { grams = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Returned weight (grams)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(grams.toInt(), reason) },
                enabled = grams.toIntOrNull()?.let { it in 1..remaining } == true
            ) { Text("Save return") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
