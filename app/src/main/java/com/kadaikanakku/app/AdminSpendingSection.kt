package com.kadaikanakku.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions

@Composable
fun AdminSpendingSection(vm: SpendingViewModel) {
    val spends by vm.filteredSpends.collectAsState()
    val totalSpent by vm.totalSpent.collectAsState()
    val filters by vm.dateFilter.collectAsState()
    var filtersExpanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSpend by remember { mutableStateOf<ShopSpend?>(null) }
    var spendName by remember { mutableStateOf("") }
    var spendAmount by remember { mutableStateOf("") }
    var spendDate by remember { mutableStateOf("") }
    var pendingDeleteSpendId by remember { mutableStateOf<Long?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Shop Spending", style = MaterialTheme.typography.titleLarge)
            Button(onClick = {
                editingSpend = null
                spendName = ""
                spendAmount = ""
                spendDate = ""
                showAddDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(" Add Spend")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AdminFilterCard(
            expanded = filtersExpanded,
            onExpandedChange = { filtersExpanded = it },
        ) {
            AdminDateFilterControls(
                filter = filters,
                onDateModeChange = vm::setDateMode,
                onSingleDateChange = vm::setSingleDate,
                onFromDateChange = vm::setFromDate,
                onToDateChange = vm::setToDate,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        AdminDateSummary(
            filter = filters,
            countLabel = "${spends.size} entries",
            totalLabel = "₹${"%.2f".format(totalSpent)}",
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Total Spent: ₹${"%.2f".format(totalSpent)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (spends.isEmpty()) {
            EmptyAdminState("No spending entries found for the selected dates")
        } else {
            LazyColumn {
                items(spends, key = { it.id }) { spend ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        onClick = {
                            editingSpend = spend
                            spendName = spend.itemName
                            spendAmount = spend.amount.toString()
                            spendDate = spend.date
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spend.itemName, fontWeight = FontWeight.Medium)
                                Text(
                                    spend.date,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text("₹${"%.2f".format(spend.amount)}", fontWeight = FontWeight.Bold)
                            IconButton(onClick = {
                                editingSpend = spend
                                spendName = spend.itemName
                                spendAmount = spend.amount.toString()
                                spendDate = spend.date
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            if (pendingDeleteSpendId == spend.id) {
                                IconButton(onClick = {
                                    vm.deleteSpend(spend)
                                    pendingDeleteSpendId = null
                                }) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Olive)
                                }
                                IconButton(onClick = { pendingDeleteSpendId = null }) {
                                    Icon(Icons.Default.Close, contentDescription = null)
                                }
                            } else {
                                IconButton(onClick = { pendingDeleteSpendId = spend.id }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        SpendEditorDialog(
            title = "Add Spend",
            itemName = spendName,
            amount = spendAmount,
            date = spendDate,
            confirmLabel = "Add",
            onItemNameChange = { spendName = sanitizeAdminInput(it, 50) },
            onAmountChange = { spendAmount = it },
            onDateChange = { spendDate = it },
            onDismiss = { showAddDialog = false },
            onConfirm = {
                val amount = spendAmount.toDoubleOrNull()
                if (spendName.isNotBlank() && amount != null) {
                    vm.addSpend(spendName, amount, spendDate.ifBlank { null })
                    spendName = ""
                    spendAmount = ""
                    spendDate = ""
                    showAddDialog = false
                }
            },
        )
    }

    editingSpend?.let { spend ->
        SpendEditorDialog(
            title = "Edit Spend",
            itemName = spendName,
            amount = spendAmount,
            date = spendDate,
            confirmLabel = "Save",
            onItemNameChange = { spendName = sanitizeAdminInput(it, 50) },
            onAmountChange = { spendAmount = it },
            onDateChange = { spendDate = it },
            onDismiss = { editingSpend = null },
            onConfirm = {
                val amount = spendAmount.toDoubleOrNull()
                if (spendName.isNotBlank() && amount != null && spendDate.isNotBlank()) {
                    vm.updateSpend(spend.copy(itemName = spendName, amount = amount, date = spendDate))
                    editingSpend = null
                }
            },
        )
    }
}

@Composable
private fun SpendEditorDialog(
    title: String,
    itemName: String,
    amount: String,
    date: String,
    confirmLabel: String,
    onItemNameChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = itemName,
                    onValueChange = onItemNameChange,
                    label = { Text("Item Name") },
                    singleLine = true,
                    colors = makuluOutlinedTextFieldColors(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = onAmountChange,
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = makuluOutlinedTextFieldColors(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null)
                    Spacer(modifier = Modifier.height(0.dp))
                    Text(if (date.isBlank()) "Select date" else date)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )

    if (showDatePicker) {
        MakuluDatePicker(
            onDateSelected = onDateChange,
            onDismiss = { showDatePicker = false },
        )
    }
}
