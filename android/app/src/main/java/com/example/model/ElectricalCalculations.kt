package com.example.model

import kotlin.math.sqrt

/**
 * Cálculos elétricos conforme a NBR 5410 (cabos flexíveis de cobre).
 *
 * Convenções:
 * - A distância é sempre o comprimento de ida do circuito (do quadro até a
 *   carga). O retorno já está incluído no fator k (2 no monofásico/bifásico,
 *   √3 no trifásico equilibrado, para a queda de tensão de linha).
 * - Entradas inválidas (zero, negativas ou fator de potência fora de
 *   0 < FP ≤ 1) NÃO são corrigidas silenciosamente: os calculadores
 *   retornam um resultado marcado como inválido e a interface mostra o
 *   erro no campo correspondente.
 */
enum class CircuitType(val label: String, val kFactor: Double) {
    SINGLE_OR_TWO_PHASE("Monofásico / Bifásico (2 condutores)", 2.0),
    THREE_PHASE("Trifásico (3 ou 4 condutores)", sqrt(3.0)) // ≈ 1,73205
}

enum class VoltageDropStatus(val title: String, val description: String, val isCompliant: Boolean) {
    COMPLIANT("Em Conformidade NBR 5410", "Perda dentro do limite máximo de 4% para circuitos terminais.", true),
    WARNING("Atenção (Alimentador)", "Perda entre 4% e 7%. Aceitável apenas para alimentadores dedicados.", true),
    NON_COMPLIANT("Queda Excessiva (Não Conforme)", "Perda acima de 7%. Risco de aquecimento e perda de rendimento. Aumente a bitola.", false)
}

data class VoltageDropResult(
    val voltageDropVolts: Double,
    val voltageDropPercent: Double,
    val finalVoltageAtLoad: Double,
    val status: VoltageDropStatus,
    val suggestedSectionMm2: Double,
    val totalPowerLossWatts: Double,
    /** `false` quando alguma entrada era inválida (zero/negativa): os valores acima não devem ser exibidos como resultado. */
    val isValid: Boolean = true,
    /** `false` quando nem a maior bitola padrão (120 mm²) mantém a queda em até 4%. */
    val suggestedSectionMeetsLimit: Boolean = true
)

object VoltageDropCalculator {
    // Resistividade do cobre eletrolítico em regime normal a 70°C conforme NBR 5410 (Ω·mm²/m)
    const val COPPER_RESISTIVITY_70C = 0.0210

    // Resistividade a 20°C (referência, sem aquecimento do condutor)
    const val COPPER_RESISTIVITY_20C = 0.0178

    /** Limite de queda para circuitos terminais (NBR 5410). */
    const val MAX_DROP_PERCENT_TERMINAL = 4.0

    /** Limite absoluto considerado para alimentadores (NBR 5410). */
    const val MAX_DROP_PERCENT_FEEDER = 7.0

    fun calculate(
        distanceMeters: Double,
        sectionMm2: Double,
        currentAmperes: Double,
        nominalVoltageVolts: Double,
        circuitType: CircuitType,
        useOperatingTemp70C: Boolean = true
    ): VoltageDropResult {
        if (distanceMeters <= 0 || sectionMm2 <= 0 || currentAmperes <= 0 || nominalVoltageVolts <= 0 ||
            !distanceMeters.isFinite() || !sectionMm2.isFinite() ||
            !currentAmperes.isFinite() || !nominalVoltageVolts.isFinite()
        ) {
            return VoltageDropResult(
                voltageDropVolts = 0.0,
                voltageDropPercent = 0.0,
                finalVoltageAtLoad = nominalVoltageVolts.coerceAtLeast(0.0),
                status = VoltageDropStatus.NON_COMPLIANT,
                suggestedSectionMm2 = sectionMm2,
                totalPowerLossWatts = 0.0,
                isValid = false,
                suggestedSectionMeetsLimit = false
            )
        }

        val rho = if (useOperatingTemp70C) COPPER_RESISTIVITY_70C else COPPER_RESISTIVITY_20C
        val k = circuitType.kFactor

        // ΔV = (k · ρ · L · I) / S
        val deltaV = (k * rho * distanceMeters * currentAmperes) / sectionMm2
        val deltaVPercent = (deltaV / nominalVoltageVolts) * 100.0
        val finalVoltage = (nominalVoltageVolts - deltaV).coerceAtLeast(0.0)

        val status = when {
            deltaVPercent <= MAX_DROP_PERCENT_TERMINAL -> VoltageDropStatus.COMPLIANT
            deltaVPercent <= MAX_DROP_PERCENT_FEEDER -> VoltageDropStatus.WARNING
            else -> VoltageDropStatus.NON_COMPLIANT
        }

        // Resistência de um condutor: R = ρ · L / S
        // Perda por efeito Joule: monofásico/bifásico = 2·R·I²; trifásico = 3·R·I²
        val resistancePerWire = (rho * distanceMeters) / sectionMm2
        val powerLoss = when (circuitType) {
            CircuitType.SINGLE_OR_TWO_PHASE -> 2.0 * resistancePerWire * currentAmperes * currentAmperes
            CircuitType.THREE_PHASE -> 3.0 * resistancePerWire * currentAmperes * currentAmperes
        }

        // Menor seção padrão que mantém a queda em até 4%:
        // S_mín = (k · ρ · L · I) / (0,04 · V_nom)
        val minSectionNeeded = (k * rho * distanceMeters * currentAmperes) /
            ((MAX_DROP_PERCENT_TERMINAL / 100.0) * nominalVoltageVolts)
        val suggested = StandardCableSections.ALL.firstOrNull { it.sectionMm2 >= minSectionNeeded }

        return VoltageDropResult(
            voltageDropVolts = deltaV,
            voltageDropPercent = deltaVPercent,
            finalVoltageAtLoad = finalVoltage,
            status = status,
            suggestedSectionMm2 = suggested?.sectionMm2 ?: StandardCableSections.ALL.last().sectionMm2,
            totalPowerLossWatts = powerLoss,
            isValid = true,
            suggestedSectionMeetsLimit = suggested != null
        )
    }
}

