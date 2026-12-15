package name.dallastella.kaladroid.ui

import name.dallastella.kaladroid.data.Vocabulary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAddTokensTest {
    private val vocabulary = Vocabulary(
        tags = listOf("project:kala", "status:open", "home"),
        namespaces = mapOf("priority" to listOf("high", "low"), "status" to listOf("open", "delegated")),
    )

    private fun suggest(text: String) = suggestions(checkNotNull(currentToken(text)), vocabulary)

    @Test
    fun `the token at the cursor is found`() {
        assertEquals(Token('#', "ho", start = 10), currentToken("buy milk #ho"))
        assertEquals(Token('@', "kala", start = 1), currentToken("@Kala"))
        assertEquals(Token('!', "", start = 5), currentToken("fix !"))
        assertNull(currentToken("buy milk"))
        assertNull(currentToken("mail a#b"))
        assertNull(currentToken("#home "))
    }

    @Test
    fun `tags, projects and priorities are completed`() {
        assertEquals(listOf("status:delegated"), suggest("x #del"))
        assertEquals(listOf("home"), suggest("x #ho"))
        assertEquals(listOf("kala"), suggest("x @k"))
        assertEquals(listOf("high", "low"), suggest("x !"))
        assertEquals(emptyList<String>(), suggest("x !high"))
    }
}
