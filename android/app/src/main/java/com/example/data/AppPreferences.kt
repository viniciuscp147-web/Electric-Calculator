package com.example.data

import android.content.Context
import android.content.SharedPreferences

enum class ThemeMode { LIGHT, DARK }

/**
 * Preferências locais do app (não guardam login: a conta vem do FirebaseAuth).
 *
 * - tema manual (null = segue o aparelho até a pessoa escolher);
 * - fornecedor escolhido pela pessoa (null = usa o mais barato);
 * - semana do precos.json central já adotada (só registro: a busca do
 *   arquivo acontece em toda abertura, mesmo já tendo adotado a semana);
 * - últimos valores das telas Queda de Tensão e Calculadora (null = nunca
 *   salvo: a tela abre nos valores padrão).
 */
class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        // Limpa o login falso/local das versões antigas (arquivo separado).
        context.getSharedPreferences(LEGACY_AUTH_PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    var themeMode: ThemeMode?
        get() = when (prefs.getString(KEY_THEME_MODE, null)) {
            "light" -> ThemeMode.LIGHT
            "dark" -> ThemeMode.DARK
            else -> null
        }
        set(value) {
            prefs.edit().apply {
                when (value) {
                    ThemeMode.LIGHT -> putString(KEY_THEME_MODE, "light")
                    ThemeMode.DARK -> putString(KEY_THEME_MODE, "dark")
                    null -> remove(KEY_THEME_MODE)
                }
            }.apply()
        }

    var chosenSupplierName: String?
        get() = prefs.getString(KEY_CHOSEN_SUPPLIER, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_CHOSEN_SUPPLIER)
                else putString(KEY_CHOSEN_SUPPLIER, value)
            }.apply()
        }

    /**
     * Chave da semana (ex.: "2026-S51") do precos.json já adotado.
     * Serve só para saber se a semana atual já foi adotada; nunca impede
     * buscar o arquivo de novo ao abrir o app.
     */
    var lastAdoptedPricesWeekKey: String?
        get() = prefs.getString(KEY_LAST_ADOPTED_PRICES_WEEK, null)
        set(value) {
            prefs.edit().apply {
                if (value.isNullOrBlank()) remove(KEY_LAST_ADOPTED_PRICES_WEEK)
                else putString(KEY_LAST_ADOPTED_PRICES_WEEK, value)
            }.apply()
        }

    // --- Últimos valores da Queda de Tensão ---
    // Guardados do jeito que a pessoa deixou (texto do campo, inclusive
    // vazio); só sem nada salvo a tela usa o padrão (30 m, 16 A, ...).

    var vdDistance: String?
        get() = prefs.getString(KEY_VD_DISTANCE, null)
        set(value) = putOrRemove(KEY_VD_DISTANCE, value)

    var vdCurrent: String?
        get() = prefs.getString(KEY_VD_CURRENT, null)
        set(value) = putOrRemove(KEY_VD_CURRENT, value)

    var vdVoltage: String?
        get() = prefs.getString(KEY_VD_VOLTAGE, null)
        set(value) = putOrRemove(KEY_VD_VOLTAGE, value)

    var vdSectionMm2: Double?
        get() = prefs.getString(KEY_VD_SECTION, null)?.toDoubleOrNull()
        set(value) = putOrRemove(KEY_VD_SECTION, value?.toString())

    /** Nome do enum CircuitType (ex.: "SINGLE_OR_TWO_PHASE"). */
    var vdCircuitTypeName: String?
        get() = prefs.getString(KEY_VD_CIRCUIT_TYPE, null)
        set(value) = putOrRemove(KEY_VD_CIRCUIT_TYPE, value)

    // --- Últimos valores da Calculadora (potência / Lei de Ohm) ---

    /** Nome do enum PowerCalcMode (ex.: "CALCULATE_CURRENT"). */
    var powerModeName: String?
        get() = prefs.getString(KEY_POWER_MODE, null)
        set(value) = putOrRemove(KEY_POWER_MODE, value)

    var powerWatts: String?
        get() = prefs.getString(KEY_POWER_WATTS, null)
        set(value) = putOrRemove(KEY_POWER_WATTS, value)

    var powerVolts: String?
        get() = prefs.getString(KEY_POWER_VOLTS, null)
        set(value) = putOrRemove(KEY_POWER_VOLTS, value)

    var powerCurrent: String?
        get() = prefs.getString(KEY_POWER_CURRENT, null)
        set(value) = putOrRemove(KEY_POWER_CURRENT, value)

    var powerFactor: String?
        get() = prefs.getString(KEY_POWER_FACTOR, null)
        set(value) = putOrRemove(KEY_POWER_FACTOR, value)

    var powerIsThreePhase: Boolean?
        get() = if (prefs.contains(KEY_POWER_THREE_PHASE)) {
            prefs.getBoolean(KEY_POWER_THREE_PHASE, false)
        } else {
            null
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_POWER_THREE_PHASE)
                else putBoolean(KEY_POWER_THREE_PHASE, value)
            }.apply()
        }

    private fun putOrRemove(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }

    /** Apaga todas as preferências (exclusão de conta: nada pode sobrar). */
    fun clearAll(context: Context) {
        prefs.edit().clear().apply()
        context.getSharedPreferences(LEGACY_AUTH_PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "eletric_calc_prefs"
        private const val LEGACY_AUTH_PREFS = "eletric_calc_auth"
        private const val KEY_THEME_MODE = "key_theme_mode"
        private const val KEY_CHOSEN_SUPPLIER = "key_chosen_supplier"
        // Nome da chave mantido do fluxo antigo para não deixar valor órfão.
        private const val KEY_LAST_ADOPTED_PRICES_WEEK = "key_last_price_search_week"
        private const val KEY_VD_DISTANCE = "key_vd_distance"
        private const val KEY_VD_CURRENT = "key_vd_current"
        private const val KEY_VD_VOLTAGE = "key_vd_voltage"
        private const val KEY_VD_SECTION = "key_vd_section"
        private const val KEY_VD_CIRCUIT_TYPE = "key_vd_circuit_type"
        private const val KEY_POWER_MODE = "key_power_mode"
        private const val KEY_POWER_WATTS = "key_power_watts"
        private const val KEY_POWER_VOLTS = "key_power_volts"
        private const val KEY_POWER_CURRENT = "key_power_current"
        private const val KEY_POWER_FACTOR = "key_power_factor"
        private const val KEY_POWER_THREE_PHASE = "key_power_three_phase"
    }
}
