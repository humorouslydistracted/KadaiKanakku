package com.kadaikanakku.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

data class BillLine(
    val localId: Long,
    val menuItemId: Long,
    val itemName: String,
    val categoryId: Long?,
    val basePrice: Double,
    val quantity: Int = 1,
    val customLineAmount: Double? = null,
) {
    val lineAmount: Double get() = customLineAmount ?: (basePrice * quantity)
}

data class BillingSettings(
    val useTables: Boolean = true,
    val showCategories: Boolean = true,
    val allowDraftOrders: Boolean = true,
    val enableParcel: Boolean = true,
    val parcelChargeText: String = "",
    val parcelCharge: Double = 0.0,
    val allowBillDiscount: Boolean = true,
    val requireCounterPreview: Boolean = false,
    val counterAutoPrint: Boolean = false,
    val globalDiscountEnabled: Boolean = false,
    val globalDiscountType: String = "percentage",
    val globalDiscountValue: Double = 0.0,
    val gstEnabled: Boolean = false,
    val cgstPercentage: Double = 2.5,
    val sgstPercentage: Double = 2.5,
)

data class BillSummary(
    val itemTotal: Double,
    val parcelCharge: Double,
    val discountAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val grandTotal: Double,
    val usesGlobalDiscount: Boolean,
)

data class ReceiptPreviewSettings(
    val orderShowOrderNo: Boolean = true,
    val orderShowDateTime: Boolean = true,
    val orderShowTable: Boolean = true,
    val orderShowItems: Boolean = true,
    val orderShowTotal: Boolean = true,
    val orderItemSize: String = "Normal",
    val orderItemBold: Boolean = false,
    val orderDotsTop: Int = 1,
    val orderDotsBottom: Int = 2,
    val kitchenShowOrderNo: Boolean = true,
    val kitchenShowDateTime: Boolean = true,
    val kitchenItemSize: String = "Normal",
    val kitchenItemBold: Boolean = false,
    val paperChars: Int = 32,
)

fun receiptPreviewWidthDp(paperChars: Int): Int = if (paperChars >= 48) 360 else 260

fun receiptPreviewBaseTextStyle(paperChars: Int): Pair<Int, Int> {
    return if (paperChars >= 48) 9 to 12 else 11 to 14
}

fun receiptPreviewContentPaddingDp(paperChars: Int): Int = if (paperChars >= 48) 6 else 8

fun formatReceiptPreviewLine(item: String, qty: String, amount: String, maxWidth: Int): String {
    val qtyWidth = if (maxWidth >= 48) 6 else 4
    val amountWidth = if (maxWidth >= 48) 14 else 9
    val itemWidth = (maxWidth - qtyWidth - amountWidth).coerceAtLeast(8)

    if (item.length <= itemWidth) {
        val c1 = item.padEnd(itemWidth)
        val c2 = qty.padStart(qtyWidth)
        val c3 = amount.padStart(amountWidth)
        return "$c1$c2$c3"
    }

    val chunks = item.chunked(itemWidth)
    val sb = StringBuilder()
    chunks.dropLast(1).forEach { chunk ->
        sb.append(chunk).append("\n")
    }
    val lastChunk = chunks.last().padEnd(itemWidth)
    val c2 = qty.padStart(qtyWidth)
    val c3 = amount.padStart(amountWidth)
    sb.append("$lastChunk$c2$c3")
    return sb.toString()
}

fun formatKitchenPreviewDisplayLine(item: String, value: String, maxWidth: Int = 32, valueWidth: Int? = null): String {
    return formatKitchenReceiptLine(item, value, maxWidth, valueWidth)
        .lineSequence()
        .joinToString("\n") { it.trimEnd() }
}

fun formatKitchenReceiptValue(quantity: Int, basePrice: Double, customLineAmount: Double?): String {
    if (customLineAmount == null) return "x$quantity"
    val amountText = "Rs.${formatKitchenReceiptNumber(customLineAmount)}"
    if (basePrice <= 0.0) return "-> $amountText"
    val calculatedQuantity = customLineAmount / basePrice
    return "x${formatKitchenReceiptNumber(calculatedQuantity)} -> $amountText"
}

fun kitchenReceiptValueColumnWidth(values: List<String>, maxWidth: Int): Int {
    val defaultWidth = if (maxWidth >= 48) 7 else 6
    val minItemWidth = 8
    val maxValueWidth = (maxWidth - minItemWidth).coerceAtLeast(defaultWidth)
    val requiredWidth = (values.maxOfOrNull { it.length } ?: 0).coerceAtLeast(defaultWidth)
    return requiredWidth.coerceAtMost(maxValueWidth)
}

fun formatKitchenReceiptLine(item: String, value: String, maxWidth: Int = 32, valueWidth: Int? = null): String {
    val resolvedValueWidth = valueWidth ?: kitchenReceiptValueColumnWidth(listOf(value), maxWidth)
    val itemWidth = (maxWidth - resolvedValueWidth).coerceAtLeast(8)

    if (item.length <= itemWidth) {
        val c1 = item.padEnd(itemWidth)
        val c2 = value.padStart(resolvedValueWidth)
        return "$c1$c2\n"
    }

    val chunks = item.chunked(itemWidth)
    val sb = StringBuilder()
    chunks.dropLast(1).forEach { chunk ->
        sb.append(chunk.padEnd(maxWidth)).append("\n")
    }
    val lastChunk = chunks.last().padEnd(itemWidth)
    val c2 = value.padStart(resolvedValueWidth)
    sb.append("$lastChunk$c2\n")
    return sb.toString()
}

