package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.AuthManager
import com.example.data.CableRepository
import com.example.data.DefaultSupplierData
import com.example.data.PriceRefreshResult
import com.example.data.RecentLoginRequired
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.data.WeekUtils
import com.example.data.WeeklyPriceUpdater
import com.example.model.BudgetItem
import com.example.model.CableColor
import com.example.model.CircuitType
import com.example.model.PowerCalcMode
import com.example.model.PowerCalcResult
import com.example.model.PowerCalculator
import com.example.model.PtBrNumbers
import com.example.model.SavedQuote
import com.example.model.StandardCableSections
import com.example.model.SupplierWeeklyTable
import com.example.model.VoltageDropCalculator
import com.example.model.VoltageDropResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppTab(val title: String) {
    VOLTAGE_DROP("Queda Tensão"),
    POWER_OHM("Calculadora"),
    CABLE_PRICES("Preço Cabos"),
    TABLES("Tabelas Semanal"),
    BUDGET("Orçamento"),
    GUIDE("Guia NBR"),
    SETTINGS("Perfil/Conta")
}

/** De quanto em quanto tempo conferir se já saiu o precos.json da semana. */
private const val PRICE_CHECK_INTERVAL_MS = 60L * 60L * 1000L // 1 hora

class CableViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: CableRepository
    private val authManager: AuthManager = AuthManager(application)
    private val preferences: AppPreferences = AppPreferences(application)
    private val priceUpdater: WeeklyPriceUpdater

    val allTables: StateFlow<List<SupplierWeeklyTable>>
    val activeTable: StateFlow<SupplierWeeklyTable?>
    val savedQuotes: StateFlow<List<SavedQuote>>

    // Active Navigation Tab
    private val _currentTab = MutableStateFlow(AppTab.VOLTAGE_DROP)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    // Conta (estado vem do FirebaseAuth)
    private val _currentUser = MutableStateFlow<UserProfile?>(authManager.currentUserProfile)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _authInfo = MutableStateFlow<String?>(null)
    val authInfo: StateFlow<String?> = _authInfo.asStateFlow()

    /** Provedor ("EMAIL"/"GOOGLE") quando excluir a conta exige login recente. */
    private val _pendingDeleteReauth = MutableStateFlow<String?>(null)
    val pendingDeleteReauth: StateFlow<String?> = _pendingDeleteReauth.asStateFlow()

    // Tema: sem preferência salva, o padrão é CLARO (com o botão Claro
    // marcado). Nunca fica nenhum dos dois sem marcação.
    private val _themeMode = MutableStateFlow<ThemeMode?>(preferences.themeMode ?: ThemeMode.LIGHT)
    val themeMode: StateFlow<ThemeMode?> = _themeMode.asStateFlow()

    // Busca do precos.json central em andamento ("Atualizando valores...")
    private val _priceUpdating = MutableStateFlow(false)
    val priceUpdating: StateFlow<Boolean> = _priceUpdating.asStateFlow()

    @Volatile
    private var priceRefreshInFlight = false

    // Semana do último precos.json lido com sucesso nesta sessão.
    // Null = ainda não leu (sem internet/erro): tenta de novo em 1 hora.
    @Volatile
    private var lastFetchedPricesYear: Int? = null

    @Volatile
    private var lastFetchedPricesWeek: Int? = null

    // --- Voltage Drop State ---
    // Reabre com os últimos valores usados (SharedPreferences); o padrão
    // (30 m, 16 A, 220 V, 2,5 mm², monofásico) só vale sem nada salvo.
    private val _vdDistance = MutableStateFlow(preferences.vdDistance ?: "30")
    val vdDistance: StateFlow<String> = _vdDistance.asStateFlow()

    private val _vdSection = MutableStateFlow(
        preferences.vdSectionMm2?.takeIf { saved ->
            StandardCableSections.ALL.any { it.sectionMm2 == saved }
        } ?: 2.5
    )
    val vdSection: StateFlow<Double> = _vdSection.asStateFlow()

    private val _vdCurrent = MutableStateFlow(preferences.vdCurrent ?: "16")
    val vdCurrent: StateFlow<String> = _vdCurrent.asStateFlow()

    private val _vdVoltage = MutableStateFlow(preferences.vdVoltage ?: "220")
    val vdVoltage: StateFlow<String> = _vdVoltage.asStateFlow()

    private val _vdCircuitType = MutableStateFlow(
        preferences.vdCircuitTypeName
            ?.let { name -> CircuitType.entries.firstOrNull { it.name == name } }
            ?: CircuitType.SINGLE_OR_TWO_PHASE
    )
    val vdCircuitType: StateFlow<CircuitType> = _vdCircuitType.asStateFlow()

    // --- Power & Ohm's Law State (Calculadora, mesmos últimos valores) ---
    private val _powerMode = MutableStateFlow(
        preferences.powerModeName
            ?.let { name -> PowerCalcMode.entries.firstOrNull { it.name == name } }
            ?: PowerCalcMode.CALCULATE_CURRENT
    )
    val powerMode: StateFlow<PowerCalcMode> = _powerMode.asStateFlow()

    private val _powerWatts = MutableStateFlow(preferences.powerWatts ?: "3500")
    val powerWatts: StateFlow<String> = _powerWatts.asStateFlow()

    private val _powerVolts = MutableStateFlow(preferences.powerVolts ?: "220")
    val powerVolts: StateFlow<String> = _powerVolts.asStateFlow()

    private val _powerCurrent = MutableStateFlow(preferences.powerCurrent ?: "16")
    val powerCurrent: StateFlow<String> = _powerCurrent.asStateFlow()

    private val _powerFactor = MutableStateFlow(preferences.powerFactor ?: "1,0")
    val powerFactor: StateFlow<String> = _powerFactor.asStateFlow()

    private val _powerIsThreePhase = MutableStateFlow(preferences.powerIsThreePhase ?: false)
    val powerIsThreePhase: StateFlow<Boolean> = _powerIsThreePhase.asStateFlow()

    // --- Cable Pricing State ---
    private val _selectedSection = MutableStateFlow(2.5)
    val selectedSection: StateFlow<Double> = _selectedSection.asStateFlow()

    private val _selectedColor = MutableStateFlow(CableColor.BLUE)
    val selectedColor: StateFlow<CableColor> = _selectedColor.asStateFlow()

    private val _metersInput = MutableStateFlow("100")
    val metersInput: StateFlow<String> = _metersInput.asStateFlow()

    // --- Budget State ---
    private val _budgetItems = MutableStateFlow<List<BudgetItem>>(emptyList())
    val budgetItems: StateFlow<List<BudgetItem>> = _budgetItems.asStateFlow()

    private val _clientName = MutableStateFlow("")
    val clientName: StateFlow<String> = _clientName.asStateFlow()

    private val _projectName = MutableStateFlow("")
    val projectName: StateFlow<String> = _projectName.asStateFlow()

    private val _budgetMarginPercent = MutableStateFlow(0.0)
    val budgetMarginPercent: StateFlow<Double> = _budgetMarginPercent.asStateFlow()

    private val _budgetDiscountPercent = MutableStateFlow(0.0)
    val budgetDiscountPercent: StateFlow<Double> = _budgetDiscountPercent.asStateFlow()

    // Notifications
    private val _snackbarEvent = MutableSharedFlow<String>()
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    init {
        val database = AppDatabase.getDatabase(application, viewModelScope)
        repository = CableRepository(database.priceTableDao(), database.savedQuoteDao())
        priceUpdater = WeeklyPriceUpdater(repository, preferences)

        allTables = repository.allTables.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        activeTable = repository.activeTable.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            null
        )

        savedQuotes = repository.savedQuotes.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

        // Semana atual + preços do precos.json central, sem travar a abertura.
        startPriceUpdateLoop()

        // Estado da conta direto do FirebaseAuth. (Preço não depende de
        // login: o precos.json é público.)
        viewModelScope.launch {
            authManager.authStateFlow().collect { user ->
                _currentUser.value = user
            }
        }
    }

    /**
     * Ciclo de preços enquanto o app estiver aberto:
     *
     * - na abertura, pula para a semana ISO atual (mantendo preços) e
     *   busca o precos.json uma vez, sempre;
     * - se o arquivo ainda for de semana anterior (robô atrasado) ou a
     *   busca falhar, tenta de novo a cada 1 hora, até a semana atualizar;
     * - se o arquivo já for da semana atual, não busca de hora em hora:
     *   só acorda de hora em hora para perceber a virada de semana com o
     *   app aberto (aí a semana pula e a busca volta a acontecer).
     */
    private fun startPriceUpdateLoop() {
        viewModelScope.launch {
            while (true) {
                try {
                    val iso = priceUpdater.prepareCurrentWeek()
                    val fetchedYear = lastFetchedPricesYear
                    val fetchedWeek = lastFetchedPricesWeek
                    val alreadyCurrentWeek = fetchedYear != null && fetchedWeek != null &&
                        WeekUtils.compare(fetchedYear, fetchedWeek, iso.year, iso.week) >= 0
                    if (!alreadyCurrentWeek) {
                        fetchPricesOnce(iso)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Falha no ciclo nunca trava nem quebra o app.
                }
                delay(PRICE_CHECK_INTERVAL_MS)
            }
        }
    }

    /** Uma busca do precos.json, com o aviso "Atualizando valores...". */
    private suspend fun fetchPricesOnce(iso: WeekUtils.IsoWeek) {
        if (priceRefreshInFlight) return
        priceRefreshInFlight = true
        _priceUpdating.value = true
        try {
            val result = priceUpdater.refreshPrices(iso)
            if (result.fileYear != null && result.fileWeek != null) {
                lastFetchedPricesYear = result.fileYear
                lastFetchedPricesWeek = result.fileWeek
            }
            if (result is PriceRefreshResult.Updated && result.changedPriceCount > 0) {
                _snackbarEvent.emit("Preços da semana atualizados automaticamente.")
            }
            // Sem mudança ou sem internet: mantém preços, sem incomodar.
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Falha na busca nunca trava nem quebra o app.
        } finally {
            _priceUpdating.value = false
            priceRefreshInFlight = false
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.themeMode = mode
        _themeMode.value = mode
    }

    fun clearAuthMessages() {
        _authError.value = null
        _authInfo.value = null
    }

    fun setTab(tab: AppTab) {
        _currentTab.value = tab
    }

    // --- Conta (Firebase Auth) ---
    fun loginWithGoogle(activityContext: Context) {
        if (_authBusy.value) return
        clearAuthMessages()
        _authBusy.value = true
        viewModelScope.launch {
            val result = authManager.loginWithGoogle(activityContext)
            _authBusy.value = false
            result.onSuccess { user ->
                _snackbarEvent.emit("Conectado com o Google (${user.email})")
            }.onFailure { error ->
                _authError.value = error.message ?: "Não foi possível entrar com o Google."
            }
        }
    }

    fun loginWithEmail(email: String, pass: String) {
        if (_authBusy.value) return
        clearAuthMessages()
        _authBusy.value = true
        viewModelScope.launch {
            val result = authManager.loginWithEmail(email, pass)
            _authBusy.value = false
            result.onSuccess {
                _snackbarEvent.emit("Sessão iniciada com sucesso!")
            }.onFailure { error ->
                _authError.value = error.message ?: "Não foi possível entrar."
            }
        }
    }

    fun createAccount(name: String, email: String, pass: String) {
        if (_authBusy.value) return
        clearAuthMessages()
        _authBusy.value = true
        viewModelScope.launch {
            val result = authManager.createAccount(name, email, pass)
            _authBusy.value = false
            result.onSuccess {
                _snackbarEvent.emit("Conta criada com sucesso!")
            }.onFailure { error ->
                _authError.value = error.message ?: "Não foi possível criar a conta."
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (_authBusy.value) return
        clearAuthMessages()
        _authBusy.value = true
        viewModelScope.launch {
            val result = authManager.sendPasswordReset(email)
            _authBusy.value = false
            result.onSuccess {
                _authInfo.value = "Se existir uma conta com esse e-mail, enviamos " +
                    "um e-mail de confirmação. Abra ele e toque no link para criar a nova senha."
            }.onFailure { error ->
                _authError.value = error.message ?: "Não foi possível enviar o e-mail."
            }
        }
    }

    fun logout() {
        authManager.logout()
        clearAuthMessages()
        viewModelScope.launch {
            _snackbarEvent.emit("Desconectado com sucesso.")
        }
    }

    /**
     * Exclui a conta e tudo dela: documento no Firestore, dados locais
     * (tabelas/orçamentos e preferências) e a conta no Firebase Auth.
     * Se exigir login recente, [pendingDeleteReauth] avisa a tela para
     * pedir a confirmação (senha ou Google) e concluir a exclusão.
     */
    fun deleteAccount() {
        if (_authBusy.value) return
        clearAuthMessages()
        _authBusy.value = true
        viewModelScope.launch {
            try {
                authManager.deleteFirestoreUserData()
                wipeLocalUserData()
                authManager.deleteAuthAccount()
                _authInfo.value = "Conta excluída. Seus dados foram apagados."
                _snackbarEvent.emit("Conta excluída.")
            } catch (e: RecentLoginRequired) {
                _pendingDeleteReauth.value = e.provider
            } catch (e: Exception) {
                _authError.value = e.message ?: "Não foi possível excluir a conta."
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun confirmDeleteWithPassword(password: String) {
        if (_authBusy.value) return
        _authBusy.value = true
        viewModelScope.launch {
            try {
                authManager.reauthenticateWithPasswordAndDelete(password)
                _pendingDeleteReauth.value = null
                _authInfo.value = "Conta excluída. Seus dados foram apagados."
                _snackbarEvent.emit("Conta excluída.")
            } catch (e: Exception) {
                _authError.value = e.message ?: "Não foi possível excluir a conta."
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun confirmDeleteWithGoogle(activityContext: Context) {
        if (_authBusy.value) return
        _authBusy.value = true
        viewModelScope.launch {
            try {
                authManager.reauthenticateWithGoogleAndDelete(activityContext)
                _pendingDeleteReauth.value = null
                _authInfo.value = "Conta excluída. Seus dados foram apagados."
                _snackbarEvent.emit("Conta excluída.")
            } catch (e: Exception) {
                _authError.value = e.message ?: "Não foi possível excluir a conta."
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun cancelDeleteReauth() {
        _pendingDeleteReauth.value = null
    }

    private suspend fun wipeLocalUserData() {
        repository.clearAllLocalDataAndReseed()
        preferences.clearAll(getApplication<Application>())
        _themeMode.value = ThemeMode.LIGHT
        // Últimos valores apagados junto: telas voltam ao padrão sem
        // regravar nada nas preferências (atribuição direta, sem setter).
        _vdDistance.value = "30"
        _vdSection.value = 2.5
        _vdCurrent.value = "16"
        _vdVoltage.value = "220"
        _vdCircuitType.value = CircuitType.SINGLE_OR_TWO_PHASE
        _powerMode.value = PowerCalcMode.CALCULATE_CURRENT
        _powerWatts.value = "3500"
        _powerVolts.value = "220"
        _powerCurrent.value = "16"
        _powerFactor.value = "1,0"
        _powerIsThreePhase.value = false
        _budgetItems.value = emptyList()
        _clientName.value = ""
        _projectName.value = ""
        // Tabelas de referência já na semana atual, fornecedor mais barato,
        // e preços do precos.json de novo (a exclusão voltou aos padrões).
        val iso = priceUpdater.prepareCurrentWeek()
        lastFetchedPricesYear = null
        lastFetchedPricesWeek = null
        fetchPricesOnce(iso)
    }

    // --- Voltage Drop Methods ---
    // Cada mudança também vira o "último valor" guardado para a próxima
    // abertura do app.
    fun setVdDistance(distance: String) {
        val value = PtBrNumbers.sanitize(distance)
        _vdDistance.value = value
        preferences.vdDistance = value
        autoSelectSmallestUsableSection()
    }

    /**
     * Mudou distância/corrente/tensão/sistema: seleciona sempre a menor
     * seção utilizável do novo caso (mesmo que a atual ainda servisse ou
     * tivesse sido escolhida à mão; a escolha manual só fica até a
     * próxima mudança de entrada). Entrada inválida/incompleta não troca
     * nada. Ao abrir o app isto NÃO roda: os últimos valores voltam como
     * estavam. A seção automática também vira último valor guardado.
     */
    private fun autoSelectSmallestUsableSection() {
        val dist = PtBrNumbers.parse(_vdDistance.value) ?: return
        val curr = PtBrNumbers.parse(_vdCurrent.value) ?: return
        val volt = PtBrNumbers.parse(_vdVoltage.value) ?: return
        val smallest = VoltageDropCalculator.smallestUsableSection(
            dist, curr, volt, _vdCircuitType.value
        ) ?: return
        _vdSection.value = smallest
        preferences.vdSectionMm2 = smallest
    }

    fun setVdSection(section: Double) {
        _vdSection.value = section
        preferences.vdSectionMm2 = section
    }

    fun setVdCurrent(current: String) {
        val value = PtBrNumbers.sanitize(current)
        _vdCurrent.value = value
        preferences.vdCurrent = value
        autoSelectSmallestUsableSection()
    }

    fun setVdVoltage(voltage: String) {
        val value = PtBrNumbers.sanitize(voltage)
        _vdVoltage.value = value
        preferences.vdVoltage = value
        autoSelectSmallestUsableSection()
    }

    fun setVdCircuitType(type: CircuitType) {
        _vdCircuitType.value = type
        preferences.vdCircuitTypeName = type.name
        autoSelectSmallestUsableSection()
    }

    fun getVoltageDropResult(): VoltageDropResult {
        // Valor inválido vira 0 e o calculador marca o resultado como
        // inválido; a tela mostra o erro no campo (nada é "corrigido" calado).
        val dist = PtBrNumbers.parse(_vdDistance.value) ?: 0.0
        val curr = PtBrNumbers.parse(_vdCurrent.value) ?: 0.0
        val volt = PtBrNumbers.parse(_vdVoltage.value) ?: 0.0
        val sec = _vdSection.value
        val type = _vdCircuitType.value

        return VoltageDropCalculator.calculate(
            distanceMeters = dist,
            sectionMm2 = sec,
            currentAmperes = curr,
            nominalVoltageVolts = volt,
            circuitType = type
        )
    }

    // --- Power / Ohm's Law Methods ---
    // Como na Queda de Tensão, cada mudança vira o último valor guardado.
    fun setPowerMode(mode: PowerCalcMode) {
        _powerMode.value = mode
        preferences.powerModeName = mode.name
    }

    fun setPowerWatts(watts: String) {
        val value = PtBrNumbers.sanitize(watts)
        _powerWatts.value = value
        preferences.powerWatts = value
    }

    fun setPowerVolts(volts: String) {
        val value = PtBrNumbers.sanitize(volts)
        _powerVolts.value = value
        preferences.powerVolts = value
    }

    fun setPowerCurrent(current: String) {
        val value = PtBrNumbers.sanitize(current)
        _powerCurrent.value = value
        preferences.powerCurrent = value
    }

    fun setPowerFactor(pf: String) {
        val value = PtBrNumbers.sanitize(pf)
        _powerFactor.value = value
        preferences.powerFactor = value
    }

    fun setPowerIsThreePhase(threePhase: Boolean) {
        _powerIsThreePhase.value = threePhase
        preferences.powerIsThreePhase = threePhase
    }

    fun getPowerCalcResult(): PowerCalcResult {
        val w = PtBrNumbers.parse(_powerWatts.value) ?: 0.0
        val v = PtBrNumbers.parse(_powerVolts.value) ?: 0.0
        val a = PtBrNumbers.parse(_powerCurrent.value) ?: 0.0
        // FP inválido (vazio, 0 ou > 1) NÃO vira 1,0: o resultado é marcado
        // como inválido e a tela pede a correção no campo.
        val pf = PtBrNumbers.parse(_powerFactor.value) ?: 0.0
        val threePhase = _powerIsThreePhase.value

        return when (_powerMode.value) {
            PowerCalcMode.CALCULATE_CURRENT -> PowerCalculator.calculateCurrent(w, v, pf, threePhase)
            PowerCalcMode.CALCULATE_POWER -> PowerCalculator.calculatePower(v, a, pf, threePhase)
            PowerCalcMode.CALCULATE_VOLTAGE -> PowerCalculator.calculateVoltage(w, a, pf, threePhase)
        }
    }

    // --- Cable Pricing Methods ---
    fun selectSection(section: Double) {
        _selectedSection.value = section
    }

    fun selectColor(color: CableColor) {
        _selectedColor.value = color
    }

    fun setMetersInput(meters: String) {
        _metersInput.value = PtBrNumbers.sanitize(meters)
    }

    fun addMeters(delta: Double) {
        val current = PtBrNumbers.parse(_metersInput.value) ?: 0.0
        val updated = (current + delta).coerceAtLeast(1.0)
        _metersInput.value = PtBrNumbers.formatTrimmed(updated, maxDecimals = 1)
    }

    fun getCurrentUnitPrice(): Double {
        val section = _selectedSection.value
        val tablePrice = activeTable.value?.getPrice(section) ?: 0.0
        // Se a tabela ativa não tem preço para a bitola, usa a tabela padrão
        // em vez de mostrar R$ 0,00 (o que geraria orçamento zerado).
        return if (tablePrice > 0) tablePrice
        else DefaultSupplierData.silPrices[section] ?: 0.0
    }

    fun getCurrentRollDiscount(): Double {
        return activeTable.value?.rollDiscountPercent ?: 5.0
    }

    fun getCurrentMeters(): Double {
        return PtBrNumbers.parse(_metersInput.value) ?: 0.0
    }

    fun getCalculatedTotal(): Double {
        val meters = getCurrentMeters()
        val unitPrice = getCurrentUnitPrice()
        val discount = getCurrentRollDiscount()
        if (meters <= 0 || unitPrice <= 0) return 0.0
        // Mesma regra do BudgetItem: rolos fechados de 100 m com desconto +
        // metros avulsos pelo preço cheio.
        val rolls = (meters / 100).toInt()
        val leftover = meters % 100
        val rollUnitPrice = unitPrice * 100 * (1.0 - discount.coerceIn(0.0, 100.0) / 100.0)
        return (rolls * rollUnitPrice) + (leftover * unitPrice)
    }

    fun getCalculatedCopperWeight(): Double {
        val meters = getCurrentMeters()
        val info = StandardCableSections.getBySection(_selectedSection.value)
        return (meters.coerceAtLeast(0.0) / 1000.0) * info.copperWeightKgKm
    }

    // --- Budget Methods ---
    fun addItemToBudget() {
        val meters = getCurrentMeters()
        if (meters <= 0) {
            viewModelScope.launch {
                _snackbarEvent.emit("Informe a quantidade de metros do cabo (maior que zero).")
            }
            return
        }
        if (getCurrentUnitPrice() <= 0) {
            viewModelScope.launch {
                _snackbarEvent.emit("Esta bitola está sem preço na tabela ativa.")
            }
            return
        }

        val item = BudgetItem(
            sectionMm2 = _selectedSection.value,
            color = _selectedColor.value,
            meters = meters,
            unitPricePerMeter = getCurrentUnitPrice(),
            rollDiscountPercent = getCurrentRollDiscount()
        )

        _budgetItems.value = _budgetItems.value + item
        viewModelScope.launch {
            _snackbarEvent.emit("Adicionado: ${PtBrNumbers.formatMeters(item.meters)} de ${PtBrNumbers.formatSection(item.sectionMm2)} (${item.color.ptName})")
        }
    }

    fun removeItemFromBudget(itemId: String) {
        _budgetItems.value = _budgetItems.value.filterNot { it.id == itemId }
    }

    fun clearBudget() {
        _budgetItems.value = emptyList()
    }

    fun setClientName(name: String) {
        _clientName.value = name
    }

    fun setProjectName(name: String) {
        _projectName.value = name
    }

    fun setMarginPercent(margin: Double) {
        _budgetMarginPercent.value = margin.coerceIn(0.0, 50.0)
    }

    fun setDiscountPercent(discount: Double) {
        _budgetDiscountPercent.value = discount.coerceIn(0.0, 25.0)
    }

    /** Mostra uma mensagem rápida (snackbar) a partir das telas. */
    fun notify(message: String) {
        viewModelScope.launch { _snackbarEvent.emit(message) }
    }

    fun saveBudget() {
        if (_budgetItems.value.isEmpty()) {
            viewModelScope.launch {
                _snackbarEvent.emit("O orçamento está vazio. Adicione itens primeiro.")
            }
            return
        }

        val table = activeTable.value
        val supplier = table?.supplierName ?: "Fornecedor Padrão"
        val week = table?.weekTitle ?: "Semana Vigente"

        viewModelScope.launch {
            repository.saveQuote(
                clientName = _clientName.value.ifBlank { "Cliente Geral" },
                projectName = _projectName.value.ifBlank { "Obra Residencial/Comercial" },
                supplierName = supplier,
                weekRef = week,
                items = _budgetItems.value,
                discountPercent = _budgetDiscountPercent.value,
                marginPercent = _budgetMarginPercent.value,
                notes = "Gerado por Eletric Calculator com tabela $supplier"
            )
            _snackbarEvent.emit("Orçamento salvo com sucesso!")
        }
    }

    fun loadQuoteIntoBudget(quote: SavedQuote) {
        _budgetItems.value = quote.items
        _clientName.value = quote.clientName
        _projectName.value = quote.projectName
        _budgetDiscountPercent.value = quote.discountPercent
        _budgetMarginPercent.value = quote.marginPercent
        _currentTab.value = AppTab.BUDGET
        viewModelScope.launch {
            _snackbarEvent.emit("Orçamento de '${quote.clientName}' carregado!")
        }
    }

    fun deleteQuote(quoteId: String) {
        viewModelScope.launch {
            repository.deleteQuote(quoteId)
            _snackbarEvent.emit("Orçamento removido.")
        }
    }

    // Tabelas semanais automáticas: a pessoa só escolhe o fornecedor,
    // e a escolha fica guardada para as próximas aberturas.
    fun selectSupplier(table: SupplierWeeklyTable) {
        preferences.chosenSupplierName = table.supplierName
        viewModelScope.launch {
            repository.setActiveTable(table.id)
            _snackbarEvent.emit("Fornecedor ativo: ${table.supplierName}")
        }
    }

    fun formatCurrency(value: Double): String = PtBrNumbers.formatCurrency(value)

    fun buildShareableQuoteText(): String {
        val table = activeTable.value
        val items = _budgetItems.value
        val subtotal = items.sumOf { it.totalPrice }
        val discount = _budgetDiscountPercent.value
        val margin = _budgetMarginPercent.value
        val total = (subtotal * (1.0 - discount.coerceIn(0.0, 100.0) / 100.0)) *
            (1.0 + margin.coerceAtLeast(0.0) / 100.0)
        val totalMeters = items.sumOf { it.meters.coerceAtLeast(0.0) }
        val totalCopperKg = items.sumOf { it.totalCopperWeightKg }

        val sb = StringBuilder()
        sb.append("📋 *ORÇAMENTO DE CABOS ELÉTRICOS*\n")
        sb.append("════════════════════════════\n")
        if (_clientName.value.isNotBlank()) sb.append("👤 *Cliente:* ${_clientName.value}\n")
        if (_projectName.value.isNotBlank()) sb.append("📍 *Obra:* ${_projectName.value}\n")
        sb.append("🏢 *Fornecedor:* ${table?.supplierName ?: "Sil / Cobrecom"}\n")
        sb.append("📅 *Vigência:* ${table?.weekTitle ?: "Semana Vigente"}\n")
        sb.append("════════════════════════════\n\n")

        sb.append("📦 *ITENS:*\n")
        items.forEachIndexed { index, item ->
            val sectionStr = PtBrNumbers.formatSection(item.sectionMm2)
            val rollsStr = if (item.rolls100mCount > 0) {
                if (item.leftoverMeters > 0) " (${item.rolls100mCount} rolos + ${PtBrNumbers.formatMeters(item.leftoverMeters)})"
                else " (${item.rolls100mCount} rolos de 100m)"
            } else ""

            sb.append("${index + 1}. *Cabo Flexível $sectionStr - ${item.color.ptName}*\n")
            sb.append("   • Metragem: ${PtBrNumbers.formatMeters(item.meters)}$rollsStr\n")
            sb.append("   • Unitário: ${formatCurrency(item.unitPricePerMeter)}/m\n")
            sb.append("   • Subtotal: *${formatCurrency(item.totalPrice)}*\n\n")
        }

        sb.append("════════════════════════════\n")
        sb.append("📏 *Total de Cabos:* ${PtBrNumbers.formatMeters(totalMeters)}\n")
        sb.append("⚖️ *Peso Estimado Cobre:* ${PtBrNumbers.format(totalCopperKg)} kg\n")
        sb.append("💵 *Subtotal:* ${formatCurrency(subtotal)}\n")
        if (discount > 0) sb.append("🏷️ *Desconto (${PtBrNumbers.formatPercent(discount)}):* -${formatCurrency(subtotal * discount / 100.0)}\n")
        if (margin > 0) sb.append("📈 *Margem (${PtBrNumbers.formatPercent(margin)}):* +${formatCurrency(subtotal * (1.0 - discount / 100.0) * margin / 100.0)}\n")
        sb.append("💰 *TOTAL: ${formatCurrency(total)}*\n")
        sb.append("════════════════════════════\n")
        sb.append("ℹ️ *Normas:* NBR NM 247-3 / NBR 5410.\n")
        sb.append("Gerado por Eletric Calculator")

        return sb.toString()
    }
}
