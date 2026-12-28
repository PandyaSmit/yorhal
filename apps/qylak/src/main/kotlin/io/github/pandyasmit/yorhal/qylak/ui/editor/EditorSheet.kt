package io.github.pandyasmit.yorhal.qylak.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
import io.github.pandyasmit.yorhal.core.design.theme.tabularMono
import io.github.pandyasmit.yorhal.qylak.crypto.GeneratorConfig
import io.github.pandyasmit.yorhal.qylak.crypto.PasswordGenerator
import io.github.pandyasmit.yorhal.qylak.crypto.TotpGenerator
import io.github.pandyasmit.yorhal.qylak.model.CardBranding
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import io.github.pandyasmit.yorhal.qylak.ui.components.GradientCreditCard
import java.time.Instant
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorBottomSheet(
    initialItem: VaultItem?,
    initialType: ItemType,
    prefilledPassword: String? = null,
    onDismiss: () -> Unit,
    onSave: (VaultItem) -> Unit,
    onDelete: (String) -> Unit,
    onCopy: (String, String, Boolean) -> Unit,
    onUnlockSensitiveEdit: (() -> Unit) -> Unit,
) {
    val isNew = initialItem == null
    val type = initialItem?.type ?: initialType
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isFavorite by remember { mutableStateOf(initialItem?.isFavorite ?: false) }
    var colorKey by remember { mutableStateOf(initialItem?.colorKey.orEmpty()) }
    var nickname by remember { mutableStateOf(initialItem?.nickname.orEmpty()) }
    var number by remember { mutableStateOf(initialItem?.number.orEmpty()) }
    var network by remember { mutableStateOf(initialItem?.network.orEmpty()) }
    var bankKey by remember { mutableStateOf(initialItem?.bankKey.orEmpty()) }
    var cardTier by remember { mutableStateOf(initialItem?.cardTier.orEmpty()) }
    var expiry by remember { mutableStateOf(initialItem?.expiry.orEmpty()) }
    var cvv by remember { mutableStateOf(initialItem?.cvv.orEmpty()) }
    var pin by remember { mutableStateOf(initialItem?.pin.orEmpty()) }
    var name by remember { mutableStateOf(initialItem?.name.orEmpty()) }
    var billDate by remember { mutableStateOf(initialItem?.billDate.orEmpty()) }
    var dueDate by remember { mutableStateOf(initialItem?.dueDate.orEmpty()) }

    var site by remember { mutableStateOf(initialItem?.site.orEmpty()) }
    var url by remember { mutableStateOf(initialItem?.url.orEmpty()) }
    var username by remember { mutableStateOf(initialItem?.username.orEmpty()) }
    var password by remember { mutableStateOf(prefilledPassword ?: initialItem?.password.orEmpty()) }
    var totpSecret by remember { mutableStateOf(initialItem?.totpSecret.orEmpty()) }

    var label by remember { mutableStateOf(initialItem?.label.orEmpty()) }
    var pinApp by remember { mutableStateOf(initialItem?.pinApp.orEmpty()) }
    var value by remember { mutableStateOf(initialItem?.value.orEmpty()) }
    var text by remember { mutableStateOf(initialItem?.text.orEmpty()) }
    var notes by remember { mutableStateOf(initialItem?.notes.orEmpty()) }

    var sensitiveUnlocked by remember { mutableStateOf(isNew || (initialItem?.cvv.isNullOrBlank() && initialItem?.pin.isNullOrBlank())) }
    var showHistory by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val draftId = remember { initialItem?.id ?: UUID.randomUUID().toString() }
    val previewGrad = YorhalGradient.pickForId(colorKey, draftId)
    val history = initialItem?.passwordHistory.orEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isNew) "New ${type.singular}" else "Edit ${type.singular}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Row {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline, "Pin item", tint = if (isFavorite) Color(0xFFD99B00) else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (confirmDelete && initialItem != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Delete item? (Undo available 5s)", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelLarge)
                    Row {
                        TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                        TextButton(onClick = { onDelete(initialItem.id) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }

            if (type == ItemType.CARD) {
                val digits = CardHelpers.digitsOnly(number)
                val preview = VaultItem(
                    id = draftId, type = ItemType.CARD, isFavorite = isFavorite, colorKey = colorKey,
                    nickname = nickname, network = network.ifBlank { CardHelpers.detectNetwork(digits) },
                    number = CardHelpers.formatCardFours(digits), last4 = digits.takeLast(4),
                    expiry = expiry, bankKey = bankKey, cardTier = cardTier, name = name, billDate = billDate, dueDate = dueDate,
                )
                GradientCreditCard(
                    item = preview, gradient = previewGrad, numberRevealed = true, revealedSecret = null,
                    onToggleNumber = {}, onRevealCvv = {}, onRevealPin = {}, onHideSecret = {},
                    onCopyNumber = {}, onCopyCvv = {}, onCopyPin = {}, onClick = {}, previewOnly = true,
                )
            }

            Text("Card color", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (grad in YorhalGradient.entries) {
                    val selected = colorKey == grad.key || (colorKey.isBlank() && grad == previewGrad)
                    Box(
                        modifier = Modifier
                            .size(34.dp).clip(CircleShape).background(grad.spec.brush())
                            .then(if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { colorKey = grad.key },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, grad.label, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            when (type) {
                ItemType.CARD -> {
                    OutlinedTextField(nickname, { nickname = it }, label = { Text("Nickname") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = number,
                        onValueChange = {
                            val d = CardHelpers.digitsOnly(it).take(19)
                            number = CardHelpers.formatCardFours(d)
                            if (network.isBlank()) network = CardHelpers.detectNetwork(d)
                        },
                        label = { Text("Card number") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(expiry, { expiry = CardHelpers.normalizeExpiry(it) }, label = { Text("MM/YY") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = if (sensitiveUnlocked) cvv else "•".repeat(cvv.length.coerceAtLeast(3)),
                            onValueChange = { if (sensitiveUnlocked) cvv = CardHelpers.digitsOnly(it).take(4) },
                            readOnly = !sensitiveUnlocked, label = { Text("CVV") }, singleLine = true,
                            visualTransformation = if (sensitiveUnlocked) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = if (sensitiveUnlocked) pin else "•".repeat(pin.length),
                            onValueChange = { if (sensitiveUnlocked) pin = CardHelpers.digitsOnly(it).take(6) },
                            readOnly = !sensitiveUnlocked, label = { Text("PIN") }, singleLine = true,
                            visualTransformation = if (sensitiveUnlocked) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                    }
                    if (!sensitiveUnlocked) {
                        OutlinedButton(onClick = { onUnlockSensitiveEdit { sensitiveUnlocked = true } }) {
                            Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unlock CVV / PIN to edit")
                        }
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Cardholder name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(billDate, { billDate = CardHelpers.digitsOnly(it).take(2) }, label = { Text("Bill day") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(dueDate, { dueDate = CardHelpers.digitsOnly(it).take(2) }, label = { Text("Due day") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Text("Bank", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (bank in CardBranding.banks) {
                            FilterChip(selected = bankKey == bank.key, onClick = {
                                bankKey = if (bankKey == bank.key) "" else bank.key
                                if (colorKey.isBlank() && bankKey.isNotBlank()) colorKey = bank.defaultGradientKey
                            }, label = { Text(bank.shortName) })
                        }
                    }
                    Text("Network", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (net in CardBranding.networks) {
                            FilterChip(selected = network == net.key, onClick = { network = net.key }, label = { Text(net.label) })
                        }
                    }
                    Text("Tier", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (tier in CardBranding.tiers) {
                            FilterChip(selected = cardTier == tier.key, onClick = { cardTier = if (cardTier == tier.key) "" else tier.key }, label = { Text(tier.label) })
                        }
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.LOGIN -> {
                    OutlinedTextField(site, { site = it }, label = { Text("Site / app name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(url, { url = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(username, { username = it }, label = { Text("Username / email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { password = PasswordGenerator.generate(GeneratorConfig(length = 20)).value }) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Generate strong password")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = totpSecret,
                        onValueChange = { totpSecret = it },
                        label = { Text("2FA TOTP secret or otpauth:// URI") },
                        singleLine = true,
                        supportingText = {
                            if (totpSecret.isNotBlank()) {
                                val parsed = TotpGenerator.generate(totpSecret)
                                Text(if (parsed != null) "Live code preview: ${parsed.formatted}" else "Invalid Base32 / otpauth URI")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { showHistory = !showHistory }) {
                            Icon(Icons.Rounded.History, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showHistory) "Hide password history (${history.size})" else "Show password history (${history.size})")
                        }
                        if (showHistory) {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    history.forEachIndexed { idx, oldPw ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${idx + 1}. $oldPw", style = MaterialTheme.typography.bodyMedium.tabularMono(), modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onCopy("Old password", oldPw, true) }) {
                                                Icon(Icons.Rounded.ContentCopy, "Copy", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.PIN -> {
                    OutlinedTextField(label, { label = it }, label = { Text("Label (e.g. UPI PIN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pinApp, { pinApp = it }, label = { Text("Bank / app subtitle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = if (sensitiveUnlocked) pin else "•".repeat(pin.length.coerceAtLeast(4)),
                        onValueChange = { if (sensitiveUnlocked) pin = CardHelpers.digitsOnly(it).take(12) },
                        readOnly = !sensitiveUnlocked, label = { Text("PIN (4–12 digits)") }, singleLine = true,
                        visualTransformation = if (sensitiveUnlocked) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                    if (!sensitiveUnlocked) {
                        OutlinedButton(onClick = { onUnlockSensitiveEdit { sensitiveUnlocked = true } }) {
                            Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unlock PIN to edit")
                        }
                    }
                    Text("Bank (optional)", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (bank in CardBranding.banks) {
                            FilterChip(selected = bankKey == bank.key, onClick = { bankKey = if (bankKey == bank.key) "" else bank.key }, label = { Text(bank.shortName) })
                        }
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.KEY -> {
                    OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value, { value = it }, label = { Text("API key / recovery code") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.NOTE -> {
                    OutlinedTextField(text, { text = it }, label = { Text("Note text") }, modifier = Modifier.fillMaxWidth(), minLines = 6)
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val digits = CardHelpers.digitsOnly(number)
                    val saved = VaultItem(
                        id = draftId, type = type,
                        createdAt = initialItem?.createdAt ?: Instant.now().toString(),
                        updatedAt = Instant.now().toString(),
                        isFavorite = isFavorite, colorKey = colorKey,
                        nickname = nickname.trim(),
                        network = network.ifBlank { CardHelpers.detectNetwork(digits) },
                        number = CardHelpers.formatCardFours(digits),
                        last4 = digits.takeLast(4).ifBlank { initialItem?.last4.orEmpty() },
                        expiry = expiry.trim(), cvv = cvv, pin = pin, bankKey = bankKey, cardTier = cardTier,
                        name = name.trim(), billDate = billDate.trim(), dueDate = dueDate.trim(),
                        site = site.trim(), url = url.trim(), username = username.trim(), password = password,
                        totpSecret = totpSecret.trim(), passwordHistory = history,
                        label = label.trim(), pinApp = pinApp.trim(), value = value, text = text, notes = notes.trim(),
                    )
                    onSave(saved)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(if (isNew) "Save ${type.singular}" else "Save Changes")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