private fun formatKitchenReceiptNumber(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        "%.2f".format(value).trimEnd('0').trimEnd('.')
    }
}

private const val COUNTER_TABLE_ID = 0L
private const val COUNTER_TABLE_NAME = "Counter"

@Singleton
class PaymentMethodRepository @Inject constructor(
    private val dao: PaymentMethodDao,
) {
    fun getAll() = dao.getAll()
    fun getEnabled() = dao.getEnabled()

    suspend fun ensureDefaults() {
        if (dao.getAllSync().isEmpty()) {
            dao.insert(PaymentMethod(label = "Cash", sortOrder = 0))
            dao.insert(PaymentMethod(label = "GPay", sortOrder = 1))
        }
    }

    suspend fun add(label: String) {
        val current = dao.getAllSync()
        dao.insert(PaymentMethod(label = label, sortOrder = current.size))
    }

    suspend fun update(method: PaymentMethod) = dao.update(method)
    suspend fun delete(method: PaymentMethod) = dao.delete(method)
}

@Singleton
class BillingRepository @Inject constructor(
    private val orderDao: OrderDao,
    private val settingsRepo: SettingsRepository,
) {
    suspend fun loadSettings(): BillingSettings {
        return BillingSettings(
            useTables = settingsRepo.get(SettingsRepository.KEY_USE_TABLES) != "false",
            showCategories = settingsRepo.get(SettingsRepository.KEY_SHOW_CATEGORIES) != "false",
            allowDraftOrders = settingsRepo.get(SettingsRepository.KEY_ALLOW_DRAFT_ORDERS) != "false",
            enableParcel = settingsRepo.get(SettingsRepository.KEY_ENABLE_PARCEL) != "false",
            parcelChargeText = settingsRepo.get(SettingsRepository.KEY_PARCEL_CHARGE).orEmpty(),
            parcelCharge = settingsRepo.get(SettingsRepository.KEY_PARCEL_CHARGE)?.toDoubleOrNull() ?: 0.0,
            allowBillDiscount = settingsRepo.get(SettingsRepository.KEY_ALLOW_BILL_DISCOUNT) != "false",
            requireCounterPreview = settingsRepo.get(SettingsRepository.KEY_REQUIRE_COUNTER_PREVIEW) == "true",
            counterAutoPrint = settingsRepo.get(SettingsRepository.KEY_COUNTER_AUTO_PRINT) == "true",
            globalDiscountEnabled = settingsRepo.get(SettingsRepository.KEY_DISCOUNT_ENABLED) == "true",
            globalDiscountType = settingsRepo.get(SettingsRepository.KEY_DISCOUNT_TYPE) ?: "percentage",
            globalDiscountValue = settingsRepo.get(SettingsRepository.KEY_DISCOUNT_VALUE)?.toDoubleOrNull() ?: 0.0,
            gstEnabled = settingsRepo.get(SettingsRepository.KEY_GST_ENABLED) == "true",
            cgstPercentage = settingsRepo.get(SettingsRepository.KEY_CGST_PERCENTAGE)?.toDoubleOrNull() ?: 2.5,
            sgstPercentage = settingsRepo.get(SettingsRepository.KEY_SGST_PERCENTAGE)?.toDoubleOrNull() ?: 2.5,
        )
    }

    suspend fun generateOrderNumber(): String {
        val today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        val count = orderDao.getOrderCountForDate(LocalDate.now().toString()) + 1
        return "ORD-$today-${count.toString().padStart(3, '0')}"
    }

    suspend fun getActiveOrderForTable(tableId: Long): OrderWithItems? = orderDao.getActiveOrderForTable(tableId)
    suspend fun getActiveCounterOrder(): OrderWithItems? = orderDao.getActiveCounterOrder()
    suspend fun getOrderWithItems(orderId: Long): OrderWithItems? = orderDao.getOrderWithItems(orderId)
    fun getTopSellingItems() = orderDao.getTopSellingItems(limit = 5)

    fun mapToLines(order: OrderWithItems): List<BillLine> {
        return order.items.sortedBy { it.sortOrder }.map { item ->
            BillLine(
                localId = item.id.takeIf { it != 0L } ?: System.nanoTime(),
                menuItemId = item.menuItemId,
                itemName = item.menuItemName,
                categoryId = null,
                basePrice = item.price,
                quantity = item.quantity,
                customLineAmount = item.customLineAmount,
            )
        }
    }

    suspend fun saveOrder(
        orderId: Long?,
        billType: BillType,
        tableInfo: TableInfo?,
        status: OrderStatus,
        lines: List<BillLine>,
        parcelEnabled: Boolean,
        parcelChargeValue: Double,
        manualDiscountEnabled: Boolean,
        manualDiscountValue: Double,
        paymentMode: String,
    ): Long {
        val settings = loadSettings()
        val summary = calculateSummary(
            lines = lines,
            parcelEnabled = parcelEnabled,
            parcelChargeValue = parcelChargeValue,
            manualDiscountEnabled = manualDiscountEnabled,
            manualDiscountValue = manualDiscountValue,
            settings = settings,
        )
        val now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        val tableId = if (billType == BillType.COUNTER) COUNTER_TABLE_ID else (tableInfo?.id ?: COUNTER_TABLE_ID)
        val tableName = if (billType == BillType.COUNTER) COUNTER_TABLE_NAME else (tableInfo?.name ?: COUNTER_TABLE_NAME)

        val persistedId = if (orderId == null) {
            orderDao.insertOrder(
                Order(
                    orderNumber = generateOrderNumber(),
                    tableId = tableId,
                    tableName = tableName,
                    billType = billType,
                    status = status,
                    totalAmount = summary.itemTotal,
                    discountAmount = summary.discountAmount,
                    cgstAmount = summary.cgstAmount,
                    sgstAmount = summary.sgstAmount,
                    finalTotal = summary.grandTotal,
                    parcelEnabled = parcelEnabled,
                    parcelChargeAmount = if (parcelEnabled) summary.parcelCharge else 0.0,
                    manualDiscountEnabled = manualDiscountEnabled,
                    manualDiscountValue = manualDiscountValue,
                    paymentMode = paymentMode,
                    completedAt = if (status == OrderStatus.COMPLETED) now else null,
                )
            )
        } else {
            val existing = orderDao.getOrderWithItems(orderId)?.order ?: return orderId
            orderDao.updateOrder(
                existing.copy(
                    tableId = tableId,
                    tableName = tableName,
                    billType = billType,
                    status = status,
                    totalAmount = summary.itemTotal,
                    discountAmount = summary.discountAmount,
                    cgstAmount = summary.cgstAmount,
                    sgstAmount = summary.sgstAmount,
                    finalTotal = summary.grandTotal,
                    parcelEnabled = parcelEnabled,
                    parcelChargeAmount = if (parcelEnabled) summary.parcelCharge else 0.0,
                    manualDiscountEnabled = manualDiscountEnabled,
                    manualDiscountValue = manualDiscountValue,
                    paymentMode = paymentMode,
                    completedAt = if (status == OrderStatus.COMPLETED) now else existing.completedAt,
                )
            )
            orderId
        }

        orderDao.deleteOrderItems(persistedId)
        orderDao.insertOrderItems(
            lines.mapIndexed { index, line ->
                OrderItem(
                    orderId = persistedId,
                    menuItemId = line.menuItemId,
                    menuItemName = line.itemName,
                    price = line.basePrice,
                    quantity = line.quantity,
                    customLineAmount = line.customLineAmount,
                    sortOrder = index,
                )
            }
        )
        return persistedId
    }

    suspend fun cancelOrder(orderId: Long) {
        orderDao.getOrderWithItems(orderId)?.order?.let { orderDao.deleteOrder(it) }
    }

    suspend fun updatePaymentMode(orderId: Long, mode: String) {
        orderDao.updatePaymentMode(orderId, mode)
    }

    suspend fun reopenCompletedOrder(orderId: Long): String? {
        val existing = orderDao.getOrderWithItems(orderId) ?: return null
        val activeConflict = when (existing.order.billType) {
            BillType.COUNTER -> orderDao.getActiveCounterOrder()?.order?.id?.takeIf { it != orderId }
            BillType.TABLE -> orderDao.getActiveOrderForTable(existing.order.tableId)?.order?.id?.takeIf { it != orderId }
        }
        if (activeConflict != null) return null
        orderDao.updateOrder(existing.order.copy(status = OrderStatus.PLACED, completedAt = null))
        return existing.order.tableName
    }

    suspend fun calculateSummary(
        lines: List<BillLine>,
        parcelEnabled: Boolean,
        parcelChargeValue: Double,
        manualDiscountEnabled: Boolean,
        manualDiscountValue: Double,
        settings: BillingSettings,
    ): BillSummary {
        val itemTotal = lines.sumOf { it.lineAmount }
        val parcelCharge = if (parcelEnabled) parcelChargeValue.coerceAtLeast(0.0) else 0.0
        val discountBase = itemTotal
        val usesGlobalDiscount = settings.globalDiscountEnabled && manualDiscountEnabled
        val discountAmount = if (manualDiscountEnabled) manualDiscountValue.coerceAtMost(discountBase) else 0.0
        val taxableAmount = (itemTotal - discountAmount).coerceAtLeast(0.0)
        val cgst = if (settings.gstEnabled) taxableAmount * settings.cgstPercentage / 100.0 else 0.0
        val sgst = if (settings.gstEnabled) taxableAmount * settings.sgstPercentage / 100.0 else 0.0
        return BillSummary(
            itemTotal = itemTotal,
            parcelCharge = parcelCharge,
            discountAmount = discountAmount,
            cgstAmount = cgst,
            sgstAmount = sgst,
            grandTotal = taxableAmount + cgst + sgst + parcelCharge,
            usesGlobalDiscount = usesGlobalDiscount,
        )
    }
}

