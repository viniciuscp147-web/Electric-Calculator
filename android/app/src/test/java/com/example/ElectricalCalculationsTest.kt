package com.example

import com.example.model.CircuitType
import com.example.model.PowerCalculator
import com.example.model.SectionUsability
import com.example.model.StandardCableSections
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
    fun `secao inutilizavel 30m 16A 220V monofasico`() {
        // Ampacidade B1: 0,5=9A, 0,75=12A, 1,0=14,5A (não aguentam 16A) e a
        // queda também passa de 4% (1,0 mm²: 20,16V = 9,16%): os dois
        // problemas juntos (vermelho na tela). 1,5=17,5A aguenta, mas a
        // queda = 13,44V (6,11%) > 4%: só queda (também vermelho).
        // 2,5=24A e queda 3,67%: utilizável; 10 utilizável.
        val mono = CircuitType.SINGLE_OR_TWO_PHASE
        fun cor(sec: Double) = VoltageDropCalculator.sectionUsability(sec, 30.0, 16.0, 220.0, mono)
        assertEquals(SectionUsability.OVER_CURRENT_AND_DROP, cor(0.5))
        assertEquals(SectionUsability.OVER_CURRENT_AND_DROP, cor(0.75))
        assertEquals(SectionUsability.OVER_CURRENT_AND_DROP, cor(1.0))
        assertEquals(SectionUsability.DROP_OVER_LIMIT, cor(1.5))
        assertEquals(SectionUsability.OK, cor(2.5))
        assertEquals(SectionUsability.OK, cor(10.0))
        // Resultado acompanha o motivo: dois problemas = sobrecorrente E
        // queda fora do limite (os dois avisos); só queda = sem sobrecorrente.
        val dois = VoltageDropCalculator.calculate(30.0, 1.0, 16.0, 220.0, mono)
        assertTrue(dois.overCurrent)
        assertEquals(VoltageDropStatus.NON_COMPLIANT, dois.status)
        val soQueda = VoltageDropCalculator.calculate(30.0, 1.5, 16.0, 220.0, mono)
        assertFalse(soQueda.overCurrent)
        assertEquals(VoltageDropStatus.NON_COMPLIANT, soQueda.status)
    }

    @Test
    fun `so nao aguenta a corrente`() {
        // 5 m, 16 A, 220 V, 1,0 mm² (ampacidade 14,5 A): não aguenta a
        // corrente, mas a queda é pequena: ΔV = 2 × 0,0210 × 5 × 16 / 1,0
        // = 3,36 V (1,53%) ≤ 4%. Só o problema da corrente.
        val mono = CircuitType.SINGLE_OR_TWO_PHASE
        assertEquals(
            SectionUsability.OVER_CURRENT,
            VoltageDropCalculator.sectionUsability(1.0, 5.0, 16.0, 220.0, mono)
        )
        val soCorrente = VoltageDropCalculator.calculate(5.0, 1.0, 16.0, 220.0, mono)
        assertTrue(soCorrente.overCurrent)
        assertEquals(VoltageDropStatus.COMPLIANT, soCorrente.status)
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
    fun `circuito extremo usa bitola acima de 120mm2`() {
        // 500 m, 200 A, 220 V: S_mín = 477 mm² → sugere 500 mm² (antes
        // parava em 120 mm² e não resolvia).
        val result = VoltageDropCalculator.calculate(500.0, 120.0, 200.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(500.0, result.suggestedSectionMm2, 0.0)
        assertTrue(result.suggestedSectionMeetsLimit)
        // Nem 1.000 mm² resolve: 5.000 m, 200 A → sugere 1.000 sem atender.
        val extreme = VoltageDropCalculator.calculate(5000.0, 1000.0, 200.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertEquals(1000.0, extreme.suggestedSectionMm2, 0.0)
        assertFalse(extreme.suggestedSectionMeetsLimit)
    }

    @Test
    fun `distancia zero e valida e ignora a queda`() {
        // Distância 0 = não considerar a distância: perda 0%, queda 0 V,
        // tensão restante = nominal, potência dissipada 0 W.
        val zero = VoltageDropCalculator.calculate(0.0, 2.5, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertTrue(zero.isValid)
        assertEquals(0.0, zero.voltageDropPercent, 0.0)
        assertEquals(0.0, zero.voltageDropVolts, 0.0)
        assertEquals(220.0, zero.finalVoltageAtLoad, 0.0)
        assertEquals(0.0, zero.totalPowerLossWatts, 0.0)
        assertEquals(VoltageDropStatus.COMPLIANT, zero.status)
        // Com distância 0, quadradinho só depende da corrente: 40 A em
        // 4,0 mm² (32 A) não pode; em 6,0 mm² (41 A) pode.
        val mono = CircuitType.SINGLE_OR_TWO_PHASE
        assertEquals(
            SectionUsability.OVER_CURRENT,
            VoltageDropCalculator.sectionUsability(4.0, 0.0, 40.0, 220.0, mono)
        )
        assertEquals(
            SectionUsability.OK,
            VoltageDropCalculator.sectionUsability(6.0, 0.0, 40.0, 220.0, mono)
        )
    }

    @Test
    fun `menor secao utilizavel automatica`() {
        val mono = CircuitType.SINGLE_OR_TWO_PHASE
        // Distância 0 e 40 A: mínima só pela corrente = 6,0 mm² (41 A).
        assertEquals(
            6.0,
            VoltageDropCalculator.smallestUsableSection(0.0, 40.0, 220.0, mono)!!, 0.0
        )
        // 30 m, 30 A, 220 V: 4,0 mm² aguenta (32 A), mas a queda é
        // 2×0,021×30×30/4 = 9,45 V (4,30%) > 4%; a mínima é 6,0 mm².
        assertEquals(
            6.0,
            VoltageDropCalculator.smallestUsableSection(30.0, 30.0, 220.0, mono)!!, 0.0
        )
        // Reduzir a corrente desce para a menor possível, mesmo que a
        // seção atual (6,0 mm²) continuasse utilizável: 30 m, 20 A, 220 V
        // → 2,5 mm² (24 A; queda 10,08 V = 4,58% > 4%... não serve);
        // 4,0 mm²: queda 6,3 V (2,86%) e aguenta 20 A → 4,0 mm².
        assertEquals(
            4.0,
            VoltageDropCalculator.smallestUsableSection(30.0, 20.0, 220.0, mono)!!, 0.0
        )
        // 30 m, 16 A, 220 V → 2,5 mm² (queda 3,67%, aguenta 24 A).
        assertEquals(
            2.5,
            VoltageDropCalculator.smallestUsableSection(30.0, 16.0, 220.0, mono)!!, 0.0
        )
        // 500 m, 200 A, 220 V: precisa S >= 477,3 mm² para a queda e
        // aguenta a corrente: a mínima agora é 500 mm² (antes parava em 120).
        assertEquals(
            500.0,
            VoltageDropCalculator.smallestUsableSection(500.0, 200.0, 220.0, mono)!!, 0.0
        )
        // Nenhuma serve (5.000 m, 200 A): maior seção, 1.000 mm².
        assertEquals(
            1000.0,
            VoltageDropCalculator.smallestUsableSection(5000.0, 200.0, 220.0, mono)!!, 0.0
        )
        // Entrada inválida/incompleta: null, sem trocar a seção.
        assertEquals(null, VoltageDropCalculator.smallestUsableSection(-1.0, 16.0, 220.0, mono))
        assertEquals(null, VoltageDropCalculator.smallestUsableSection(30.0, 0.0, 220.0, mono))
        assertEquals(null, VoltageDropCalculator.smallestUsableSection(30.0, 16.0, 0.0, mono))
    }

    @Test
    fun `bitolas padronizadas completas ate 1000 mm2`() {
        // Lista completa, sem pular nenhuma acima de 120 mm².
        assertEquals(
            listOf(0.5, 0.75, 1.0, 1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0,
                50.0, 70.0, 95.0, 120.0, 150.0, 185.0, 240.0, 300.0, 400.0,
                500.0, 630.0, 800.0, 1000.0),
            StandardCableSections.ALL.map { it.sectionMm2 }
        )
        // Ampacidades das novas: NBR 5410 tabela 36, método B1, PVC,
        // 2 condutores carregados (mesma coluna das atuais).
        val expected = mapOf(
            150.0 to 309.0, 185.0 to 353.0, 240.0 to 415.0, 300.0 to 477.0,
            400.0 to 571.0, 500.0 to 656.0, 630.0 to 758.0, 800.0 to 881.0,
            1000.0 to 1012.0
        )
        for ((sec, amp) in expected) {
            assertEquals(amp, StandardCableSections.getBySection(sec).nominalCurrentA, 0.0)
        }
        // Preços só até 120 mm² (sem preço inventado para as novas).
        assertEquals(120.0, StandardCableSections.PRICE_SECTIONS.last().sectionMm2, 0.0)
        assertEquals(15, StandardCableSections.PRICE_SECTIONS.size)
        // Corrente alta com distância 0 seleciona acima de 120:
        // 300 A não cabe em 120 (269 A); mínima é 150 mm² (309 A).
        assertEquals(
            150.0,
            VoltageDropCalculator.smallestUsableSection(
                0.0, 300.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE
            )!!, 0.0
        )
        // Impossível: 2.000 A nem em 1.000 mm² (1.012 A) — seleciona
        // 1.000 e o quadradinho fica vermelho (não aguenta a corrente).
        assertEquals(
            1000.0,
            VoltageDropCalculator.smallestUsableSection(
                0.0, 2000.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE
            )!!, 0.0
        )
        assertEquals(
            SectionUsability.OVER_CURRENT,
            VoltageDropCalculator.sectionUsability(
                1000.0, 0.0, 2000.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE
            )
        )
    }

    @Test
    fun `entradas invalidas nao viram resultado conforme`() {
        val negativeDistance = VoltageDropCalculator.calculate(-5.0, 2.5, 16.0, 220.0, CircuitType.SINGLE_OR_TWO_PHASE)
        assertFalse(negativeDistance.isValid)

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
    fun `mesma entrada muda o resultado ao trocar o sistema`() {
        // Mesmos valores, só troca Monofásico/Bifásico <-> Trifásico:
        // o resultado TEM que mudar (fator 1 vira √3).
        val monoI = PowerCalculator.calculateCurrent(5500.0, 220.0, 1.0, isThreePhase = false)
        val triI = PowerCalculator.calculateCurrent(5500.0, 220.0, 1.0, isThreePhase = true)
        assertEquals(25.0, monoI.calculatedValue, 0.001)
        assertEquals(14.434, triI.calculatedValue, 0.001)
        assertEquals("I = P / (V × FP)", monoI.formulaUsed)
        assertEquals("I = P / (√3 × V × FP)", triI.formulaUsed)

        val monoP = PowerCalculator.calculatePower(220.0, 16.0, 1.0, isThreePhase = false)
        val triP = PowerCalculator.calculatePower(220.0, 16.0, 1.0, isThreePhase = true)
        assertEquals(3520.0, monoP.calculatedValue, 0.001)
        assertEquals(6096.82, triP.calculatedValue, 0.01)

        val monoV = PowerCalculator.calculateVoltage(4400.0, 20.0, 1.0, isThreePhase = false)
        val triV = PowerCalculator.calculateVoltage(4400.0, 20.0, 1.0, isThreePhase = true)
        assertEquals(220.0, monoV.calculatedValue, 0.001)
        assertEquals(127.02, triV.calculatedValue, 0.01)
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
