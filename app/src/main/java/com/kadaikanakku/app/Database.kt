package com.kadaikanakku.app

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// ENTITIES
// ─────────────────────────────────────────────────────────────────────────────

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "menu_items",
    foreignKeys = [ForeignKey(
        entity = Category::class,
        parentColumns = ["id"],
        childColumns = ["categoryId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("categoryId")]
)
data class MenuItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val price: Double,
    val categoryId: Long? = null,
    val isAvailable: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(tableName = "tables")
data class TableInfo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, // up to 3 chars alphanumeric
    val sortOrder: Int = 0
)

enum class OrderStatus { DRAFT, PLACED, COMPLETED }
enum class BillType { TABLE, COUNTER }

@Entity(tableName = "orders")
data class Order(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String, // ORD-YYYYMMDD-001
    val tableId: Long,
    val tableName: String, // snapshot at time of order
    val billType: BillType = BillType.TABLE,
    val status: OrderStatus = OrderStatus.DRAFT,
    val totalAmount: Double = 0.0, // item total (before GST/discount)
    val discountAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val finalTotal: Double = 0.0, // after discount + GST
    val parcelEnabled: Boolean = false,
    val parcelChargeAmount: Double = 0.0,
    val manualDiscountEnabled: Boolean = false,
    val manualDiscountValue: Double = 0.0,
    val paymentMode: String = "", // "GPay", "Cash", or custom alphanumeric (max 10)
    val createdAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    val completedAt: String? = null
)

@Entity(
    tableName = "order_items",
    foreignKeys = [ForeignKey(
        entity = Order::class,
        parentColumns = ["id"],
        childColumns = ["orderId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("orderId")]
)
data class OrderItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val menuItemId: Long,
    val menuItemName: String, // snapshot
    val price: Double, // snapshot
    val quantity: Int,
    val customLineAmount: Double? = null,
    val sortOrder: Int = 0,
) {
    val lineTotal: Double get() = customLineAmount ?: (price * quantity)
    val isCustomAmount: Boolean get() = customLineAmount != null
}

@Entity(tableName = "shop_spends")
data class ShopSpend(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemName: String,
    val amount: Double,
    val date: String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE),
    val createdAt: String = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
)

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "receipt_fields")
data class ReceiptField(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fieldName: String,
    val fieldValue: String,
    val isEnabled: Boolean = true,
    val isHeader: Boolean = true,
    val sortOrder: Int = 0,
    val fontSize: String = "Normal", // "Normal", "Large", "Double"
    val isBold: Boolean = false,
    val receiptType: String = "order" // "order" or "kitchen"
)

// Relation
data class OrderWithItems(
    @Embedded val order: Order,
    @Relation(parentColumn = "id", entityColumn = "orderId")
    val items: List<OrderItem>
)

data class MenuItemSales(
    val menuItemId: Long,
    val quantitySold: Int,
)

// ─────────────────────────────────────────────────────────────────────────────
// TYPE CONVERTERS
// ─────────────────────────────────────────────────────────────────────────────

class Converters {
    @TypeConverter
    fun fromOrderStatus(status: OrderStatus): String = status.name

    @TypeConverter
    fun toOrderStatus(value: String): OrderStatus = OrderStatus.valueOf(value)

    @TypeConverter
    fun fromBillType(type: BillType): String = type.name

    @TypeConverter
    fun toBillType(value: String): BillType = BillType.valueOf(value)

    @TypeConverter
    fun fromBulkOrderType(type: BulkOrderType): String = type.name

    @TypeConverter
    fun toBulkOrderType(value: String): BulkOrderType = BulkOrderType.valueOf(value)

    @TypeConverter
    fun fromBulkOrderStatus(status: BulkOrderStatus): String = status.name

    @TypeConverter
    fun toBulkOrderStatus(value: String): BulkOrderStatus = BulkOrderStatus.valueOf(value)

    @TypeConverter
    fun fromBulkOrderItemSource(source: BulkOrderItemSource): String = source.name

    @TypeConverter
    fun toBulkOrderItemSource(value: String): BulkOrderItemSource = BulkOrderItemSource.valueOf(value)
}

// ─────────────────────────────────────────────────────────────────────────────
// DAOs
// ─────────────────────────────────────────────────────────────────────────────

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    fun getAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC")
    suspend fun getAllSync(): List<Category>

    @Insert
    suspend fun insert(category: Category): Long

    @Update
    suspend fun update(category: Category)

    @Delete
    suspend fun delete(category: Category)

    @Query("UPDATE categories SET sortOrder = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Int)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(categories: List<Category>)
}

@Dao
interface MenuItemDao {
    @Query("SELECT * FROM menu_items WHERE categoryId = :categoryId ORDER BY sortOrder ASC")
    fun getByCategory(categoryId: Long): Flow<List<MenuItem>>

    @Query("SELECT * FROM menu_items WHERE isAvailable = 1 ORDER BY sortOrder ASC")
    fun getAvailable(): Flow<List<MenuItem>>

    @Query("SELECT * FROM menu_items ORDER BY sortOrder ASC")
    fun getAll(): Flow<List<MenuItem>>

    @Query("SELECT * FROM menu_items ORDER BY sortOrder ASC")
    suspend fun getAllSync(): List<MenuItem>

    @Insert
    suspend fun insert(item: MenuItem): Long

    @Update
    suspend fun update(item: MenuItem)

    @Delete
    suspend fun delete(item: MenuItem)

    @Query("UPDATE menu_items SET isAvailable = :available WHERE id = :id")
    suspend fun setAvailability(id: Long, available: Boolean)

    @Query("UPDATE menu_items SET sortOrder = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Int)

    @Query("DELETE FROM menu_items WHERE categoryId = :categoryId")
    suspend fun deleteByCategoryId(categoryId: Long)

    @Query("DELETE FROM menu_items")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(items: List<MenuItem>)
}

@Dao
interface TableDao {
    @Query("SELECT * FROM tables ORDER BY sortOrder ASC")
    fun getAll(): Flow<List<TableInfo>>

    @Query("SELECT * FROM tables ORDER BY sortOrder ASC")
    suspend fun getAllSync(): List<TableInfo>

    @Insert
    suspend fun insert(table: TableInfo): Long

    @Update
    suspend fun update(table: TableInfo)

    @Delete
    suspend fun delete(table: TableInfo)

    @Query("UPDATE tables SET sortOrder = :order WHERE id = :id")
    suspend fun updateSortOrder(id: Long, order: Int)

    @Query("DELETE FROM tables")
    suspend fun deleteAll()
}

@Dao
interface OrderDao {
    @Insert
    suspend fun insertOrder(order: Order): Long

    @Update
    suspend fun updateOrder(order: Order)

    @Insert
    suspend fun insertOrderItems(items: List<OrderItem>)

    @Query("DELETE FROM order_items WHERE orderId = :orderId")
    suspend fun deleteOrderItems(orderId: Long)

    @Delete
    suspend fun deleteOrder(order: Order)

    @Transaction
    @Query("SELECT * FROM orders WHERE id = :orderId")
    suspend fun getOrderWithItems(orderId: Long): OrderWithItems?

    @Transaction
    @Query("SELECT * FROM orders WHERE tableId = :tableId AND status != 'COMPLETED' LIMIT 1")
    suspend fun getActiveOrderForTable(tableId: Long): OrderWithItems?

    @Transaction
    @Query("SELECT * FROM orders WHERE billType = 'COUNTER' AND status != 'COMPLETED' ORDER BY createdAt DESC LIMIT 1")
    suspend fun getActiveCounterOrder(): OrderWithItems?

    @Transaction
    @Query("SELECT * FROM orders WHERE status = 'COMPLETED' AND completedAt LIKE :datePrefix || '%' ORDER BY completedAt DESC")
    fun getCompletedOrdersForDate(datePrefix: String): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getAllCompletedOrders(): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE status = 'COMPLETED' ORDER BY completedAt DESC")
    suspend fun getAllCompletedOrdersSync(): List<OrderWithItems>

    @Transaction
    @Query("SELECT * FROM orders WHERE status = 'COMPLETED' AND completedAt >= :startDate ORDER BY completedAt DESC")
    fun getCompletedOrdersSince(startDate: String): Flow<List<OrderWithItems>>

    @Transaction
    @Query("SELECT * FROM orders WHERE status = 'COMPLETED' AND completedAt >= :startDate AND completedAt < :endExclusive ORDER BY completedAt DESC")
    fun getCompletedOrdersBetween(startDate: String, endExclusive: String): Flow<List<OrderWithItems>>

    @Query("SELECT * FROM orders WHERE status != 'COMPLETED'")
    suspend fun getAllActiveOrders(): List<Order>

    @Query("""
        SELECT oi.menuItemId AS menuItemId, SUM(oi.quantity) AS quantitySold
        FROM order_items oi
        INNER JOIN orders o ON o.id = oi.orderId
        WHERE o.status = 'COMPLETED'
        GROUP BY oi.menuItemId
        ORDER BY quantitySold DESC
        LIMIT :limit
    """)
    fun getTopSellingItems(limit: Int): Flow<List<MenuItemSales>>

    @Query("SELECT COUNT(*) FROM orders WHERE completedAt LIKE :datePrefix || '%' AND status = 'COMPLETED'")
    suspend fun getOrderCountForDate(datePrefix: String): Int

    @Query("""
        SELECT COALESCE(SUM(COALESCE(NULLIF(finalTotal, 0), totalAmount)), 0.0) FROM orders 
        WHERE status = 'COMPLETED' AND completedAt >= :startDate
    """)
    suspend fun getRevenueSince(startDate: String): Double

    @Query("""
        SELECT COALESCE(SUM(COALESCE(NULLIF(finalTotal, 0), totalAmount)), 0.0) FROM orders
        WHERE status = 'COMPLETED' AND completedAt >= :startDate AND completedAt < :endExclusive
    """)
    suspend fun getRevenueBetween(startDate: String, endExclusive: String): Double

    @Query("""
        SELECT COALESCE(SUM(COALESCE(NULLIF(finalTotal, 0), totalAmount)), 0.0) FROM orders 
        WHERE status = 'COMPLETED' AND completedAt LIKE :datePrefix || '%'
    """)
    suspend fun getRevenueForDate(datePrefix: String): Double

    @Query("UPDATE orders SET paymentMode = :mode WHERE id = :orderId")
    suspend fun updatePaymentMode(orderId: Long, mode: String)

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("DELETE FROM order_items")
    suspend fun deleteAllOrderItems()

    @Insert
    suspend fun insertOrders(orders: List<Order>)
}

@Dao
interface ShopSpendDao {
    @Query("SELECT * FROM shop_spends ORDER BY createdAt DESC LIMIT 10")
    fun getLastTen(): Flow<List<ShopSpend>>

    @Query("SELECT * FROM shop_spends ORDER BY createdAt DESC")
    fun getAll(): Flow<List<ShopSpend>>

    @Query("SELECT * FROM shop_spends ORDER BY createdAt DESC")
    suspend fun getAllSync(): List<ShopSpend>

    @Query("SELECT * FROM shop_spends WHERE date = :date ORDER BY createdAt DESC")
    fun getByDate(date: String): Flow<List<ShopSpend>>

    @Query("SELECT * FROM shop_spends WHERE date >= :startDate ORDER BY createdAt DESC")
    fun getSince(startDate: String): Flow<List<ShopSpend>>

    @Query("SELECT * FROM shop_spends WHERE date >= :startDate AND date <= :endDate ORDER BY createdAt DESC")
    fun getBetween(startDate: String, endDate: String): Flow<List<ShopSpend>>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM shop_spends WHERE date = :date")
    suspend fun getTotalForDate(date: String): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM shop_spends WHERE date >= :startDate")
    suspend fun getTotalSince(startDate: String): Double

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM shop_spends WHERE date >= :startDate AND date <= :endDate")
    suspend fun getTotalBetween(startDate: String, endDate: String): Double

    @Insert
    suspend fun insert(spend: ShopSpend): Long

    @Update
    suspend fun update(spend: ShopSpend)

    @Delete
    suspend fun delete(spend: ShopSpend)

    @Query("DELETE FROM shop_spends")
    suspend fun deleteAll()

    @Insert
    suspend fun insertAll(spends: List<ShopSpend>)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(setting: AppSettings)

    @Query("SELECT * FROM app_settings")
    suspend fun getAll(): List<AppSettings>

    @Query("DELETE FROM app_settings")
    suspend fun deleteAll()
}

@Dao
interface ReceiptFieldDao {
    @Query("SELECT * FROM receipt_fields ORDER BY sortOrder ASC")
    fun getAll(): Flow<List<ReceiptField>>

    @Query("SELECT * FROM receipt_fields WHERE isEnabled = 1 ORDER BY sortOrder ASC")
    suspend fun getEnabled(): List<ReceiptField>

    @Query("SELECT * FROM receipt_fields WHERE receiptType = :type ORDER BY sortOrder ASC")
    fun getByType(type: String): Flow<List<ReceiptField>>

    @Query("SELECT * FROM receipt_fields WHERE receiptType = :type AND isEnabled = 1 ORDER BY sortOrder ASC")
    suspend fun getEnabledByType(type: String): List<ReceiptField>

    @Insert
    suspend fun insert(field: ReceiptField): Long

    @Update
    suspend fun update(field: ReceiptField)

    @Delete
    suspend fun delete(field: ReceiptField)

    @Query("DELETE FROM receipt_fields")
    suspend fun deleteAll()
}

// ─────────────────────────────────────────────────────────────────────────────
// DATABASE
// ─────────────────────────────────────────────────────────────────────────────

@Database(
    entities = [
        Category::class,
        MenuItem::class,
        TableInfo::class,
        Order::class,
        OrderItem::class,
        ShopSpend::class,
        AppSettings::class,
        ReceiptField::class,
        PaymentMethod::class,
        BulkOrder::class,
        BulkOrderPayment::class,
        BulkOrderItem::class,
    ],
    version = 10,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class KadaiKanakkuDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun menuItemDao(): MenuItemDao
    abstract fun tableDao(): TableDao
    abstract fun orderDao(): OrderDao
    abstract fun shopSpendDao(): ShopSpendDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun receiptFieldDao(): ReceiptFieldDao
    abstract fun paymentMethodDao(): PaymentMethodDao
    abstract fun bulkOrderDao(): BulkOrderDao
    abstract fun bulkOrderPaymentDao(): BulkOrderPaymentDao
    abstract fun bulkOrderItemDao(): BulkOrderItemDao

    companion object {
        @Volatile
        private var INSTANCE: KadaiKanakkuDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN discountAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE orders ADD COLUMN cgstAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE orders ADD COLUMN sgstAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE orders ADD COLUMN finalTotal REAL NOT NULL DEFAULT 0.0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN paymentMode TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipt_fields ADD COLUMN fontSize TEXT NOT NULL DEFAULT 'Normal'")
                db.execSQL("ALTER TABLE receipt_fields ADD COLUMN isBold INTEGER NOT NULL DEFAULT 0")
                // Default the first header field (shop name) to Double size + bold
                db.execSQL("""
                    UPDATE receipt_fields SET fontSize = 'Double', isBold = 1
                    WHERE isHeader = 1 AND sortOrder = (
                        SELECT MIN(sortOrder) FROM receipt_fields WHERE isHeader = 1
                    )
                """.trimIndent())
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipt_fields ADD COLUMN receiptType TEXT NOT NULL DEFAULT 'order'")
                // Seed a bold Double-size 'KITCHEN ORDER' header for kitchen receipts
                db.execSQL("""
                    INSERT INTO receipt_fields (fieldName, fieldValue, isEnabled, isHeader, sortOrder, fontSize, isBold, receiptType)
                    VALUES ('Title', 'KITCHEN ORDER', 1, 1, 0, 'Double', 1, 'kitchen')
                """.trimIndent())
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN billType TEXT NOT NULL DEFAULT 'TABLE'")
                db.execSQL("ALTER TABLE orders ADD COLUMN parcelEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE orders ADD COLUMN parcelChargeAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE order_items ADD COLUMN customLineAmount REAL")
                db.execSQL("ALTER TABLE order_items ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payment_methods (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bulk_orders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        customerName TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        address TEXT NOT NULL,
                        eventDate TEXT NOT NULL,
                        type TEXT NOT NULL,
                        orderDetails TEXT NOT NULL,
                        includeGst INTEGER NOT NULL,
                        subtotalAmount REAL NOT NULL,
                        cgstAmount REAL NOT NULL,
                        sgstAmount REAL NOT NULL,
                        totalAmount REAL NOT NULL,
                        status TEXT NOT NULL,
                        internalNotes TEXT NOT NULL,
                        createdAt TEXT NOT NULL,
                        updatedAt TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bulk_order_payments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        bulkOrderId INTEGER NOT NULL,
                        entryLabel TEXT NOT NULL,
                        amount REAL NOT NULL,
                        paymentMode TEXT NOT NULL,
                        createdAt TEXT NOT NULL,
                        FOREIGN KEY(bulkOrderId) REFERENCES bulk_orders(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bulk_order_payments_bulkOrderId ON bulk_order_payments(bulkOrderId)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN manualDiscountEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE orders ADD COLUMN manualDiscountValue REAL NOT NULL DEFAULT 0.0")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS menu_items_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        price REAL NOT NULL,
                        categoryId INTEGER,
                        isAvailable INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        FOREIGN KEY(categoryId) REFERENCES categories(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO menu_items_new (id, name, price, categoryId, isAvailable, sortOrder)
                    SELECT id, name, price, categoryId, isAvailable, sortOrder FROM menu_items
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE menu_items")
                db.execSQL("ALTER TABLE menu_items_new RENAME TO menu_items")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_menu_items_categoryId ON menu_items(categoryId)")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bulk_orders ADD COLUMN deliveryCharge REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bulk_order_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        bulkOrderId INTEGER NOT NULL,
                        menuItemId INTEGER,
                        itemName TEXT NOT NULL,
                        source TEXT NOT NULL,
                        quantity REAL,
                        rate REAL NOT NULL,
                        lineAmount REAL NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        FOREIGN KEY(bulkOrderId) REFERENCES bulk_orders(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bulk_order_items_bulkOrderId ON bulk_order_items(bulkOrderId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bulk_order_items_menuItemId ON bulk_order_items(menuItemId)")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bulk_orders ADD COLUMN eventTime TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): KadaiKanakkuDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    KadaiKanakkuDatabase::class.java,
                    "kadaikanakku_database"
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