@Singleton
class BulkOrderRepository @Inject constructor(
    private val bulkOrderDao: BulkOrderDao,
    private val bulkOrderPaymentDao: BulkOrderPaymentDao,
    private val bulkOrderItemDao: BulkOrderItemDao,
) {
    fun getAll() = bulkOrderDao.getAll()

    suspend fun upsertOrder(
        existingId: Long?,
        customerName: String,
        phone: String,
        address: String,
        eventDate: String,
        eventTime: String,
        type: BulkOrderType,
        orderDetails: String,
        deliveryCharge: Double,
        includeGst: Boolean,
        subtotalAmount: Double,
        cgstAmount: Double,
        sgstAmount: Double,
        totalAmount: Double,
        status: BulkOrderStatus,
        internalNotes: String,
        items: List<BulkOrderItemInput>,
    ): Long {
        val now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        val order = BulkOrder(
            id = existingId ?: 0L,
            customerName = customerName,
            phone = phone,
            address = address,
            eventDate = eventDate,
            eventTime = eventTime,
            type = type,
            orderDetails = orderDetails,
            deliveryCharge = deliveryCharge,
            includeGst = includeGst,
            subtotalAmount = subtotalAmount,
            cgstAmount = cgstAmount,
            sgstAmount = sgstAmount,
            totalAmount = totalAmount,
            status = status,
            internalNotes = internalNotes,
            updatedAt = now,
        )
        val orderId = if (existingId == null) bulkOrderDao.insert(order) else {
            bulkOrderDao.update(order)
            existingId
        }
        bulkOrderItemDao.deleteForOrder(orderId)
        val normalizedItems = items.mapIndexed { index, item ->
            BulkOrderItem(
                bulkOrderId = orderId,
                menuItemId = item.menuItemId,
                itemName = item.itemName,
                source = item.source,
                quantity = item.quantity,
                rate = item.rate,
                lineAmount = item.lineAmount,
                sortOrder = index,
            )
        }
        if (normalizedItems.isNotEmpty()) {
            bulkOrderItemDao.insertAll(normalizedItems)
        }
        return orderId
    }

    suspend fun addPayment(orderId: Long, label: String, amount: Double, mode: String) {
        bulkOrderPaymentDao.insert(
            BulkOrderPayment(
                bulkOrderId = orderId,
                entryLabel = label,
                amount = amount,
                paymentMode = mode,
            )
        )
    }

    suspend fun replacePaymentSummary(orderId: Long, amount: Double, mode: String, label: String = "Advance paid") {
        bulkOrderPaymentDao.deleteForOrder(orderId)
        if (amount > 0.0 && mode.isNotBlank()) {
            bulkOrderPaymentDao.insert(
                BulkOrderPayment(
                    bulkOrderId = orderId,
                    entryLabel = label,
                    amount = amount,
                    paymentMode = mode,
                )
            )
        }
    }

    suspend fun getById(orderId: Long) = bulkOrderDao.getById(orderId)
    suspend fun delete(order: BulkOrder) = bulkOrderDao.delete(order)
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val paymentMethodRepo: PaymentMethodRepository,
    private val billingRepo: BillingRepository,
) : ViewModel() {
    val paymentMethods = paymentMethodRepo.getAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _billingSettings = MutableStateFlow(BillingSettings())
    val billingSettings: StateFlow<BillingSettings> = _billingSettings.asStateFlow()

    init {
        viewModelScope.launch {
            paymentMethodRepo.ensureDefaults()
            refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _billingSettings.value = billingRepo.loadSettings()
        }
    }

    fun setBoolean(key: String, value: Boolean) {
        viewModelScope.launch {
            settingsRepo.set(key, value.toString())
            refresh()
        }
    }

    fun setValue(key: String, value: String) {
        viewModelScope.launch {
            settingsRepo.set(key, value)
            refresh()
        }
    }

    fun addPaymentMethod(label: String) {
        viewModelScope.launch {
            paymentMethodRepo.add(label)
        }
    }

    fun updatePaymentMethod(method: PaymentMethod) {
        viewModelScope.launch {
            paymentMethodRepo.update(method)
        }
    }

    fun deletePaymentMethod(method: PaymentMethod) {
        viewModelScope.launch {
            paymentMethodRepo.delete(method)
        }
    }
}

