package com.example.data.repository

/**
 * Sanitizes noisy or spammy media tags (URLs, Telegram links, pure digits, file IDs)
 * so lists and metadata views display clean titles and "Unknown" for junk album/artist tags.
 */
object MediaMetadataSanitizer {

    private val junkSubstrings = listOf("http", "t.me", "www", ".com")
    private val fileIdPattern = Regex(
        """^(?:[0-9a-fA-F]{12,}|[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}|(?:AUD|VID|IMG|PTT|STK|DOC|WA|VN|MSG|REC|SCR|CLIP)[-_]?\d{4,}(?:[-_][A-Za-z0-9]+)*|\d{5,}[-_]\d+.*)$""",
        RegexOption.IGNORE_CASE,
    )

    fun isGarbageTag(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase()
        if (lower == "<unknown>" || lower == "unknown" || lower == "null" || lower == "n/a") return true
        if (junkSubstrings.any { lower.contains(it) }) return true
        if (trimmed.all { it.isDigit() || it.isWhitespace() || it == '-' || it == '_' || it == '.' }) return true
        if (fileIdPattern.matches(trimmed)) return true
        return false
    }

    fun cleanTitle(
        rawTitle: String?,
        displayName: String?,
        fallback: String,
    ): String {
        val titleTrimmed = rawTitle?.trim().orEmpty()
        if (!isGarbageTag(titleTrimmed)) return titleTrimmed

        val nameBase = displayName
            ?.trim()
            ?.substringBeforeLast('.')
            ?.trim()
            .orEmpty()
        if (nameBase.isNotEmpty()) return nameBase

        return titleTrimmed.takeIf { it.isNotEmpty() } ?: fallback
    }

    fun cleanArtist(rawArtist: String?): String {
        val trimmed = rawArtist?.trim().orEmpty()
        return if (isGarbageTag(trimmed)) "Unknown" else trimmed
    }

    fun cleanAlbum(rawAlbum: String?): String {
        val trimmed = rawAlbum?.trim().orEmpty()
        return if (isGarbageTag(trimmed)) "Unknown" else trimmed
    }
}
