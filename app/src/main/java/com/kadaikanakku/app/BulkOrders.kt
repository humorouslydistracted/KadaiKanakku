package com.kadaikanakku.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class BulkOrderType { DELIVERY, PICKUP }
enum class BulkOrderStatus { PENDING, CONFIRMED, PAID, DELIVERED, CANCELLED }
enum class BulkOrderItemSource { MENU, MANUAL_QUANTITY, MANUAL_AMOUNT }

@Entity(tableName = "bulk_orders")
data class BulkOrder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val phone: String,
    val address: String = "",
    val eventDate: String,
    val eventTime: String = "",
    val type: BulkOrderType = BulkOrderType.DELIVERY,
    val orderDetails: String,
    val deliveryCharge: Double = 0.0,
    val includeGst: Boolean = false,
    val subtotalAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val status: BulkOrderStatus = BulkOrderStatus.PENDING,
    val internalNotes: String = "",
    val createdAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    val updatedAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
)

@Entity(
    tableName = "bulk_order_items",
    foreignKeys = [ForeignKey(
        entity = BulkOrder::class,
        parentColumns = ["id"],
        childColumns = ["bulkOrderId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("bulkOrderId"), Index("menuItemId")],
)
data class BulkOrderItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bulkOrderId: Long,
    val menuItemId: Long? = null,
    val itemName: String,
    val source: BulkOrderItemSource = BulkOrderItemSource.MANUAL_QUANTITY,
    val quantity: Double? = null,
    val rate: Double = 0.0,
    val lineAmount: Double,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "bulk_order_payments",
    foreignKeys = [ForeignKey(
        entity = BulkOrder::class,
        parentColumns = ["id"],
        childColumns = ["bulkOrderId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("bulkOrderId")],
)
data class BulkOrderPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bulkOrderId: Long,
    val entryLabel: String = "Payment",
    val amount: Double,
    val paymentMode: String,
    val createdAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
)

data class BulkOrderWithPayments(
    @Embedded val order: BulkOrder,
    @Relation(parentColumn = "id", entityColumn = "bulkOrderId")
    val items: List<BulkOrderItem>,
    @Relation(parentColumn = "id", entityColumn = "bulkOrderId")
    val payments: List<BulkOrderPayment>,
) {
    val paidAmount: Double get() = payments.sumOf { it.amount }
    val pendingAmount: Double get() = (order.totalAmount - paidAmount).coerceAtLeast(0.0)
}

data class BulkOrderItemInput(
    val menuItemId: Long? = null,
    val itemName: String,
    val source: BulkOrderItemSource,
    val quantity: Double? = null,
    val rate: Double = 0.0,
    val lineAmount: Double,
)

@Dao
interface BulkOrderDao {
    @Insert
    suspend fun insert(order: BulkOrder): Long

    @Update
    suspend fun update(order: BulkOrder)

    @Delete
    suspend fun delete(order: BulkOrder)

    @Transaction
    @Query("SELECT * FROM bulk_orders ORDER BY eventDate ASC, eventTime ASC, createdAt DESC")
    fun getAll(): Flow<List<BulkOrderWithPayments>>

    @Transaction
    @Query("SELECT * FROM bulk_orders WHERE eventDate = :date ORDER BY eventTime ASC, createdAt DESC")
    fun getByDate(date: String): Flow<List<BulkOrderWithPayments>>

    @Transaction
    @Query("SELECT * FROM bulk_orders WHERE id = :orderId")
    suspend fun getById(orderId: Long): BulkOrderWithPayments?

    @Transaction
    @Query("SELECT * FROM bulk_orders ORDER BY eventDate ASC, eventTime ASC, createdAt DESC")
    suspend fun getAllSync(): List<BulkOrderWithPayments>

    @Query("DELETE FROM bulk_orders")
    suspend fun deleteAll()

    @Query("SELECT DISTINCT eventDate FROM bulk_orders")
    suspend fun getAllEventDates(): List<String>
}

@Dao
interface BulkOrderItemDao {
    @Insert
    suspend fun insertAll(items: List<BulkOrderItem>)

    @Query("DELETE FROM bulk_order_items WHERE bulkOrderId = :bulkOrderId")
    suspend fun deleteForOrder(bulkOrderId: Long)

    @Query("DELETE FROM bulk_order_items")
    suspend fun deleteAll()
}

@Dao
interface BulkOrderPaymentDao {
    @Insert
    suspend fun insert(payment: BulkOrderPayment): Long

    @Update
    suspend fun update(payment: BulkOrderPayment)

    @Delete
    suspend fun delete(payment: BulkOrderPayment)

    @Query("DELETE FROM bulk_order_payments WHERE bulkOrderId = :bulkOrderId")
    suspend fun deleteForOrder(bulkOrderId: Long)

    @Query("DELETE FROM bulk_order_payments")
    suspend fun deleteAll()
}

fun BulkOrderWithPayments.needsReminder(today: LocalDate = LocalDate.now()): Boolean {
    val event = runCatching { LocalDate.parse(order.eventDate) }.getOrNull() ?: return false
    return event.isAfter(today) &&
        order.status != BulkOrderStatus.DELIVERED &&
        order.status != BulkOrderStatus.CANCELLED
}

fun BulkOrderWithPayments.displayDetails(): String = buildBulkOrderDetails(items, order.orderDetails)

fun buildBulkOrderDetails(items: List<BulkOrderItem>, freeTextDetails: String): String {
    val structured = items
        .sortedBy { it.sortOrder }
        .joinToString("\n") { item ->
            when (item.source) {
                BulkOrderItemSource.MANUAL_AMOUNT -> "${item.itemName} - Rs.${"%.2f".format(item.lineAmount)}"
                else -> {
                    val quantityText = formatBulkQuantity(item.quantity)
                    "${item.itemName} x$quantityText @ Rs.${"%.2f".format(item.rate)} = Rs.${"%.2f".format(item.lineAmount)}"
                }
            }
        }
        .trim()
    val text = freeTextDetails.trim()
    return listOf(structured.takeIf { it.isNotBlank() }, text.takeIf { it.isNotBlank() })
        .filterNotNull()
        .joinToString("\n")
}

fun BulkOrderItem.toInput(): BulkOrderItemInput = BulkOrderItemInput(
    menuItemId = menuItemId,
    itemName = itemName,
    source = source,
    quantity = quantity,
    rate = rate,
    lineAmount = lineAmount,
)

fun formatBulkQuantity(quantity: Double?): String {
    if (quantity == null) return ""
    return if (quantity % 1.0 == 0.0) quantity.toInt().toString() else "%.2f".format(quantity).trimEnd('0').trimEnd('.')
}

fun formatBulkEventDateTime(eventDate: String, eventTime: String): String {
    val dateText = runCatching {
        LocalDate.parse(eventDate).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
    }.getOrDefault(eventDate)
    if (eventTime.isBlank()) return dateText
    val timeText = runCatching {
        LocalTime.parse(eventTime).format(DateTimeFormatter.ofPattern("hh:mm a"))
    }.getOrDefault(eventTime)
    return "$dateText $timeText"
}