@HiltViewModel
class BillingViewModel @Inject constructor(
    private val menuRepo: MenuRepository,
    private val tableRepo: TableRepository,
    private val billingRepo: BillingRepository,
    private val paymentMethodRepo: PaymentMethodRepository,
    private val settingsRepo: SettingsRepository,
    private val csvManager: CsvManager,
) : ViewModel() {
    val categories = menuRepo.getAllCategories().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val availableItems = menuRepo.getAvailableItems().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val topPickedItems = billingRepo.getTopSellingItems()
        .combine(availableItems) { topSales, items ->
            val byId = items.associateBy { it.id }
            topSales.mapNotNull { byId[it.menuItemId] }.take(5)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val paymentMethods = paymentMethodRepo.getEnabled().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val receiptFields = settingsRepo.getReceiptFields().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _settings = MutableStateFlow(BillingSettings())
    val settings: StateFlow<BillingSettings> = _settings.asStateFlow()

    private val _receiptPreviewSettings = MutableStateFlow(ReceiptPreviewSettings())
    val receiptPreviewSettings: StateFlow<ReceiptPreviewSettings> = _receiptPreviewSettings.asStateFlow()

    private val _tables = MutableStateFlow<List<TableState>>(emptyList())
    val tables: StateFlow<List<TableState>> = _tables.asStateFlow()

    private val _selectedTable = MutableStateFlow<TableInfo?>(null)
    val selectedTable: StateFlow<TableInfo?> = _selectedTable.asStateFlow()

    private val _lines = MutableStateFlow<List<BillLine>>(emptyList())
    val lines: StateFlow<List<BillLine>> = _lines.asStateFlow()

    private val _orderId = MutableStateFlow<Long?>(null)
    val orderId: StateFlow<Long?> = _orderId.asStateFlow()

    private val _orderStatus = MutableStateFlow<OrderStatus?>(null)
    val orderStatus: StateFlow<OrderStatus?> = _orderStatus.asStateFlow()

    private val _paymentMode = MutableStateFlow("")
    val paymentMode: StateFlow<String> = _paymentMode.asStateFlow()

    private val _parcelEnabled = MutableStateFlow(false)
    val parcelEnabled: StateFlow<Boolean> = _parcelEnabled.asStateFlow()

    private val _parcelChargeValue = MutableStateFlow("")
    val parcelChargeValue: StateFlow<String> = _parcelChargeValue.asStateFlow()

    private val _manualDiscountEnabled = MutableStateFlow(false)
    val manualDiscountEnabled: StateFlow<Boolean> = _manualDiscountEnabled.asStateFlow()

    private val _manualDiscountValue = MutableStateFlow("")
    val manualDiscountValue: StateFlow<String> = _manualDiscountValue.asStateFlow()

    private var discountEdited = false

    private val _summary = MutableStateFlow(BillSummary(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, false))
    val summary: StateFlow<BillSummary> = _summary.asStateFlow()

    init {
        viewModelScope.launch {
            paymentMethodRepo.ensureDefaults()
            refreshSettings()
            refreshReceiptPreviewSettings()
            if (tableRepo.getAllSync().isEmpty()) {
                listOf("T01", "T02", "T03", "T04", "T05").forEachIndexed { index, name ->
                    tableRepo.insert(name, index)
                }
            }
            tableRepo.getAll().collect { refreshTableStates(it) }
        }
    }

    fun refreshSettings() {
        viewModelScope.launch {
            _settings.value = billingRepo.loadSettings()
            refreshReceiptPreviewSettings()
            if (!_settings.value.useTables) {
                _selectedTable.value = null
                loadCounterOrder()
            } else if (_selectedTable.value != null) {
                selectTable(_selectedTable.value!!)
            }
            refreshSummary()
        }
    }

    private fun configuredDiscountAmount(itemTotal: Double = _lines.value.sumOf { it.lineAmount }): Double {
        val settings = _settings.value
        if (!settings.globalDiscountEnabled) return 0.0
        val base = itemTotal.coerceAtLeast(0.0)
        return if (settings.globalDiscountType == "flat") {
            settings.globalDiscountValue.coerceAtMost(base)
        } else {
            (base * settings.globalDiscountValue / 100.0).coerceAtMost(base)
        }
    }

    private fun resetBillAdjustments() {
        val parcelDefault = _settings.value.parcelChargeText
        _parcelEnabled.value = _settings.value.enableParcel
        _parcelChargeValue.value = if (_settings.value.enableParcel) parcelDefault else ""
        _manualDiscountEnabled.value = _settings.value.globalDiscountEnabled
        _manualDiscountValue.value = if (_settings.value.globalDiscountEnabled) {
            configuredDiscountAmount().takeIf { it > 0.0 }?.toString() ?: ""
        } else {
            ""
        }
        discountEdited = false
    }

    private suspend fun refreshReceiptPreviewSettings() {
        _receiptPreviewSettings.value = ReceiptPreviewSettings(
            orderShowOrderNo = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_ORDER_NO) != "false",
            orderShowDateTime = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_DATETIME) != "false",
            orderShowTable = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_TABLE) != "false",
            orderShowItems = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_ITEMS) != "false",
            orderShowTotal = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_TOTAL) != "false",
            orderItemSize = settingsRepo.get(SettingsRepository.KEY_ORDER_ITEM_SIZE) ?: "Normal",
            orderItemBold = settingsRepo.get(SettingsRepository.KEY_ORDER_ITEM_BOLD) == "true",
            orderDotsTop = settingsRepo.get(SettingsRepository.KEY_ORDER_DOTS_TOP)?.toIntOrNull() ?: 1,
            orderDotsBottom = settingsRepo.get(SettingsRepository.KEY_ORDER_DOTS_BOTTOM)?.toIntOrNull() ?: 2,
            kitchenShowOrderNo = settingsRepo.get(SettingsRepository.KEY_KITCHEN_SHOW_ORDER_NO) != "false",
            kitchenShowDateTime = settingsRepo.get(SettingsRepository.KEY_KITCHEN_SHOW_DATETIME) != "false",
            kitchenItemSize = settingsRepo.get(SettingsRepository.KEY_KITCHEN_ITEM_SIZE) ?: "Normal",
            kitchenItemBold = settingsRepo.get(SettingsRepository.KEY_KITCHEN_ITEM_BOLD) == "true",
            paperChars = if (settingsRepo.get(SettingsRepository.KEY_PAPER_WIDTH) == "80") 48 else 32,
        )
    }

    private suspend fun refreshTableStates(source: List<TableInfo>? = null) {
        val tableList = source ?: tableRepo.getAllSync()
        val activeOrders = (tableList.mapNotNull { table ->
            billingRepo.getActiveOrderForTable(table.id)?.order
        }).associateBy { it.tableId }
        _tables.value = tableList.map { table ->
            TableState(table = table, status = activeOrders[table.id]?.status)
        }
    }

    fun loadCounterOrder() {
        viewModelScope.launch {
            val active = billingRepo.getActiveCounterOrder()
            if (active == null) {
                _orderId.value = null
                _orderStatus.value = null
                _lines.value = emptyList()
                _paymentMode.value = ""
                resetBillAdjustments()
            } else {
                hydrateFromOrder(active)
            }
            refreshSummary()
        }
    }

    fun selectTable(table: TableInfo) {
        viewModelScope.launch {
            autoSaveCurrent()
            _selectedTable.value = table
            val active = billingRepo.getActiveOrderForTable(table.id)
            if (active == null) {
                _orderId.value = null
                _orderStatus.value = null
                _lines.value = emptyList()
                _paymentMode.value = ""
                resetBillAdjustments()
            } else {
                hydrateFromOrder(active)
            }
            refreshSummary()
        }
    }

    private fun hydrateFromOrder(order: OrderWithItems) {
        _orderId.value = order.order.id
        _orderStatus.value = order.order.status
        _paymentMode.value = order.order.paymentMode
        _parcelEnabled.value = order.order.parcelEnabled
        _parcelChargeValue.value = order.order.parcelChargeAmount.takeIf { it > 0.0 }?.toString() ?: _settings.value.parcelChargeText
        _manualDiscountEnabled.value = order.order.manualDiscountEnabled
        _manualDiscountValue.value = order.order.manualDiscountValue.takeIf { it > 0.0 }?.toString().orEmpty()
        discountEdited = true
        _lines.value = billingRepo.mapToLines(order)
        if (order.order.billType == BillType.TABLE) {
            _selectedTable.value = TableInfo(order.order.tableId, order.order.tableName)
        }
    }

    fun addItem(menuItem: MenuItem) {
        val current = _lines.value.toMutableList()
        val existingIndex = current.indexOfLast { it.menuItemId == menuItem.id && it.customLineAmount == null }
        if (existingIndex >= 0) {
            val existing = current[existingIndex]
            current[existingIndex] = existing.copy(quantity = existing.quantity + 1)
        } else {
            current.add(
                BillLine(
                    localId = System.nanoTime(),
                    menuItemId = menuItem.id,
                    itemName = menuItem.name,
                    categoryId = menuItem.categoryId,
                    basePrice = menuItem.price,
                )
            )
        }
        _lines.value = current
        onBillChanged()
    }

    fun duplicateLine(localId: Long) {
        val current = _lines.value.toMutableList()
        val index = current.indexOfFirst { it.localId == localId }
        if (index < 0) return
        val source = current[index]
        current.add(index + 1, source.copy(localId = System.nanoTime(), quantity = 1, customLineAmount = null))
        _lines.value = current
        onBillChanged()
    }

    fun updateQuantity(localId: Long, quantityText: String) {
        val qty = quantityText.toIntOrNull()?.coerceAtLeast(1) ?: return
        _lines.value = _lines.value.map {
            if (it.localId == localId) it.copy(quantity = qty) else it
        }
        onBillChanged()
    }

    fun updateLineAmount(localId: Long, amountText: String) {
        val amount = amountText.toDoubleOrNull() ?: return
        _lines.value = _lines.value.map {
            if (it.localId == localId) it.copy(customLineAmount = amount.coerceAtLeast(0.0)) else it
        }
        onBillChanged()
    }

    fun removeLine(localId: Long) {
        _lines.value = _lines.value.filterNot { it.localId == localId }
        onBillChanged()
    }

    fun setParcelEnabled(value: Boolean) {
        _parcelEnabled.value = value
        if (value) {
            _parcelChargeValue.value = if (_settings.value.enableParcel) {
                _settings.value.parcelChargeText.ifBlank { "0" }
            } else {
                "0"
            }
        } else {
            _parcelChargeValue.value = ""
        }
        onBillChanged()
    }

    fun setParcelChargeValue(value: String) {
        _parcelChargeValue.value = value
        onBillChanged()
    }

    fun setManualDiscountEnabled(value: Boolean) {
        _manualDiscountEnabled.value = value
        if (value && _settings.value.globalDiscountEnabled) {
            _manualDiscountValue.value = configuredDiscountAmount().takeIf { it > 0.0 }?.toString().orEmpty()
            discountEdited = false
        } else if (value) {
            _manualDiscountValue.value = "0"
            discountEdited = false
        } else if (!value) {
            _manualDiscountValue.value = ""
            discountEdited = false
        }
        onBillChanged()
    }

    fun setManualDiscountValue(value: String) {
        _manualDiscountValue.value = value
        discountEdited = true
        onBillChanged()
    }

    fun setPaymentMode(value: String) {
        _paymentMode.value = value
        viewModelScope.launch {
            _orderId.value?.let { billingRepo.updatePaymentMode(it, value) }
        }
    }

    private fun onBillChanged() {
        if (_settings.value.globalDiscountEnabled && _manualDiscountEnabled.value && !discountEdited) {
            _manualDiscountValue.value = configuredDiscountAmount().takeIf { it > 0.0 }?.toString().orEmpty()
        }
        viewModelScope.launch {
            refreshSummary()
            if (_orderStatus.value == OrderStatus.PLACED) {
                persistCurrent(OrderStatus.PLACED)
            }
        }
    }

    private suspend fun refreshSummary() {
        _summary.value = billingRepo.calculateSummary(
            lines = _lines.value,
            parcelEnabled = _parcelEnabled.value,
            parcelChargeValue = _parcelChargeValue.value.toDoubleOrNull() ?: _settings.value.parcelCharge,
            manualDiscountEnabled = _manualDiscountEnabled.value,
            manualDiscountValue = _manualDiscountValue.value.toDoubleOrNull() ?: 0.0,
            settings = _settings.value,
        )
    }

    private suspend fun autoSaveCurrent() {
        if (_lines.value.isEmpty()) return
        if (_settings.value.useTables && _selectedTable.value == null) return
        val targetStatus = _orderStatus.value ?: OrderStatus.DRAFT
        persistCurrent(targetStatus)
    }

    private suspend fun persistCurrent(status: OrderStatus): Long {
        val billType = if (_settings.value.useTables) BillType.TABLE else BillType.COUNTER
        val savedId = billingRepo.saveOrder(
            orderId = _orderId.value,
            billType = billType,
            tableInfo = _selectedTable.value,
            status = status,
            lines = _lines.value,
            parcelEnabled = _parcelEnabled.value,
            parcelChargeValue = _parcelChargeValue.value.toDoubleOrNull() ?: _settings.value.parcelCharge,
            manualDiscountEnabled = _manualDiscountEnabled.value,
            manualDiscountValue = _manualDiscountValue.value.toDoubleOrNull() ?: 0.0,
            paymentMode = _paymentMode.value,
        )
        _orderId.value = savedId
        _orderStatus.value = status
        refreshTableStates()
        return savedId
    }

    fun saveDraft(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (_lines.value.isEmpty()) return@launch
            persistCurrent(OrderStatus.DRAFT)
            onDone()
        }
    }

    fun placeOrder(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            if (_lines.value.isEmpty()) return@launch
            val savedId = persistCurrent(OrderStatus.PLACED)
            onDone(savedId)
        }
    }

    fun completeCounterBill(onDone: (Long) -> Unit = {}) {
        viewModelScope.launch {
            if (_lines.value.isEmpty()) return@launch
            val savedId = persistCurrent(OrderStatus.COMPLETED)
            csvManager.onOrderCompleted()
            _orderId.value = null
            _orderStatus.value = null
            _lines.value = emptyList()
            resetBillAdjustments()
            _paymentMode.value = ""
            refreshSummary()
            onDone(savedId)
        }
    }

    fun completeTableBill(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (_orderId.value == null) return@launch
            persistCurrent(OrderStatus.COMPLETED)
            csvManager.onOrderCompleted()
            _orderId.value = null
            _orderStatus.value = null
            _lines.value = emptyList()
            resetBillAdjustments()
            _paymentMode.value = ""
            refreshTableStates()
            refreshSummary()
            onDone()
        }
    }

    fun updatePlacedOrder(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (_orderId.value == null) return@launch
            persistCurrent(OrderStatus.PLACED)
            onDone()
        }
    }

    fun clearCurrent(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _orderId.value?.let { billingRepo.cancelOrder(it) }
            _orderId.value = null
            _orderStatus.value = null
            _lines.value = emptyList()
            resetBillAdjustments()
            _paymentMode.value = ""
            refreshTableStates()
            refreshSummary()
            onDone()
        }
    }
}

