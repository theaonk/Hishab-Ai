package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatNumber
import com.example.core.formatTaka
import com.example.core.parseLocalizedDouble
import com.example.data.ai.ScannedInventoryItem
import com.example.domain.Product
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertLight
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ScannerState
import java.io.File

@Composable
fun InventoryScreen(
    products: List<Product>,
    scannerState: ScannerState,
    businessId: String,
    language: AppLanguage,
    onSaveProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onScanCameraBitmap: (android.graphics.Bitmap) -> Unit,
    onScanUri: (android.content.Context, Uri) -> Unit,
    onImportScannedItems: (List<ScannedInventoryItem>) -> Unit,
    onResetScanner: () -> Unit
) {
    val context = LocalContext.current
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraTempUri
        if (success && uri != null) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)?.let { bmp ->
                    onScanCameraBitmap(bmp)
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = File(File(context.cacheDir, "camera").apply { mkdirs() }, "scan_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraTempUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onScanUri(context, uri)
    }

    // Zero-permission Storage Access Framework for CSV/Spreadsheets/PDF/Price Lists
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onScanUri(context, uri)
    }

    Box(modifier = Modifier.fillMaxSize().background(SoftSlate)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Smart AI Price List / Spreadsheet Scanner Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrispWhite),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            bi("AI প্রাইস লিস্ট ও ফাইল স্ক্যানার", "AI Price List & Spreadsheet Scanner", language),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepNavy
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            bi(
                                "দোকানের মূল্যতালিকার ছবি তুলুন, গ্যালারি থেকে নিন অথবা CSV/PDF ফাইল দিন — AI স্বয়ংক্রিয়ভাবে পণ্য যোগ করবে।",
                                "Snap a price list photo, pick from gallery, or open a spreadsheet/PDF — AI imports items automatically.",
                                language
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (hasCam) {
                                        val file = File(File(context.cacheDir, "camera").apply { mkdirs() }, "scan_${System.currentTimeMillis()}.jpg")
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        cameraTempUri = uri
                                        takePictureLauncher.launch(uri)
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).testTag("scan_camera_button")
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(bi("ক্যামেরা", "Camera", language), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).testTag("scan_gallery_button")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(bi("গ্যালারি", "Gallery", language), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    documentPickerLauncher.launch(
                                        arrayOf("text/csv", "text/plain", "application/pdf", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "image/*")
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f).testTag("scan_file_button")
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(bi("ফাইল", "File", language), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Product List
            if (products.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CrispWhite),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                bi("মজুদ পণ্যের তালিকা খালি", "No inventory products yet", language),
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepNavy
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                bi("নিচের + বাটনে চাপ দিয়ে বা প্রাইস লিস্ট স্ক্যান করে পণ্য যোগ করুন।", "Tap + below or scan a price list to add products.", language),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(products, key = { idx, it -> "${idx}_${it.id}" }) { _, product ->
                    ProductCard(
                        product = product,
                        language = language,
                        onEdit = {
                            editingProduct = product
                            showProductDialog = true
                        },
                        onDelete = { onDeleteProduct(product.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingProduct = null
                showProductDialog = true
            },
            containerColor = ProfitGreen,
            contentColor = CrispWhite,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = bi("পণ্য যোগ করুন", "Add Product", language))
        }
    }

    if (showProductDialog) {
        AddEditProductDialog(
            initial = editingProduct,
            businessId = businessId,
            language = language,
            onDismiss = {
                showProductDialog = false
                editingProduct = null
            },
            onSave = { p ->
                onSaveProduct(p)
                showProductDialog = false
                editingProduct = null
            }
        )
    }

    // Scanner Result / Progress Dialog
    when (scannerState) {
        is ScannerState.Scanning -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(bi("AI বিশ্লেষণ চলছে...", "Scanning Price List...", language)) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = DeepNavy)
                        Text(bi("ছবি/ফাইল থেকে পণ্যের নাম ও দাম বের করা হচ্ছে...", "Extracting products and prices...", language))
                    }
                },
                confirmButton = {}
            )
        }
        is ScannerState.Error -> {
            AlertDialog(
                onDismissRequest = onResetScanner,
                title = { Text(bi("স্ক্যান ব্যর্থ হয়েছে", "Scan Error", language), color = LossRed) },
                text = { Text(scannerState.message) },
                confirmButton = {
                    TextButton(onClick = onResetScanner) { Text(bi("ঠিক আছে", "OK", language)) }
                }
            )
        }
        is ScannerState.Extracted -> {
            AlertDialog(
                onDismissRequest = onResetScanner,
                title = {
                    Text(
                        bi("${scannerState.items.size}টি পণ্য পাওয়া গেছে", "${scannerState.items.size} Items Extracted", language),
                        color = DeepNavy
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        scannerState.previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Scanned preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        scannerState.items.forEach { item ->
                            Surface(color = SoftSlate, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(item.nameBn, style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                                    Text(
                                        "${bi("ক্রয়:", "Buy:", language)} ${formatTaka(item.purchasePrice, language)} • " +
                                            "${bi("বিক্রয়:", "Sell:", language)} ${formatTaka(item.sellingPrice, language)} • " +
                                            "${formatNumber(item.stockQuantity, language)} ${item.unit}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onImportScannedItems(scannerState.items) },
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen)
                    ) {
                        Text(bi("ইনভেন্টরিতে যোগ করুন", "Import All", language))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onResetScanner) {
                        Text(bi("বাতিল", "Cancel", language))
                    }
                }
            )
        }
        ScannerState.Idle -> Unit
    }
}

@Composable
private fun ProductCard(
    product: Product,
    language: AppLanguage,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        product.displayName(language),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                    if (!product.nameEn.isNullOrBlank() && language == AppLanguage.BN) {
                        Text(product.nameEn, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
                Surface(
                    color = if (product.isLowStock) AmberAlertLight else ProfitGreenLight,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (product.isLowStock) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = AmberAlert, modifier = Modifier.size(14.dp))
                        }
                        Text(
                            "${formatNumber(product.stockQuantity, language)} ${product.unit}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (product.isLowStock) AmberAlert else ProfitGreen
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "${bi("ক্রয়:", "Buy:", language)} ${formatTaka(product.purchasePrice, language)}   ${bi("বিক্রয়:", "Sell:", language)} ${formatTaka(product.sellingPrice, language)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        "${bi("লাভ/ইউনিট:", "Profit/unit:", language)} ${formatTaka(product.unitMargin, language)} (${String.format("%.1f%%", product.marginPercent)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (product.unitMargin >= 0) ProfitGreen else LossRed
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Product", tint = DeepNavy)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete Product", tint = LossRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddEditProductDialog(
    initial: Product?,
    businessId: String,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var nameBn by remember { mutableStateOf(initial?.nameBn.orEmpty()) }
    var nameEn by remember { mutableStateOf(initial?.nameEn.orEmpty()) }
    var unit by remember { mutableStateOf(initial?.unit ?: "কেজি") }
    var buyText by remember { mutableStateOf(initial?.purchasePrice?.toString().orEmpty()) }
    var sellText by remember { mutableStateOf(initial?.sellingPrice?.toString().orEmpty()) }
    var stockText by remember { mutableStateOf(initial?.stockQuantity?.toString() ?: "0") }
    var alertText by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) bi("নতুন পণ্য যোগ করুন", "Add Product", language)
                else bi("পণ্য সংশোধন", "Edit Product", language),
                color = DeepNavy
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text(bi("পণ্যের নাম (বাংলায়) *", "Product Name (Bangla) *", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(bi("ইংরেজি নাম (ঐচ্ছিক)", "English Name (Optional)", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text(bi("একক (কেজি/লিটার/পিস)", "Unit (kg/L/pcs)", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = buyText,
                    onValueChange = { buyText = it },
                    label = { Text(bi("ক্রয়মূল্য (৳)", "Purchase Price (৳)", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it },
                    label = { Text(bi("বিক্রয়মূল্য (৳)", "Selling Price (৳)", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it },
                    label = { Text(bi("বর্তমান স্টক", "Available Stock", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = alertText,
                    onValueChange = { alertText = it },
                    label = { Text(bi("লো-স্টক সতর্কতা সীমা", "Low Stock Alert Threshold", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameBn.isNotBlank()) {
                        val stock = (parseLocalizedDouble(stockText) ?: 0.0).coerceAtLeast(0.0)
                        onSave(
                            (initial ?: Product()).copy(
                                businessId = businessId,
                                nameBn = nameBn.trim(),
                                nameEn = nameEn.trim().takeIf { it.isNotBlank() },
                                unit = unit.trim().ifBlank { "পিস" },
                                purchasePrice = (parseLocalizedDouble(buyText) ?: 0.0).coerceAtLeast(0.0),
                                sellingPrice = (parseLocalizedDouble(sellText) ?: 0.0).coerceAtLeast(0.0),
                                stockQuantity = stock,
                                lowStockThreshold = (parseLocalizedDouble(alertText) ?: 5.0).coerceAtLeast(0.0),
                                openingStock = initial?.openingStock ?: stock
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen)
            ) {
                Text(bi("সংরক্ষণ", "Save", language))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("বাতিল", "Cancel", language)) }
        }
    )
}
