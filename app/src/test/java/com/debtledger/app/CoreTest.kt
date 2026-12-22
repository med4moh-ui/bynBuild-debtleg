package com.debtledger.app

import com.debtledger.app.data.importer.TableReader
import com.debtledger.app.data.usecase.SortMethod
import com.debtledger.app.data.usecase.isZeroBalance
import com.debtledger.app.data.usecase.roundMoney
import com.debtledger.app.export.MessageSender
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.ui.util.parseNumber
import com.debtledger.app.ui.util.plainNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    @Test
    fun roundMoney_roundsToTwoDecimals() {
        assertEquals(1234.57, roundMoney(1234.567), 0.0001)
        assertEquals(2000.0, roundMoney(1000.0 * 2), 0.0001)
    }

    @Test
    fun zeroBalance_threshold() {
        assertTrue(isZeroBalance(0.004))
        assertFalse(isZeroBalance(0.01))
        assertFalse(isZeroBalance(-5.0))
    }

    @Test
    fun parseNumber_handlesArabicDigitsAndSeparators() {
        assertEquals(123.5, parseNumber("\u0661\u0662\u0663\u066B\u0665")!!, 0.0001)
        assertEquals(1000.0, parseNumber("1,000")!!, 0.0001)
        assertNull(parseNumber("abc"))
        assertNull(parseNumber(""))
    }

    @Test
    fun formatting() {
        assertEquals("1,234.5", formatAmount(1234.5))
        assertEquals("1000", plainNumber(1000.0))
    }

    @Test
    fun sortMethod_fallsBackToDefault() {
        assertEquals(SortMethod.NAME, SortMethod.from("NAME"))
        assertEquals(SortMethod.CREATED_DESC, SortMethod.from("unknown"))
    }

    @Test
    fun phone_normalization() {
        assertEquals("967771234567", MessageSender.normalizePhone("771234567"))
        assertEquals("967771234567", MessageSender.normalizePhone("0771234567"))
        assertEquals("967771234567", MessageSender.normalizePhone("00967771234567"))
        assertNull(MessageSender.normalizePhone(""))
    }

    @Test
    fun csv_parsesQuotesBomAndSemicolons() {
        val rows = TableReader.readCsv("\uFEFFa;b;c\n\"x;1\";2;\"he said \"\"hi\"\"\"\n")
        assertEquals(2, rows.size)
        assertEquals(listOf("a", "b", "c"), rows[0])
        assertEquals(listOf("x;1", "2", "he said \"hi\""), rows[1])
    }
}