@HiltViewModel
class BulkOrdersViewModel @Inject constructor(
    private val bulkRepo: BulkOrderRepository,
    private val paymentMethodRepo: PaymentMethodRepository,
    private val menuRepo: MenuRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    val orders = bulkRepo.getAll().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val paymentMethods = paymentMethodRepo.getEnabled().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val menuItems = menuRepo.getAllItems().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val receiptFields = settingsRepo.getReceiptFields().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    private val _billingSettings = MutableStateFlow(BillingSettings())
    val billingSettings: StateFlow<BillingSettings> = _billingSettings.asStateFlow()
    private val _receiptPreviewSettings = MutableStateFlow(ReceiptPreviewSettings())
    val receiptPreviewSettings: StateFlow<ReceiptPreviewSettings> = _receiptPreviewSettings.asStateFlow()

    init {
        viewModelScope.launch {
            paymentMethodRepo.ensureDefaults()
            refreshBillingSettings()
            refreshReceiptPreviewSettings()
        }
    }

    private suspend fun refreshBillingSettings() {
        _billingSettings.value = BillingSettings(
            gstEnabled = settingsRepo.get(SettingsRepository.KEY_GST_ENABLED) == "true",
            cgstPercentage = settingsRepo.get(SettingsRepository.KEY_CGST_PERCENTAGE)?.toDoubleOrNull() ?: 2.5,
            sgstPercentage = settingsRepo.get(SettingsRepository.KEY_SGST_PERCENTAGE)?.toDoubleOrNull() ?: 2.5,
        )
    }

    private suspend fun refreshReceiptPreviewSettings() {
        _receiptPreviewSettings.value = ReceiptPreviewSettings(
            orderShowOrderNo = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_ORDER_NO) != "false",
            orderShowDateTime = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_DATETIME) != "false",
            orderShowTable = false,
            orderShowItems = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_ITEMS) != "false",
            orderShowTotal = settingsRepo.get(SettingsRepository.KEY_RECEIPT_SHOW_TOTAL) != "false",
            orderItemSize = settingsRepo.get(SettingsRepository.KEY_ORDER_ITEM_SIZE) ?: "Normal",
            orderItemBold = settingsRepo.get(SettingsRepository.KEY_ORDER_ITEM_BOLD) == "true",
            orderDotsTop = settingsRepo.get(SettingsRepository.KEY_ORDER_DOTS_TOP)?.toIntOrNull() ?: 1,
            orderDotsBottom = settingsRepo.get(SettingsRepository.KEY_ORDER_DOTS_BOTTOM)?.toIntOrNull() ?: 2,
            kitchenShowOrderNo = false,
            kitchenShowDateTime = false,
            kitchenItemSize = "Normal",
            kitchenItemBold = false,
            paperChars = if (settingsRepo.get(SettingsRepository.KEY_PAPER_WIDTH) == "80") 48 else 32,
        )
    }

    fun saveOrder(
        existingId: Long?,
        customerName: String,
        phone: String,
        address: String,
        eventDate: String,
        eventTime: String,
        type: BulkOrderType,
        orderDetails: String,
        lineItems: List<BulkOrderItemInput>,
        deliveryCharge: Double,
        includeGst: Boolean,
        status: BulkOrderStatus,
        notes: String,
        initialPaymentAmount: Double = 0.0,
        initialPaymentMode: String = "",
        onDone: (Long) -> Unit = {},
    ) {
        viewModelScope.launch {
            val itemsSubtotal = lineItems.sumOf { it.lineAmount.coerceAtLeast(0.0) }
            val normalizedDelivery = if (type == BulkOrderType.DELIVERY) deliveryCharge.coerceAtLeast(0.0) else 0.0
            val taxable = itemsSubtotal + normalizedDelivery
            val cgstPct = settingsRepo.get(SettingsRepository.KEY_CGST_PERCENTAGE)?.toDoubleOrNull() ?: 2.5
            val sgstPct = settingsRepo.get(SettingsRepository.KEY_SGST_PERCENTAGE)?.toDoubleOrNull() ?: 2.5
            val cgst = if (includeGst) taxable * cgstPct / 100.0 else 0.0
            val sgst = if (includeGst) taxable * sgstPct / 100.0 else 0.0
            val total = taxable + cgst + sgst
            val requestedStatus = resolveBulkOrderStatus(status, total, initialPaymentAmount)
            val id = bulkRepo.upsertOrder(
                existingId = existingId,
                customerName = customerName,
                phone = phone,
                address = address,
                eventDate = eventDate,
                eventTime = eventTime,
                type = type,
                orderDetails = orderDetails,
                deliveryCharge = normalizedDelivery,
                includeGst = includeGst,
                subtotalAmount = taxable,
                cgstAmount = cgst,
                sgstAmount = sgst,
                totalAmount = total,
                status = requestedStatus,
                internalNotes = notes,
                items = lineItems,
            )
            bulkRepo.replacePaymentSummary(id, initialPaymentAmount, initialPaymentMode, "Advance paid")
            onDone(id)
        }
    }

    fun addPayment(orderId: Long, label: String, amount: Double, mode: String) {
        viewModelScope.launch {
            bulkRepo.addPayment(orderId, label, amount, mode)
            val order = bulkRepo.getById(orderId) ?: return@launch
            val nextStatus = when {
                order.paidAmount >= order.order.totalAmount -> BulkOrderStatus.PAID
                else -> order.order.status
            }
            bulkRepo.upsertOrder(
                existingId = order.order.id,
                customerName = order.order.customerName,
                phone = order.order.phone,
                address = order.order.address,
                eventDate = order.order.eventDate,
                eventTime = order.order.eventTime,
                type = order.order.type,
                orderDetails = order.order.orderDetails,
                deliveryCharge = order.order.deliveryCharge,
                includeGst = order.order.includeGst,
                subtotalAmount = order.order.subtotalAmount,
                cgstAmount = order.order.cgstAmount,
                sgstAmount = order.order.sgstAmount,
                totalAmount = order.order.totalAmount,
                status = nextStatus,
                internalNotes = order.order.internalNotes,
                items = order.items.map { it.toInput() },
            )
        }
    }

    fun updatePaymentSummary(orderId: Long, amount: Double, mode: String) {
        viewModelScope.launch {
            val order = bulkRepo.getById(orderId) ?: return@launch
            bulkRepo.replacePaymentSummary(orderId, amount, mode, "Advance paid")
            val refreshed = bulkRepo.getById(orderId) ?: return@launch
            val nextStatus = resolveBulkOrderStatus(refreshed.order.status, refreshed.order.totalAmount, amount)
            bulkRepo.upsertOrder(
                existingId = refreshed.order.id,
                customerName = refreshed.order.customerName,
                phone = refreshed.order.phone,
                address = refreshed.order.address,
                eventDate = refreshed.order.eventDate,
                eventTime = refreshed.order.eventTime,
                type = refreshed.order.type,
                orderDetails = refreshed.order.orderDetails,
                deliveryCharge = refreshed.order.deliveryCharge,
                includeGst = refreshed.order.includeGst,
                subtotalAmount = refreshed.order.subtotalAmount,
                cgstAmount = refreshed.order.cgstAmount,
                sgstAmount = refreshed.order.sgstAmount,
                totalAmount = refreshed.order.totalAmount,
                status = nextStatus,
                internalNotes = refreshed.order.internalNotes,
                items = refreshed.items.map { it.toInput() },
            )
        }
    }

    fun updateStatus(order: BulkOrderWithPayments, status: BulkOrderStatus) {
        viewModelScope.launch {
            bulkRepo.upsertOrder(
                existingId = order.order.id,
                customerName = order.order.customerName,
                phone = order.order.phone,
                address = order.order.address,
                eventDate = order.order.eventDate,
                eventTime = order.order.eventTime,
                type = order.order.type,
                orderDetails = order.order.orderDetails,
                deliveryCharge = order.order.deliveryCharge,
                includeGst = order.order.includeGst,
                subtotalAmount = order.order.subtotalAmount,
                cgstAmount = order.order.cgstAmount,
                sgstAmount = order.order.sgstAmount,
                totalAmount = order.order.totalAmount,
                status = status,
                internalNotes = order.order.internalNotes,
                items = order.items.map { it.toInput() },
            )
        }
    }

    fun deleteOrder(order: BulkOrderWithPayments) {
        viewModelScope.launch {
            bulkRepo.delete(order.order)
        }
    }

    private fun resolveBulkOrderStatus(
        requestedStatus: BulkOrderStatus,
        totalAmount: Double,
        paidAmount: Double,
    ): BulkOrderStatus {
        return when {
            totalAmount > 0.0 && paidAmount >= totalAmount -> BulkOrderStatus.PAID
            paidAmount > 0.0 -> BulkOrderStatus.CONFIRMED
            requestedStatus == BulkOrderStatus.DELIVERED || requestedStatus == BulkOrderStatus.CANCELLED -> requestedStatus
            requestedStatus == BulkOrderStatus.PAID -> BulkOrderStatus.PENDING
            else -> requestedStatus
        }
    }
}
