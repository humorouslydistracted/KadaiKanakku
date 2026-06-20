package com.kadaikanakku.app

import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class AdminDateMode { SINGLE, RANGE }

data class AdminDateFilterState(
    val dateMode: AdminDateMode = AdminDateMode.RANGE,
    val singleDate: LocalDate? = null,
    val fromDate: LocalDate? = LocalDate.now().withDayOfMonth(1),
    val toDate: LocalDate? = LocalDate.now(),
) {
    fun matches(isoDate: String?): Boolean {
        val date = isoDate?.take(10)?.let {
            runCatching { LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        } ?: return false
        return when (dateMode) {
            AdminDateMode.SINGLE -> singleDate?.let { date == it } ?: false
            AdminDateMode.RANGE -> {
                val afterFrom = fromDate == null || !date.isBefore(fromDate)
                val beforeTo = toDate == null || !date.isAfter(toDate)
                afterFrom && beforeTo
            }
        }
    }

    fun withDateMode(mode: AdminDateMode): AdminDateFilterState {
        val today = LocalDate.now()
        return when (mode) {
            AdminDateMode.SINGLE -> copy(
                dateMode = mode,
                singleDate = singleDate ?: today,
                fromDate = null,
                toDate = null,
            )
            AdminDateMode.RANGE -> copy(
                dateMode = mode,
                singleDate = null,
                fromDate = fromDate ?: today.withDayOfMonth(1),
                toDate = toDate ?: today,
            )
        }
    }

    companion object {
        fun currentMonth(): AdminDateFilterState = AdminDateFilterState()
    }
}

data class AdminLedgerFilterState(
    val dateFilter: AdminDateFilterState = AdminDateFilterState.currentMonth(),
    val billTypes: Set<BillType> = setOf(BillType.TABLE),
    val paymentModes: Set<String> = emptySet(),
)

enum class AnalysisSortColumn { ITEM, QTY, PERCENT, AMOUNT }

data class AnalysisSortState(
    val column: AnalysisSortColumn = AnalysisSortColumn.QTY,
    val ascending: Boolean = false,
)