/**
 * Potência e Lei de Ohm: P = V · I · FP (monofásico/bifásico) e
 * P = √3 · V · I · FP (trifásico, com V = tensão de linha).
 */
enum class PowerCalcMode(val title: String) {
    CALCULATE_CURRENT("Calcular Amperes (I)"),
    CALCULATE_POWER("Calcular Potência (P)"),
    CALCULATE_VOLTAGE("Calcular Tensão (V)")
}

data class PowerCalcResult(
    val calculatedValue: Double,
    val unit: String,
    val formatted: String,
    val formulaUsed: String,
    /** `false` quando alguma entrada era inválida: [formatted] é "—" e a interface mostra o erro no campo. */
    val isValid: Boolean = true
)

object PowerCalculator {

    private fun isValidPowerFactor(powerFactor: Double): Boolean =
        powerFactor.isFinite() && powerFactor > 0.0 && powerFactor <= 1.0

    private fun invalid(unit: String, formula: String): PowerCalcResult =
        PowerCalcResult(
            calculatedValue = 0.0,
            unit = unit,
            formatted = "—",
            formulaUsed = formula,
            isValid = false
        )

    /** I = P / (V · FP) ou I = P / (√3 · V · FP) no trifásico. */
    fun calculateCurrent(
        powerWatts: Double,
        voltageVolts: Double,
        powerFactor: Double = 1.0,
        isThreePhase: Boolean = false
    ): PowerCalcResult {
        val formula = if (isThreePhase) "I = P / (√3 × V × FP)" else "I = P / (V × FP)"
        if (powerWatts <= 0 || voltageVolts <= 0 || !isValidPowerFactor(powerFactor) ||
            !powerWatts.isFinite() || !voltageVolts.isFinite()
        ) {
            return invalid("A", formula)
        }
        val factor = if (isThreePhase) sqrt(3.0) else 1.0
        val current = powerWatts / (voltageVolts * factor * powerFactor)
        return PowerCalcResult(
            calculatedValue = current,
            unit = "A",
            formatted = "${PtBrNumbers.format(current)} A",
            formulaUsed = formula
        )
    }

    /** P = V · I · FP ou P = √3 · V · I · FP no trifásico. */
    fun calculatePower(
        voltageVolts: Double,
        currentAmperes: Double,
        powerFactor: Double = 1.0,
        isThreePhase: Boolean = false
    ): PowerCalcResult {
        val formula = if (isThreePhase) "P = √3 × V × I × FP" else "P = V × I × FP"
        if (voltageVolts <= 0 || currentAmperes <= 0 || !isValidPowerFactor(powerFactor) ||
            !voltageVolts.isFinite() || !currentAmperes.isFinite()
        ) {
            return invalid("W", formula)
        }
        val factor = if (isThreePhase) sqrt(3.0) else 1.0
        val powerWatts = voltageVolts * currentAmperes * factor * powerFactor
        val formatted = if (powerWatts >= 1000) {
            "${PtBrNumbers.format(powerWatts / 1000.0)} kW (${PtBrNumbers.format(powerWatts, decimals = 0)} W)"
        } else {
            "${PtBrNumbers.format(powerWatts, decimals = 1)} W"
        }
        return PowerCalcResult(
            calculatedValue = powerWatts,
            unit = "W",
            formatted = formatted,
            formulaUsed = formula
        )
    }

    /** V = P / (I · FP) ou V = P / (√3 · I · FP) no trifásico. */
    fun calculateVoltage(
        powerWatts: Double,
        currentAmperes: Double,
        powerFactor: Double = 1.0,
        isThreePhase: Boolean = false
    ): PowerCalcResult {
        val formula = if (isThreePhase) "V = P / (√3 × I × FP)" else "V = P / (I × FP)"
        if (powerWatts <= 0 || currentAmperes <= 0 || !isValidPowerFactor(powerFactor) ||
            !powerWatts.isFinite() || !currentAmperes.isFinite()
        ) {
            return invalid("V", formula)
        }
        val factor = if (isThreePhase) sqrt(3.0) else 1.0
        val voltage = powerWatts / (currentAmperes * factor * powerFactor)
        return PowerCalcResult(
            calculatedValue = voltage,
            unit = "V",
            formatted = "${PtBrNumbers.format(voltage, decimals = 1)} V",
            formulaUsed = formula
        )
    }
}
