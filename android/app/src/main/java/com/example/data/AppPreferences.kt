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
 *   arquivo acontece em toda abertura, mesmo já tendo adotado a semana).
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
    }
}
