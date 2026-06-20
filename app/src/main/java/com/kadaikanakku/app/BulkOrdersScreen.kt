package com.kadaikanakku.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private data class BulkOrderLineDraft(
    val menuItemId: Long? = null,
    val itemName: String,
    val source: BulkOrderItemSource,
    val quantity: Double? = null,
    val rate: Double = 0.0,
    val lineAmount: Double,
)

private fun sanitizeBulkText(input: String, maxLen: Int): String {
    return input.filter { c ->
        c.isLetterOrDigit() || c in " -./()&@#:+,%'"
    }.take(maxLen)
}

private fun sanitizeBulkPhone(input: String): String {
    return input.filter { it.isDigit() }.take(10)
}

@Composable
private fun BulkCompactFieldLabel(text: String) {
    Text(text, fontSize = 11.sp)
}

private fun isValidBulkPhone(phone: String): Boolean {
    return phone.length == 10 && phone.all { it.isDigit() }
}

private fun parseBulkTimeParts(eventTime: String): Triple<Int, Int, Boolean> {
    val parsed = runCatching { LocalTime.parse(eventTime.ifBlank { "09:00" }) }.getOrDefault(LocalTime.of(9, 0))
    val hour24 = parsed.hour
    val minute = parsed.minute
    val isPm = hour24 >= 12
    val hour12 = when (val normalized = hour24 % 12) {
        0 -> 12
        else -> normalized
    }
    return Triple(hour12, minute, isPm)
}

private fun buildBulkEventTime(hour12: Int, minute: Int, isPm: Boolean): String {
    val normalizedHour = when {
        hour12 == 12 && !isPm -> 0
        hour12 == 12 -> 12
        isPm -> hour12 + 12
        else -> hour12
    }
    return "%02d:%02d".format(normalizedHour, minute)
}

private fun formatBulkTimeDisplay(eventTime: String): String {
    return runCatching {
        LocalTime.parse(eventTime.ifBlank { "09:00" }).format(DateTimeFormatter.ofPattern("hh:mm a"))
    }.getOrDefault(eventTime.ifBlank { "09:00 AM" })
}

