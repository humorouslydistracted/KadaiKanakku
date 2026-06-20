package com.kadaikanakku.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.sp

@Composable
fun AdminAnalysisSection(vm: AnalysisViewModel) {
    val filters by vm.dateFilter.collectAsState()
    val summary by vm.summary.collectAsState()
    val showAll by vm.showAll.collectAsState()
    val sortState by vm.sortState.collectAsState()
    var filtersExpanded by remember { mutableStateOf(false) }
    var showCategory by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Analysis", style = MaterialTheme.typography.titleLarge)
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
            countLabel = "${summary.itemSales.sumOf { it.quantity } + summary.orphanItemSales.sumOf { it.quantity }} qty",
            totalLabel = "₹${"%.0f".format(summary.net)} net",
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (summary.showDateHint) {
            Text(
                "No data in this date range. Imported older backups can still be checked by selecting older dates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                SummaryMetric("Revenue", summary.revenue, Olive)
                SummaryMetric("Spending", summary.spending, MaterialTheme.colorScheme.error)
                SummaryMetric("Net", summary.net, if (summary.net >= 0) Olive else MaterialTheme.colorScheme.error)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { showCategory = !showCategory }) {
                Text(if (showCategory) "📂 Category" else "📋 List")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        AnalysisHeader(sortState = sortState, onSortColumnClick = vm::onSortColumnClick)
        HorizontalDivider()

        val itemsToShow = if (showAll) summary.itemSales else summary.itemSales.take(20)
        val orphanItems = summary.orphanItemSales
        val totalQty = (summary.itemSales.sumOf { it.quantity } + orphanItems.sumOf { it.quantity }).coerceAtLeast(1)
        val primaryColor = MaterialTheme.colorScheme.primary
        val tertiaryColor = MaterialTheme.colorScheme.tertiary

        if (summary.itemSales.isEmpty() && orphanItems.isEmpty()) {
            EmptyAdminState("No sales found for the selected dates")
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                if (showCategory) {
                    val groups = buildCategoryGroups(
                        items = itemsToShow,
                        orphanItems = orphanItems,
                        totalQty = totalQty,
                        sortState = sortState,
                        primaryColor = primaryColor,
                        tertiaryColor = tertiaryColor,
                    )
                    groups.forEach { group ->
                        item(key = "header_${group.name}") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(group.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = group.color)
                                Text("${group.quantity}", modifier = Modifier.width(52.dp), fontWeight = FontWeight.Bold)
                                Text("${"%.1f".format(group.percent)}%", modifier = Modifier.width(62.dp), fontWeight = FontWeight.Bold, color = group.color)
                                Text("₹${"%.0f".format(group.amount)}", modifier = Modifier.width(86.dp), fontWeight = FontWeight.Bold, color = group.color)
                            }
                            HorizontalDivider(color = group.color.copy(alpha = 0.3f))
                        }
                        itemsIndexed(group.items, key = { _, sale -> "cat_${group.name}_${sale.name}" }) { index, sale ->
                            AnalysisRow(index + 1, sale, totalQty)
                        }
                    }
                } else {
                    itemsIndexed(itemsToShow, key = { _, sale -> sale.name }) { index, sale ->
                        AnalysisRow(index + 1, sale, totalQty)
                    }
                    if (orphanItems.isNotEmpty()) {
                        item("orph_divider") {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text(
                                "Items not in menu",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                        itemsIndexed(orphanItems, key = { _, sale -> "orphan_${sale.name}" }) { index, sale ->
                            AnalysisRow(itemsToShow.size + index + 1, sale, totalQty)
                        }
                    }
                }
            }
        }

        if (summary.itemSales.size > 20 && !showAll) {
            TextButton(onClick = { vm.toggleShowAll() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Show All (${summary.itemSales.size} items)")
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: Double, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text("₹${"%.0f".format(value)}", fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun AnalysisHeader(
    sortState: AnalysisSortState,
    onSortColumnClick: (AnalysisSortColumn) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("#", modifier = Modifier.width(28.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SortHeaderCell("Item", AnalysisSortColumn.ITEM, sortState, onSortColumnClick, Modifier.weight(1f))
        SortHeaderCell("Qty", AnalysisSortColumn.QTY, sortState, onSortColumnClick, Modifier.width(52.dp))
        SortHeaderCell("%", AnalysisSortColumn.PERCENT, sortState, onSortColumnClick, Modifier.width(62.dp))
        SortHeaderCell("Amount", AnalysisSortColumn.AMOUNT, sortState, onSortColumnClick, Modifier.width(86.dp))
    }
}

@Composable
private fun SortHeaderCell(
    label: String,
    column: AnalysisSortColumn,
    sortState: AnalysisSortState,
    onSortColumnClick: (AnalysisSortColumn) -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier = modifier.clickable { onSortColumnClick(column) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        if (sortState.column == column) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = if (sortState.ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = null,
                modifier = Modifier.width(12.dp),
            )
        }
    }
}

@Composable
private fun AnalysisRow(index: Int, sale: AnalysisViewModel.ItemSales, totalQty: Int) {
    val pct = sale.quantity * 100.0 / totalQty.coerceAtLeast(1)
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text("$index", modifier = Modifier.width(28.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(sale.name, modifier = Modifier.weight(1f), fontSize = 13.sp)
        Text("${sale.quantity}", modifier = Modifier.width(52.dp), fontSize = 13.sp)
        Text("${"%.1f".format(pct)}%", modifier = Modifier.width(62.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("₹${"%.0f".format(sale.revenue)}", modifier = Modifier.width(86.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class AnalysisCategoryGroup(
    val name: String,
    val quantity: Int,
    val percent: Double,
    val amount: Double,
    val color: androidx.compose.ui.graphics.Color,
    val items: List<AnalysisViewModel.ItemSales>,
)

private fun buildCategoryGroups(
    items: List<AnalysisViewModel.ItemSales>,
    orphanItems: List<AnalysisViewModel.ItemSales>,
    totalQty: Int,
    sortState: AnalysisSortState,
    primaryColor: androidx.compose.ui.graphics.Color,
    tertiaryColor: androidx.compose.ui.graphics.Color,
): List<AnalysisCategoryGroup> {
    val grouped = items.groupBy { it.categoryName }.map { (categoryName, categoryItems) ->
        AnalysisCategoryGroup(
            name = categoryName,
            quantity = categoryItems.sumOf { it.quantity },
            percent = categoryItems.sumOf { it.quantity } * 100.0 / totalQty.coerceAtLeast(1),
            amount = categoryItems.sumOf { it.revenue },
            color = primaryColor,
            items = categoryItems,
        )
    }.toMutableList()

    if (orphanItems.isNotEmpty()) {
        grouped += AnalysisCategoryGroup(
            name = "Items not in menu",
            quantity = orphanItems.sumOf { it.quantity },
            percent = orphanItems.sumOf { it.quantity } * 100.0 / totalQty.coerceAtLeast(1),
            amount = orphanItems.sumOf { it.revenue },
            color = tertiaryColor,
            items = orphanItems,
        )
    }

    val comparator = when (sortState.column) {
        AnalysisSortColumn.ITEM -> compareBy<AnalysisCategoryGroup> { it.name.lowercase() }
        AnalysisSortColumn.QTY -> compareBy<AnalysisCategoryGroup> { it.quantity }
        AnalysisSortColumn.PERCENT -> compareBy<AnalysisCategoryGroup> { it.percent }
        AnalysisSortColumn.AMOUNT -> compareBy<AnalysisCategoryGroup> { it.amount }
    }
    return if (sortState.ascending) grouped.sortedWith(comparator) else grouped.sortedWith(comparator.reversed())
}
