package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Invoice
import com.example.model.LocalAppStrings
import com.example.model.StoreConfig
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun InvoicesScreen(
    config: StoreConfig,
    invoices: List<Invoice>,
    onExportInvoicePdf: (Invoice) -> Unit,
    onPrintInvoice: (Invoice) -> Unit
) {
    val s = LocalAppStrings.current
    LedgerCard(
        title = s.invoicesHistory,
        icon = Icons.AutoMirrored.Filled.ReceiptLong,
        badge = {
            StatusPill(text = "${invoices.size} ${s.invoicesWord}", isActive = true)
        }
    ) {
        if (invoices.isEmpty()) {
            EmptyLedgerState(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = s.noInvoicesRecorded,
                subtitle = s.noInvoicesSub
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                invoices.forEach { inv ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invoice_card_${inv.formattedNo()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${s.invoiceHash}${inv.formattedNo()}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${inv.dateStr}  ·  ${inv.items.sumOf { it.qty }} ${s.itemsWord}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatMoney(inv.total, config.currency),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            val summary = inv.items.joinToString(", ") { "${it.name} ×${it.qty}" }
                            if (summary.isNotBlank()) {
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${s.discount}: ${formatMoney(inv.discount, config.currency)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onPrintInvoice(inv) },
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier.testTag("print_invoice_${inv.formattedNo()}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Print,
                                            contentDescription = "${s.print} ${s.invoiceHash}${inv.formattedNo()}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(s.print)
                                    }
                                    OutlinedButton(
                                        onClick = { onExportInvoicePdf(inv) },
                                        shape = RoundedCornerShape(9.dp),
                                        modifier = Modifier.testTag("pdf_invoice_${inv.formattedNo()}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureAsPdf,
                                            contentDescription = "${s.pdf} ${s.invoiceHash}${inv.formattedNo()}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(s.pdf)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
