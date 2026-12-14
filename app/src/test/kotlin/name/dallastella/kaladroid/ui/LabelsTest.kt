package name.dallastella.kaladroid.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LabelsTest {
    @Test
    fun `tags that say nothing new are left out`() {
        val tags = listOf("client:acme", "priority:high", "project:kala:api", "status:open", "status:pending")
        assertEquals(listOf("client:acme", "kala:api", "status:pending"), tagLabels(tags))
    }
}
