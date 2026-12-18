package com.selwiro.lxmusic.data.source

object CustomSourceScriptParser {
    private val INFO_LIMITS = mapOf(
        "name" to 24,
        "description" to 36,
        "author" to 56,
        "homepage" to 1024,
        "version" to 36,
    )
    private val HEADER_BLOCK = Regex("""^\s*/\*[\s\S]+?\*/""")
    private val INFO_LINE = Regex("""^\s*\*\s*@(\w+)\s+(.+?)\s*$""")

    /**
     * Matches the legacy LX Music script header, for example:
     * ```
     * /**
     *  * @name My source
     *  * @version 1.0.0
     *  */
     * ```
     */
    fun parse(script: String): CustomSourceMetadata {
        val header = HEADER_BLOCK.find(script)?.value
            ?: throw CustomSourceException("Script has no metadata comment header")
        val values = mutableMapOf<String, String>()
        header.lineSequence().forEach { line ->
            val match = INFO_LINE.find(line) ?: return@forEach
            val key = match.groupValues[1]
            val limit = INFO_LIMITS[key] ?: return@forEach
            val value = match.groupValues[2].trim()
            values[key] = if (value.length > limit) {
                value.substring(0, limit) + "..."
            } else {
                value
            }
        }
        return CustomSourceMetadata(
            name = values["name"].orEmpty(),
            description = values["description"].orEmpty(),
            version = values["version"].orEmpty(),
            author = values["author"].orEmpty(),
            homepage = values["homepage"].orEmpty(),
        )
    }
}
