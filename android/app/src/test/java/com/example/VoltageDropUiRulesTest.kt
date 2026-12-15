package com.example

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regras visuais pedidas após o teste no celular:
 * - seção selecionada com fundo branco (superfície no escuro) e só a
 *   voltinha preta (clara no escuro), sem preenchimento colorido;
 * - nenhum selo no topo da caixa de resultado;
 * - todos os avisos embaixo dos resultados (verde quando pode usar,
 *   vermelhos quando não pode).
 */
class VoltageDropUiRulesTest {

    private fun screenSource(): String {
        val candidates = listOf(
            File("src/main/java/com/example/ui/screens/VoltageDropScreen.kt"),
            File("app/src/main/java/com/example/ui/screens/VoltageDropScreen.kt"),
            File("../app/src/main/java/com/example/ui/screens/VoltageDropScreen.kt")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("VoltageDropScreen.kt não encontrado a partir de ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun `selecionado sem preenchimento colorido`() {
        val src = screenSource()
        assertTrue(src.contains("isSelected && usability == SectionUsability.OK -> Triple("))
        assertTrue(src.contains("scheme.surface, scheme.onSurface, scheme.onSurface"))
        assertTrue(src.contains("scheme.surface, scheme.error, scheme.onSurface"))
        assertTrue(src.contains("BorderStroke(2.5.dp, scheme.onSurface)"))
        assertFalse(src.contains("if (isSelected) scheme.primary"))
        assertFalse(src.contains("if (isSelected) scheme.error else"))
    }

    @Test
    fun `sem selo no topo e avisos embaixo dos resultados`() {
        val src = screenSource()
        assertFalse(src.contains("Limite NBR: 4,0%"))
        assertFalse(src.contains("result.status.title"))
        assertFalse(src.contains("result.status.description"))

        val results = src.indexOf("Perda de Tensão (%)")
        val power = src.indexOf("Potência dissipada no cabo:")
        val green = src.indexOf("Este cabo pode ser usado. Ele suporta a corrente da carga")
        val redCurrent = src.indexOf("Ele suporta no máximo")
        val redDrop = src.indexOf("A queda de tensão passa do limite de 4%.")
        assertTrue(results in 0 until power)
        assertTrue(power < green)
        assertTrue(power < redCurrent)
        assertTrue(power < redDrop)
        assertTrue(src.contains("distância 0: queda não considerada"))
        assertTrue(src.contains("Icons.Default.CheckCircle"))
    }
}