@Composable
fun BulkOrdersScreen(
    vm: BulkOrdersViewModel = hiltViewModel(),
    onPrintReceipt: (BulkOrderWithPayments) -> Unit = {},
) {
    val orders by vm.orders.collectAsState()
    val paymentMethods by vm.paymentMethods.collectAsState()
    val menuItems by vm.menuItems.collectAsState()
    val receiptFields by vm.receiptFields.collectAsState()
    val receiptPreviewSettings by vm.receiptPreviewSettings.collectAsState()
    val billingSettings by vm.billingSettings.collectAsState()

    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BulkOrderWithPayments?>(null) }
    var settling by remember { mutableStateOf<BulkOrderWithPayments?>(null) }
    var editingPayment by remember { mutableStateOf<BulkOrderWithPayments?>(null) }
    var previewingOrder by remember { mutableStateOf<BulkOrderWithPayments?>(null) }

    val eventDates = orders.mapNotNull { runCatching { LocalDate.parse(it.order.eventDate) }.getOrNull() }.toSet()
    val today = LocalDate.now()
    val visibleOrders = remember(orders, selectedDate) {
        val filtered = selectedDate?.let { date -> orders.filter { it.order.eventDate == date.toString() } } ?: orders
        if (selectedDate != null) {
            filtered.sortedByDescending { it.order.createdAt }
        } else {
            filtered.sortedWith(
                compareBy<BulkOrderWithPayments> {
                    val event = runCatching { LocalDate.parse(it.order.eventDate) }.getOrNull() ?: LocalDate.MAX
                    event.isBefore(today) || it.order.status == BulkOrderStatus.DELIVERED || it.order.status == BulkOrderStatus.CANCELLED
                }.thenBy {
                    val event = runCatching { LocalDate.parse(it.order.eventDate) }.getOrNull() ?: LocalDate.MAX
                    if (event.isBefore(today)) LocalDate.MAX.minusDays(event.toEpochDay()) else event
                }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Bulk Orders", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Button(onClick = {
                editing = null
                showEditor = true
            }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        BulkCalendar(
            month = visibleMonth,
            selectedDate = selectedDate,
            eventDates = eventDates,
            onPrevious = { visibleMonth = visibleMonth.minusMonths(1) },
            onNext = { visibleMonth = visibleMonth.plusMonths(1) },
            onDateClick = { date -> selectedDate = if (selectedDate == date) null else date }
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(selectedDate?.format(DateTimeFormatter.ISO_DATE) ?: "All orders", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (selectedDate != null) {
                TextButton(onClick = { selectedDate = null }) { Text("Clear") }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibleOrders, key = { it.order.id }) { bulk ->
                BulkOrderCard(
                    bulk = bulk,
                    onSettle = { settling = bulk },
                    onEditPayment = { editingPayment = bulk },
                    onEdit = {
                        editing = bulk
                        showEditor = true
                    },
                    onDelivered = { vm.updateStatus(bulk, BulkOrderStatus.DELIVERED) },
                    onCancel = { vm.updateStatus(bulk, BulkOrderStatus.CANCELLED) },
                    onDelete = { vm.deleteOrder(bulk) },
                    onPrint = { previewingOrder = bulk }
                )
            }
        }
    }

    if (showEditor) {
        BulkOrderEditorDialog(
            existing = editing,
            initialDate = selectedDate ?: LocalDate.now(),
            menuItems = menuItems,
            paymentMethods = paymentMethods.map { it.label },
            billingSettings = billingSettings,
            previewSettings = receiptPreviewSettings,
            receiptFields = receiptFields,
            onDismiss = { showEditor = false },
            onPrint = onPrintReceipt,
            onSave = { existingId, name, phone, address, date, time, type, details, lineItems, deliveryCharge, includeGst, status, notes, paidNow, paymentMode ->
                vm.saveOrder(existingId, name, phone, address, date, time, type, details, lineItems, deliveryCharge, includeGst, status, notes, paidNow, paymentMode) {
                    showEditor = false
                }
            }
        )
    }

    settling?.let { order ->
        BulkOrderPaymentDialog(
            pendingAmount = order.pendingAmount,
            methods = paymentMethods.map { it.label },
            onDismiss = { settling = null },
            onSave = { amount, mode ->
                vm.addPayment(order.order.id, "Payment", amount, mode)
                settling = null
            }
        )
    }

    editingPayment?.let { order ->
        BulkOrderPaymentDialog(
            title = "Edit Payment",
            totalAmount = order.order.totalAmount,
            currentPaid = order.paidAmount,
            pendingAmount = order.pendingAmount,
            initialAmount = order.paidAmount,
            maxAmount = order.order.totalAmount,
            methods = paymentMethods.map { it.label },
            initialMode = order.payments.maxByOrNull { it.createdAt }?.paymentMode ?: paymentMethods.firstOrNull()?.label.orEmpty(),
            confirmLabel = "Update",
            onDismiss = { editingPayment = null },
            onSave = { amount, mode ->
                vm.updatePaymentSummary(order.order.id, amount, mode)
                editingPayment = null
            }
        )
    }

    previewingOrder?.let { order ->
        BulkOrderReceiptPreviewDialog(
            order = order,
            previewSettings = receiptPreviewSettings,
            receiptFields = receiptFields,
            onDismiss = { previewingOrder = null },
            onPrint = {
                onPrintReceipt(order)
                previewingOrder = null
            }
        )
    }
}

@Composable
private fun BulkCalendar(
    month: YearMonth,
    selectedDate: LocalDate?,
    eventDates: Set<LocalDate>,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDateClick: (LocalDate) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) { Icon(Icons.Default.ChevronLeft, contentDescription = null) }
                Text(
                    month.month.name.lowercase().replaceFirstChar { it.titlecase() } + " ${month.year}",
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onNext) { Icon(Icons.Default.ChevronRight, contentDescription = null) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val first = month.atDay(1)
            val blanks = first.dayOfWeek.value - 1
            val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
            val cells = List<LocalDate?>(blanks) { null } + days
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.height(228.dp),
                userScrollEnabled = false
            ) {
                items(cells) { date ->
                    if (date == null) {
                        Box(modifier = Modifier.size(32.dp))
                    } else {
                        val isToday = date == LocalDate.now()
                        val isSelected = date == selectedDate
                        Column(
                            modifier = Modifier
                                .padding(3.dp)
                                .size(28.dp)
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        isToday -> MaterialTheme.colorScheme.primaryContainer
                                        else -> Color.Transparent
                                    },
                                    CircleShape
                                )
                                .clickable { onDateClick(date) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            if (eventDates.contains(date)) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BulkOrderCard(
    bulk: BulkOrderWithPayments,
    onSettle: () -> Unit,
    onEditPayment: () -> Unit,
    onEdit: () -> Unit,
    onDelivered: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onPrint: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val inactive = bulk.order.status == BulkOrderStatus.DELIVERED || bulk.order.status == BulkOrderStatus.CANCELLED
    val emphasizedTextStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Name: ${bulk.order.customerName}", style = emphasizedTextStyle)
                        StatusChip(bulk.order.status)
                    }
                    Text(
                        "Mobile: ${bulk.order.phone}",
                        style = emphasizedTextStyle
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = null) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Edit order") }, onClick = { menuOpen = false; onEdit() })
                        if (!inactive) {
                            DropdownMenuItem(text = { Text("Mark as Delivered") }, onClick = { menuOpen = false; onDelivered() })
                            DropdownMenuItem(text = { Text("Cancel order") }, onClick = { menuOpen = false; onCancel() })
                        }
                        DropdownMenuItem(text = { Text("Print receipt") }, onClick = { menuOpen = false; onPrint() })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menuOpen = false; onDelete() })
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Date & Time: ${formatBulkEventDateTime(bulk.order.eventDate, bulk.order.eventTime)}",
                style = emphasizedTextStyle
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Address: ${bulk.order.address.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("Items:", fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            if (bulk.items.isEmpty()) {
                Text("No items added.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                bulk.items.sortedBy { it.sortOrder }.forEach { item ->
                    BulkOrderOverviewItemRow(item = item)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Note: ${bulk.order.orderDetails.ifBlank { "-" }}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            BulkOrderAmountLine("Item Total", bulk.items.sumOf { it.lineAmount })
            BulkOrderAmountLine("Delivery Charges", bulk.order.deliveryCharge)
            BulkOrderAmountLine("Total", bulk.order.totalAmount)
            BulkOrderAmountLine("Advance Paid", bulk.paidAmount)
            BulkOrderAmountLine("Pending", bulk.pendingAmount, emphasize = true)
            if (bulk.payments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Payment Mode: ${bulk.payments.maxByOrNull { it.createdAt }?.paymentMode.orEmpty()}")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = if (bulk.pendingAmount > 0.0) onSettle else onEditPayment,
                enabled = !inactive && (bulk.pendingAmount > 0.0 || bulk.paidAmount > 0.0),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (bulk.pendingAmount > 0.0) "Settle Payment" else "Edit Payment")
            }
        }
    }
}

@Composable
private fun BulkOrderOverviewItemRow(item: BulkOrderItem) {
    val qtyText = if (item.source == BulkOrderItemSource.MANUAL_AMOUNT || item.quantity == null) "" else "x${formatBulkQuantity(item.quantity)}"
    val amountText = "Rs.${"%.2f".format(item.lineAmount)}"
    Text(
        formatReceiptPreviewLine(item.itemName, qtyText, amountText, 34),
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
private fun BulkOrderAmountLine(label: String, amount: Double, emphasize: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal)
        Text("Rs.${"%.2f".format(amount)}", fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun StatusChip(status: BulkOrderStatus) {
    Surface(
        shape = CircleShape,
        color = when (status) {
            BulkOrderStatus.PAID -> MaterialTheme.colorScheme.tertiaryContainer
            BulkOrderStatus.DELIVERED, BulkOrderStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
            else -> MaterialTheme.colorScheme.primaryContainer
        }
    ) {
        Text(
            status.name.lowercase().replaceFirstChar { it.titlecase() },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun BulkOrderEditorDialog(
    existing: BulkOrderWithPayments?,
    initialDate: LocalDate,
    menuItems: List<MenuItem>,
    paymentMethods: List<String>,
    billingSettings: BillingSettings,
    previewSettings: ReceiptPreviewSettings,
    receiptFields: List<ReceiptField>,
    onDismiss: () -> Unit,
    onPrint: (BulkOrderWithPayments) -> Unit,
    onSave: (Long?, String, String, String, String, String, BulkOrderType, String, List<BulkOrderItemInput>, Double, Boolean, BulkOrderStatus, String, Double, String) -> Unit,
) {
    var customerName by remember(existing) { mutableStateOf(sanitizeBulkText(existing?.order?.customerName ?: "", 30)) }
    var phone by remember(existing) { mutableStateOf(sanitizeBulkPhone(existing?.order?.phone ?: "")) }
    var address by remember(existing) { mutableStateOf(sanitizeBulkText(existing?.order?.address ?: "", 50)) }
    var eventDate by remember(existing, initialDate) { mutableStateOf(existing?.order?.eventDate ?: initialDate.toString()) }
    val initialTimeParts = remember(existing) {
        existing?.order?.eventTime?.takeIf { it.isNotBlank() }?.let(::parseBulkTimeParts)
    }
    var selectedHour by remember(existing) { mutableStateOf(initialTimeParts?.first) }
    var selectedMinute by remember(existing) { mutableStateOf(initialTimeParts?.second) }
    var isPm by remember(existing) { mutableStateOf(initialTimeParts?.third) }
    var notes by remember(existing) {
        mutableStateOf(
            sanitizeBulkText(
                existing?.order?.orderDetails?.takeIf { it.isNotBlank() }
                    ?: existing?.order?.internalNotes.orEmpty(),
                120
            )
        )
    }
    var includeGst by remember(existing) { mutableStateOf(existing?.order?.includeGst ?: false) }
    var type by remember(existing) { mutableStateOf(existing?.order?.type ?: BulkOrderType.DELIVERY) }
    var status by remember(existing) { mutableStateOf(existing?.order?.status ?: BulkOrderStatus.PENDING) }
    var paidNow by remember(existing) {
        mutableStateOf(existing?.paidAmount?.takeIf { it > 0.0 }?.toString() ?: "")
    }
    var paymentMode by remember(existing, paymentMethods) {
        mutableStateOf(existing?.payments?.maxByOrNull { it.createdAt }?.paymentMode ?: paymentMethods.firstOrNull().orEmpty())
    }
    var deliveryChargeText by remember(existing) { mutableStateOf(existing?.order?.deliveryCharge?.takeIf { it > 0.0 }?.toString() ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val itemDrafts = remember(existing) {
        mutableStateListOf<BulkOrderLineDraft>().apply {
            addAll(existing?.items?.sortedBy { it.sortOrder }?.map {
                BulkOrderLineDraft(
                    menuItemId = it.menuItemId,
                    itemName = it.itemName,
                    source = it.source,
                    quantity = it.quantity,
                    rate = it.rate,
                    lineAmount = it.lineAmount,
                )
            }.orEmpty())
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var selectedMenuItemId by remember { mutableStateOf<Long?>(null) }
    var menuQuantity by remember { mutableStateOf("") }
    var manualItemName by remember { mutableStateOf("") }
    var manualQuantity by remember { mutableStateOf("") }
    var manualAmount by remember { mutableStateOf("") }
    var paymentExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }

    val selectedMenuItem = menuItems.firstOrNull { it.id == selectedMenuItemId }
    val parsedDeliveryCharge = if (type == BulkOrderType.DELIVERY) deliveryChargeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0 else 0.0
    val itemsSubtotal = itemDrafts.sumOf { it.lineAmount.coerceAtLeast(0.0) }
    val taxableSubtotal = itemsSubtotal + parsedDeliveryCharge
    val cgst = if (includeGst) taxableSubtotal * billingSettings.cgstPercentage / 100.0 else 0.0
    val sgst = if (includeGst) taxableSubtotal * billingSettings.sgstPercentage / 100.0 else 0.0
    val total = taxableSubtotal + cgst + sgst
    val advancePaid = paidNow.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val eventTime = if (selectedHour != null && selectedMinute != null && isPm != null) {
        buildBulkEventTime(selectedHour!!, selectedMinute!!, isPm!!)
    } else {
        ""
    }
    val normalizedLines = itemDrafts.map {
        BulkOrderItemInput(
            menuItemId = it.menuItemId,
            itemName = it.itemName.trim(),
            source = it.source,
            quantity = it.quantity,
            rate = it.rate,
            lineAmount = it.lineAmount,
        )
    }.filter { it.itemName.isNotBlank() && it.lineAmount > 0.0 }
    val canSubmit = customerName.isNotBlank() &&
        address.length <= 50 &&
        isValidBulkPhone(phone) &&
        eventTime.isNotBlank() &&
        (normalizedLines.isNotEmpty() || notes.isNotBlank())
    val compactGap = 6.dp
    val statusOptions = listOf(
        BulkOrderStatus.PENDING,
        BulkOrderStatus.CONFIRMED,
        BulkOrderStatus.PAID,
        BulkOrderStatus.DELIVERED,
        BulkOrderStatus.CANCELLED,
    )

    fun buildPreviewOrder(): BulkOrderWithPayments {
        val requestedStatus = when {
            total > 0.0 && advancePaid >= total -> BulkOrderStatus.PAID
            advancePaid > 0.0 -> BulkOrderStatus.CONFIRMED
            status == BulkOrderStatus.PAID -> BulkOrderStatus.PENDING
            else -> status
        }
        val order = BulkOrder(
            id = existing?.order?.id ?: 0L,
            customerName = customerName.trim(),
            phone = phone.trim(),
            address = address.trim(),
            eventDate = eventDate,
            eventTime = eventTime,
            type = type,
            orderDetails = notes.trim(),
            deliveryCharge = parsedDeliveryCharge,
            includeGst = includeGst,
            subtotalAmount = taxableSubtotal,
            cgstAmount = cgst,
            sgstAmount = sgst,
            totalAmount = total,
            status = requestedStatus,
            internalNotes = "",
            createdAt = existing?.order?.createdAt ?: LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            updatedAt = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
        )
        val items = normalizedLines.mapIndexed { index, line ->
            BulkOrderItem(
                id = existing?.items?.getOrNull(index)?.id ?: 0L,
                bulkOrderId = order.id,
                menuItemId = line.menuItemId,
                itemName = line.itemName,
                source = line.source,
                quantity = line.quantity,
                rate = line.rate,
                lineAmount = line.lineAmount,
                sortOrder = index,
            )
        }
        val payments = if (advancePaid > 0.0 && paymentMode.isNotBlank()) {
            listOf(
                BulkOrderPayment(
                    bulkOrderId = order.id,
                    entryLabel = "Advance paid",
                    amount = advancePaid,
                    paymentMode = paymentMode,
                )
            )
        } else {
            emptyList()
        }
        return BulkOrderWithPayments(order = order, items = items, payments = payments)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.18f))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.94f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    Text(if (existing == null) "New Bulk Order" else "Edit Bulk Order", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(compactGap))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(compactGap)
                    ) {
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = sanitizeBulkText(it, 30) },
                            label = { Text("Customer Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            colors = OutlinedTextFieldDefaults.colors()
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = sanitizeBulkPhone(it) },
                            label = { Text("Phone") },
                            supportingText = { Text("Only a 10-digit mobile number is accepted") },
                            isError = phone.isNotBlank() && !isValidBulkPhone(phone),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = sanitizeBulkText(it, 50) },
                            label = { Text("Address") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(eventDate)
                            }
                            BulkTimeSelector(
                                selectedHour = selectedHour,
                                selectedMinute = selectedMinute,
                                isPm = isPm,
                                onClick = { showTimePicker = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1.9f)) {
                                OutlinedButton(onClick = { menuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        selectedMenuItem?.let { it.name } ?: "Menu item",
                                        maxLines = 1
                                    )
                                }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    menuItems.sortedBy { it.name.lowercase() }.forEach { item ->
                                        DropdownMenuItem(
                                            text = { Text("${item.name} - Rs.${"%.2f".format(item.price)}", fontSize = 11.sp) },
                                            onClick = {
                                                selectedMenuItemId = item.id
                                                menuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = menuQuantity,
                                onValueChange = { menuQuantity = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                                label = { BulkCompactFieldLabel("Qty") },
                                modifier = Modifier.weight(0.8f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            Button(
                                onClick = {
                                    val item = selectedMenuItem ?: return@Button
                                    val quantity = menuQuantity.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@Button
                                    itemDrafts.add(
                                        BulkOrderLineDraft(
                                            menuItemId = item.id,
                                            itemName = item.name,
                                            source = BulkOrderItemSource.MENU,
                                            quantity = quantity,
                                            rate = item.price,
                                            lineAmount = item.price * quantity,
                                        )
                                    )
                                    menuQuantity = ""
                                },
                                modifier = Modifier.weight(0.9f)
                            ) { Text("Add") }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = manualItemName,
                                onValueChange = { manualItemName = sanitizeBulkText(it, 40) },
                                label = { BulkCompactFieldLabel("Item name") },
                                modifier = Modifier.weight(1.6f),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                            OutlinedTextField(
                                value = manualQuantity,
                                onValueChange = { manualQuantity = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                                label = { BulkCompactFieldLabel("Qty") },
                                modifier = Modifier.weight(0.7f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            OutlinedTextField(
                                value = manualAmount,
                                onValueChange = { manualAmount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                label = { BulkCompactFieldLabel("Amount") },
                                modifier = Modifier.weight(0.9f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            Button(
                                onClick = {
                                    val amount = manualAmount.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@Button
                                    val name = manualItemName.trim()
                                    if (name.isBlank()) return@Button
                                    val quantity = manualQuantity.toDoubleOrNull()?.takeIf { it > 0.0 }
                                    val source = if (quantity == null) BulkOrderItemSource.MANUAL_AMOUNT else BulkOrderItemSource.MANUAL_QUANTITY
                                    val lineAmount = if (quantity != null) quantity * amount else amount
                                    itemDrafts.add(
                                        BulkOrderLineDraft(
                                            itemName = name,
                                            source = source,
                                            quantity = quantity,
                                            rate = amount,
                                            lineAmount = lineAmount,
                                        )
                                    )
                                    manualItemName = ""
                                    manualQuantity = ""
                                    manualAmount = ""
                                },
                                modifier = Modifier.weight(0.9f)
                            ) { Text("Add") }
                        }

                        Text(
                            "Manual item: amount alone = total. Qty + amount = per-unit rate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = sanitizeBulkText(it, 120) },
                            label = { Text("Notes") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 3
                        )

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Order items", fontWeight = FontWeight.SemiBold)
                                if (itemDrafts.isEmpty()) {
                                    Text("No items added yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    itemDrafts.forEachIndexed { index, item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.itemName, fontWeight = FontWeight.Medium, maxLines = 1)
                                                Text(
                                                    if (item.source == BulkOrderItemSource.MANUAL_AMOUNT) {
                                                        "Amount only"
                                                    } else {
                                                        "Qty ${formatBulkQuantity(item.quantity)}"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text("Rs.${"%.2f".format(item.lineAmount)}", fontWeight = FontWeight.SemiBold)
                                            IconButton(onClick = { itemDrafts.removeAt(index) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove item")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(selected = type == BulkOrderType.DELIVERY, onClick = { type = BulkOrderType.DELIVERY }, label = { Text("Delivery") })
                            OutlinedTextField(
                                value = deliveryChargeText,
                                onValueChange = {
                                    if (type == BulkOrderType.DELIVERY) deliveryChargeText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8)
                                },
                                label = { BulkCompactFieldLabel("Amount") },
                                enabled = type == BulkOrderType.DELIVERY,
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            FilterChip(selected = type == BulkOrderType.PICKUP, onClick = {
                                type = BulkOrderType.PICKUP
                                deliveryChargeText = ""
                            }, label = { Text("Pickup") })
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(selected = includeGst, onClick = { includeGst = !includeGst }, label = { Text("Include GST") })
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = paidNow,
                                onValueChange = { paidNow = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                label = { Text("Advance paid") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                            )
                            ExposedDropdownMenuBox(
                                expanded = paymentExpanded,
                                onExpandedChange = { paymentExpanded = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = paymentMode,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Payment mode") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                DropdownMenu(expanded = paymentExpanded, onDismissRequest = { paymentExpanded = false }) {
                                    paymentMethods.forEach { method ->
                                        DropdownMenuItem(
                                            text = { Text(method) },
                                            onClick = {
                                                paymentMode = method
                                                paymentExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = statusExpanded,
                            onExpandedChange = { statusExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = status.name.lowercase().replaceFirstChar { it.titlecase() },
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Status") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            DropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                                statusOptions.forEach { item ->
                                    DropdownMenuItem(
                                        text = { Text(item.name.lowercase().replaceFirstChar { it.titlecase() }) },
                                        onClick = {
                                            status = item
                                            statusExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            "Total Rs.${"%.2f".format(total)}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (canSubmit) showPreview = true },
                            enabled = canSubmit,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print")
                        }
                        Button(
                            onClick = {
                                if (canSubmit) {
                                    onSave(
                                        existing?.order?.id,
                                        customerName.trim(),
                                        phone.trim(),
                                        address.trim(),
                                        eventDate,
                                        eventTime,
                                        type,
                                        notes.trim(),
                                        normalizedLines,
                                        parsedDeliveryCharge,
                                        includeGst,
                                        status,
                                        "",
                                        advancePaid,
                                        paymentMode
                                    )
                                }
                            },
                            enabled = canSubmit,
                            modifier = Modifier.weight(1f)
                        ) { Text("Save") }
                        TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        MakuluDatePicker(
            onDateSelected = { selected -> eventDate = selected },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        val initialDialogTime = if (selectedHour != null && selectedMinute != null && isPm != null) {
            buildBulkEventTime(selectedHour!!, selectedMinute!!, isPm!!)
        } else {
            "09:00"
        }
        val initialLocalTime = runCatching { LocalTime.parse(initialDialogTime) }.getOrDefault(LocalTime.of(9, 0))
        val timePickerState = rememberTimePickerState(
            initialHour = initialLocalTime.hour,
            initialMinute = initialLocalTime.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select time") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        val parts = parseBulkTimeParts(selected.format(DateTimeFormatter.ofPattern("HH:mm")))
                        selectedHour = parts.first
                        selectedMinute = parts.second
                        isPm = parts.third
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showPreview) {
        BulkOrderReceiptPreviewDialog(
            order = buildPreviewOrder(),
            previewSettings = previewSettings,
            receiptFields = receiptFields,
            onDismiss = { showPreview = false },
            onPrint = {
                onPrint(buildPreviewOrder())
                showPreview = false
                onDismiss()
            }
        )
    }
}

@Composable
private fun BulkOrderReceiptPreviewDialog(
    order: BulkOrderWithPayments,
    previewSettings: ReceiptPreviewSettings,
    receiptFields: List<ReceiptField>,
    onDismiss: () -> Unit,
    onPrint: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Bulk Order Receipt Preview", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("This is what will be printed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                BulkOrderReceiptPaperPreview(order = order, previewSettings = previewSettings, receiptFields = receiptFields)
            }
        },
        confirmButton = { TextButton(onClick = onPrint) { Text("OK / Print") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun BulkOrderReceiptPaperPreview(
    order: BulkOrderWithPayments,
    previewSettings: ReceiptPreviewSettings,
    receiptFields: List<ReceiptField>,
) {
    val previewChars = 32
    val mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = Color.Black
    )
    val divider = "-".repeat(previewChars)
    val recordedDate = formatBulkRecordedDateTime(order.order.createdAt)
    val headers = receiptFields.filter { it.receiptType == "order" && it.isHeader && it.isEnabled }
    val footers = receiptFields.filter { it.receiptType == "order" && !it.isHeader && it.isEnabled }
    val itemStyle = bulkReceiptItemTextStyle(mono, previewSettings.orderItemSize, previewSettings.orderItemBold)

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
            repeat(previewSettings.orderDotsTop.coerceAtLeast(0)) {
                Spacer(modifier = Modifier.height(4.dp))
            }
            if (headers.isNotEmpty()) {
                headers.forEach { field ->
                    Text(field.fieldValue, style = bulkReceiptFieldTextStyle(mono, field), textAlign = TextAlign.Center)
                }
            } else {
                Text("KadaiKanakku", style = mono.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
            }
            Text("BULK ORDER", style = mono.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold))
            if (previewSettings.orderShowDateTime && recordedDate.isNotBlank()) {
                Text("Date: $recordedDate", style = mono)
            }
            Text(divider, style = mono)
            Text("Customer: ${order.order.customerName}", style = mono.copy(fontWeight = FontWeight.Bold))
            Text("Phone: ${order.order.phone}", style = mono.copy(fontWeight = FontWeight.Bold))
            if (order.order.address.isNotBlank()) Text("Address: ${order.order.address}", style = mono)
            Text("Event: ${formatBulkEventDateTime(order.order.eventDate, order.order.eventTime)}", style = mono.copy(fontWeight = FontWeight.Bold))
            Text("Type: ${order.order.type.name.lowercase().replaceFirstChar { it.titlecase() }}", style = mono)
            Text("Status: ${order.order.status.name.lowercase().replaceFirstChar { it.titlecase() }}", style = mono)

            if (previewSettings.orderShowItems) {
                Text(divider, style = mono)
                BulkReceiptPreviewThreeColumnRow(
                    item = "Item",
                    qty = "Qty",
                    amount = "Amount",
                    paperChars = previewChars,
                    textStyle = mono.copy(fontWeight = FontWeight.Bold)
                )
                Text(divider, style = mono)
                order.items.sortedBy { it.sortOrder }.forEach { item ->
                    BulkReceiptPreviewItem(item = item, style = itemStyle, paperChars = previewChars)
                }
                if (order.order.orderDetails.isNotBlank()) {
                    Text(divider, style = mono)
                    Text(order.order.orderDetails, style = mono)
                }
            }

            if (previewSettings.orderShowTotal) {
                Text(divider, style = mono)
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    BulkReceiptPreviewTotalRow("Items", "Rs.${"%.2f".format(order.items.sumOf { it.lineAmount })}", mono)
                    if (order.order.deliveryCharge > 0.0) {
                        BulkReceiptPreviewTotalRow("Delivery", "Rs.${"%.2f".format(order.order.deliveryCharge)}", mono)
                    }
                    BulkReceiptPreviewTotalRow("Subtotal", "Rs.${"%.2f".format(order.order.subtotalAmount)}", mono)
                    if (order.order.includeGst) {
                        BulkReceiptPreviewTotalRow("CGST", "Rs.${"%.2f".format(order.order.cgstAmount)}", mono)
                        BulkReceiptPreviewTotalRow("SGST", "Rs.${"%.2f".format(order.order.sgstAmount)}", mono)
                    }
                    BulkReceiptPreviewTotalRow("TOTAL", "Rs.${"%.2f".format(order.order.totalAmount)}", mono.copy(fontWeight = FontWeight.Bold))
                    BulkReceiptPreviewTotalRow("Paid", "Rs.${"%.2f".format(order.paidAmount)}", mono)
                    BulkReceiptPreviewTotalRow("Pending", "Rs.${"%.2f".format(order.pendingAmount)}", mono)
                }
            }

            if (footers.isNotEmpty()) {
                Text(divider, style = mono)
                footers.forEach { field ->
                    Text(field.fieldValue, style = bulkReceiptFieldTextStyle(mono, field), textAlign = TextAlign.Center)
                }
            }
            repeat(previewSettings.orderDotsBottom.coerceAtLeast(0)) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
    }
}

@Composable
private fun BulkReceiptPreviewItem(item: BulkOrderItem, style: TextStyle, paperChars: Int) {
    val qtyText = if (item.source == BulkOrderItemSource.MANUAL_AMOUNT || item.quantity == null) "" else "x${formatBulkQuantity(item.quantity)}"
    val amountText = "Rs.${"%.2f".format(item.lineAmount)}"
    BulkReceiptPreviewThreeColumnRow(
        item = item.itemName,
        qty = qtyText,
        amount = amountText,
        paperChars = paperChars,
        textStyle = style
    )
}

@Composable
private fun BulkReceiptPreviewThreeColumnRow(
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
private fun BulkReceiptPreviewTotalRow(label: String, amount: String, textStyle: TextStyle) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = textStyle)
        Text(amount, style = textStyle, textAlign = TextAlign.End)
    }
}

private fun bulkReceiptItemTextStyle(base: TextStyle, itemSize: String, itemBold: Boolean): TextStyle {
    return when (itemSize) {
        "Large" -> base.copy(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = if (itemBold) FontWeight.Bold else FontWeight.Normal)
        "Double" -> base.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = if (itemBold) FontWeight.Bold else FontWeight.Normal)
        else -> base.copy(fontWeight = if (itemBold) FontWeight.Bold else FontWeight.Normal)
    }
}

private fun bulkReceiptFieldTextStyle(base: TextStyle, field: ReceiptField): TextStyle {
    val fontSize = when (field.fontSize) {
        "Double" -> 18.sp
        "Large" -> 14.sp
        else -> 11.sp
    }
    val lineHeight = when (field.fontSize) {
        "Double" -> 22.sp
        "Large" -> 18.sp
        else -> 14.sp
    }
    return base.copy(
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = if (field.isBold) FontWeight.Bold else FontWeight.Normal
    )
}

private fun formatBulkRecordedDateTime(isoDateTime: String?): String {
    if (isoDateTime.isNullOrBlank()) return ""
    return try {
        LocalDateTime.parse(isoDateTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .format(DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a"))
    } catch (_: Exception) {
        isoDateTime
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BulkTimeSelector(
    selectedHour: Int?,
    selectedMinute: Int?,
    isPm: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Text(selectedHour?.let { "%02d".format(it) } ?: "Hr")
        Spacer(modifier = Modifier.width(8.dp))
        Text(selectedMinute?.let { "%02d".format(it) } ?: "Min")
        if (isPm != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isPm) "PM" else "AM")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BulkOrderPaymentDialog(
    title: String = "Settle Payment",
    totalAmount: Double? = null,
    currentPaid: Double? = null,
    pendingAmount: Double,
    initialAmount: Double = pendingAmount,
    maxAmount: Double = pendingAmount,
    methods: List<String>,
    initialMode: String = methods.firstOrNull().orEmpty(),
    confirmLabel: String = "Confirm",
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    var amount by remember(initialAmount) { mutableStateOf("%.2f".format(initialAmount)) }
    var mode by remember(methods, initialMode) { mutableStateOf(initialMode.ifBlank { methods.firstOrNull().orEmpty() }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                totalAmount?.let {
                    Text("Total amount: Rs.${"%.2f".format(it)}")
                    Spacer(modifier = Modifier.height(4.dp))
                }
                currentPaid?.let {
                    Text("Advance paid: Rs.${"%.2f".format(it)}")
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text("Pending amount: Rs.${"%.2f".format(pendingAmount)}", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount received") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                PaymentModeChips(methods, mode) { mode = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave((amount.toDoubleOrNull() ?: 0.0).coerceIn(0.0, maxAmount), mode) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentModeChips(methods: List<String>, selected: String, onSelect: (String) -> Unit) {
    if (methods.isEmpty()) return
    Spacer(modifier = Modifier.height(8.dp))
    Text("Payment Mode", fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        methods.forEach { method ->
            FilterChip(selected = selected == method, onClick = { onSelect(method) }, label = { Text(method) })
        }
    }
}
