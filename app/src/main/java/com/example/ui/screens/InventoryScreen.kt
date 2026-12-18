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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.model.LocalAppStrings
import com.example.model.PosConstants
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun InventoryScreen(
    config: StoreConfig,
    products: List<Product>,
    isBusy: Boolean,
    onLoadGroceryPreset: () -> Unit,
    onDeleteAllProducts: () -> Unit,
    onAddProduct: (name: String, cat: String, cost: Double, price: Double, stock: Long) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val atLimit = products.size >= PosConstants.MAX_PRODUCTS
    var confirmClearAll by remember { mutableStateOf(false) }

    var nameIn by remember { mutableStateOf("") }
    var catIn by remember { mutableStateOf("Groceries") }
    var costIn by remember { mutableStateOf("") }
    var priceIn by remember { mutableStateOf("") }
    var stockIn by remember { mutableStateOf("10") }

    LedgerCard(
        title = s.inventoryCatalog,
        icon = Icons.Filled.Inventory2,
        badge = {
            StatusPill(
                text = "${products.size} / ${PosConstants.MAX_PRODUCTS} ${s.maxWord}",
                isActive = !atLimit,
                isWarning = atLimit
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onLoadGroceryPreset,
                enabled = !atLimit && !isBusy,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("load_grocery_preset_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.groceryPreset)
            }

            if (!confirmClearAll) {
                OutlinedButton(
                    onClick = { confirmClearAll = true },
                    enabled = products.isNotEmpty() && !isBusy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("ask_clear_products_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.deleteAll)
                }
            }
        }

        if (confirmClearAll) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.deleteAllConfirm,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            confirmClearAll = false
                            onDeleteAllProducts()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("confirm_clear_products_button")
                    ) {
                        Text(s.confirm)
                    }
                    OutlinedButton(
                        onClick = { confirmClearAll = false },
                        shape = RoundedCornerShape(9.dp)
                    ) {
                        Text(s.cancel)
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            text = s.addNewProduct,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nameIn,
                    onValueChange = { nameIn = it },
                    label = { Text(s.productName) },
                    placeholder = { Text(s.productPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("new_product_name_input")
                )
                OutlinedTextField(
                    value = catIn,
                    onValueChange = { catIn = it },
                    label = { Text(s.category) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_product_category_input")
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = costIn,
                    onValueChange = { costIn = it },
                    label = { Text(s.cost) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_product_cost_input")
                )
                OutlinedTextField(
                    value = priceIn,
                    onValueChange = { priceIn = it },
                    label = { Text(s.salePrice) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("new_product_price_input")
                )
                OutlinedTextField(
                    value = stockIn,
                    onValueChange = { stockIn = it },
                    label = { Text(s.stock) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("new_product_stock_input")
                )
            }

            Button(
                onClick = {
                    val cost = costIn.toDoubleOrNull() ?: 0.0
                    val price = priceIn.toDoubleOrNull() ?: 0.0
                    val stock = stockIn.toLongOrNull() ?: 0L
                    if (nameIn.trim().isNotEmpty()) {
                        onAddProduct(nameIn, catIn, cost, price, stock)
                        nameIn = ""
                        costIn = ""
                        priceIn = ""
                        stockIn = "10"
                    }
                },
                enabled = !atLimit && !isBusy && nameIn.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_product_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.addProduct)
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (products.isEmpty()) {
            EmptyLedgerState(
                icon = Icons.Filled.Inventory2,
                title = s.noProductsAdded,
                subtitle = s.noProductsAddedSub
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                products.forEach { prod ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_card_${prod.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prod.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${prod.cat}  ·  ${s.cost}: ${formatMoney(prod.cost, config.currency)}  ·  ${s.salePrice}: ${formatMoney(prod.price, config.currency)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "${s.qtyPrefix} ${prod.stock}",
                                isActive = prod.stock > 10L,
                                isWarning = prod.stock in 1L..10L
                            )
                            IconButton(
                                onClick = { onDeleteProduct(prod.id) },
                                modifier = Modifier.testTag("delete_product_${prod.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete ${prod.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
