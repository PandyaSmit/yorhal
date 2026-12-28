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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pandyasmit.yorhal.core.design.components.TacticalButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalCard
import io.github.pandyasmit.yorhal.core.design.components.TacticalChip
import io.github.pandyasmit.yorhal.core.design.components.TacticalHeaderIconButton
import io.github.pandyasmit.yorhal.core.design.components.TacticalTone
import io.github.pandyasmit.yorhal.core.design.theme.LocalYorhalTactical
import io.github.pandyasmit.yorhal.core.design.theme.YorhalGradient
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
    skipStepUpWhenUnlocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (VaultItem) -> Unit,
    onDelete: (String) -> Unit,
    onCopy: (String, String, Boolean) -> Unit,
    onUnlockSensitiveEdit: (() -> Unit) -> Unit,
) {
    val t = LocalYorhalTactical.current
    val isNew = initialItem == null
    val type = initialItem?.type ?: initialType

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

    var sensitiveUnlocked by remember(skipStepUpWhenUnlocked) {
        mutableStateOf(
            skipStepUpWhenUnlocked || isNew || (initialItem?.cvv.isNullOrBlank() && initialItem?.pin.isNullOrBlank()),
        )
    }
    var showHistory by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val draftId = remember { initialItem?.id ?: UUID.randomUUID().toString() }
    val previewGrad = YorhalGradient.pickForId(colorKey, draftId)
    val history = initialItem?.passwordHistory.orEmpty()

    // Dirty-state guard: prevents accidental swipe-down while scrolling from discarding unsaved edits.
    val isDirty by remember(initialItem, prefilledPassword) {
        derivedStateOf {
            if (initialItem == null) {
                isFavorite || colorKey.isNotEmpty() || nickname.isNotBlank() || number.isNotBlank() ||
                    network.isNotBlank() || bankKey.isNotBlank() || cardTier.isNotBlank() || expiry.isNotBlank() ||
                    cvv.isNotBlank() || pin.isNotBlank() || name.isNotBlank() || billDate.isNotBlank() ||
                    dueDate.isNotBlank() || site.isNotBlank() || url.isNotBlank() || username.isNotBlank() ||
                    password.isNotBlank() || totpSecret.isNotBlank() || label.isNotBlank() ||
                    pinApp.isNotBlank() || value.isNotBlank() || text.isNotBlank() || notes.isNotBlank()
            } else {
                isFavorite != initialItem.isFavorite ||
                    colorKey != initialItem.colorKey ||
                    nickname != initialItem.nickname ||
                    number != initialItem.number ||
                    network != initialItem.network ||
                    bankKey != initialItem.bankKey ||
                    cardTier != initialItem.cardTier ||
                    expiry != initialItem.expiry ||
                    cvv != initialItem.cvv ||
                    pin != initialItem.pin ||
                    name != initialItem.name ||
                    billDate != initialItem.billDate ||
                    dueDate != initialItem.dueDate ||
                    site != initialItem.site ||
                    url != initialItem.url ||
                    username != initialItem.username ||
                    password != initialItem.password ||
                    totpSecret != initialItem.totpSecret ||
                    label != initialItem.label ||
                    pinApp != initialItem.pinApp ||
                    value != initialItem.value ||
                    text != initialItem.text ||
                    notes != initialItem.notes
            }
        }
    }

    val requestClose: () -> Unit = {
        if (isDirty) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden && isDirty) {
                showDiscardDialog = true
                false
            } else {
                true
            }
        },
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = t.accent,
        unfocusedBorderColor = t.borderStrong,
        focusedTextColor = t.text,
        unfocusedTextColor = t.text,
        focusedLabelColor = t.accent,
        unfocusedLabelColor = t.textDim,
        cursorColor = t.accent,
        focusedContainerColor = t.bgInset,
        unfocusedContainerColor = t.bgInset,
        focusedSupportingTextColor = t.textMuted,
        unfocusedSupportingTextColor = t.textDim,
    )

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        containerColor = t.bgSurface,
        contentColor = t.text,
        shape = t.cardShape,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 3.dp)
                    .background(t.borderStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = (if (isNew) "NEW ${type.singular}" else "EDIT ${type.singular}").uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                        color = t.text,
                    )
                    Text(
                        text = if (isDirty) "UNSAVED CHANGES · SWIPE GUARD ACTIVE" else "LOCAL ENCRYPTED RECORD",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = if (isDirty) t.warn else t.textDim,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Pin item",
                            tint = if (isFavorite) t.warn else t.textMuted,
                        )
                    }
                    if (!isNew) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = t.err)
                        }
                    }
                    TacticalHeaderIconButton(Icons.Rounded.Close, "Close", requestClose)
                }
            }

            if (confirmDelete && initialItem != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(t.errSoft, t.chipShape)
                        .border(1.dp, t.err, t.chipShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("DELETE ITEM? (UNDO 5S)", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = t.err)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { confirmDelete = false }) { Text("CANCEL", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = t.textMuted) }
                        TextButton(onClick = { onDelete(initialItem.id) }) { Text("DELETE", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = t.err) }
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

            if (t.theme == io.github.pandyasmit.yorhal.core.design.theme.TacticalTheme.OCEAN) {
                Text("CARD COLOR", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = t.textDim)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (grad in YorhalGradient.entries) {
                        val selected = colorKey == grad.key || (colorKey.isBlank() && grad == previewGrad)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(grad.spec.brush())
                                .then(if (selected) Modifier.border(2.dp, t.accent, CircleShape) else Modifier)
                                .clickable { colorKey = grad.key },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Rounded.Check, grad.label, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            } else if (type == ItemType.CARD) {
                Text(
                    text = "Card color follows your active theme (custom colors apply in Ocean theme).",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    color = t.textDim,
                )
            }

            when (type) {
                ItemType.CARD -> {
                    OutlinedTextField(nickname, { nickname = it }, label = { Text("Nickname") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = number,
                        onValueChange = {
                            val d = CardHelpers.digitsOnly(it).take(19)
                            number = CardHelpers.formatCardFours(d)
                            if (network.isBlank()) network = CardHelpers.detectNetwork(d)
                        },
                        label = { Text("Card number") }, singleLine = true, shape = t.chipShape, colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(expiry, { expiry = CardHelpers.normalizeExpiry(it) }, label = { Text("MM/YY") }, singleLine = true, shape = t.chipShape, colors = fieldColors, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = if (sensitiveUnlocked) cvv else "•".repeat(cvv.length.coerceAtLeast(3)),
                            onValueChange = { if (sensitiveUnlocked) cvv = CardHelpers.digitsOnly(it).take(4) },
                            readOnly = !sensitiveUnlocked, label = { Text("CVV") }, singleLine = true, shape = t.chipShape, colors = fieldColors,
                            visualTransformation = if (sensitiveUnlocked) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = if (sensitiveUnlocked) pin else "•".repeat(pin.length),
                            onValueChange = { if (sensitiveUnlocked) pin = CardHelpers.digitsOnly(it).take(6) },
                            readOnly = !sensitiveUnlocked, label = { Text("PIN") }, singleLine = true, shape = t.chipShape, colors = fieldColors,
                            visualTransformation = if (sensitiveUnlocked) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                    }
                    if (!sensitiveUnlocked) {
                        TacticalButton(
                            text = "UNLOCK CVV / PIN TO EDIT",
                            leadingIcon = Icons.Rounded.Lock,
                            onClick = { onUnlockSensitiveEdit { sensitiveUnlocked = true } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(name, { name = it }, label = { Text("Cardholder name") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(billDate, { billDate = CardHelpers.digitsOnly(it).take(2) }, label = { Text("Bill day") }, singleLine = true, shape = t.chipShape, colors = fieldColors, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(dueDate, { dueDate = CardHelpers.digitsOnly(it).take(2) }, label = { Text("Due day") }, singleLine = true, shape = t.chipShape, colors = fieldColors, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Text("BANK", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = t.textDim)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (bank in CardBranding.banks) {
                            TacticalChip(label = bank.shortName, selected = bankKey == bank.key, onClick = {
                                bankKey = if (bankKey == bank.key) "" else bank.key
                                if (colorKey.isBlank() && bankKey.isNotBlank()) colorKey = bank.defaultGradientKey
                            })
                        }
                    }
                    Text("NETWORK", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = t.textDim)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (net in CardBranding.networks) {
                            TacticalChip(label = net.label, selected = network == net.key, onClick = { network = net.key })
                        }
                    }
                    Text("TIER", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = t.textDim)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (tier in CardBranding.tiers) {
                            TacticalChip(label = tier.label, selected = cardTier == tier.key, onClick = { cardTier = if (cardTier == tier.key) "" else tier.key })
                        }
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.LOGIN -> {
                    OutlinedTextField(site, { site = it }, label = { Text("Site / app name") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(url, { url = it }, label = { Text("URL") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(username, { username = it }, label = { Text("Username / email") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        shape = t.chipShape,
                        colors = fieldColors,
                        trailingIcon = {
                            IconButton(onClick = { password = PasswordGenerator.generate(GeneratorConfig(length = 20)).value }) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Generate strong password", tint = t.accent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = totpSecret,
                        onValueChange = { totpSecret = it },
                        label = { Text("2FA TOTP secret or otpauth:// URI") },
                        singleLine = true,
                        shape = t.chipShape,
                        colors = fieldColors,
                        supportingText = {
                            if (totpSecret.isNotBlank()) {
                                val parsed = TotpGenerator.generate(totpSecret)
                                Text(
                                    text = if (parsed != null) "LIVE CODE: ${parsed.formatted}" else "Invalid Base32 / otpauth URI",
                                    fontFamily = FontFamily.Monospace,
                                    color = if (parsed != null) t.ok else t.err,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (history.isNotEmpty()) {
                        TacticalButton(
                            text = if (showHistory) "HIDE HISTORY (${history.size})" else "PASSWORD HISTORY (${history.size})",
                            leadingIcon = Icons.Rounded.History,
                            onClick = { showHistory = !showHistory },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (showHistory) {
                            TacticalCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    history.forEachIndexed { idx, oldPw ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${idx + 1}. $oldPw", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = t.textMuted, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onCopy("Old password", oldPw, true) }) {
                                                Icon(Icons.Rounded.ContentCopy, "Copy", tint = t.accent, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.PIN -> {
                    OutlinedTextField(label, { label = it }, label = { Text("Label (e.g. UPI PIN)") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pinApp, { pinApp = it }, label = { Text("Bank / app subtitle") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = if (sensitiveUnlocked) pin else "•".repeat(pin.length.coerceAtLeast(4)),
                        onValueChange = { if (sensitiveUnlocked) pin = CardHelpers.digitsOnly(it).take(12) },
                        readOnly = !sensitiveUnlocked, label = { Text("PIN (4–12 digits)") }, singleLine = true, shape = t.chipShape, colors = fieldColors,
                        visualTransformation = if (sensitiveUnlocked) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                    )
                    if (!sensitiveUnlocked) {
                        TacticalButton(
                            text = "UNLOCK PIN TO EDIT",
                            leadingIcon = Icons.Rounded.Lock,
                            onClick = { onUnlockSensitiveEdit { sensitiveUnlocked = true } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text("BANK (OPTIONAL)", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = t.textDim)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (bank in CardBranding.banks) {
                            TacticalChip(label = bank.shortName, selected = bankKey == bank.key, onClick = { bankKey = if (bankKey == bank.key) "" else bank.key })
                        }
                    }
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.KEY -> {
                    OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value, { value = it }, label = { Text("API key / recovery code") }, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
                ItemType.NOTE -> {
                    OutlinedTextField(text, { text = it }, label = { Text("Note text") }, shape = t.chipShape, colors = fieldColors, modifier = Modifier.fillMaxWidth(), minLines = 6)
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TacticalButton(
                    text = "CANCEL",
                    onClick = requestClose,
                    modifier = Modifier.weight(0.35f),
                )
                TacticalButton(
                    text = if (isNew) "SAVE ${type.singular}" else "SAVE CHANGES",
                    tone = TacticalTone.PRIMARY,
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
                    modifier = Modifier.weight(0.65f),
                )
            }
            Spacer(Modifier.height(22.dp))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = t.bgSurface,
            titleContentColor = t.text,
            textContentColor = t.textMuted,
            shape = t.cardShape,
            title = {
                Text(
                    "DISCARD UNSAVED CHANGES?",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            },
            text = {
                Text("You have unsaved edits in this ${type.singular.lowercase()}. Closing now will discard them.", fontSize = 12.sp, color = t.textMuted)
            },
            confirmButton = {
                TacticalButton(
                    text = "DISCARD",
                    tone = TacticalTone.ERR,
                    onClick = { showDiscardDialog = false; onDismiss() },
                )
            },
            dismissButton = {
                TacticalButton(
                    text = "KEEP EDITING",
                    tone = TacticalTone.PRIMARY,
                    onClick = { showDiscardDialog = false },
                )
            },
        )
    }
}
