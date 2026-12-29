package io.github.pandyasmit.yorhal.qylak.data

import io.github.pandyasmit.yorhal.core.crypto.JsonDepthGuard
import io.github.pandyasmit.yorhal.core.storage.optCleanString
import io.github.pandyasmit.yorhal.qylak.model.CardHelpers
import io.github.pandyasmit.yorhal.qylak.model.ItemType
import io.github.pandyasmit.yorhal.qylak.model.VaultItem
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class InteropParseResult(
    val formatLabel: String,
    val items: List<VaultItem>,
    val skippedCount: Int,
    val assignedIdCount: Int,
    val generatedIds: Set<String> = emptySet(),
)

/**
 * Offline interoperability codecs for:
 * - Bitwarden JSON (import & export: cards, logins + TOTP, keys, notes)
 * - Chrome / Edge / Brave password CSV (import & export, handles `android://` URIs + formula-injection guard)
 */
object InteropCodecs {
    const val MAX_IMPORT_BYTES = 16L * 1024L * 1024L

    fun isLikelyCsv(fileName: String, rawText: String): Boolean {
        if (fileName.endsWith(".csv", ignoreCase = true)) return true
        val trimmed = rawText.removePrefix("\uFEFF").trimStart()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return false
        val firstLine = trimmed.lineSequence().firstOrNull { it.isNotBlank() }?.lowercase(Locale.ROOT).orEmpty()
        return firstLine.contains("url") && firstLine.contains("username") && firstLine.contains("password")
    }

    fun isBitwardenJson(rawText: String): Boolean = runCatching {
        val trimmed = rawText.removePrefix("\uFEFF").trim()
        if (!trimmed.startsWith("{")) return false
        JsonDepthGuard.check(trimmed)
        val root = JSONObject(trimmed)
        val items = root.optJSONArray("items") ?: return false
        if (items.length() == 0) return root.has("encrypted") || root.has("folders")
        val first = items.optJSONObject(0) ?: return false
        first.has("login") || first.has("card") || first.has("secureNote") || first.optInt("type", 0) in 1..4
    }.getOrDefault(false)

    // --- Bitwarden JSON ---

    fun parseBitwardenJson(rawText: String): InteropParseResult {
        val trimmed = rawText.removePrefix("\uFEFF").trim()
        JsonDepthGuard.check(trimmed)
        val root = JSONObject(trimmed)
        if (root.optBoolean("encrypted", false)) {
            throw IllegalArgumentException("Encrypted Bitwarden exports are not supported. Export unencrypted JSON to import.")
        }
        val arr = root.optJSONArray("items") ?: JSONArray()
        val parsed = mutableListOf<VaultItem>()
        var skipped = 0
        var assignedIds = 0
        val now = Instant.now().toString()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i)
            if (obj == null) { skipped += 1; continue }
            val rawId = obj.optCleanString("id").trim()
            val id = if (rawId.isNotEmpty()) rawId else { assignedIds += 1; UUID.randomUUID().toString() }
            val name = obj.optCleanString("name").trim()
            val notes = obj.optCleanString("notes").trim()
            val fav = obj.optBoolean("favorite", false)
            val updated = obj.optCleanString("revisionDate").ifEmpty { now }
            val created = obj.optCleanString("creationDate").ifEmpty { updated }

