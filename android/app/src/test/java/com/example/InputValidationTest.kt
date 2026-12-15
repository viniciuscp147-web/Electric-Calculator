package com.example

import com.example.model.InputValidation
import com.example.model.PtBrNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Testes de leitura/formatação pt-BR e das mensagens de validação. */
class InputValidationTest {

    @Test
    fun `parse aceita virgula ponto e milhar brasileiro`() {
        assertEquals(2.5, PtBrNumbers.parse("2,5")!!, 0.0)
        assertEquals(2.5, PtBrNumbers.parse("2.5")!!, 0.0)
        assertEquals(1234.56, PtBrNumbers.parse("1.234,56")!!, 0.001)
        assertEquals(0.92, PtBrNumbers.parse("0,92")!!, 0.0)
        assertEquals(-1.8, PtBrNumbers.parse("-1,8")!!, 0.0)
        assertEquals(220.0, PtBrNumbers.parse(" 220 ")!!, 0.0)
    }

    @Test
    fun `parse rejeita vazio e texto invalido`() {
        assertNull(PtBrNumbers.parse(""))
        assertNull(PtBrNumbers.parse("-"))
        assertNull(PtBrNumbers.parse("abc"))
        assertNull(PtBrNumbers.parse("1,2,3"))
        assertNull(PtBrNumbers.parse("1..2"))
    }

    @Test
    fun `sanitize mantem um separador e sinal opcional`() {
        assertEquals("2,5", PtBrNumbers.sanitize("2,5a"))
        assertEquals("2,53", PtBrNumbers.sanitize("2,5,3"))
        assertEquals("16", PtBrNumbers.sanitize("-16"))
        assertEquals("-1,8", PtBrNumbers.sanitize("-1,8", allowNegative = true))
        assertEquals("1,8", PtBrNumbers.sanitize("1,-8", allowNegative = true))
    }

    @Test
    fun `formatacao pt-BR de numeros bitola metragem e moeda`() {
        assertEquals("1.234,50", PtBrNumbers.format(1234.5))
        assertEquals("10", PtBrNumbers.formatTrimmed(10.0))
        assertEquals("2,5 mm²", PtBrNumbers.formatSection(2.5))
        assertEquals("10 mm²", PtBrNumbers.formatSection(10.0))
        assertEquals("50,5 m", PtBrNumbers.formatMeters(50.5))
        // NumberFormat pt-BR usa espaço não separável após "R$"
        assertEquals("R$ 1.234,50", PtBrNumbers.formatCurrency(1234.5).replace('\u00A0', ' '))
        assertEquals("+2,5%", PtBrNumbers.formatPercent(2.5, withSign = true))
        assertEquals("-1,8%", PtBrNumbers.formatPercent(-1.8, withSign = true))
    }

    @Test
    fun `campo positivo exige valor maior que zero`() {
        assertNotNull(InputValidation.positiveField("", "a distância"))
        assertNotNull(InputValidation.positiveField("0", "a distância"))
        assertNotNull(InputValidation.positiveField("-5", "a distância"))
        assertNotNull(InputValidation.positiveField("abc", "a distância"))
        assertNull(InputValidation.positiveField("30", "a distância"))
        assertNull(InputValidation.positiveField("2,5", "a distância"))
    }

    @Test
    fun `distancia zero e valida e negativa nao`() {
        // Distância 0 = não considerar a distância; negativa é inválida.
        assertNull(InputValidation.nonNegativeField("0", "a distância"))
        assertNull(InputValidation.nonNegativeField("30", "a distância"))
        assertNotNull(InputValidation.nonNegativeField("-5", "a distância"))
        assertNotNull(InputValidation.nonNegativeField("", "a distância"))
    }

    @Test
    fun `fator de potencia entre 0 e 1 sem incluir zero`() {
        assertNotNull(InputValidation.powerFactorField(""))
        assertNotNull(InputValidation.powerFactorField("0"))
        assertNotNull(InputValidation.powerFactorField("1,5"))
        assertNotNull(InputValidation.powerFactorField("-0,9"))
        assertNull(InputValidation.powerFactorField("0,92"))
        assertNull(InputValidation.powerFactorField("1,0"))
        assertNull(InputValidation.powerFactorField("0,05"))
    }

    @Test
    fun `percentual inteiro e data dentro das faixas`() {
        assertNull(InputValidation.percentField("-1,8", "o reajuste", -99.0, 500.0))
        assertNotNull(InputValidation.percentField("-100", "o reajuste", -99.0, 500.0))
        assertNull(InputValidation.integerField("44", "a semana", 1, 53))
        assertNotNull(InputValidation.integerField("54", "a semana", 1, 53))
        assertNull(InputValidation.dateField("26/10/2026", "a data de início"))
        assertNotNull(InputValidation.dateField("32/13/2026", "a data de início"))
        assertNotNull(InputValidation.dateField("2026-10-26", "a data de início"))
    }
}
