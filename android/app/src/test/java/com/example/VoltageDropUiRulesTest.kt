package com.example

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regras visuais pedidas após o teste no celular:
 * - seção selecionada com linha preta fina em volta: meio branco
 *   (superfície no escuro) quando utilizável e meio vermelho clarinho
 *   quando inutilizável;
 * - nenhum selo no topo da caixa de resultado;
 * - todos os avisos embaixo dos resultados (verde quando pode usar,
 *   vermelhos quando não pode).
 */
class VoltageDropUiRulesTest {

    private fun sourceOf(rel: String): String {
        val candidates = listOf(
            File("src/main/java/com/example/$rel"),
            File("app/src/main/java/com/example/$rel"),
            File("../app/src/main/java/com/example/$rel")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("$rel não encontrado a partir de ${File(".").absolutePath}")
        return file.readText()
    }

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
    fun `selecionado com linha preta fina e meio conforme a cor`() {
        val src = screenSource()
        assertTrue(src.contains("isSelected && usability == SectionUsability.OK -> Triple("))
        // Utilizável selecionado: meio branco.
        assertTrue(src.contains("scheme.surface, scheme.onSurface, scheme.onSurface"))
        // Vermelho selecionado: meio continua vermelho clarinho.
        assertTrue(src.contains("scheme.errorContainer, scheme.onErrorContainer, scheme.onSurface"))
        // Linha preta fina (não mais 2.5.dp).
        assertTrue(src.contains("BorderStroke(1.5.dp, scheme.onSurface)"))
        assertFalse(src.contains("BorderStroke(2.5.dp"))
        assertFalse(src.contains("if (isSelected) scheme.primary"))
        assertFalse(src.contains("if (isSelected) scheme.error else"))
    }

    @Test
    fun `sistema so na queda de tensao, calculadora sem botoes`() {
        val src = screenSource()
        // Queda de Tensão mantém os dois botões (K = 2 / K = √3).
        assertTrue(src.contains("\"Monofásico/Bifásico\""))
        assertTrue(src.contains("\"Trifásico equilibrado\""))
        assertTrue(src.contains("\"2 condutores, K = 2\""))
        assertTrue(src.contains("\"3/4 condutores, K = √3\""))
        assertFalse(src.contains("powerCalculator"))

        // Calculadora: nenhum botão de sistema, subtítulo fixo da conta
        // única e nenhuma preferência de sistema no ViewModel (a antiga,
        // se existir no aparelho, é ignorada ao abrir).
        val power = sourceOf("ui/screens/PowerOhmScreen.kt")
        assertFalse(power.contains("CircuitTypeSelector"))
        assertFalse(power.contains("Monofásico"))
        assertFalse(power.contains("Trifásico"))
        assertFalse(power.contains("√3"))
        assertTrue(power.contains("\"Lei de Ohm e Potência Elétrica (P = V × I × FP)\""))
        val vm = sourceOf("viewmodel/CableViewModel.kt")
        assertFalse(vm.contains("powerIsThreePhase"))
        assertFalse(vm.contains("setPowerIsThreePhase"))
    }

    @Test
    fun `aparencia padrao claro marcado`() {
        // Sem preferência salva: tema claro e botão Claro marcado.
        val vm = sourceOf("viewmodel/CableViewModel.kt")
        assertTrue(vm.contains("preferences.themeMode ?: ThemeMode.LIGHT"))
        val main = sourceOf("MainActivity.kt")
        assertTrue(main.contains("val darkTheme = themeMode == ThemeMode.DARK"))
        assertFalse(main.contains("isSystemInDarkTheme()"))
        val account = sourceOf("ui/screens/AccountScreen.kt")
        assertTrue(account.contains("selected = (themeMode ?: ThemeMode.LIGHT) == ThemeMode.LIGHT"))
        assertTrue(account.contains("selected = themeMode == ThemeMode.DARK"))
        assertFalse(account.contains("Seguindo o aparelho"))
    }

    @Test
    fun `esqueci minha senha so pede o email`() {
        val account = sourceOf("ui/screens/AccountScreen.kt")
        // Apertar "Esqueci minha senha" abre a tela de recuperação, sem
        // validar/exigir a senha atual.
        assertTrue(account.contains("enum class AccountForm { LOGIN, CREATE, FORGOT }"))
        assertTrue(account.contains("form = AccountForm.FORGOT"))
        assertTrue(account.contains("if (form != AccountForm.FORGOT)"))
        assertTrue(account.contains("Enviar e-mail de redefinição"))
        assertTrue(account.contains("Voltar para o login"))
        assertTrue(account.contains("AccountForm.FORGOT -> if (emailError == null)"))
        assertTrue(account.contains("viewModel.sendPasswordReset(emailInput.trim())"))
        // Sucesso genérico, sem revelar se a conta existe.
        val auth = sourceOf("data/AuthManager.kt")
        val reset = auth.substringAfter("suspend fun sendPasswordReset")
        assertTrue(reset.contains("FirebaseAuthInvalidUserException"))
        assertTrue(reset.contains("Result.success(Unit)"))
        assertFalse(reset.substringBefore("fun logout").contains("MSG_NO_ACCOUNT"))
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
