@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kadaikanakku.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val adminDisplayDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

fun formatAdminDate(date: LocalDate?): String = date?.format(adminDisplayDateFormatter).orEmpty()

fun formatAdminDateTime(isoDateTime: String?): String {
    if (isoDateTime == null) return ""
    return try {
        val ldt = LocalDateTime.parse(isoDateTime, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        ldt.format(DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a"))
    } catch (_: Exception) {
        isoDateTime
    }
}

fun sanitizeAdminInput(input: String, maxLen: Int = 50): String {
    return input.filter { c ->
        c.isLetterOrDigit() || c in " -./()&@#:+₹%"
    }.take(maxLen)
}

@Composable
fun AdminFilterCard(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandedChange(!expanded) }
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort & Filter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse filters" else "Expand filters",
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun AdminDateFilterControls(
    filter: AdminDateFilterState,
    onDateModeChange: (AdminDateMode) -> Unit,
    onSingleDateChange: (LocalDate?) -> Unit,
    onFromDateChange: (LocalDate?) -> Unit,
    onToDateChange: (LocalDate?) -> Unit,
) {
    var pickerTarget by remember { mutableStateOf<AdminDatePickerTarget?>(null) }

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = filter.dateMode == AdminDateMode.SINGLE,
            onClick = { onDateModeChange(AdminDateMode.SINGLE) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
        ) {
            Text("Single date")
        }
        SegmentedButton(
            selected = filter.dateMode == AdminDateMode.RANGE,
            onClick = { onDateModeChange(AdminDateMode.RANGE) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
        ) {
            Text("Date range")
        }
    }

    when (filter.dateMode) {
        AdminDateMode.SINGLE -> {
            DateButtonRow(
                label = filter.singleDate?.let(::formatAdminDate).orEmpty().ifBlank { "Select date" },
                onClick = { pickerTarget = AdminDatePickerTarget.SINGLE },
                onClear = if (filter.singleDate != null) ({ onSingleDateChange(null) }) else null,
            )
        }
        AdminDateMode.RANGE -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateButtonRow(
                    label = filter.fromDate?.let(::formatAdminDate).orEmpty().ifBlank { "From" },
                    onClick = { pickerTarget = AdminDatePickerTarget.FROM },
                    onClear = if (filter.fromDate != null) ({ onFromDateChange(null) }) else null,
                    modifier = Modifier.weight(1f),
                )
                DateButtonRow(
                    label = filter.toDate?.let(::formatAdminDate).orEmpty().ifBlank { "To" },
                    onClick = { pickerTarget = AdminDatePickerTarget.TO },
                    onClear = if (filter.toDate != null) ({ onToDateChange(null) }) else null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    pickerTarget?.let { target ->
        val initialDate = when (target) {
            AdminDatePickerTarget.SINGLE -> filter.singleDate ?: LocalDate.now()
            AdminDatePickerTarget.FROM -> filter.fromDate ?: LocalDate.now().withDayOfMonth(1)
            AdminDatePickerTarget.TO -> filter.toDate ?: filter.fromDate ?: LocalDate.now()
        }
        AdminLocalDatePicker(
            initialDate = initialDate,
            onDateSelected = { selected ->
                when (target) {
                    AdminDatePickerTarget.SINGLE -> onSingleDateChange(selected)
                    AdminDatePickerTarget.FROM -> onFromDateChange(selected)
                    AdminDatePickerTarget.TO -> onToDateChange(selected)
                }
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun DateButtonRow(
    label: String,
    onClick: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.CalendarToday, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(label)
        }
        if (onClear != null) {
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Close, contentDescription = "Clear date")
            }
        }
    }
}

@Composable
fun AdminDateSummary(filter: AdminDateFilterState, countLabel: String, totalLabel: String) {
    val dateLabel = when (filter.dateMode) {
        AdminDateMode.SINGLE -> formatAdminDate(filter.singleDate).ifBlank { "No date selected" }
        AdminDateMode.RANGE -> {
            val from = formatAdminDate(filter.fromDate)
            val to = formatAdminDate(filter.toDate)
            when {
                from.isNotBlank() && to.isNotBlank() -> "$from - $to"
                from.isNotBlank() -> "From $from"
                to.isNotBlank() -> "Until $to"
                else -> "All dates"
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(dateLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(countLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.weight(1f))
            Text(totalLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AdminLocalDatePicker(
    initialDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    key(initialDate) {
        val datePickerState = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = java.time.Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onDateSelected(date)
                    }
                    onDismiss()
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            },
        ) {
            androidx.compose.material3.DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun EmptyAdminState(message: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private enum class AdminDatePickerTarget { SINGLE, FROM, TO }
