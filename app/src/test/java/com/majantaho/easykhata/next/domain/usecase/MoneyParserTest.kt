package com.majantaho.easykhata.next.domain.usecase

import com.majantaho.easykhata.next.data.SaleLineInput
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

    @Test
    fun convertsMoneyToWeightAtExactRate() {
        assertEquals(100, SaleQuantityCalculator.amountToGrams(10_000L, 100_000L))
        assertEquals(250, SaleQuantityCalculator.amountToGrams(25_000L, 100_000L))
    }

    @Test
    fun roundsMoneyToWeightHalfUp() {
        assertEquals(67, SaleQuantityCalculator.amountToGrams(10_000L, 150_000L))
    }

    @Test
    fun convertsWeightToMoneyAtExactRate() {
        assertEquals(25_000L, SaleQuantityCalculator.gramsToAmount(250, 100_000L))
        assertEquals(100L, SaleQuantityCalculator.gramsToAmount(1, 100_000L))
    }

    @Test
    fun roundsWeightToMoneyHalfUp() {
        assertEquals(1L, SaleQuantityCalculator.gramsToAmount(1, 500L))
    }

    @Test
    fun rejectsNonPositiveMoneyOrRateForWeightConversion() {
        assertThrows(IllegalArgumentException::class.java) {
            SaleQuantityCalculator.amountToGrams(0L, 100_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SaleQuantityCalculator.amountToGrams(100L, 0L)
        }
    }

    @Test
    fun rejectsNonPositiveWeightOrRateForMoneyConversion() {
        assertThrows(IllegalArgumentException::class.java) {
            SaleQuantityCalculator.gramsToAmount(0, 100_000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            SaleQuantityCalculator.gramsToAmount(10, -1L)
        }
    }

    @Test
    fun detectsWeightConversionIntegerOverflow() {
        assertThrows(ArithmeticException::class.java) {
            SaleQuantityCalculator.amountToGrams(Long.MAX_VALUE, 1L)
        }
    }

    @Test
    fun roundsAmountEnteredAtRupeesTwoHundredAndRateSeventeenHundredPerKgToNearestGram() {
        val enteredAmount = MoneyParser.rupeesToPaisa("200")
        val grams = SaleQuantityCalculator.amountToGrams(enteredAmount, MoneyParser.rupeesToPaisa("1700"))
        assertEquals(118, grams)
        // The sale line retains the exact Rs 200 entered by the customer;
        // the rounded 118 g is its display/quantity approximation.
        val saleLine = SaleLineInput(1L, "Test product", grams, 170_000L, 0L, enteredAmount)
        assertEquals(enteredAmount, saleLine.lineTotalPaisaOverride)
        assertEquals(20_060L, SaleQuantityCalculator.gramsToAmount(grams, 170_000L))
    }

    @Test
    fun detectsMoneyConversionLongOverflow() {
        assertThrows(ArithmeticException::class.java) {
            SaleQuantityCalculator.gramsToAmount(Int.MAX_VALUE, Long.MAX_VALUE)
        }
    }
}
