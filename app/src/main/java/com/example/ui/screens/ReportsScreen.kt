package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AppStrings
import com.example.model.Debt
import com.example.model.Expense
import com.example.model.Invoice
import com.example.model.LocalAppStrings
import com.example.model.LocalLanguageCode
import com.example.model.PosCalculators
import com.example.model.PosConstants
import com.example.model.Product
import com.example.model.ReportRange
import com.example.model.StoreConfig
import com.example.ui.components.KpiTile
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

private fun localizedRangeLabel(range: ReportRange, s: AppStrings): String = when (range) {
    ReportRange.TODAY -> s.rangeToday
    ReportRange.WEEK -> s.rangeWeek
    ReportRange.MONTH -> s.rangeMonth
    ReportRange.QUARTER -> s.rangeQuarter
    ReportRange.YEAR -> s.rangeYear
    ReportRange.ALL -> s.rangeAll
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    config: StoreConfig,
    products: List<Product>,
    invoices: List<Invoice>,
    expenses: List<Expense>,
    debts: List<Debt>,
    selectedRange: ReportRange,
    onSelectRange: (ReportRange) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onPrintReport: () -> Unit
) {
    val s = LocalAppStrings.current
    val langCode = LocalLanguageCode.current
    val cur = config.currency
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val shortMonths = remember(langCode) {
        DateFormatSymbols.getInstance(Locale.forLanguageTag(langCode)).shortMonths
    }
    val report = remember(selectedRange, products, invoices, expenses, debts) {
        PosCalculators.buildInventoryReport(selectedRange, products, invoices, expenses, debts)
    }
    val (monthlyRows, monthlyTotal) = remember(currentYear, products, invoices, expenses) {
        PosCalculators.buildMonthlySales(currentYear, products, invoices, expenses)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LedgerCard(
            title = s.inventoryFinancialReports,
            icon = Icons.Filled.Assessment,
            badge = { StatusPill(text = localizedRangeLabel(selectedRange, s), isActive = true) }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReportRange.entries.forEach { range ->
                    FilterChip(
                        selected = selectedRange == range,
                        onClick = { onSelectRange(range) },
                        label = { Text(localizedRangeLabel(range, s)) },
                        modifier = Modifier.testTag("report_range_${range.key}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_report_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.pdf)
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_report_csv_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.csv)
                }
                OutlinedButton(
                    onClick = onPrintReport,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("print_report_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.print)
                }
            }

            Text(
                text = s.salesProfitSummary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            KpiGrid(
                items = listOf(
                    Triple(s.invoicesCount, report.invoiceCount.toString(), MaterialTheme.colorScheme.primary),
                    Triple(s.unitsSold, report.itemsSold.toString(), MaterialTheme.colorScheme.primary),
                    Triple(s.totalSales, formatMoney(report.sales, cur), MaterialTheme.colorScheme.primary),
                    Triple(s.costOfGoods, formatMoney(report.cogs, cur), MaterialTheme.colorScheme.onSurface),
                    Triple(s.grossProfit, formatMoney(report.grossProfit, cur), MaterialTheme.colorScheme.primary),
                    Triple(s.expenses, formatMoney(report.expenses, cur), MaterialTheme.colorScheme.secondary),
                    Triple(
                        s.netProfit,
                        formatMoney(report.netProfit, cur),
                        if (report.netProfit < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                )
            )

            Text(
                text = s.currentStockSummary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            KpiGrid(
                items = listOf(
                    Triple("${s.productsWord} (${s.maxWord} ${PosConstants.MAX_PRODUCTS})", "${products.size} / ${PosConstants.MAX_PRODUCTS}", MaterialTheme.colorScheme.primary),
                    Triple(s.totalUnits, report.stockUnits.toString(), MaterialTheme.colorScheme.primary),
                    Triple(s.stockValueCost, formatMoney(report.stockCost, cur), MaterialTheme.colorScheme.onSurface),
                    Triple(s.stockValueSale, formatMoney(report.stockSale, cur), MaterialTheme.colorScheme.primary),
                    Triple(s.expectedProfit, formatMoney(report.stockSale - report.stockCost, cur), MaterialTheme.colorScheme.primary),
                    Triple(s.totalDebts, formatMoney(report.debtTotal, cur), MaterialTheme.colorScheme.secondary)
                )
            )
        }

        LedgerCard(
            title = "${s.monthlySales} - $currentYear",
            icon = Icons.Filled.CalendarMonth
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MonthlyTableRow(
                    col1 = s.colMonth, col2 = s.colInv, col3 = s.colSales, col4 = s.colGross, col5 = s.colExp, col6 = s.colNet,
                    isHeader = true
                )
                monthlyRows.forEachIndexed { idx, row ->
                    val mLabel = shortMonths.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: row.name.take(3)
                    MonthlyTableRow(
                        col1 = mLabel,
                        col2 = row.count.toString(),
                        col3 = formatMoney(row.sales, cur),
                        col4 = formatMoney(row.grossProfit, cur),
                        col5 = formatMoney(row.expenses, cur),
                        col6 = formatMoney(row.netProfit, cur),
                        isHeader = false
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MonthlyTableRow(
                    col1 = s.totalLabel,
                    col2 = monthlyTotal.count.toString(),
                    col3 = formatMoney(monthlyTotal.sales, cur),
                    col4 = formatMoney(monthlyTotal.grossProfit, cur),
                    col5 = formatMoney(monthlyTotal.expenses, cur),
                    col6 = formatMoney(monthlyTotal.netProfit, cur),
                    isHeader = false,
                    isBold = true
                )
            }
        }

        LedgerCard(title = s.topSellingItems, icon = Icons.Filled.EmojiEvents) {
            if (report.topProducts.isEmpty()) {
                Text(s.noSalesInPeriod, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                report.topProducts.forEach { item ->
                    ReportLineRow(item.name, "${s.qtyPrefix} ${item.qty}", formatMoney(item.revenue, cur))
                }
            }
        }

        LedgerCard(title = s.salesByCategory, icon = Icons.Filled.Category) {
            if (report.categoryStats.isEmpty()) {
                Text(s.noSalesInPeriod, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                report.categoryStats.forEach { cat ->
                    ReportLineRow(cat.name, "${s.qtyPrefix} ${cat.qty}", formatMoney(cat.revenue, cur))
                }
            }
        }

        LedgerCard(
            title = s.lowStockItems,
            icon = Icons.Filled.WarningAmber,
            badge = { StatusPill(text = report.lowStock.size.toString(), isActive = false, isWarning = true) }
        ) {
            if (report.lowStock.isEmpty()) {
                Text(s.noLowStock, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                report.lowStock.forEach { p ->
                    ReportLineRow(p.name, p.cat, "${s.leftPrefix}: ${p.stock}")
                }
            }
        }

        LedgerCard(
            title = s.outOfStockItems,
            icon = Icons.Filled.ErrorOutline,
            badge = { StatusPill(text = report.outOfStock.size.toString(), isActive = false) }
        ) {
            if (report.outOfStock.isEmpty()) {
                Text(s.noOutOfStock, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                report.outOfStock.forEach { p ->
                    ReportLineRow(p.name, p.cat, "0 ${s.leftPrefix}")
                }
            }
        }

        LedgerCard(title = s.detailedInventory, icon = Icons.Filled.Inventory) {
            if (products.isEmpty()) {
                Text(s.noProducts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                products.forEach { p ->
                    ReportLineRow(
                        title = p.name,
                        subtitle = "${s.qtyPrefix} ${p.stock} · ${s.cost} ${formatMoney(p.cost, cur)} · ${s.salePrice} ${formatMoney(p.price, cur)}",
                        trailing = formatMoney(p.stock * p.cost, cur)
                    )
                }
            }
        }
    }
}

@Composable
private fun KpiGrid(items: List<Triple<String, String, androidx.compose.ui.graphics.Color>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { (label, value, color) ->
                    KpiTile(
                        label = label,
                        value = value,
                        valueColor = color,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MonthlyTableRow(
    col1: String,
    col2: String,
    col3: String,
    col4: String,
    col5: String,
    col6: String,
    isHeader: Boolean,
    isBold: Boolean = false
) {
    val bg = if (isHeader) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    val weight = if (isHeader || isBold) FontWeight.Bold else FontWeight.Normal
    val style = MaterialTheme.typography.bodySmall.copy(
        fontFamily = if (isHeader) MaterialTheme.typography.bodySmall.fontFamily else JetBrainsMonoFontFamily,
        fontWeight = weight
    )
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(col1, style = style, modifier = Modifier.width(56.dp))
            Text(col2, style = style, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
            Text(col3, style = style, textAlign = TextAlign.End, modifier = Modifier.width(86.dp))
            Text(col4, style = style, textAlign = TextAlign.End, modifier = Modifier.width(86.dp))
            Text(col5, style = style, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
            Text(col6, style = style, textAlign = TextAlign.End, modifier = Modifier.width(86.dp))
        }
    }
}

@Composable
private fun ReportLineRow(
    title: String,
    subtitle: String,
    trailing: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
