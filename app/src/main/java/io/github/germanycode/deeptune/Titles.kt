package io.github.germanycode.deeptune

// Turns the long names of downloaded videos into short song names for the list.
// Only what the app shows changes; the files on the phone keep their names.
object Titles {

    private val EXT = Regex("\\.(mp3|m4a|aac|ogg|opus|oga|flac|wav|wma|mp4|webm)$", RegexOption.IGNORE_CASE)
    private val YT_ID_BRACKET = Regex("[\\[(](?=[\\w-]*[0-9A-Z_-])[\\w-]{11}[\\])]\\s*$")
    private val HASHTAG = Regex("(?<=^|\\s)#[\\p{L}\\p{N}_]+")
    private val BRACKETS = Regex("\\(([^()]*)\\)|\\[([^\\[\\]]*)]|【([^【】]*)】|「([^「」]*)」|\\{([^{}]*)\\}")
    private val EMPTY_BRACKETS = Regex("\\(\\s*\\)|\\[\\s*]|【\\s*】|\\{\\s*\\}")
    private val SPACES = Regex("\\s+")
    private val SPLIT = Regex("\\s*[|｜║┃•·]+\\s*|\\s+/{1,2}\\s+")
    private val DASH = Regex("\\s+[-–—]+\\s+")

    // Words that say how the video was made or uploaded, never which song it is.
    private const val W =
        "official|music|lyrics?|audio|video|clip|visuali[sz]er|mv|m/v|hd|hq|uhd|fhd|4k|8k|1080p|720p|2160p|" +
            "full|version|ver|with|and|karaoke|vietsub|engsub|sub|subtitles?|kara|prod|new|" +
            "chính|thức|chinh|thuc|nhạc|ca|khúc|bản|high|quality|best|hot|tiktok|trending|" +
            "no|non|copyright|copyrighted|free|royalty|download|ncs|release|out|now|ost|teaser|premiere|stereo|320kbps|128kbps|kbps|mp3"
    private val ONLY_NOISE = Regex("^(?:(?:$W)(?:[\\s.,!&+/-]+|$))+$", RegexOption.IGNORE_CASE)
    private val STRONG_NOISE = Regex(
        "(?<![\\p{L}\\p{N}])(official|m/v|mv|lyrics?|lyric video|visuali[sz]er|hd|hq|uhd|4k|8k|1080p|720p|vietsub|engsub|" +
            "copyright|royalty|320kbps|audio|video|chính thức)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE
    )
    private val KEEP = Regex(
        "(?<![\\p{L}\\p{N}])(remix|cover|live|acoustic|piano|guitar|instrumental|slowed|sped|speed|reverb|feat|ft|lofi|lo-fi|beat|part|pt|phần|tập|hours?|giờ|loop)(?![\\p{L}\\p{N}])",
        RegexOption.IGNORE_CASE
    )
    private val TAIL_NOISE = Regex(
        "[\\s,.:_–—-]*(?<![\\p{L}\\p{N}])(?:official\\s+(?:lyrics?\\s+|music\\s+|audio\\s+)?(?:music\\s+)?(?:video|audio|mv|m/v|clip|visuali[sz]er|teaser)|official\\s+lyrics?|" +
            "music\\s+video|lyrics?\\s+video|video\\s+lyrics?|(?:full\\s+)?(?:hd|hq|uhd|4k|8k|1080p|720p)|m/v|mv|official|vietsub|engsub|no\\s+copyright(?:\\s+music)?)\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val KEEP_UPPER = setOf("ADHD", "BGM", "EDM", "DJ", "NCS", "ASMR", "OST", "II", "III", "IV", "MTP", "M-TP", "TP", "TV", "UK", "US", "R&B", "BPM")

    fun clean(raw: String, artist: String = ""): String {
        val base = basic(raw)
        var s = BRACKETS.replace(base) { m ->
            val inside = m.groupValues.drop(1).firstOrNull { it.isNotEmpty() }?.trim().orEmpty()
            val noise = inside.isEmpty() || ONLY_NOISE.matches(inside) ||
                (STRONG_NOISE.containsMatchIn(inside) && !KEEP.containsMatchIn(inside))
            if (noise) " " else m.value
        }
        s = squeeze(s)
        val parts = s.split(SPLIT).map { trimEdges(it) }.filter { it.isNotEmpty() && !ONLY_NOISE.matches(it) }
        s = when {
            parts.isEmpty() -> s
            parts.size == 1 -> parts[0]
            // "Song | Album | Channel | Study music": the first piece is the name.
            letters(parts[0]) >= 8 -> parts[0]
            else -> parts[0] + " - " + parts[1]
        }
        s = dropNoiseDashes(s)
        while (true) {
            val t = trimEdges(TAIL_NOISE.replace(s, ""))
            if (t == s || letters(t) < 2) break
            s = t
        }
        s = dropArtist(s, artist)
        s = calm(trimEdges(squeeze(s)))
        return if (letters(s) == 0) base.ifEmpty { raw.trim() } else s
    }

    // The name with only the file ending, video id, emoji and hashtags taken off.
    fun basic(raw: String): String {
        var s = EXT.replace(raw.trim(), "")
        s = YT_ID_BRACKET.replace(s, "")
        if (!s.contains(' ')) s = s.replace('_', ' ')
        s = HASHTAG.replace(s, " ")
        s = squeeze(dropSymbols(s))
        val t = trimEdges(s)
        return if (letters(t) == 0) squeeze(EXT.replace(raw.trim(), "")) else t
    }

    // Uploader names such as "Some Singer Official" or "Some Singer - Topic".
    fun cleanArtist(raw: String): String {
        val s = squeeze(dropSymbols(raw)).removeSuffix(" - Topic")
        val t = Regex("[\\s-]+(official|channel|music official|vevo)$", RegexOption.IGNORE_CASE).replace(s, "")
        return trimEdges(t).ifEmpty { s }
    }

    private fun dropNoiseDashes(s: String): String {
        val seps = DASH.findAll(s).map { it.value }.toList()
        val bits = s.split(DASH)
        if (bits.size < 2) return s
        val kept = ArrayList<String>()
        for ((i, b) in bits.withIndex()) {
            val t = trimEdges(b)
            if (t.isEmpty() || (i > 0 && ONLY_NOISE.matches(t))) continue
            kept.add(t)
        }
        if (kept.isEmpty()) return s
        val sep = if (seps.any { it.contains('–') || it.contains('—') }) " – " else " - "
        // File names turn "|" into "-", so a long chain of dashes is a chain of descriptions.
        val cut = if (kept.size > 2 && kept.joinToString(sep).length > 60) kept.take(2) else kept
        return cut.joinToString(sep)
    }

    private fun dropArtist(s: String, artist: String): String {
        val a = key(cleanArtist(artist))
        if (a.length < 2) return s
        val m = DASH.find(s) ?: return s
        val head = key(s.substring(0, m.range.first))
        val rest = s.substring(m.range.last + 1)
        return if (head == a && letters(rest) >= 2) rest else s
    }

    private fun key(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private fun calm(s: String): String {
        val l = s.filter { it.isLetter() }
        if (l.length < 9 || !s.contains(' ') || l.any { it.isLowerCase() }) return s
        return s.split(' ').joinToString(" ") { w ->
            if (w.filter { it.isLetterOrDigit() || it == '-' || it == '&' } in KEEP_UPPER) w
            else {
                val i = w.indexOfFirst { it.isLetter() }
                if (i < 0) w else w.substring(0, i) + w[i] + w.substring(i + 1).lowercase()
            }
        }
    }

    private fun letters(s: String) = s.count { it.isLetterOrDigit() }

    private fun squeeze(s: String) = SPACES.replace(EMPTY_BRACKETS.replace(s, " "), " ").trim()

    private fun trimEdges(s: String) = s.trim { it.isWhitespace() || it in "-–—|_,.:;~*+=/\\•·'\"“”" && !(it == '.' && s.endsWith("...")) }

    // Emoji, music notes, stars, arrows and invisible characters.
    private fun dropSymbols(s: String): String {
        val b = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s.codePointAt(i)
            i += Character.charCount(c)
            val drop = when (Character.getType(c).toByte()) {
                Character.OTHER_SYMBOL, Character.PRIVATE_USE, Character.UNASSIGNED, Character.SURROGATE,
                Character.FORMAT, Character.CONTROL -> true
                else -> c in 0xFE00..0xFE0F || c in 0x1F3FB..0x1F3FF || c == 0x20E3
            }
            if (drop) b.append(' ') else b.appendCodePoint(c)
        }
        return b.toString()
    }
}
