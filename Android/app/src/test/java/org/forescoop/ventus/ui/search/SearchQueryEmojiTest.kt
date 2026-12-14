package org.forescoop.ventus.ui.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueryEmojiTest {
    @Test
    fun emojiAreRemovedAndTextIsKept() {
        assertEquals(" Bariloche ", "😁😁 Bariloche 👍🏽".withoutEmoji())
        assertEquals("São Paulo, 1234 #42", "São Paulo, 1234 #42".withoutEmoji())
        assertEquals("東京 Zürich", "東京 Zürich".withoutEmoji())
        assertEquals("1", "👨‍👩‍👧1️⃣🇦🇷".withoutEmoji())
    }
}
