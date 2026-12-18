package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CartItem
import com.example.model.LocalAppStrings
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.SubscriptionStatus
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PosDraftState
import kotlin.math.max
import kotlin.math.min

@Composable
fun PosScreen(
    config: StoreConfig,
    products: List<Product>,
    draft: PosDraftState,
    subStatus: SubscriptionStatus,
    onSelectProduct: (String) -> Unit,
    onAddToCart: (Product) -> Unit,
    onUpdateCartQty: (String, Long) -> Unit,
    onDiscountChange: (String) -> Unit,
    onClearCart: () -> Unit,
    onIssueAndPdf: () -> Unit,
    onQuickGoInventory: () -> Unit
) {
    val s = LocalAppStrings.current
    val selectedProduct = remember(products, draft.selectedProductId) {
        products.find { it.id == draft.selectedProductId }
    }
    val subBadgeText = when {
        subStatus.active -> "${s.subActivePrefix} (${subStatus.days} ${s.daysWord})"
        subStatus.expired -> s.subExpired
        else -> s.subInactive
    }

    LedgerCard(
        title = s.pointOfSale,
        icon = Icons.Filled.PointOfSale,
        badge = {
            StatusPill(text = subBadgeText, isActive = subStatus.active)
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 720.dp
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ProductPickerColumn(
                        products = products,
                        selectedProduct = selectedProduct,
                        currency = config.currency,
                        onSelectProduct = onSelectProduct,
                        onAddToCart = onAddToCart,
                        onQuickGoInventory = onQuickGoInventory,
                        modifier = Modifier.weight(1.1f)
                    )
                    InvoiceDraftColumn(
                        cart = draft.cart,
                        discountText = draft.discountText,
                        discountAmount = draft.discountAmount,
                        currency = config.currency,
                        isBusy = draft.isBusy,
                        onUpdateCartQty = onUpdateCartQty,
                        onDiscountChange = onDiscountChange,
                        onClearCart = onClearCart,
                        onIssueAndPdf = onIssueAndPdf,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ProductPickerColumn(
                        products = products,
                        selectedProduct = selectedProduct,
                        currency = config.currency,
                        onSelectProduct = onSelectProduct,
                        onAddToCart = onAddToCart,
                        onQuickGoInventory = onQuickGoInventory,
                        modifier = Modifier.fillMaxWidth()
                    )
                    InvoiceDraftColumn(
                        cart = draft.cart,
                        discountText = draft.discountText,
                        discountAmount = draft.discountAmount,
                        currency = config.currency,
                        isBusy = draft.isBusy,
                        onUpdateCartQty = onUpdateCartQty,
                        onDiscountChange = onDiscountChange,
                        onClearCart = onClearCart,
                        onIssueAndPdf = onIssueAndPdf,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPickerColumn(
    products: List<Product>,
    selectedProduct: Product?,
    currency: String,
    onSelectProduct: (String) -> Unit,
    onAddToCart: (Product) -> Unit,
    onQuickGoInventory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (products.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.inventoryEmptyPos,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onQuickGoInventory,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("pos_go_inventory_button")
                    ) {
                        Text(s.openInventory)
                    }
                }
            }
        } else {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = selectedProduct?.let { "${it.name} (${formatMoney(it.price, currency)} | ${s.stock}: ${it.stock})" }
                        ?: s.chooseProduct,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(s.selectProduct) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("pos_product_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    products.forEach { p ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${p.name} (${formatMoney(p.price, currency)} | ${s.inStockPrefix}: ${p.stock})",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            onClick = {
                                onSelectProduct(p.id)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (selectedProduct != null) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailLine(s.selectedItem, selectedProduct.name, boldValue = true)
                    DetailLine(s.category, selectedProduct.cat.ifBlank { "Groceries" })
                    DetailLine(
                        s.price,
                        formatMoney(selectedProduct.price, currency),
                        boldValue = true,
                        mono = true
                    )
                    DetailLine(
                        s.availableStock,
                        selectedProduct.stock.toString(),
                        boldValue = true,
                        mono = true
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { onAddToCart(selectedProduct) },
                        enabled = selectedProduct.stock > 0L,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_to_invoice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedProduct.stock > 0L) s.addToInvoice else s.outOfStock)
                    }
                }
            } else {
                Text(
                    text = s.selectProductHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun InvoiceDraftColumn(
    cart: List<CartItem>,
    discountText: String,
    discountAmount: Double,
    currency: String,
    isBusy: Boolean,
    onUpdateCartQty: (String, Long) -> Unit,
    onDiscountChange: (String) -> Unit,
    onClearCart: () -> Unit,
    onIssueAndPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val subtotal = cart.sumOf { it.price * max(1L, it.qty) }
    val safeDisc = min(max(0.0, discountAmount), subtotal)
    val netDue = max(0.0, subtotal - safeDisc)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = s.invoiceDraft,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (cart.isEmpty()) {
                EmptyLedgerState(
                    icon = Icons.Filled.Receipt,
                    title = s.noItemsAdded,
                    subtitle = s.noItemsAddedSub
                )
            } else {
                cart.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${formatMoney(item.price, currency)} × ${item.qty} = ${formatMoney(item.price * item.qty, currency)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onUpdateCartQty(item.productId, -1L) },
                                modifier = Modifier.testTag("cart_dec_${item.productId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "${s.decreaseQty}: ${item.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = item.qty.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            IconButton(
                                onClick = { onUpdateCartQty(item.productId, 1L) },
                                modifier = Modifier.testTag("cart_inc_${item.productId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "${s.increaseQty}: ${item.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            DetailLine(s.subtotal, formatMoney(subtotal, currency), boldValue = true, mono = true)

            OutlinedTextField(
                value = discountText,
                onValueChange = onDiscountChange,
                label = { Text("${s.discount} ($currency)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pos_discount_input")
            )

            DetailLine(s.discount, "- ${formatMoney(safeDisc, currency)}", boldValue = true, mono = true)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.netDue,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = formatMoney(netDue, currency),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onIssueAndPdf,
                    enabled = !isBusy && cart.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("issue_invoice_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBusy) s.issuing else s.issueAndPdf)
                }
                OutlinedButton(
                    onClick = onClearCart,
                    enabled = !isBusy && (cart.isNotEmpty() || discountAmount > 0.0),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("clear_cart_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ClearAll,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.clear)
                }
            }
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: String,
    boldValue: Boolean = false,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (mono) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
