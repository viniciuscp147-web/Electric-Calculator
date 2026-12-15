package com.example.model

import java.text.NumberFormat
import java.util.Locale

/**
 * Conversão e formatação de números no padrão brasileiro (pt-BR).
 *
 * O usuário digita com vírgula decimal (ex.: "2,5", "0,92", "1.234,56") e
 * todos os resultados são exibidos com vírgula decimal e ponto de milhar.
 * Por compatibilidade, o ponto também é aceito como separador decimal
 * quando não há vírgula (ex.: "2.5"), pois valores internos antigos e
 * atalhos do app usam esse formato.
 */
object PtBrNumbers {

    private val ptBr: Locale = Locale("pt", "BR")

    /**
     * Converte o texto digitado em [Double], ou retorna `null` se o texto
     * estiver vazio ou não for um número válido.
     *
     * Aceita: "220", "2,5", "2.5", "1.234,56", "-1,8", ",5".
     * Rejeita: "", "-", "abc", "1,2,3", "1..2", "1.2.3".
     */
    fun parse(text: String): Double? {
        val cleaned = text.trim().replace(" ", "")
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "+" ||
            cleaned == "," || cleaned == "."
        ) {
            return null
        }
        val normalized = when {
            // Formato brasileiro completo: ponto = milhar, vírgula = decimal.
            cleaned.contains(',') -> cleaned.replace(".", "").replace(',', '.')
            else -> cleaned
        }
        // toDoubleOrNull rejeita separadores repetidos e letras.
        val value = normalized.toDoubleOrNull() ?: return null
        return if (value.isFinite()) value else null
    }

    /**
     * Limpa o texto enquanto o usuário digita: mantém apenas dígitos, um
     * único separador decimal (vírgula ou ponto, como digitado) e, se
     * [allowNegative], um sinal de menos no início. Não converte a vírgula
     * para ponto — o campo mostra exatamente o que foi digitado.
     */
    fun sanitize(input: String, allowNegative: Boolean = false): String {
        val result = StringBuilder()
        var separatorUsed = false
        for ((index, char) in input.withIndex()) {
            when {
                char.isDigit() -> result.append(char)
                (char == ',' || char == '.') && !separatorUsed -> {
                    result.append(char)
                    separatorUsed = true
                }
                char == '-' && allowNegative && index == 0 -> result.append(char)
            }
        }
        return result.toString()
    }

    /** Formata com casas decimais fixas e separador de milhar: 1234.5 -> "1.234,50". */
    fun format(value: Double, decimals: Int = 2): String {
        if (!value.isFinite()) return "—"
        val format = NumberFormat.getNumberInstance(ptBr).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }
        return format.format(value)
    }

    /**
     * Formata removendo zeros desnecessários: 10.0 -> "10", 2.50 -> "2,5",
     * 0.75 -> "0,75", 50.5 -> "50,5". Útil para bitolas e metragens.
     */
    fun formatTrimmed(value: Double, maxDecimals: Int = 2): String {
        if (!value.isFinite()) return "—"
        val format = NumberFormat.getNumberInstance(ptBr).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = maxDecimals
        }
        return format.format(value)
    }

    /** Seção do cabo: 2.5 -> "2,5 mm²", 10.0 -> "10 mm²". */
    fun formatSection(sectionMm2: Double): String = "${formatTrimmed(sectionMm2)} mm²"

    /** Metragem: 100.0 -> "100 m", 50.5 -> "50,5 m". */
    fun formatMeters(meters: Double): String = "${formatTrimmed(meters)} m"

    /** Moeda: 1234.5 -> "R$ 1.234,50". */
    fun formatCurrency(value: Double): String {
        if (!value.isFinite()) return "—"
        return NumberFormat.getCurrencyInstance(ptBr).format(value)
    }

    /** Percentual com sinal opcional: 2.5 -> "+2,5%", -1.8 -> "-1,8%". */
    fun formatPercent(value: Double, withSign: Boolean = false, decimals: Int = 1): String {
        val formatted = formatTrimmed(value, maxDecimals = decimals)
        val sign = if (withSign && value > 0) "+" else ""
        return "$sign$formatted%"
    }
}

