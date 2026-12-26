package utils

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class InstallmentUtilsTest {

    @Test
    fun `finds installment markers in statement text`() {
        assertEquals(Installment(1, 12), findInstallmentInText("Loja - Parcela 1/12"))
        assertEquals(Installment(3, 10), findInstallmentInText("LOJA PARC 03/10"))
        assertEquals(Installment(2, 6), findInstallmentInText("Loja (parcela 2 de 6)"))
        assertEquals("Loja", removeInstallmentMarker("Loja - Parcela 1/12"))
    }

    @Test
    fun `ignores dates and impossible numbers`() {
        assertNull(findInstallmentInText("Pix enviado 12/03"))
        assertNull(findInstallmentInText("Loja Parcela 5/3"))
        assertEquals("Parque 1/2", removeInstallmentMarker("Parque 1/2"))
    }
}
