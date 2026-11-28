package com.clandestiny.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class AppendDictationTest {
    @Test fun intoEmptyText() = assertEquals("hello there", appendDictation("", "  hello there "))
    @Test fun addsOneSpace() = assertEquals("I was at home. He came in", appendDictation("I was at home.  ", "He came in"))
    @Test fun blankPhraseKeepsText() = assertEquals("keep me ", appendDictation("keep me ", "  "))
    @Test fun keepsGermanCharacters() = assertEquals("Er hat mich geschlagen. Gestern Abend", appendDictation("Er hat mich geschlagen.", "Gestern Abend"))
}