            when (obj.optInt("type", 0)) {
                1 -> {
                    val login = obj.optJSONObject("login")
                    if (login == null) { skipped += 1; continue }
                    val uris = login.optJSONArray("uris")
                    val url = uris?.optJSONObject(0)?.optCleanString("uri").orEmpty().trim()
                    parsed.add(
                        VaultItem(
                            id = id,
                            type = ItemType.LOGIN,
                            createdAt = created,
                            updatedAt = updated,
                            isFavorite = fav,
                            site = name.ifBlank { CardHelpers.displayHost(url) },
                            url = url,
                            username = login.optCleanString("username").trim(),
                            password = login.optCleanString("password"),
                            totpSecret = login.optCleanString("totp").trim(),
                            notes = notes,
                        ),
                    )
                }
                2 -> {
                    parsed.add(
                        VaultItem(
                            id = id,
                            type = ItemType.NOTE,
                            createdAt = created,
                            updatedAt = updated,
                            isFavorite = fav,
                            text = if (name.isNotBlank() && !notes.startsWith(name)) "$name\n$notes" else notes,
                        ),
                    )
                }
                3 -> {
                    val card = obj.optJSONObject("card")
                    if (card == null) { skipped += 1; continue }
                    val digits = CardHelpers.digitsOnly(card.optCleanString("number")).take(19)
                    val expM = card.optCleanString("expMonth").trim().padStart(2, '0').take(2)
                    val expY = card.optCleanString("expYear").trim().takeLast(2)
                    val expiry = if (expM != "00" && expY.isNotEmpty()) "$expM/$expY" else ""
                    parsed.add(
                        VaultItem(
                            id = id,
                            type = ItemType.CARD,
                            createdAt = created,
                            updatedAt = updated,
                            isFavorite = fav,
                            nickname = name,
                            name = card.optCleanString("cardholderName").trim(),
                            number = CardHelpers.formatCardFours(digits),
                            last4 = digits.takeLast(4),
                            network = card.optCleanString("brand").trim().ifEmpty { CardHelpers.detectNetwork(digits) },
                            expiry = expiry,
                            cvv = CardHelpers.digitsOnly(card.optCleanString("code")).take(4),
                            notes = notes,
                        ),
                    )
                }
                else -> {
                    skipped += 1
                }
            }
        }
        return InteropParseResult("Bitwarden JSON", parsed, skipped, assignedIds)
    }

    fun exportBitwardenJson(items: List<VaultItem>): String {
        val root = JSONObject()
            .put("encrypted", false)
            .put("folders", JSONArray())
        val arr = JSONArray()
        for (item in items) {
            when (item.type) {
                ItemType.LOGIN -> {
                    val login = JSONObject()
                        .put("username", item.username)
                        .put("password", item.password)
                    if (item.totpSecret.isNotBlank()) login.put("totp", item.totpSecret)
                    if (item.url.isNotBlank()) {
                        login.put("uris", JSONArray().put(JSONObject().put("match", JSONObject.NULL).put("uri", item.url)))
                    }
                    arr.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("type", 1)
                            .put("name", item.displayTitle())
                            .put("notes", item.notes)
                            .put("favorite", item.isFavorite)
                            .put("revisionDate", item.updatedAt)
                            .put("login", login),
                    )
                }
                ItemType.CARD -> {
                    val parts = item.expiry.split("/")
                    val expM = parts.getOrNull(0)?.trim().orEmpty()
                    val expY = parts.getOrNull(1)?.trim()?.let { if (it.length == 2) "20$it" else it }.orEmpty()
                    val extraNotes = buildString {
                        if (item.notes.isNotBlank()) append(item.notes)
                        if (item.pin.isNotBlank()) {
                            if (isNotEmpty()) append("\n")
                            append("Card PIN: ").append(item.pin)
                        }
                    }
                    val cardObj = JSONObject()
                        .put("cardholderName", item.name)
                        .put("brand", item.network)
                        .put("number", CardHelpers.digitsOnly(item.number))
                        .put("expMonth", expM)
                        .put("expYear", expY)
                        .put("code", item.cvv)
                    arr.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("type", 3)
                            .put("name", item.displayTitle())
                            .put("notes", extraNotes)
                            .put("favorite", item.isFavorite)
                            .put("revisionDate", item.updatedAt)
                            .put("card", cardObj),
                    )
                }
                ItemType.PIN -> {
                    arr.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("type", 2)
                            .put("name", item.displayTitle())
                            .put("notes", "PIN: ${item.pin}\n${item.pinApp}\n${item.notes}".trim())
                            .put("favorite", item.isFavorite)
                            .put("revisionDate", item.updatedAt)
                            .put("secureNote", JSONObject().put("type", 0)),
                    )
                }
                ItemType.KEY -> {
                    arr.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("type", 2)
                            .put("name", item.displayTitle())
                            .put("notes", "${item.value}\n${item.notes}".trim())
                            .put("favorite", item.isFavorite)
                            .put("revisionDate", item.updatedAt)
                            .put("secureNote", JSONObject().put("type", 0)),
                    )
                }
                ItemType.NOTE -> {
                    arr.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("type", 2)
                            .put("name", item.displayTitle())
                            .put("notes", item.text)
                            .put("favorite", item.isFavorite)
                            .put("revisionDate", item.updatedAt)
                            .put("secureNote", JSONObject().put("type", 0)),
                    )
                }
            }
        }
        root.put("items", arr)
        return root.toString(2)
    }

    // --- Chrome / Edge / Brave CSV ---

    fun parseCsvImport(rawText: String): InteropParseResult {
        val rows = parseRfc4180Csv(rawText.removePrefix("\uFEFF"))
        if (rows.isEmpty()) throw IllegalArgumentException("CSV file is empty.")
        val header = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        val nameIdx = header.indexOfFirst { it == "name" || it == "title" }
        val urlIdx = header.indexOfFirst { it == "url" || it == "login_uri" || it == "origin" }
        val userIdx = header.indexOfFirst { it == "username" || it == "login_username" || it == "user" }
        val passIdx = header.indexOfFirst { it == "password" || it == "login_password" }
        val noteIdx = header.indexOfFirst { it == "note" || it == "notes" }

        if (passIdx < 0 || (urlIdx < 0 && nameIdx < 0)) {
            throw IllegalArgumentException("Unrecognized CSV columns. Expected Chrome/Edge/Brave password CSV.")
        }

        val now = Instant.now().toString()
        val parsed = mutableListOf<VaultItem>()
        val generatedIds = mutableSetOf<String>()
        var skipped = 0

        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val rawUrl = if (urlIdx in row.indices) row[urlIdx].trim() else ""
            val rawName = if (nameIdx in row.indices) row[nameIdx].trim() else ""
            val username = if (userIdx in row.indices) row[userIdx].trim() else ""
            val password = if (passIdx in row.indices) row[passIdx] else ""
            val notes = if (noteIdx in row.indices) row[noteIdx].trim() else ""

            if (rawUrl.isEmpty() && rawName.isEmpty() && password.isEmpty()) {
                skipped += 1
                continue
            }

            val cleanSite = when {
                rawName.isNotBlank() -> rawName
                rawUrl.startsWith("android://", ignoreCase = true) -> {
                    val pkg = rawUrl.substringAfter("@", rawUrl.removePrefix("android://")).substringBefore("/")
                    pkg.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }.ifBlank { pkg }
                }
                else -> CardHelpers.displayHost(rawUrl).ifBlank { rawUrl }
            }

            val id = UUID.randomUUID().toString()
            generatedIds.add(id)
            parsed.add(
                VaultItem(
                    id = id,
                    type = ItemType.LOGIN,
                    createdAt = now,
                    updatedAt = now,
                    site = cleanSite,
                    url = rawUrl,
                    username = username,
                    password = password,
                    notes = notes,
                ),
            )
        }
        return InteropParseResult("Chrome / Browser CSV", parsed, skipped, generatedIds.size, generatedIds)
    }

    fun exportChromeLoginCsv(items: List<VaultItem>): String {
        val sb = StringBuilder()
        sb.appendLine("name,url,username,password,note")
        for (item in items) {
            if (item.type != ItemType.LOGIN) continue
            sb.append(csvEscape(neutralizeFormula(item.displayTitle()))).append(',')
            sb.append(csvEscape(neutralizeFormula(item.url))).append(',')
            sb.append(csvEscape(neutralizeFormula(item.username))).append(',')
            sb.append(csvEscape(item.password)).append(',')
            sb.append(csvEscape(neutralizeFormula(item.notes))).append('\n')
        }
        return sb.toString()
    }

    private fun neutralizeFormula(value: String): String {
        if (value.isEmpty()) return value
        return when (value[0]) {
            '=', '+', '-', '@', '\t', '\r' -> "'$value"
            else -> value
        }
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    fun parseRfc4180Csv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i += 1
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i += 1
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i += 1
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
