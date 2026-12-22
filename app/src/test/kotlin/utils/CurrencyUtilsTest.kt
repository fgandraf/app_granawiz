package utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CurrencyUtilsTest {

    @Test
    fun `zero is never shown as negative`() {
        val residue = 0.3 - 0.1 - 0.2 // -2.7e-17
        for (zero in listOf(0.0, -0.0, residue, -0.004)) {
            assertEquals("0,00", formatNumber(zero))
            assertEquals("R$ 0,00", formatCurrency(zero, "R$"))
        }
    }

    @Test
    fun `other amounts keep sign and cents`() {
        assertEquals("-0,01", formatNumber(-0.01))
        assertEquals("-1.234,56", formatNumber(-1234.56))
        assertEquals("1.234,50", formatNumber(1234.5))
    }
}
