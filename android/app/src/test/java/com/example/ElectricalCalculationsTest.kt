package com.example

import com.example.model.CircuitType
import com.example.model.PowerCalculator
import com.example.model.SectionUsability
import com.example.model.VoltageDropCalculator
import com.example.model.VoltageDropStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Testes das fórmulas elétricas (NBR 5410).
 * Valores esperados calculados manualmente a partir de ΔV = k·ρ·L·I/S
 * (ρ cobre a 70°C = 0,0210 Ω·mm²/m) e P = V·I·FP / P = √3·V·I·FP.
 */
class ElectricalCalculationsTest {

    // ---------- Queda de tensão ----------

    @Test
    fun `queda monofasica 30m 2,5mm2 16A 220V`() {
        // ΔV = 2 × 0,0210 × 30 × 16 / 2,5 = 8,064 V (3,67%)
        val result = VoltageDropCalculator.calculate(30.0, 2.5, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertTrue(result.isValid)
        assertEquals(8.064, result.voltageDropVolts, 0.001)
        assertEquals(3.665, result.voltageDropPercent, 0.01)
        assertEquals(211.936, result.finalVoltageAtLoad, 0.01)
        assertEquals(VoltageDropStatus.COMPLIANT, result.status)
        // Perda Joule: 2 × (0,0210 × 30 / 2,5) × 16² = 129,024 W
        assertEquals(129.024, result.totalPowerLossWatts, 0.01)
    }

    @Test
    fun `trocar a secao muda a queda na mesma distancia corrente e tensao`() {
        // Mesmos 30 m, 16 A, 220 V: só a seção muda.
        // 1,0 mm²: ΔV = 2 × 0,0210 × 30 × 16 / 1,0 = 20,16 V (9,16%)
        // 2,5 mm²: ΔV = 8,064 V (3,67%) · 4,0 mm²: ΔV = 5,04 V (2,29%)
        val um = VoltageDropCalculator.calculate(30.0, 1.0, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        val doisEMeio = VoltageDropCalculator.calculate(30.0, 2.5, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        val quatro = VoltageDropCalculator.calculate(30.0, 4.0, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(20.16, um.voltageDropVolts, 0.001)
        assertEquals(9.164, um.voltageDropPercent, 0.01)
        assertEquals(8.064, doisEMeio.voltageDropVolts, 0.001)
        assertEquals(5.04, quatro.voltageDropVolts, 0.001)
        assertTrue(um.voltageDropPercent > doisEMeio.voltageDropPercent)
        assertTrue(doisEMeio.voltageDropPercent > quatro.voltageDropPercent)
    }

    @Test
    fun `cor da secao 30m 16A 220V monofasico`() {
        // Ampacidade B1: 0,5=9A, 0,75=12A, 1,0=14,5A (não aguentam 16A) e a
        // queda também passa de 4% (1,0 mm²: 20,16V = 9,16%): roxo, os dois
        // problemas juntos. 1,5=17,5A aguenta, mas queda = 13,44V (6,11%)
        // > 4%: laranja. 2,5=24A e queda 3,67%: normal; 10 normal.
        val mono = CircuitType.SINGLE_OR_TWO_PHASE
        fun cor(sec: Double) = VoltageDropCalculator.sectionUsability(sec, 30.0, 16.0, 220.0, mono)
        assertEquals(SectionUsability.OVER_CURRENT_AND_DROP, cor(0.5))
        assertEquals(SectionUsability.OVER_CURRENT_AND_DROP, cor(0.75))
        assertEquals(SectionUsability.OVER_CURRENT_AND_DROP, cor(1.0))
        assertEquals(SectionUsability.DROP_OVER_LIMIT, cor(1.5))
        assertEquals(SectionUsability.OK, cor(2.5))
        assertEquals(SectionUsability.OK, cor(10.0))
        // Resultado da seção selecionada acompanha a cor: roxo = sobrecorrente
        // E queda fora do limite (os dois avisos); laranja = só a queda.
        val roxo = VoltageDropCalculator.calculate(30.0, 1.0, 16.0, 220.0, mono)
        assertTrue(roxo.overCurrent)
        assertEquals(VoltageDropStatus.NON_COMPLIANT, roxo.status)
        val laranja = VoltageDropCalculator.calculate(30.0, 1.5, 16.0, 220.0, mono)
        assertFalse(laranja.overCurrent)
        assertEquals(VoltageDropStatus.NON_COMPLIANT, laranja.status)
    }

    @Test
    fun `so nao aguenta a corrente e vermelho, sem roxo`() {
        // 5 m, 16 A, 220 V, 1,0 mm² (ampacidade 14,5 A): não aguenta a
        // corrente, mas a queda é pequena: ΔV = 2 × 0,0210 × 5 × 16 / 1,0
        // = 3,36 V (1,53%) ≤ 4%. Só vermelho.
        val mono = CircuitType.SINGLE_OR_TWO_PHASE
        assertEquals(
            SectionUsability.OVER_CURRENT,
            VoltageDropCalculator.sectionUsability(1.0, 5.0, 16.0, 220.0, mono)
        )
        val vermelho = VoltageDropCalculator.calculate(5.0, 1.0, 16.0, 220.0, mono)
        assertTrue(vermelho.overCurrent)
        assertEquals(VoltageDropStatus.COMPLIANT, vermelho.status)
    }

    @Test
    fun `queda trifasica 50m 4mm2 25A 380V`() {
        // ΔV = √3 × 0,0210 × 50 × 25 / 4 = 11,367 V (2,99%)
        val result = VoltageDropCalculator.calculate(50.0, 4.0, 25.0, 380.0, CircuitType.THREE_PHASE)
        assertEquals(11.367, result.voltageDropVolts, 0.01)
        assertEquals(2.991, result.voltageDropPercent, 0.01)
        assertEquals(VoltageDropStatus.COMPLIANT, result.status)
        // Perda Joule trifásica: 3 × (0,0210 × 50 / 4) × 25² = 492,19 W
        assertEquals(492.19, result.totalPowerLossWatts, 0.1)
    }

    @Test
    fun `fronteira de status 4 por cento`() {
        // 30 m, 2,5 mm², 220 V: 4% ≈ 17,46 A; acima disso já está fora do limite
        val atLimit = VoltageDropCalculator.calculate(30.0, 2.5, 17.46, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(VoltageDropStatus.COMPLIANT, atLimit.status)

        val aboveLimit = VoltageDropCalculator.calculate(30.0, 2.5, 25.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(VoltageDropStatus.NON_COMPLIANT, aboveLimit.status)
        assertFalse(aboveLimit.status.isCompliant)

        val excessive = VoltageDropCalculator.calculate(30.0, 2.5, 40.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(VoltageDropStatus.NON_COMPLIANT, excessive.status)
        assertFalse(excessive.status.isCompliant)
    }

    @Test
    fun `bitola sugerida para manter queda ate 4 por cento`() {
        // 100 m, 32 A, 220 V: S_mín = 2 × 0,0210 × 100 × 32 / (0,04 × 220) = 15,27 mm² → 16 mm²
        val result = VoltageDropCalculator.calculate(100.0, 2.5, 32.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(16.0, result.suggestedSectionMm2, 0.0)
        assertTrue(result.suggestedSectionMeetsLimit)
    }

    @Test
    fun `nem 120mm2 resolve circuito extremo`() {
        // 500 m, 200 A, 220 V: S_mín = 477 mm², acima da maior bitola padrão
        val result = VoltageDropCalculator.calculate(500.0, 120.0, 200.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(120.0, result.suggestedSectionMm2, 0.0)
        assertFalse(result.suggestedSectionMeetsLimit)
    }

    @Test
    fun `entradas invalidas nao viram resultado conforme`() {
        val zeroDistance = VoltageDropCalculator.calculate(0.0, 2.5, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertFalse(zeroDistance.isValid)

        val negativeCurrent = VoltageDropCalculator.calculate(30.0, 2.5, -16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertFalse(negativeCurrent.isValid)

        val zeroVoltage = VoltageDropCalculator.calculate(30.0, 2.5, 16.0, 0.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertFalse(zeroVoltage.isValid)
    }

    // ---------- Potência / Lei de Ohm ----------

    @Test
    fun `corrente monofasica e trifasica`() {
        // 5500 W / 220 V = 25 A
        assertEquals(25.0, PowerCalculator.calculateCurrent(5500.0, 220.0, 1.0).calculatedValue, 0.001)
        // 15000 W / (√3 × 380 V × 0,92) = 24,77 A
        val threePhase = PowerCalculator.calculateCurrent(15000.0, 380.0, 0.92, isThreePhase = true)
        assertEquals(24.772, threePhase.calculatedValue, 0.01)
        assertEquals("24,77 A", threePhase.formatted)
    }

    @Test
    fun `potencia monofasica e trifasica`() {
        // 220 V × 16 A = 3520 W
        val single = PowerCalculator.calculatePower(220.0, 16.0, 1.0)
        assertEquals(3520.0, single.calculatedValue, 0.001)
        assertEquals("3,52 kW (3.520 W)", single.formatted)

        // √3 × 380 V × 32 A × 0,92 = 19.376,80 W
        val threePhase = PowerCalculator.calculatePower(380.0, 32.0, 0.92, isThreePhase = true)
        assertEquals(sqrt(3.0) * 380.0 * 32.0 * 0.92, threePhase.calculatedValue, 0.01)
        assertEquals(19376.80, threePhase.calculatedValue, 0.1)
    }

    @Test
    fun `tensao a partir de potencia e corrente`() {
        // 4400 W / 20 A = 220 V
        assertEquals(220.0, PowerCalculator.calculateVoltage(4400.0, 20.0, 1.0).calculatedValue, 0.001)
    }

    @Test
    fun `fator de potencia baixo nao e corrigido silenciosamente`() {
        // FP = 0,05: I = 1000 / (220 × 0,05) = 90,91 A.
        // (Antes o FP era limitado a no mínimo 0,1 e o resultado saía 45,45 A, errado.)
        val result = PowerCalculator.calculateCurrent(1000.0, 220.0, 0.05)
        assertTrue(result.isValid)
        assertEquals(90.909, result.calculatedValue, 0.01)
    }

    @Test
    fun `fator de potencia fora de 0 a 1 e invalido`() {
        assertFalse(PowerCalculator.calculateCurrent(1000.0, 220.0, 0.0).isValid)
        assertFalse(PowerCalculator.calculateCurrent(1000.0, 220.0, 1.5).isValid)
        assertFalse(PowerCalculator.calculatePower(220.0, 16.0, -0.9).isValid)
        assertFalse(PowerCalculator.calculateVoltage(1000.0, 10.0, 2.0).isValid)
        assertEquals("—", PowerCalculator.calculateCurrent(1000.0, 220.0, 1.5).formatted)
    }

    @Test
    fun `zero e negativos nao dividem por zero`() {
        assertFalse(PowerCalculator.calculateCurrent(1000.0, 0.0, 1.0).isValid)
        assertFalse(PowerCalculator.calculateVoltage(1000.0, 0.0, 1.0).isValid)
        assertFalse(PowerCalculator.calculatePower(0.0, 16.0, 1.0).isValid)
        assertFalse(PowerCalculator.calculateCurrent(-1000.0, 220.0, 1.0).isValid)
    }
}
