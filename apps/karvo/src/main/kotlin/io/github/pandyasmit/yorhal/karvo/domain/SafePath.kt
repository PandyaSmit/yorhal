package io.github.pandyasmit.yorhal.karvo.domain

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ByteRange(val start: Long, val endInclusive: Long) {
    val length: Long get() = (endInclusive - start) + 1L
}

object SafePath {
    private val INVALID_CHARS = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")
    private val MULTI_SPACE = Regex("\\s+")
    private const val MAX_NAME_LEN = 180

    /**
     * Strips path traversal segments, control chars, and OS-reserved characters,
     * returning a safe single-segment filename.
     */
    fun sanitizeFileName(raw: String, fallback: String = "file.bin"): String {
        val decoded = try {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            raw
        }
        val tail = decoded
            .replace('\\', '/')
            .substringAfterLast('/')
            .trim()
        val cleaned = tail
            .replace(INVALID_CHARS, "_")
            .replace(MULTI_SPACE, " ")
            .trim()
            .trimStart('.')
            .trimEnd('.', ' ')
        if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") {
            return fallback
        }
        if (cleaned.length <= MAX_NAME_LEN) return cleaned
        val dot = cleaned.lastIndexOf('.')
        return if (dot > 0 && cleaned.length - dot <= 16) {
            val ext = cleaned.substring(dot)
            cleaned.substring(0, (MAX_NAME_LEN - ext.length).coerceAtLeast(1)) + ext
        } else {
            cleaned.take(MAX_NAME_LEN)
        }
    }

    /** Returns `name.ext` or `name (1).ext` etc. avoiding collisions case-insensitively. */
    fun uniqueFileName(desired: String, existingNames: Set<String>): String {
        val safe = sanitizeFileName(desired)
        val lowerExisting = existingNames.map { it.lowercase(Locale.ROOT) }.toSet()
        if (safe.lowercase(Locale.ROOT) !in lowerExisting) return safe
        val dot = safe.lastIndexOf('.')
        val stem = if (dot > 0) safe.substring(0, dot) else safe
        val ext = if (dot > 0) safe.substring(dot) else ""
        var i = 1
        while (i < 10_000) {
            val candidate = "$stem ($i)$ext"
            if (candidate.lowercase(Locale.ROOT) !in lowerExisting) return candidate
            i++
        }
        return "${stem}_${System.currentTimeMillis()}$ext"
    }

    /** Parses a single HTTP `Range: bytes=start-end` header; returns null if absent or unsupported. */
    fun parseRangeHeader(header: String?, totalLength: Long): ByteRange? {
        if (header.isNullOrBlank() || totalLength <= 0L) return null
        val trimmed = header.trim()
        if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
        val spec = trimmed.substring(6).trim()
        // Reject multi-range requests for simplicity and safety.
        if (spec.contains(',')) return null
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val startStr = spec.substring(0, dash).trim()
        val endStr = spec.substring(dash + 1).trim()
        return try {
            when {
                startStr.isEmpty() && endStr.isEmpty() -> null
                startStr.isEmpty() -> {
                    val suffix = endStr.toLong()
                    if (suffix <= 0L) return null
                    val start = (totalLength - suffix).coerceAtLeast(0L)
                    ByteRange(start, totalLength - 1L)
                }
                endStr.isEmpty() -> {
                    val start = startStr.toLong()
                    if (start < 0L || start >= totalLength) return null
                    ByteRange(start, totalLength - 1L)
                }
                else -> {
                    val start = startStr.toLong()
                    val end = endStr.toLong().coerceAtMost(totalLength - 1L)
                    if (start < 0L || start >= totalLength || end < start) return null
                    ByteRange(start, end)
                }
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** Checks whether a requested HTTP path safely stays inside `/api/` or known static routes. */
    fun isTraversalAttempt(rawPath: String): Boolean {
        val decoded = try {
            URLDecoder.decode(rawPath, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            return true
        }
        return decoded.contains("..") || decoded.contains('\\') || decoded.contains('\u0000')
    }

    fun encodeRfc5987(fileName: String): String =
        URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replace("+", "%20")

    fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js", "mjs" -> "application/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "txt", "md", "log", "csv" -> "text/plain; charset=utf-8"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "svg" -> "image/svg+xml"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "apk" -> "application/vnd.android.package-archive"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> "application/octet-stream"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "—"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun summarizeDeviceLabel(userAgent: String): String {
        val ua = userAgent.lowercase(Locale.ROOT)
        val os = when {
            ua.contains("iphone") -> "iPhone"
            ua.contains("ipad") -> "iPad"
            ua.contains("android") -> "Android"
            ua.contains("windows") -> "Windows"
            ua.contains("macintosh") || ua.contains("mac os") -> "Mac"
            ua.contains("linux") -> "Linux"
            else -> "Device"
        }
        val browser = when {
            ua.contains("edg/") -> "Edge"
            ua.contains("chrome/") || ua.contains("crios/") -> "Chrome"
            ua.contains("firefox/") -> "Firefox"
            ua.contains("safari/") -> "Safari"
            else -> "Browser"
        }
        return "$os · $browser"
    }
}
