package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatDate
import com.example.core.formatTaka
import com.example.core.parseLocalizedDouble
import com.example.domain.AccountingEngine
import com.example.domain.AccountingTransaction
import com.example.domain.AuditLog
import com.example.domain.Party
import com.example.domain.PartyType
import com.example.domain.PaymentMethod
import com.example.domain.Product
import com.example.domain.TransactionType
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.util.UUID

@Composable
fun TransactionsScreen(
    transactions: List<AccountingTransaction>,
    products: List<Product>,
    parties: List<Party>,
    auditLogs: List<AuditLog>,
    businessId: String,
    language: AppLanguage,
    onAddTransaction: (AccountingTransaction, Product?, Party?) -> Unit,
    onUpdateTransaction: (AccountingTransaction, AccountingTransaction) -> Unit,
    onDeleteTransaction: (AccountingTransaction) -> Unit,
    onSaveParty: (Party) -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<TransactionType?>(null) }

    var showTxDialog by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<AccountingTransaction?>(null) }
    var inspectingTx by remember { mutableStateOf<AccountingTransaction?>(null) }
    var showPartyDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(SoftSlate)) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = selectedSubTab, containerColor = CrispWhite) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    text = { Text(bi("লেনদেন", "Ledger", language)) },
                    icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    text = { Text(bi("বাকি ও দেনা", "Dues", language)) },
                    icon = { Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedSubTab == 2,
                    onClick = { selectedSubTab = 2 },
                    text = { Text(bi("অডিট", "Audit", language)) },
                    icon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedSubTab) {
                0 -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(bi("পণ্য, ব্যক্তি বা নোট খুঁজুন...", "Search product, party or note...", language)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedTypeFilter == null,
                                    onClick = { selectedTypeFilter = null },
                                    label = { Text(bi("সব", "All", language)) }
                                )
                            }
                            items(TransactionType.entries) { type ->
                                FilterChip(
                                    selected = selectedTypeFilter == type,
                                    onClick = { selectedTypeFilter = if (selectedTypeFilter == type) null else type },
                                    label = { Text(type.label(language)) }
                                )
                            }
                        }
                    }

                    val filtered = remember(transactions, searchQuery, selectedTypeFilter) {
                        transactions.filter { tx ->
                            val matchesType = selectedTypeFilter == null || tx.typeEnum == selectedTypeFilter
                            val q = searchQuery.trim().lowercase()
                            val matchesText = q.isBlank() ||
                                tx.productName.orEmpty().lowercase().contains(q) ||
                                tx.partyName.orEmpty().lowercase().contains(q) ||
                                tx.category.orEmpty().lowercase().contains(q) ||
                                tx.note.orEmpty().lowercase().contains(q)
                            matchesType && matchesText
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(
                            filtered,
                            key = { idx, it -> "${idx}_${it.id.ifBlank { it.clientTxId }}" }
                        ) { _, tx ->
                            TransactionRowCard(
                                tx = tx,
                                language = language,
                                onClick = { inspectingTx = tx }
                            )
                        }
                    }
                }

                1 -> {
                    PartiesListView(
                        parties = parties,
                        language = language,
                        onRecordSettlement = { party ->
                            val txType = if (party.typeEnum == PartyType.CUSTOMER) {
                                TransactionType.CUSTOMER_PAYMENT
                            } else {
                                TransactionType.SUPPLIER_PAYMENT
                            }
                            editingTx = AccountingTransaction(
                                businessId = businessId,
                                txType = txType.name,
                                amount = party.balanceDue.coerceAtLeast(0.0),
                                paidAmount = party.balanceDue.coerceAtLeast(0.0),
                                partyId = party.id,
                                partyName = party.name,
                                note = "${party.name} ${bi("বাকি পরিশোধ", "balance settlement", language)}"
                            )
                            showTxDialog = true
                        }
                    )
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (auditLogs.isEmpty()) {
                            item {
                                Text(
                                    bi("এখনো কোনো অডিট লগ তৈরি হয়নি।", "No audit history recorded yet.", language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        } else {
                            itemsIndexed(auditLogs, key = { idx, log -> "${idx}_${log.id}" }) { _, log ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CrispWhite),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                bi(log.actionEnum.labelBn, log.actionEnum.labelEn, language),
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = DeepNavy
                                            )
                                            Text(
                                                formatDate(log.createdAt?.toDate()?.time ?: System.currentTimeMillis(), language),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (selectedSubTab == 1) {
                    showPartyDialog = true
                } else {
                    editingTx = null
                    showTxDialog = true
                }
            },
            containerColor = DeepNavy,
            contentColor = CrispWhite,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_transaction_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = bi("নতুন যোগ করুন", "Add New", language))
        }
    }

    if (showTxDialog) {
        AddEditTransactionDialog(
            initialTx = editingTx,
            businessId = businessId,
            products = products,
            parties = parties,
            language = language,
            onDismiss = {
                showTxDialog = false
                editingTx = null
            },
            onSave = { tx, prod, party ->
                val orig = editingTx
                if (orig != null && orig.id.isNotBlank()) {
                    onUpdateTransaction(orig, tx)
                } else {
                    onAddTransaction(tx, prod, party)
                }
                showTxDialog = false
                editingTx = null
            }
        )
    }

    if (inspectingTx != null) {
        val tx = inspectingTx!!
        val lines = remember(tx) { AccountingEngine.generateJournalLines(tx) }
        AlertDialog(
            onDismissRequest = { inspectingTx = null },
            title = { Text(tx.typeEnum.label(language), color = DeepNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${bi("মোট টাকা:", "Amount:", language)} ${formatTaka(tx.amount, language)}", fontWeight = FontWeight.Bold)
                    Text("${bi("পরিশোধিত:", "Paid:", language)} ${formatTaka(tx.paidAmount, language)} • ${bi("বাকি:", "Due:", language)} ${formatTaka(tx.dueAmount, language)}")
                    if (!tx.productName.isNullOrBlank()) Text("${bi("পণ্য:", "Product:", language)} ${tx.productName}")
                    if (!tx.partyName.isNullOrBlank()) Text("${bi("ব্যক্তি/প্রতিষ্ঠান:", "Party:", language)} ${tx.partyName}")
                    if (!tx.note.isNullOrBlank()) Text("${bi("নোট:", "Note:", language)} ${tx.note}")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(bi("ডাবল-এন্ট্রি জার্নাল:", "Double-Entry Journal:", language), style = MaterialTheme.typography.labelLarge, color = DeepNavy)
                    lines.forEach { line ->
                        val side = if (line.debit > 0) "Dr ${formatTaka(line.debit, language)}" else "Cr ${formatTaka(line.credit, language)}"
                        Text("• ${bi(line.account.labelBn, line.account.labelEn, language)}: $side", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Row {
                    if (tx.id.isNotBlank()) {
                        IconButton(onClick = {
                            editingTx = tx
                            inspectingTx = null
                            showTxDialog = true
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = DeepNavy)
                        }
                        IconButton(onClick = {
                            onDeleteTransaction(tx)
                            inspectingTx = null
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = LossRed)
                        }
                    }
                    TextButton(onClick = { inspectingTx = null }) {
                        Text(bi("বন্ধ করুন", "Close", language))
                    }
                }
            }
        )
    }

    if (showPartyDialog) {
        AddPartyDialog(
            businessId = businessId,
            language = language,
            onDismiss = { showPartyDialog = false },
            onSave = { party ->
                onSaveParty(party)
                showPartyDialog = false
            }
        )
    }
}

@Composable
private fun PartiesListView(
    parties: List<Party>,
    language: AppLanguage,
    onRecordSettlement: (Party) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (parties.isEmpty()) {
            item {
                Text(
                    bi("কোনো ক্রেতা বা সাপ্লায়ারের বাকি হিসাব নেই।", "No customer or supplier accounts yet.", language),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        } else {
            itemsIndexed(parties, key = { idx, party -> "${idx}_${party.id}" }) { _, party ->
                val isCustomer = party.typeEnum == PartyType.CUSTOMER
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrispWhite),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(party.name, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                            Text(
                                "${party.typeEnum.label(language)}${if (!party.phone.isNullOrBlank()) " • ${party.phone}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                "${bi("মোট লেনদেন:", "Volume:", language)} ${formatTaka(party.totalVolume, language)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatTaka(party.balanceDue, language),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isCustomer) ProfitGreen else AmberAlert
                            )
                            if (party.balanceDue > 0) {
                                TextButton(onClick = { onRecordSettlement(party) }) {
                                    Text(
                                        if (isCustomer) bi("টাকা আদায়", "Collect", language) else bi("পরিশোধ", "Pay", language)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditTransactionDialog(
    initialTx: AccountingTransaction?,
    businessId: String,
    products: List<Product>,
    parties: List<Party>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (AccountingTransaction, Product?, Party?) -> Unit
) {
    var txType by remember { mutableStateOf(initialTx?.typeEnum ?: TransactionType.SALE) }
    var amountText by remember { mutableStateOf(if (initialTx != null && initialTx.amount > 0) initialTx.amount.toString() else "") }
    var paidText by remember { mutableStateOf(if (initialTx != null && initialTx.paidAmount > 0) initialTx.paidAmount.toString() else "") }
    var qtyText by remember { mutableStateOf(if (initialTx != null && initialTx.quantity > 0) initialTx.quantity.toString() else "1") }
    var selectedProduct by remember { mutableStateOf(products.firstOrNull { it.id == initialTx?.productId }) }
    var selectedParty by remember { mutableStateOf(parties.firstOrNull { it.id == initialTx?.partyId }) }
    var partyNameText by remember { mutableStateOf(initialTx?.partyName.orEmpty()) }
    var categoryText by remember { mutableStateOf(initialTx?.category.orEmpty()) }
    var noteText by remember { mutableStateOf(initialTx?.note.orEmpty()) }
    var method by remember { mutableStateOf(initialTx?.paymentEnum ?: PaymentMethod.CASH) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialTx?.id?.isNotBlank() == true) bi("লেনদেন সংশোধন", "Edit Transaction", language)
                else bi("নতুন লেনদেন", "New Transaction", language),
                color = DeepNavy
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(bi("ধরন", "Type", language), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        TransactionType.SALE, TransactionType.PURCHASE, TransactionType.EXPENSE,
                        TransactionType.INCOME, TransactionType.CUSTOMER_PAYMENT, TransactionType.SUPPLIER_PAYMENT,
                        TransactionType.LOAN_TAKEN, TransactionType.LOAN_REPAYMENT
                    ).forEach { t ->
                        FilterChip(
                            selected = txType == t,
                            onClick = { txType = t },
                            label = { Text(t.label(language), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (txType == TransactionType.SALE || txType == TransactionType.PURCHASE) {
                    if (products.isNotEmpty()) {
                        Text(bi("পণ্য নির্বাচন (ঐচ্ছিক)", "Select Product (Optional)", language), style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(products) { p ->
                                FilterChip(
                                    selected = selectedProduct?.id == p.id,
                                    onClick = {
                                        selectedProduct = if (selectedProduct?.id == p.id) null else p
                                        if (selectedProduct != null && amountText.isBlank()) {
                                            val q = parseLocalizedDouble(qtyText) ?: 1.0
                                            val unitP = if (txType == TransactionType.SALE) p.sellingPrice else p.purchasePrice
                                            amountText = (q * unitP).toString()
                                        }
                                    },
                                    label = { Text(p.displayName(language)) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text(bi("পরিমাণ", "Quantity", language)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(bi("মোট টাকা (৳) *", "Total Amount (৳) *", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )

                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text(bi("পরিশোধিত টাকা (খালি রাখলে পূর্ণ নগদ)", "Paid Amount (blank = full paid)", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label(language), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = partyNameText,
                    onValueChange = {
                        partyNameText = it
                        selectedParty = parties.firstOrNull { p -> p.name.equals(it.trim(), ignoreCase = true) }
                    },
                    label = { Text(bi("ক্রেতা / সাপ্লায়ার নাম", "Customer / Supplier Name", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (txType == TransactionType.EXPENSE || txType == TransactionType.INCOME) {
                    OutlinedTextField(
                        value = categoryText,
                        onValueChange = { categoryText = it },
                        label = { Text(bi("খাত (যেমন: বিদ্যুৎ বিল, ভাড়া)", "Category (e.g. Rent, Utility)", language)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(bi("নোট", "Note", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = LossRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = parseLocalizedDouble(amountText) ?: 0.0
                    if (amount <= 0.0) {
                        errorMsg = bi("সঠিক টাকার পরিমাণ লিখুন।", "Enter a valid amount > 0.", language)
                        return@Button
                    }
                    val paid = when {
                        method == PaymentMethod.DUE -> 0.0
                        paidText.isBlank() -> amount
                        else -> (parseLocalizedDouble(paidText) ?: amount).coerceIn(0.0, amount)
                    }
                    val due = (amount - paid).coerceAtLeast(0.0)
                    val qty = (parseLocalizedDouble(qtyText) ?: 0.0).coerceAtLeast(0.0)
                    val tx = (initialTx ?: AccountingTransaction()).copy(
                        businessId = businessId,
                        clientTxId = initialTx?.clientTxId?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString(),
                        txType = txType.name,
                        amount = amount,
                        quantity = qty,
                        unitPrice = if (qty > 0) amount / qty else amount,
                        paidAmount = paid,
                        dueAmount = due,
                        paymentMethod = method.name,
                        txDateMillis = initialTx?.txDateMillis ?: System.currentTimeMillis(),
                        productId = selectedProduct?.id ?: initialTx?.productId,
                        productName = selectedProduct?.nameBn ?: initialTx?.productName,
                        partyId = selectedParty?.id,
                        partyName = partyNameText.trim().takeIf { it.isNotBlank() },
                        category = categoryText.trim().takeIf { it.isNotBlank() },
                        note = noteText.trim().takeIf { it.isNotBlank() }
                    )
                    onSave(tx, selectedProduct, selectedParty)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen)
            ) {
                Text(bi("সংরক্ষণ", "Save", language))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(bi("বাতিল", "Cancel", language))
            }
        }
    )
}

@Composable
private fun AddPartyDialog(
    businessId: String,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (Party) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var partyType by remember { mutableStateOf(PartyType.CUSTOMER) }
    var openingDue by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bi("নতুন ক্রেতা / সাপ্লায়ার", "Add Customer / Supplier", language), color = DeepNavy) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PartyType.entries.forEach { t ->
                        FilterChip(
                            selected = partyType == t,
                            onClick = { partyType = t },
                            label = { Text(t.label(language)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(bi("নাম *", "Name *", language)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(bi("ফোন নম্বর", "Phone", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingDue,
                    onValueChange = { openingDue = it },
                    label = { Text(bi("বর্তমান বাকি/দেনা (৳)", "Opening Due (৳)", language)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Party(
                                businessId = businessId,
                                name = name.trim(),
                                phone = phone.trim().takeIf { it.isNotBlank() },
                                partyType = partyType.name,
                                balanceDue = (parseLocalizedDouble(openingDue) ?: 0.0).coerceAtLeast(0.0)
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
            ) {
                Text(bi("যোগ করুন", "Save", language))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(bi("বাতিল", "Cancel", language)) }
        }
    )
}
