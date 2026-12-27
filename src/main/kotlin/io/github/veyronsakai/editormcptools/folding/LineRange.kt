package io.github.veyronsakai.editormcptools.folding

/** Lines [start]..[end], 1-based and inclusive. */
data class LineRange(val start: Int, val end: Int) {
    fun overlaps(other: LineRange): Boolean = start <= other.end && other.start <= end

    operator fun contains(other: LineRange): Boolean = start <= other.start && other.end <= end

    override fun toString(): String = "$start-$end"

    class InvalidException(message: String) : IllegalArgumentException(message)

    companion object {
        private val PATTERN = Regex("""(\d+)(?:\s*-\s*(\d+))?""")

        /** Parses e.g. `36-53,80`. Returns an empty list for a blank text. */
        fun parseList(text: String): List<LineRange> {
            if (text.isBlank()) return emptyList()
            return text.split(',').map { parse(it.trim()) }
        }

        private fun parse(text: String): LineRange {
            val match = PATTERN.matchEntire(text) ?: throw InvalidException("Invalid line range '$text'. $FORMAT")
            val start = match.groupValues[1].toIntOrNull()
            val end = match.groupValues[2].ifEmpty { match.groupValues[1] }.toIntOrNull()
            if (start == null || end == null || start < 1 || end < start) {
                throw InvalidException("Invalid line range '$text'. $FORMAT")
            }
            return LineRange(start, end)
        }

        private const val FORMAT = "Use 1-based inclusive ranges like \"36-53,80-92\"."
    }
}
