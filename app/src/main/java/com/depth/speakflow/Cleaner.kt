package com.depth.speakflow

object Cleaner {
    private val I = RegexOption.IGNORE_CASE
    private val fillers = Regex("\\b(um+|uh+|uhm+|erm+|er|ah+|hmm+|mm+)\\b[,.]?", I)
    private val phrases = Regex("\\b(you know|i mean|kind of like),?\\s", I)
    private val repeats = Regex("\\b(\\w+)(\\s+\\1\\b)+", I)

    fun process(raw: String, hindi: Boolean, capFirst: Boolean): String {
        var t = raw.trim()
        if (t.isEmpty()) return ""

        // voice commands
        t = t.replace(Regex("\\bnew paragraph\\b", I), "\n\n")
            .replace(Regex("\\b(new line|next line)\\b", I), "\n")
            .replace(Regex("\\b(full stop|period)\\b", I), ".")
            .replace(Regex("\\bcomma\\b", I), ",")
            .replace(Regex("\\bquestion mark\\b", I), "?")
            .replace(Regex("\\bexclamation (mark|point)\\b", I), "!")

        // filler cleanup
        t = t.replace(fillers, "").replace(phrases, "").replace(repeats, "\$1")

        // spacing
        t = t.replace(Regex("[ \\t]+"), " ")
            .replace(Regex("[ \\t]+([,.?!।])"), "\$1")
            .replace(Regex(" *\\n *"), "\n")
            .trim { it == ' ' || it == '\t' }
        if (t.isEmpty()) return ""

        if (!hindi) {
            t = t.replace(Regex("\\bi\\b(?=[ ',.]|$)"), "I")
            t = t.replace(Regex("([.?!]\\s+|\\n)([a-z])")) { it.groupValues[1] + it.groupValues[2].uppercase() }
            if (capFirst) t = t.replaceFirstChar { it.uppercase() }
        }

        if (!Regex("[.?!।\\n]$").containsMatchIn(t)) t += if (hindi) "।" else "."
        return t
    }
}
