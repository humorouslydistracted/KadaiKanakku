package com.kadaikanakku.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AdminLedgerSection(vm: LedgerViewModel) {
    val orders by vm.filteredOrders.collectAsState()
    val summary by vm.summary.collectAsState()
    val filters by vm.filterState.collectAsState()
    val paymentMethods by vm.paymentMethods.collectAsState()
    var filtersExpanded by remember { mutableStateOf(false) }
    var selectedOrder by remember { mutableStateOf<OrderWithItems?>(null) }
    var pendingDeleteOrderId by remember { mutableStateOf<Long?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Ledger", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(12.dp))

        AdminFilterCard(
            expanded = filtersExpanded,
            onExpandedChange = { filtersExpanded = it },
        ) {
            AdminDateFilterControls(
                filter = filters.dateFilter,
                onDateModeChange = vm::setDateMode,
                onSingleDateChange = vm::setSingleDate,
                onFromDateChange = vm::setFromDate,
                onToDateChange = vm::setToDate,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = filters.billTypes.contains(BillType.TABLE),
                        onClick = { vm.toggleBillType(BillType.TABLE) },
                        label = { Text("Table") },
                    )
                    FilterChip(
                        selected = filters.billTypes.contains(BillType.COUNTER),
                        onClick = { vm.toggleBillType(BillType.COUNTER) },
                        label = { Text("Counter") },
                    )
                }
                LedgerPaymentModeDropdown(
                    selectedModes = filters.paymentModes,
                    methods = paymentMethods.map { it.label },
                    onToggleMode = vm::togglePaymentMode,
                    onClear = vm::clearPaymentModes,
                    modifier = Modifier.weight(1.15f),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AdminDateSummary(
            filter = filters.dateFilter,
            countLabel = "${summary.totalOrders} orders",
            totalLabel = "₹${"%.2f".format(summary.totalFinalAmount)}",
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Total Orders: ${summary.totalOrders}", style = MaterialTheme.typography.titleMedium)
                LedgerTotalLine("Item Total", summary.totalItemAmount)
                if (summary.totalDiscount > 0) LedgerTotalLine("Discount", -summary.totalDiscount)
                if (summary.totalCgst > 0) LedgerTotalLine("CGST", summary.totalCgst)
                if (summary.totalSgst > 0) LedgerTotalLine("SGST", summary.totalSgst)
                if (summary.totalParcel > 0) LedgerTotalLine("Parcel", summary.totalParcel)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "₹${"%.2f".format(summary.totalFinalAmount)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Olive,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (orders.isEmpty()) {
            EmptyAdminState("No orders found for the selected filters")
        } else {
            LazyColumn {
                items(orders, key = { it.order.id }) { owi ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        onClick = { selectedOrder = owi },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(owi.order.tableName, fontWeight = FontWeight.Bold)
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            if (owi.order.billType == BillType.TABLE) "Table" else "Counter",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Text(owi.order.orderNumber, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${owi.items.size} items • ${formatAdminDateTime(owi.order.completedAt ?: owi.order.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (owi.order.paymentMode.isNotBlank()) {
                                    Text(
                                        "Payment: ${owi.order.paymentMode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                "₹${"%.2f".format(if (owi.order.finalTotal > 0) owi.order.finalTotal else owi.order.totalAmount)}",
                                fontWeight = FontWeight.Bold,
                            )
                            if (pendingDeleteOrderId == owi.order.id) {
                                IconButton(onClick = {
                                    vm.deleteOrder(owi.order)
                                    pendingDeleteOrderId = null
                                }) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Olive)
                                }
                                IconButton(onClick = { pendingDeleteOrderId = null }) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                }
                            } else {
                                IconButton(onClick = { pendingDeleteOrderId = owi.order.id }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedOrder?.let { owi ->
        AlertDialog(
            onDismissRequest = { selectedOrder = null },
            title = { Text(owi.order.orderNumber) },
            text = {
                Column {
                    Text("${if (owi.order.billType == BillType.TABLE) "Table" else "Counter"}: ${owi.order.tableName}")
                    Text("Date: ${formatAdminDateTime(owi.order.completedAt ?: owi.order.createdAt)}")
                    if (owi.order.paymentMode.isNotBlank()) {
                        Text("Payment: ${owi.order.paymentMode}")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    owi.items.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(item.menuItemName, modifier = Modifier.weight(1f))
                            Text("x${item.quantity}")
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("₹${"%.2f".format(item.lineTotal)}")
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    LedgerTotalLine("Item Total", owi.order.totalAmount)
                    if (owi.order.discountAmount > 0) LedgerTotalLine("Discount", -owi.order.discountAmount)
                    if (owi.order.cgstAmount > 0) LedgerTotalLine("CGST", owi.order.cgstAmount)
                    if (owi.order.sgstAmount > 0) LedgerTotalLine("SGST", owi.order.sgstAmount)
                    if (owi.order.parcelChargeAmount > 0) LedgerTotalLine("Parcel", owi.order.parcelChargeAmount)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        "Total: ₹${"%.2f".format(if (owi.order.finalTotal > 0) owi.order.finalTotal else owi.order.totalAmount)}",
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedOrder = null }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun LedgerTotalLine(label: String, amount: Double) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text("₹${"%.2f".format(amount)}")
    }
}

@Composable
private fun LedgerPaymentModeDropdown(
    selectedModes: Set<String>,
    methods: List<String>,
    onToggleMode: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when {
        selectedModes.isEmpty() -> "All"
        else -> "${selectedModes.size} selected"
    }

    Column(modifier = modifier) {
        Text(
            "Payment mode",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
        FilterChip(
            selected = selectedModes.isNotEmpty(),
            onClick = { expanded = true },
            label = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null,
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            shape = RoundedCornerShape(8.dp),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .heightIn(max = 320.dp),
        ) {
            methods.forEach { method ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selectedModes.contains(method),
                                onCheckedChange = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(method)
                        }
                    },
                    onClick = { onToggleMode(method) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = {
                    Text(
                        "Clear",
                        color = if (selectedModes.isEmpty()) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                },
                onClick = {
                    onClear()
                    expanded = false
                },
                enabled = selectedModes.isNotEmpty(),
            )
        }
    }
}
