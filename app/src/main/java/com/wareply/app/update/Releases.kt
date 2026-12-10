// Version comparison and release selection for GitHub updates. Pure logic, no Android or network.
package com.wareply.app.update

import com.wareply.app.rules.boundedJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** A SemVer version: 1.2.3 or 1.2.3-beta.2. Build metadata is not used by WAReply. */
data class Version(val major: Int, val minor: Int, val patch: Int, val pre: List<String>) : Comparable<Version> {
    val isPrerelease: Boolean get() = pre.isNotEmpty()

    override fun compareTo(other: Version): Int {
        compareValues(major, other.major).takeIf { it != 0 }?.let { return it }
        compareValues(minor, other.minor).takeIf { it != 0 }?.let { return it }
        compareValues(patch, other.patch).takeIf { it != 0 }?.let { return it }
        // A release ranks above its own pre-releases: 1.0.0 > 1.0.0-rc.1.
        if (pre.isEmpty() || other.pre.isEmpty()) return compareValues(other.pre.size, pre.size).coerceIn(-1, 1)
        for (index in 0 until minOf(pre.size, other.pre.size)) {
            val left = pre[index]
            val right = other.pre[index]
            val leftNumber = left.toIntOrNull()
            val rightNumber = right.toIntOrNull()
            val order = when {
                leftNumber != null && rightNumber != null -> compareValues(leftNumber, rightNumber)
                leftNumber != null -> -1
                rightNumber != null -> 1
                else -> left.compareTo(right)
            }
            if (order != 0) return order
        }
        return compareValues(pre.size, other.pre.size)
    }

    override fun toString(): String =
        "$major.$minor.$patch" + if (pre.isEmpty()) "" else pre.joinToString(".", prefix = "-")

    companion object {
        private val pattern = Regex("([0-9]{1,6})\\.([0-9]{1,6})\\.([0-9]{1,6})(?:-([0-9A-Za-z.-]{1,40}))?")

        /** Reads a version, with or without a leading "v". Anything else gives null. */
        fun parse(text: String): Version? {
            val match = pattern.matchEntire(text.removePrefix("v")) ?: return null
            val (major, minor, patch, pre) = match.destructured
            val parts = if (pre.isEmpty()) emptyList() else pre.split('.')
            if (parts.any { it.isEmpty() || (it.length > 1 && it.startsWith('0') && it.all(Char::isDigit)) }) return null
            return Version(major.toInt(), minor.toInt(), patch.toInt(), parts)
        }
    }
}

/** A newer release that carries the APK and its checksum, with its "What's new" notes. */
data class Release(val version: Version, val notes: List<ReleaseNote> = emptyList()) {
    val apkName: String get() = apkName(version)
    val tag: String get() = "v$version"
}

fun apkName(version: Version): String = "WAReply-$version.apk"

object Releases {
    @Serializable
    private data class Asset(val name: String = "")

    @Serializable
    private data class Entry(
        @SerialName("tag_name") val tag: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<Asset> = emptyList(),
        val body: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    /** Matches the 2 MB the downloader reads at most. */
    internal const val MAX_LIST_CHARS = 2 * 1024 * 1024

    /**
     * The newest release in a GitHub releases list that updates [installed], or null.
     * Pre-releases are offered only to people already running one, so a stable install stays stable.
     */
    fun newest(body: String, installed: Version): Release? {
        if (!boundedJson(body, MAX_LIST_CHARS, 8, 50_000)) return null
        val entries = try {
            json.decodeFromString<List<Entry>>(body)
        } catch (_: SerializationException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
        return entries.asSequence()
            .filter { !it.draft && (installed.isPrerelease || !it.prerelease) }
            .mapNotNull { entry -> Version.parse(entry.tag)?.let { it to entry } }
            .filter { (version, entry) ->
                version > installed && (installed.isPrerelease || !version.isPrerelease) &&
                    entry.assets.map { it.name }.let { apkName(version) in it && "${apkName(version)}.sha256" in it }
            }
            .maxByOrNull { it.first }
            ?.let { (version, entry) -> Release(version, ReleaseNotes.parse(entry.body)) }
    }

    /** Whole percent of a download, or null when the server did not say how big it is. */
    fun percent(read: Long, size: Long): Int? = if (size <= 0) null else (read * 100 / size).toInt().coerceIn(0, 100)

    private val sha256 = Regex("[0-9a-f]{64}")

    /** The expected hash from a `sha256sum` line for [fileName], or null if the line is malformed. */
    fun checksum(line: String, fileName: String): String? {
        val text = line.trim()
        val hash = text.substringBefore(' ')
        val name = text.substringAfter(' ', "").trim().removePrefix("*")
        return hash.takeIf { sha256.matches(it) && name == fileName }
    }
}
