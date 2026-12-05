package com.majantaho.easykhata.next.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MoneyParserTest {
    @Test
    fun convertsRupeesToIntegerPaisaWithoutFloatingPoint() {
        assertEquals(12345L, MoneyParser.rupeesToPaisa("123.45"))
        assertEquals(100L, MoneyParser.rupeesToPaisa("1"))
        assertEquals(1L, MoneyParser.rupeesToPaisa("0.01"))
        assertEquals(0L, MoneyParser.rupeesToPaisa("0"))
    }

    @Test
    fun trimsWhitespaceBeforeParsing() {
        assertEquals(12345L, MoneyParser.rupeesToPaisa("  123.45  "))
    }

    @Test
    fun roundsMoreThanTwoDecimalPlacesHalfUp() {
        assertEquals(124L, MoneyParser.rupeesToPaisa("1.235"))
        assertEquals(123L, MoneyParser.rupeesToPaisa("1.234"))
        assertEquals(125L, MoneyParser.rupeesToPaisa("1.245"))
    }

    @Test
    fun rejectsNegativeAmounts() {
        assertThrows(IllegalArgumentException::class.java) {
            MoneyParser.rupeesToPaisa("-0.01")
        }
    }

    @Test
    fun rejectsMalformedAndEmptyAmounts() {
        assertThrows(NumberFormatException::class.java) {
            MoneyParser.rupeesToPaisa("")
        }
        assertThrows(NumberFormatException::class.java) {
            MoneyParser.rupeesToPaisa("12,50")
        }
    }

    @Test
    fun rejectsValuesOutsideLongPaisaRange() {
        assertThrows(ArithmeticException::class.java) {
            MoneyParser.rupeesToPaisa("999999999999999999999999")
        }
    }

    @Test
    fun formatsPaisaAsExactRupees() {
        assertEquals("0.01", MoneyParser.paisaToRupees(1L))
        assertEquals("123.45", MoneyParser.paisaToRupees(12345L))
        assertEquals("0.00", MoneyParser.paisaToRupees(0L))
    }

    @Test
    fun rejectsNegativePaisaWhenFormatting() {
        assertThrows(IllegalArgumentException::class.java) {
            MoneyParser.paisaToRupees(-1L)
        }
    }
}
