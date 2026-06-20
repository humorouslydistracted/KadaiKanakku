package com.kadaikanakku.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OrderScreen(
    viewModel: BillingViewModel = hiltViewModel(),
    onPrintReceipt: (Long) -> Unit = {},
    onPrintKitchenOrder: (Long) -> Unit = {},
) {
    val settings by viewModel.settings.collectAsState()
    val tables by viewModel.tables.collectAsState()
    val selectedTable by viewModel.selectedTable.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val availableItems by viewModel.availableItems.collectAsState()
    val topPickedItems by viewModel.topPickedItems.collectAsState()
    val lines by viewModel.lines.collectAsState()
    val paymentMethods by viewModel.paymentMethods.collectAsState()
    val paymentMode by viewModel.paymentMode.collectAsState()
    val parcelEnabled by viewModel.parcelEnabled.collectAsState()
    val parcelChargeValue by viewModel.parcelChargeValue.collectAsState()
    val manualDiscountEnabled by viewModel.manualDiscountEnabled.collectAsState()
    val manualDiscountValue by viewModel.manualDiscountValue.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val orderStatus by viewModel.orderStatus.collectAsState()
    val orderId by viewModel.orderId.collectAsState()
    val receiptFields by viewModel.receiptFields.collectAsState()
    val receiptPreviewSettings by viewModel.receiptPreviewSettings.collectAsState()

    var showBillSheet by remember { mutableStateOf(false) }
    var showOrderReceiptConfirm by remember { mutableStateOf(false) }
    var showKitchenReceiptConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var expandedCategory by remember { mutableStateOf<Long?>(null) }
    var searchText by remember { mutableStateOf("") }
    var listViewMode by remember { mutableStateOf("categories") }
    var sortMode by remember { mutableStateOf("az") }
    var sectionOrderMode by remember { mutableStateOf("items_first") }

    LaunchedEffect(Unit) {
        viewModel.refreshSettings()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (settings.useTables && selectedTable != null) {
            TableSelector(
                tables = tables,
                selectedTable = selectedTable,
                onSelect = { viewModel.selectTable(it.table) }
            )
        } else {
            if (!settings.useTables) {
                CounterHeader()
            }
        }

        if (settings.useTables && selectedTable == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BillingEmptyState(
                        title = "Select a table to start",
                        subtitle = "Tap a table below. Active bills keep their color and drafts are protected."
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    TableSelector(
                        tables = tables,
                        selectedTable = selectedTable,
                        onSelect = { viewModel.selectTable(it.table) }
                    )
                }
            }
        } else {
            val filteredItems = availableItems.filter { it.name.contains(searchText, ignoreCase = true) }
            val sortedItems = if (sortMode == "az") filteredItems.sortedBy { it.name.lowercase() } else filteredItems.sortedByDescending { it.name.lowercase() }
            val uncategorizedItems = sortedItems.filter { it.categoryId == null }
            val categorizedSections = categories
                .sortedBy { it.name.lowercase() }
                .let { if (sortMode == "az") it else it.reversed() }
                .mapNotNull { category ->
                    val itemsInCategory = sortedItems.filter { it.categoryId == category.id }
                    if (itemsInCategory.isEmpty()) null else category to itemsInCategory
                }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (availableItems.isEmpty()) {
                    item("empty_menu") {
                        BillingEmptyState(
                            title = "No menu items available yet",
                            subtitle = "Open Admin and add categories and items before taking bills."
                        )
                    }
                } else {
                    item("view_controls") {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = true,
                                onClick = {
                                    listViewMode = if (listViewMode == "categories") "list" else "categories"
                                },
                                label = { Text(if (listViewMode == "categories") "View: Categories" else "View: List") }
                            )
                            FilterChip(
                                selected = true,
                                onClick = {
                                    sortMode = if (sortMode == "az") "za" else "az"
                                },
                                label = { Text(if (sortMode == "az") "Sort: A-Z" else "Sort: Z-A") }
                            )
                            if (listViewMode == "categories") {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        sectionOrderMode = if (sectionOrderMode == "items_first") "categories_first" else "items_first"
                                    },
                                    label = { Text(if (sectionOrderMode == "items_first") "Items first" else "Categories first") }
                                )
                            }
                        }
                    }
                    item("search") {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchText.isNotBlank()) {
                                    IconButton(onClick = { searchText = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = null)
                                    }
                                }
                            },
                            label = { Text("Search items") },
                            singleLine = true
                        )
                    }
                    if (listViewMode == "list") {
                        item("all_items_label") {
                            Text("All Items", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                        }
                        items(sortedItems, key = { it.id }) { item ->
                            MenuItemRow(
                                item = item,
                                quantity = lines.filter { it.menuItemId == item.id && it.customLineAmount == null }.sumOf { it.quantity },
                                onAdd = { viewModel.addItem(item) },
                                onRemove = { decreaseMenuItem(viewModel, lines, item) }
                            )
                        }
                    } else {
                        val showItemsFirst = sectionOrderMode == "items_first"
                        if (showItemsFirst && uncategorizedItems.isNotEmpty()) {
                            items(uncategorizedItems, key = { "standalone_top_${it.id}" }) { item ->
                                MenuItemRow(
                                    item = item,
                                    quantity = lines.filter { it.menuItemId == item.id && it.customLineAmount == null }.sumOf { it.quantity },
                                    onAdd = { viewModel.addItem(item) },
                                    onRemove = { decreaseMenuItem(viewModel, lines, item) }
                                )
                            }
                            if (categorizedSections.isNotEmpty()) {
                                item("category_gap_top") {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                        }
                        categorizedSections.forEach { (category, itemsInCategory) ->
                            item("cat_${category.id}") {
                                CategoryHeader(
                                    category = category,
                                    isExpanded = expandedCategory == category.id,
                                    itemCount = itemsInCategory.size,
                                    onClick = {
                                        expandedCategory = if (expandedCategory == category.id) null else category.id
                                    }
                                )
                            }
                            if (expandedCategory == category.id) {
                                items(itemsInCategory, key = { it.id }) { item ->
                                    MenuItemRow(
                                        item = item,
                                        quantity = lines.filter { it.menuItemId == item.id && it.customLineAmount == null }.sumOf { it.quantity },
                                        onAdd = { viewModel.addItem(item) },
                                        onRemove = { decreaseMenuItem(viewModel, lines, item) }
                                    )
                                }
                            }
                        }
                        if (!showItemsFirst && uncategorizedItems.isNotEmpty()) {
                            if (categorizedSections.isNotEmpty()) {
                                item("category_gap_bottom") {
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                            }
                            items(uncategorizedItems, key = { "standalone_bottom_${it.id}" }) { item ->
                                MenuItemRow(
                                    item = item,
                                    quantity = lines.filter { it.menuItemId == item.id && it.customLineAmount == null }.sumOf { it.quantity },
                                    onAdd = { viewModel.addItem(item) },
                                    onRemove = { decreaseMenuItem(viewModel, lines, item) }
                                )
                            }
                        }
                    }
                }
            }
        }

        BottomBillSummary(
            lines = lines,
            summary = summary,
            onClick = { if (lines.isNotEmpty()) showBillSheet = true }
        )
    }

    if (showBillSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBillSheet = false },
            sheetState = sheetState
        ) {
            BillingSheetContent(
                settings = settings,
                selectedTable = selectedTable,
                lines = lines,
                paymentMethods = paymentMethods,
                paymentMode = paymentMode,
                parcelEnabled = parcelEnabled,
                parcelChargeValue = parcelChargeValue,
                manualDiscountEnabled = manualDiscountEnabled,
                manualDiscountValue = manualDiscountValue,
                orderStatus = orderStatus,
                onDuplicate = viewModel::duplicateLine,
                onRemove = viewModel::removeLine,
                onQtyChange = viewModel::updateQuantity,
                onAmountChange = viewModel::updateLineAmount,
                onParcelToggle = viewModel::setParcelEnabled,
                onParcelChargeChange = viewModel::setParcelChargeValue,
                onManualDiscountToggle = viewModel::setManualDiscountEnabled,
                onManualDiscountValueChange = viewModel::setManualDiscountValue,
                onPaymentModeChange = viewModel::setPaymentMode,
                onSaveDraft = { viewModel.saveDraft { showBillSheet = false } },
                onPlaceOrder = { viewModel.placeOrder { showBillSheet = false } },
                onOrderReceipt = { showOrderReceiptConfirm = true },
                onKitchenReceipt = { showKitchenReceiptConfirm = true },
                onCounterPrintReceipt = { showOrderReceiptConfirm = true },
                onCompleteDineIn = { viewModel.completeTableBill { showBillSheet = false } },
                onClear = { showClearConfirm = true }
            )
        }
    }

    if (showOrderReceiptConfirm) {
        ReceiptConfirmDialog(
            title = if (settings.useTables) "Order Receipt Preview" else "Counter Receipt Preview",
            lines = lines,
            summary = summary,
            settings = settings,
            previewSettings = receiptPreviewSettings,
            receiptFields = receiptFields,
            selectedTable = selectedTable,
            parcelEnabled = parcelEnabled,
            paymentMode = paymentMode,
            receiptType = ReceiptPreviewType.ORDER,
            onDismiss = { showOrderReceiptConfirm = false },
            onPrint = {
                if (settings.useTables) {
                    orderId?.let(onPrintReceipt)
                    showOrderReceiptConfirm = false
                } else {
                    viewModel.completeCounterBill {
                        showOrderReceiptConfirm = false
                        showBillSheet = false
                        onPrintReceipt(it)
                    }
                }
            }
        )
    }

    if (showKitchenReceiptConfirm) {
        ReceiptConfirmDialog(
            title = "Kitchen Receipt Preview",
            lines = lines,
            summary = summary,
            settings = settings,
            previewSettings = receiptPreviewSettings,
            receiptFields = receiptFields,
            selectedTable = selectedTable,
            parcelEnabled = parcelEnabled,
            paymentMode = paymentMode,
            receiptType = ReceiptPreviewType.KITCHEN,
            onDismiss = { showKitchenReceiptConfirm = false },
            onPrint = {
                orderId?.let(onPrintKitchenOrder)
                showKitchenReceiptConfirm = false
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear bill?") },
            text = { Text("This will remove all items from the active bill.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearCurrent {
                        showClearConfirm = false
                        showBillSheet = false
                    }
                }) {
                    Text("Confirm", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

private fun decreaseMenuItem(viewModel: BillingViewModel, lines: List<BillLine>, item: MenuItem) {
    val target = lines.indexOfLast { it.menuItemId == item.id && it.customLineAmount == null }
        .takeIf { it >= 0 }
        ?.let { lines[it] }
        ?: return
    if (target.quantity <= 1) viewModel.removeLine(target.localId) else viewModel.updateQuantity(target.localId, (target.quantity - 1).toString())
}

private fun formatMoneyCompact(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else "%.2f".format(value).trimEnd('0').trimEnd('.')
}

private fun formatMoneyReceipt(value: Double): String = "%.2f".format(value)

@Composable
private fun BillingEmptyState(title: String, subtitle: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.RestaurantMenu, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CounterHeader() {
    Text(
        text = "Counter Billing",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun TableSelector(
    tables: List<TableState>,
    selectedTable: TableInfo?,
    onSelect: (TableState) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(tables) { tableState ->
            val bgColor = when (tableState.status) {
                null -> Color(0xFF4CAF50)
                OrderStatus.DRAFT -> Color(0xFFFFC107)
                OrderStatus.PLACED -> Color(0xFFF44336)
                OrderStatus.COMPLETED -> Color(0xFF4CAF50)
            }
            val isSelected = selectedTable?.id == tableState.table.id

            Surface(
                onClick = { onSelect(tableState) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) bgColor else bgColor.copy(alpha = 0.3f),
                border = if (isSelected) BorderStroke(2.dp, bgColor) else null,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = tableState.table.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryHeader(
    category: Category,
    isExpanded: Boolean,
    itemCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(category.name, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, modifier = Modifier.weight(1f))
            Text("$itemCount items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
        }
    }
}

@Composable
private fun MenuItemRow(
    item: MenuItem,
    quantity: Int,
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.name, fontSize = 19.sp)
            Text("Rs.${"%.2f".format(item.price)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onRemove,
                enabled = quantity > 0,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (quantity > 0) MaterialTheme.colorScheme.errorContainer else Color.Transparent)
            ) {
                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Text(quantity.toString(), modifier = Modifier.padding(horizontal = 16.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            IconButton(
                onClick = onAdd,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopPicksSection(items: List<MenuItem>, onAdd: (MenuItem) -> Unit) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Text("Top Picks", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                FilterChip(
                    selected = false,
                    onClick = { onAdd(item) },
                    label = { Text(item.name) },
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }
    }
}

@Composable
private fun BottomBillSummary(lines: List<BillLine>, summary: BillSummary, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = lines.isNotEmpty(), onClick = onClick),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ShoppingCart, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(if (lines.isEmpty()) "No items added yet" else "Review Bill", fontWeight = FontWeight.Bold)
                Text("${lines.sumOf { if (it.customLineAmount == null) it.quantity else 1 }} items", color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text("Total: Rs.${"%.2f".format(summary.grandTotal)}", fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillingSheetContent(
    settings: BillingSettings,
    selectedTable: TableInfo?,
    lines: List<BillLine>,
    paymentMethods: List<PaymentMethod>,
    paymentMode: String,
    parcelEnabled: Boolean,
    parcelChargeValue: String,
    manualDiscountEnabled: Boolean,
    manualDiscountValue: String,
    orderStatus: OrderStatus?,
    onDuplicate: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onQtyChange: (Long, String) -> Unit,
    onAmountChange: (Long, String) -> Unit,
    onParcelToggle: (Boolean) -> Unit,
    onParcelChargeChange: (String) -> Unit,
    onManualDiscountToggle: (Boolean) -> Unit,
    onManualDiscountValueChange: (String) -> Unit,
    onPaymentModeChange: (String) -> Unit,
    onSaveDraft: () -> Unit,
    onPlaceOrder: () -> Unit,
    onOrderReceipt: () -> Unit,
    onKitchenReceipt: () -> Unit,
    onCounterPrintReceipt: () -> Unit,
    onCompleteDineIn: () -> Unit,
    onClear: () -> Unit,
) {
    val isPaymentSelected = paymentMode.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.95f)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = if (settings.useTables) "${selectedTable?.name ?: "Table"} - Review Bill" else "Counter Bill",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 360.dp)) {
            items(lines, key = { it.localId }) { line ->
                BillLineRow(
                    line = line,
                    onDuplicate = { onDuplicate(line.localId) },
                    onRemove = { onRemove(line.localId) },
                    onDecrease = {
                        if (line.quantity <= 1) onRemove(line.localId) else onQtyChange(line.localId, (line.quantity - 1).toString())
                    },
                    onIncrease = { onQtyChange(line.localId, (line.quantity + 1).toString()) },
                    onAmountChange = { onAmountChange(line.localId, it) }
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

        BillOptions(
            settings = settings,
            parcelEnabled = parcelEnabled,
            parcelChargeValue = parcelChargeValue,
            manualDiscountEnabled = manualDiscountEnabled,
            manualDiscountValue = manualDiscountValue,
            onParcelToggle = onParcelToggle,
            onParcelChargeChange = onParcelChargeChange,
            onManualDiscountToggle = onManualDiscountToggle,
            onManualDiscountValueChange = onManualDiscountValueChange
        )

        Spacer(modifier = Modifier.height(10.dp))
        PaymentModeSelector(methods = paymentMethods, selectedMode = paymentMode, onModeSelected = onPaymentModeChange)
        if (!isPaymentSelected) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Select payment mode to finish this bill",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (settings.useTables) {
            if (orderStatus == OrderStatus.PLACED) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onKitchenReceipt, modifier = Modifier.weight(1f)) { Text("Kitchen Receipt", fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = onOrderReceipt,
                        modifier = Modifier.weight(1f),
                        enabled = isPaymentSelected
                    ) { Text("Order Receipt", fontSize = 12.sp) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Clear Bill") }
                    Button(onClick = onCompleteDineIn, modifier = Modifier.weight(1f), enabled = isPaymentSelected) { Text("Complete") }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onClear,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("Clear Bill") }
                    Button(onClick = onPlaceOrder, modifier = Modifier.weight(1f)) { Text("Place Order") }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear Bill") }
                Button(onClick = onCounterPrintReceipt, modifier = Modifier.weight(1f), enabled = isPaymentSelected) { Text("Print Receipt") }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun BillLineRow(
    line: BillLine,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onAmountChange: (String) -> Unit,
) {
    var amountText by remember(line.localId, line.lineAmount) {
        mutableStateOf(if (line.lineAmount == 0.0) "" else formatMoneyCompact(line.lineAmount))
    }
    val isCustom = line.customLineAmount != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isCustom) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onDuplicate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(12.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(line.itemName, fontSize = 18.sp, textDecoration = if (false) TextDecoration.LineThrough else TextDecoration.None)
            if (!isCustom) {
                Text("Rs.${formatMoneyCompact(line.basePrice)} x ${line.quantity}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Custom amount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!isCustom) {
            IconButton(onClick = onDecrease, modifier = Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer)) {
                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text("${line.quantity}", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 10.dp))
            IconButton(onClick = onIncrease, modifier = Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { input ->
                amountText = input.filter { it.isDigit() || it == '.' }
                if (amountText.isNotBlank()) onAmountChange(amountText)
            },
            modifier = Modifier.width(86.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = MaterialTheme.typography.bodyMedium,
            placeholder = { Text("Rs") }
        )
        IconButton(onClick = onRemove, modifier = Modifier.padding(start = 4.dp).size(42.dp)) {
            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun BillOptions(
    settings: BillingSettings,
    parcelEnabled: Boolean,
    parcelChargeValue: String,
    manualDiscountEnabled: Boolean,
    manualDiscountValue: String,
    onParcelToggle: (Boolean) -> Unit,
    onParcelChargeChange: (String) -> Unit,
    onManualDiscountToggle: (Boolean) -> Unit,
    onManualDiscountValueChange: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        InlineAmountOption(
            label = "Discount",
            checked = manualDiscountEnabled,
            amount = manualDiscountValue,
            onCheckedChange = onManualDiscountToggle,
            onAmountChange = onManualDiscountValueChange,
            modifier = Modifier.weight(1f)
        )
        InlineAmountOption(
            label = "Parcel",
            checked = parcelEnabled,
            amount = parcelChargeValue,
            onCheckedChange = onParcelToggle,
            onAmountChange = onParcelChargeChange,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun InlineAmountOption(
    label: String,
    checked: Boolean,
    amount: String,
    onCheckedChange: (Boolean) -> Unit,
    onAmountChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayAmount = amount.toDoubleOrNull()?.let(::formatMoneyCompact) ?: amount
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.size(34.dp))
        Text(label, modifier = Modifier.width(54.dp), fontSize = 13.sp)
        if (checked) {
            OutlinedTextField(
                value = displayAmount,
                onValueChange = { onAmountChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
                placeholder = { Text("Amount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PaymentModeSelector(
    methods: List<PaymentMethod>,
    selectedMode: String,
    onModeSelected: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Pay via", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(82.dp))
        if (methods.size <= 3) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                methods.forEach { method ->
                    FilterChip(selected = selectedMode == method.label, onClick = { onModeSelected(method.label) }, label = { Text(method.label) })
                }
            }
        } else {
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = selectedMode,
                    onValueChange = {},
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    readOnly = true,
                    label = { Text("Payment Mode") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
                )
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    methods.forEach { method ->
                        DropdownMenuItem(
                            text = { Text(method.label) },
                            onClick = {
                                onModeSelected(method.label)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewTotals(
    summary: BillSummary,
    settings: BillingSettings,
    parcelEnabled: Boolean,
    paymentMode: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TotalLine("Subtotal", summary.itemTotal)
        if (summary.discountAmount > 0) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Discount")
                Text("-Rs.${"%.2f".format(summary.discountAmount)}")
            }
        }
        if (settings.gstEnabled) {
            TotalLine("CGST", summary.cgstAmount)
            TotalLine("SGST", summary.sgstAmount)
        }
        if (parcelEnabled && summary.parcelCharge > 0) {
            TotalLine("Parcel", summary.parcelCharge)
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Rs.${"%.2f".format(summary.grandTotal)}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (paymentMode.isNotBlank()) {
            Text("Payment: $paymentMode", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TotalLine(label: String, amount: Double) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text("Rs.${"%.2f".format(amount)}")
    }
}

private enum class ReceiptPreviewType { ORDER, KITCHEN }

@Composable
private fun ReceiptConfirmDialog(
    title: String,
    lines: List<BillLine>,
    summary: BillSummary,
    settings: BillingSettings,
    previewSettings: ReceiptPreviewSettings,
    receiptFields: List<ReceiptField>,
    selectedTable: TableInfo?,
    parcelEnabled: Boolean,
    paymentMode: String,
    receiptType: ReceiptPreviewType,
    onDismiss: () -> Unit,
    onPrint: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("This is what will be printed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                ReceiptPaperPreview(
                    receiptType = receiptType,
                    lines = lines,
                    summary = summary,
                    settings = settings,
                    previewSettings = previewSettings,
                    receiptFields = receiptFields,
                    selectedTable = selectedTable,
                    parcelEnabled = parcelEnabled,
                    paymentMode = paymentMode
                )
            }
        },
        confirmButton = { TextButton(onClick = onPrint) { Text("OK / Print") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReceiptPaperPreview(
    receiptType: ReceiptPreviewType,
    lines: List<BillLine>,
    summary: BillSummary,
    settings: BillingSettings,
    previewSettings: ReceiptPreviewSettings,
    receiptFields: List<ReceiptField>,
    selectedTable: TableInfo?,
    parcelEnabled: Boolean,
    paymentMode: String,
) {
    val previewChars = 32
    val mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = Color.Black
    )
    val divider = "-".repeat(previewChars)
    val tableLabel = if (settings.useTables) "Table" else "Counter"
    val tableName = if (settings.useTables) selectedTable?.name ?: "Table" else "Counter"
    val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a"))
    val typeName = if (receiptType == ReceiptPreviewType.ORDER) "order" else "kitchen"
    val headers = receiptFields.filter { it.receiptType == typeName && it.isHeader && it.isEnabled }
    val footers = receiptFields.filter { it.receiptType == typeName && !it.isHeader && it.isEnabled }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            if (headers.isNotEmpty()) {
                headers.forEach { field ->
                    Text(field.fieldValue, style = receiptFieldTextStyle(mono, field), textAlign = TextAlign.Center)
                }
                Text(divider, style = mono)
            } else if (receiptType == ReceiptPreviewType.KITCHEN) {
                Text("KITCHEN ORDER", style = mono.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
                Text(divider, style = mono)
            }

            if (receiptType == ReceiptPreviewType.ORDER) {
                if (previewSettings.orderShowOrderNo) Text("Order: Current Bill", style = mono)
                if (previewSettings.orderShowDateTime) Text("Date: $now", style = mono)
                if (previewSettings.orderShowTable) Text("$tableLabel: $tableName", style = mono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
                if (previewSettings.orderShowItems) {
                    Text(divider, style = mono)
                    ReceiptPreviewThreeColumnRow(
                        item = "Item",
                        qty = "Qty",
                        amount = "Amount",
                        paperChars = previewChars,
                        textStyle = mono.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(divider, style = mono)
                    lines.forEach { line ->
                        ReceiptPreviewThreeColumnRow(
                            item = line.itemName,
                            qty = if (line.customLineAmount == null) "x${line.quantity}" else "",
                            amount = "Rs.${formatMoneyReceipt(line.lineAmount)}",
                            paperChars = previewChars,
                            textStyle = receiptItemTextStyle(mono, previewSettings.orderItemSize, previewSettings.orderItemBold)
                        )
                    }
                }
                if (previewSettings.orderShowTotal) {
                    Text(divider, style = mono)
                    ReceiptTotalPreview(summary, settings, parcelEnabled, paymentMode, previewChars, mono)
                }
            } else {
                Text("$tableLabel: $tableName", style = mono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold))
                if (previewSettings.kitchenShowOrderNo) Text("Order: Current Bill", style = mono)
                if (previewSettings.kitchenShowDateTime) Text("Date: $now", style = mono)
                val kitchenValues = lines.map { line ->
                    formatKitchenReceiptValue(
                        quantity = line.quantity,
                        basePrice = line.basePrice,
                        customLineAmount = line.customLineAmount
                    )
                }
                val kitchenValueWidth = kitchenReceiptValueColumnWidth(kitchenValues + "Qty", previewChars)
                Text(divider, style = mono)
                ReceiptPreviewTwoColumnRow(
                    item = "Item",
                    value = "Qty",
                    paperChars = previewChars,
                    valueWidth = kitchenValueWidth,
                    textStyle = mono.copy(fontWeight = FontWeight.Bold)
                )
                Text(divider, style = mono)
                lines.forEachIndexed { index, line ->
                    ReceiptPreviewTwoColumnRow(
                        item = line.itemName,
                        value = kitchenValues[index],
                        paperChars = previewChars,
                        valueWidth = kitchenValueWidth,
                        textStyle = receiptItemTextStyle(mono, previewSettings.kitchenItemSize, previewSettings.kitchenItemBold)
                    )
                }
            }

            if (footers.isNotEmpty()) {
                Text(divider, style = mono)
                footers.forEach { field ->
                    Text(field.fieldValue, style = receiptFieldTextStyle(mono, field), textAlign = TextAlign.Center)
                }
            }
        }
    }
    }
}

@Composable
private fun ReceiptTotalPreview(
    summary: BillSummary,
    settings: BillingSettings,
    parcelEnabled: Boolean,
    paymentMode: String,
    paperChars: Int,
    textStyle: TextStyle,
) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ReceiptPreviewTotalRow("Subtotal", "Rs.${formatMoneyReceipt(summary.itemTotal)}", textStyle)
        if (summary.discountAmount > 0) {
            ReceiptPreviewTotalRow("Discount", "-Rs.${formatMoneyReceipt(summary.discountAmount)}", textStyle)
        }
        if (settings.gstEnabled) {
            ReceiptPreviewTotalRow("CGST", "Rs.${formatMoneyReceipt(summary.cgstAmount)}", textStyle)
            ReceiptPreviewTotalRow("SGST", "Rs.${formatMoneyReceipt(summary.sgstAmount)}", textStyle)
        }
        if (parcelEnabled && summary.parcelCharge > 0) {
            ReceiptPreviewTotalRow("Parcel", "Rs.${formatMoneyReceipt(summary.parcelCharge)}", textStyle)
        }
        ReceiptPreviewTotalRow("TOTAL", "Rs.${formatMoneyReceipt(summary.grandTotal)}", textStyle.copy(fontWeight = FontWeight.Bold))
        if (paymentMode.isNotBlank()) {
            Text("Payment: $paymentMode", style = textStyle)
        }
    }
}

@Composable
private fun ReceiptPreviewThreeColumnRow(
    item: String,
    qty: String,
    amount: String,
    paperChars: Int,
    textStyle: TextStyle,
) {
    val qtyWidth = if (paperChars >= 48) 42.dp else 32.dp
    val amountWidth = if (paperChars >= 48) 86.dp else 68.dp
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            item,
            modifier = Modifier.weight(1f),
            style = textStyle,
            overflow = TextOverflow.Clip
        )
        Text(qty, modifier = Modifier.width(qtyWidth), style = textStyle, textAlign = TextAlign.End)
        Text(amount, modifier = Modifier.width(amountWidth), style = textStyle, textAlign = TextAlign.End)
    }
}

@Composable
private fun ReceiptPreviewTwoColumnRow(
    item: String,
    value: String,
    paperChars: Int,
    valueWidth: Int,
    textStyle: TextStyle,
) {
    val widthPerChar = if (paperChars >= 48) 6.dp else 7.dp
    val minValueWidth = if (paperChars >= 48) 42.dp else 36.dp
    val valueColumnWidth = (valueWidth * widthPerChar.value).dp.coerceAtLeast(minValueWidth)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            item,
            modifier = Modifier.weight(1f),
            style = textStyle,
            overflow = TextOverflow.Clip
        )
        Text(value, modifier = Modifier.width(valueColumnWidth), style = textStyle, textAlign = TextAlign.End)
    }
}

@Composable
private fun ReceiptPreviewTotalRow(label: String, amount: String, textStyle: TextStyle) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = textStyle)
        Text(amount, style = textStyle, textAlign = TextAlign.End)
    }
}

private fun receiptFieldTextStyle(base: TextStyle, field: ReceiptField): TextStyle {
    return receiptTextStyle(base, field.fontSize, field.isBold)
}

private fun receiptItemTextStyle(base: TextStyle, size: String, bold: Boolean): TextStyle {
    return receiptTextStyle(base, size, bold)
}

private fun receiptTextStyle(base: TextStyle, size: String, bold: Boolean): TextStyle {
    val fontSize = when (size) {
        "Double" -> 18.sp
        "Large" -> 14.sp
        else -> 11.sp
    }
    val lineHeight = when (size) {
        "Double" -> 22.sp
        "Large" -> 18.sp
        else -> 14.sp
    }
    return base.copy(
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )
}
