package com.asad.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisUnitTest {
    @Test
    fun sensitiveKeywordsAreFlagged() {
        val risky = listOf("send sms 123: hi", "call 5550199", "delete file notes.txt")
        val safe = listOf("open youtube", "calculate 10 * 5", "note review code")
        val markers = listOf("send sms", "call ", "delete ")
        for (cmd in risky) assertTrue(markers.any { cmd.contains(it) })
        for (cmd in safe) assertFalse(markers.any { cmd.contains(it) })
    }

    @Test
    fun basicMathExpressionParses() {
        val m = Regex("^(-?\\d+(?:\\.\\d+)?)([+\\-*/])(-?\\d+(?:\\.\\d+)?)$").find("12*8")
        assertEquals("12", m?.groupValues?.get(1))
        assertEquals("*", m?.groupValues?.get(2))
        assertEquals("8", m?.groupValues?.get(3))
    }
}
