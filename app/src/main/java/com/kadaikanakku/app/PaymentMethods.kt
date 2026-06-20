package com.kadaikanakku.app

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "payment_methods")
data class PaymentMethod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
)

@Dao
interface PaymentMethodDao {
    @Query("SELECT * FROM payment_methods ORDER BY sortOrder ASC")
    fun getAll(): Flow<List<PaymentMethod>>

    @Query("SELECT * FROM payment_methods WHERE isEnabled = 1 ORDER BY sortOrder ASC")
    fun getEnabled(): Flow<List<PaymentMethod>>

    @Query("SELECT * FROM payment_methods ORDER BY sortOrder ASC")
    suspend fun getAllSync(): List<PaymentMethod>

    @Insert
    suspend fun insert(method: PaymentMethod): Long

    @Update
    suspend fun update(method: PaymentMethod)

    @Delete
    suspend fun delete(method: PaymentMethod)

    @Query("DELETE FROM payment_methods")
    suspend fun deleteAll()
}