/**
 * Validação dos campos numéricos das telas.
 *
 * Cada função retorna a mensagem de erro em português para exibir no campo
 * (via `isError`/`supportingText` do Material 3), ou `null` se o valor
 * estiver válido. Nenhum valor inválido é "corrigido" silenciosamente:
 * quem usa o app sempre vê o que precisa ajustar.
 */
object InputValidation {

    /** Campo obrigatório que precisa ser maior que zero (distância, corrente, tensão...). */
    fun positiveField(text: String, fieldLabel: String): String? {
        if (text.isBlank()) return "Informe $fieldLabel."
        val value = PtBrNumbers.parse(text)
            ?: return "Valor inválido. Use apenas números, ex.: 2,5."
        if (value <= 0.0) return "$fieldLabel deve ser maior que zero."
        return null
    }

    /** Campo obrigatório que pode ser zero, mas não negativo (preço, metragem...). */
    fun nonNegativeField(text: String, fieldLabel: String): String? {
        if (text.isBlank()) return "Informe $fieldLabel."
        val value = PtBrNumbers.parse(text)
            ?: return "Valor inválido. Use apenas números, ex.: 2,5."
        if (value < 0.0) return "$fieldLabel não pode ser negativo."
        return null
    }

    /**
     * Fator de potência (cos φ): fisicamente fica entre 0 e 1. Zero é
     * inválido (divisão por zero / potência ativa nula) e valores acima de
     * 1 não existem. Exemplos: 1,0 (resistivo), 0,92 (motores).
     */
    fun powerFactorField(text: String): String? {
        if (text.isBlank()) return "Informe o fator de potência (ex.: 0,92)."
        val value = PtBrNumbers.parse(text)
            ?: return "Valor inválido. Use apenas números, ex.: 0,92."
        if (value <= 0.0 || value > 1.0) {
            return "O fator de potência deve ficar entre 0 e 1 (ex.: 0,92 ou 1,0)."
        }
        return null
    }

    /** Percentual dentro de uma faixa (reajuste do cobre, desconto do rolo...). */
    fun percentField(text: String, fieldLabel: String, min: Double, max: Double): String? {
        if (text.isBlank()) return "Informe $fieldLabel."
        val value = PtBrNumbers.parse(text)
            ?: return "Valor inválido. Use apenas números, ex.: 2,5."
        if (value < min || value > max) {
            return "$fieldLabel deve ficar entre ${PtBrNumbers.formatTrimmed(min)}% " +
                "e ${PtBrNumbers.formatTrimmed(max)}%."
        }
        return null
    }

    /** Número inteiro dentro de uma faixa (semana, ano...). */
    fun integerField(text: String, fieldLabel: String, min: Int, max: Int): String? {
        if (text.isBlank()) return "Informe $fieldLabel."
        val value = text.trim().toIntOrNull()
            ?: return "Valor inválido. Use apenas números inteiros."
        if (value < min || value > max) return "$fieldLabel deve ficar entre $min e $max."
        return null
    }

    /** Data no formato dd/MM/aaaa (validade dos dias/meses incluída). */
    fun dateField(text: String, fieldLabel: String): String? {
        if (text.isBlank()) return "Informe $fieldLabel."
        val parts = text.trim().split("/")
        if (parts.size != 3) return "Use o formato dd/MM/aaaa, ex.: 26/10/2026."
        val day = parts[0].toIntOrNull()
        val month = parts[1].toIntOrNull()
        val year = parts[2].toIntOrNull()
        if (day == null || month == null || year == null ||
            day !in 1..31 || month !in 1..12 || year !in 2000..2100
        ) {
            return "Data inválida. Use o formato dd/MM/aaaa, ex.: 26/10/2026."
        }
        return null
    }
}
