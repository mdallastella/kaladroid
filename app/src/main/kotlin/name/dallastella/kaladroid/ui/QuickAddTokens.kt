package name.dallastella.kaladroid.ui

import name.dallastella.kaladroid.data.Vocabulary

// Completion only, following kala's extension/src/lib/quickadd.ts. What a line means is up to the server.

private const val MAX_SUGGESTIONS = 8
private val TOKEN = Regex("""(?:^|\s)([#@!])(\S*)$""")

/** A tag (#), project (@) or priority (!) being typed. */
data class Token(
    val prefix: Char,
    val partial: String,
    /** Where [partial] starts in the text. */
    val start: Int,
)

/** The token that ends where the cursor is. */
fun currentToken(textBeforeCursor: String): Token? {
    val groups = TOKEN.find(textBeforeCursor)?.groups ?: return null
    val partial = checkNotNull(groups[2])
    return Token(checkNotNull(groups[1]).value.single(), partial.value.lowercase(), partial.range.first)
}

/** # offers the tags and the namespaces' values, @ the projects and ! the priorities. */
fun suggestions(token: Token, vocabulary: Vocabulary): List<String> {
    val pool = when (token.prefix) {
        '@' -> vocabulary.tags.filter { it.startsWith("project:") }.map { it.removePrefix("project:") }

        '!' -> vocabulary.namespaces["priority"].orEmpty()

        else -> {
            val values = vocabulary.namespaces.flatMap { (name, values) -> values.map { "$name:$it" } }
            (vocabulary.tags + values).distinct().sorted()
        }
    }
    return pool.filter { token.partial in it && it != token.partial }.take(MAX_SUGGESTIONS)
}
