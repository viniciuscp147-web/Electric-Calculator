package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToLong

/** Nome curto do fornecedor para mostrar nos botões de escolha. */
fun supplierShortName(supplierName: String): String = when {
    supplierName.contains("cobrecom", ignoreCase = true) -> "Cobrecom"
    supplierName.contains("prysmian", ignoreCase = true) -> "Prysmian"
    supplierName.contains("sil", ignoreCase = true) -> "Sil"
    else -> supplierName
}

private fun supplierSlug(supplierName: String): String =
    supplierShortName(supplierName).lowercase().replace(Regex("[^a-z0-9]+"), "_")

sealed interface PriceRefreshResult {
    /** Semana do precos.json buscado (null se a busca nem chegou a ler o arquivo). */
    val fileYear: Int?
    val fileWeek: Int?

    /**
     * precos.json lido e aplicado nas tabelas da semana atual.
     * [changedPriceCount] é quantos preços realmente mudaram (0 quando o
     * arquivo traz os mesmos preços já adotados).
     */
    data class Updated(
        override val fileYear: Int,
        override val fileWeek: Int,
        val changedPriceCount: Int
    ) : PriceRefreshResult

    /** Mantém os preços anteriores (sem internet, erro ou arquivo inválido). */
    data class KeptPrevious(
        val reason: String,
        override val fileYear: Int? = null,
        override val fileWeek: Int? = null
    ) : PriceRefreshResult
}

/**
 * Tabelas automáticas semanais, com preços centrais via GitHub:
 *
 * 1. Ao abrir, se a tabela é de semana anterior, pula direto para a semana
 *    ISO atual (segunda a domingo) mantendo os preços.
 * 2. Fornecedor ativo padrão é o mais barato; se a pessoa escolheu um
 *    fornecedor, a escolha persiste. A atualização de preços nunca troca
 *    o fornecedor selecionado.
 * 3. Os preços vêm do precos.json publicado no GitHub Pages
 *    (https://viniciuscp147-web.github.io/Electric-Calculator/precos.json),
 *    gerado toda segunda por um robô fora do app. O app só faz o GET e
 *    aplica: semana, datas, preços por bitola e nota, em TODAS as tabelas
 *    de fornecedores. Não há pesquisa dentro do app nem tabela central
 *    no Firestore, e não precisa de login para atualizar os preços.
 * 4. Travas: preço fora de 0,3x–3x do atual, que não cresce com a bitola
 *    ou com mudança maior que 30% é ignorado (mantém o anterior).
 *
 * Quem decide quando buscar (abertura + repetição de hora em hora enquanto
 * o arquivo ainda não for da semana atual) é o CableViewModel. Tudo
 * assíncrono: a abertura nunca trava esperando a busca.
 */
class WeeklyPriceUpdater(
    private val repository: CableRepository,
    private val preferences: AppPreferences
) {

    /**
     * Garante tabelas na semana ISO atual e o fornecedor ativo certo.
     * Devolve a semana atual para a etapa de busca de preços.
     */
    suspend fun prepareCurrentWeek(): WeekUtils.IsoWeek {
        repository.checkAndSeedDefaults()
        val iso = WeekUtils.currentIsoWeek()
        val entities = repository.allTableEntities()

        // Tabela mais recente de cada fornecedor.
        val latestBySupplier = entities
            .groupBy { it.supplierName }
            .mapValues { (_, list) ->
                list.maxWithOrNull(
                    compareBy<PriceTableEntity>({ it.year }, { it.weekNumber }, { it.updatedAt })
                )!!
            }

        // Semana anterior -> cria a tabela da semana atual com os mesmos preços.
        val rolled = latestBySupplier.values
            .filter { WeekUtils.compare(it.year, it.weekNumber, iso.year, iso.week) < 0 }
            .map { previous ->
                previous.copy(
                    id = "table_${supplierSlug(previous.supplierName)}_w${iso.week}_${iso.year}",
                    weekNumber = iso.week,
                    year = iso.year,
                    startDate = iso.monday,
                    endDate = iso.sunday,
                    isActive = false,
                    copperAdjustmentPercent = 0.0,
                    updatedAt = System.currentTimeMillis(),
                    notes = "Preços mantidos da semana anterior enquanto a atualização " +
                        "automática desta semana não chega. Preços de referência: " +
                        "confira antes de fechar o orçamento."
                )
            }
        if (rolled.isNotEmpty()) {
            repository.insertTables(rolled)
        }

        // Tabela salva antes das bitolas grandes (sem 150–1.000 mm²)
        // completa com a base embutida, sem mexer nos preços já salvos,
        // para Cabos/Orçamento já terem preço mesmo sem internet.
        for (table in repository.allTableEntities()
            .filter { it.year == iso.year && it.weekNumber == iso.week }) {
            val saved = JsonHelper.jsonToPrices(table.pricesJson)
            val completed = DefaultSupplierData.embeddedPrices(table.supplierName) + saved
            if (completed.size != saved.size) {
                repository.updateTableEntity(
                    table.copy(pricesJson = JsonHelper.pricesToJson(completed))
                )
            }
        }

        // Fornecedor ativo: se já há um ativo na semana atual, ele continua
        // (a atualização de preços não troca o fornecedor selecionado).
        // Sem ativo na semana atual (virada de semana ou primeira vez),
        // vale o escolhido pela pessoa, senão o mais barato.
        val currentWeekTables = repository.allTableEntities()
            .filter { it.year == iso.year && it.weekNumber == iso.week }
        if (currentWeekTables.isNotEmpty() && currentWeekTables.none { it.isActive }) {
            val chosen = preferences.chosenSupplierName
            val active = currentWeekTables.firstOrNull { it.supplierName == chosen }
                ?: currentWeekTables.minByOrNull { table ->
                    JsonHelper.jsonToPrices(table.pricesJson).values.sum()
                }
            if (active != null) {
                repository.setActiveTable(active.id)
            }
        }
        return iso
    }

    /**
     * Busca o precos.json e aplica nas tabelas da semana atual.
     * Sem internet, erro ou JSON inválido: mantém tudo como está, sem
     * travar nada. O resultado diz de que semana é o arquivo, para quem
     * chama saber se precisa tentar de novo daqui a 1 hora (robô atrasado).
     */
    suspend fun refreshPrices(iso: WeekUtils.IsoWeek): PriceRefreshResult {
        val central = fetchCentralPrices()
            ?: return PriceRefreshResult.KeptPrevious("precos.json indisponível ou inválido")

        val changed = applyCentralPrices(iso, central)
            ?: return PriceRefreshResult.KeptPrevious(
                reason = "precos.json sem preços aproveitáveis",
                fileYear = central.year,
                fileWeek = central.week
            )

        // Marcador só registra qual semana do arquivo já foi adotada;
        // ele nunca impede buscar de novo na próxima abertura.
        preferences.lastAdoptedPricesWeekKey = "${central.year}-S${central.week}"
        return PriceRefreshResult.Updated(
            fileYear = central.year,
            fileWeek = central.week,
            changedPriceCount = changed
        )
    }

    // ---------------------------------------------------------- precos.json

    /** Conteúdo do precos.json já interpretado. */
    private data class CentralPrices(
        val year: Int,
        val week: Int,
        /** inicio/fim do arquivo em dd/MM/aaaa (null se vierem inválidos). */
        val startDate: String?,
        val endDate: String?,
        val note: String,
        /** fornecedor (nome no arquivo) -> bitola -> preço do rolo de 100 m. */
        val rollPricesBySupplier: Map<String, Map<Double, Double>>
    )

    private suspend fun fetchCentralPrices(): CentralPrices? =
        withContext(Dispatchers.IO) {
            try {
                // Query de timestamp para não pegar cópia velha do cache.
                val url = URL("$PRECOS_JSON_URL?t=${System.currentTimeMillis()}")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    useCaches = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                }
                try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                        return@withContext null
                    }
                    val bytes = connection.inputStream.use { input ->
                        val buffer = ByteArray(MAX_RESPONSE_BYTES + 1)
                        var total = 0
                        while (total < buffer.size) {
                            val read = input.read(buffer, total, buffer.size - total)
                            if (read < 0) break
                            total += read
                        }
                        if (total > MAX_RESPONSE_BYTES) return@withContext null
                        buffer.copyOf(total)
                    }
                    parseCentralPrices(String(bytes, Charsets.UTF_8))
                } finally {
                    connection.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // sem internet/erro: mantém as tabelas atuais
            }
        }

    /**
     * Interpreta o formato definitivo do precos.json:
     * {ano, semana, semanaId, inicio, fim, pesquisadoEm, fonte, nota,
     *  fornecedores: {nome: {precosRolo100m: {bitola: preço},
     *                        precosMetro: {bitola: preço}}}}
     * Devolve null se o JSON não tiver o mínimo aproveitável.
     */
    private fun parseCentralPrices(text: String): CentralPrices? {
        val root = try {
            JSONObject(text)
        } catch (_: Exception) {
            return null
        }

        var year = root.optInt("ano", -1)
        var week = root.optInt("semana", -1)
        if (year < 0 || week < 0) {
            // Reserva: tirar ano/semana do semanaId (ex.: "2026-S51").
            val match = Regex("""(\d{4})-S(\d{1,2})""")
                .find(root.optString("semanaId", ""))
            if (match != null) {
                year = match.groupValues[1].toInt()
                week = match.groupValues[2].toInt()
            }
        }
        if (year !in 2020..2100 || week !in 1..53) return null

        val suppliersObj = root.optJSONObject("fornecedores") ?: return null
        val rollPricesBySupplier = mutableMapOf<String, Map<Double, Double>>()
        val supplierKeys = suppliersObj.keys()
        while (supplierKeys.hasNext()) {
            val supplierName = supplierKeys.next()
            val supplierObj = suppliersObj.optJSONObject(supplierName) ?: continue
            val rollPrices = parsePriceMap(supplierObj.optJSONObject("precosRolo100m"))
            val meterPrices = parsePriceMap(supplierObj.optJSONObject("precosMetro"))
            // Preço do rolo de 100 m manda; o por metro só completa bitola
            // que faltar no rolo.
            val combined = meterPrices.mapValues { it.value * 100.0 }.toMutableMap()
            combined.putAll(rollPrices)
            if (combined.isNotEmpty()) {
                rollPricesBySupplier[supplierName] = combined
            }
        }
        if (rollPricesBySupplier.isEmpty()) return null

        return CentralPrices(
            year = year,
            week = week,
            startDate = isoDateToBrazilian(root.optString("inicio", "")),
            endDate = isoDateToBrazilian(root.optString("fim", "")),
            note = root.optString("nota", "").trim(),
            rollPricesBySupplier = rollPricesBySupplier
        )
    }

    /** Mapa bitola -> preço, aceitando número ou texto numérico. */
    private fun parsePriceMap(obj: JSONObject?): Map<Double, Double> {
        if (obj == null) return emptyMap()
        val prices = mutableMapOf<Double, Double>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val section = key.replace(",", ".").toDoubleOrNull() ?: continue
            val value = when (val raw = obj.opt(key)) {
                is Number -> raw.toDouble()
                is String -> {
                    val cleaned = raw.replace("R$", "").trim()
                    // "1.234,56" (pt-BR) ou "1234.56": decide pelo separador.
                    if (cleaned.contains(",")) {
                        cleaned.replace(".", "").replace(",", ".").toDoubleOrNull()
                    } else {
                        cleaned.toDoubleOrNull()
                    }
                }
                else -> null
            }
            if (section > 0 && value != null && value.isFinite() && value > 0) {
                prices[section] = value
            }
        }
        return prices
    }

    /** "2026-12-14" -> "14/12/2026"; null se não for uma data válida. */
    private fun isoDateToBrazilian(isoDate: String): String? {
        val match = Regex("""(\d{4})-(\d{2})-(\d{2})""").matchEntire(isoDate.trim())
            ?: return null
        val (year, month, day) = match.destructured
        if (month.toInt() !in 1..12 || day.toInt() !in 1..31) return null
        return "$day/$month/$year"
    }

    // ------------------------------------------------------------- Aplicação

    /**
     * Aplica o precos.json em TODAS as tabelas da semana atual, com as
     * travas obrigatórias por preço. Devolve quantos preços mudaram, ou
     * null se nenhum fornecedor do arquivo casou com as tabelas locais.
     *
     * Se o arquivo ainda for de semana anterior (robô atrasado), os preços
     * e a nota dele valem, mas a semana/datas da tabela continuam as da
     * semana atual: a semana nunca anda para trás.
     */
    private suspend fun applyCentralPrices(
        iso: WeekUtils.IsoWeek,
        central: CentralPrices
    ): Int? {
        val currentWeekTables = repository.allTableEntities()
            .filter { it.year == iso.year && it.weekNumber == iso.week }
        var matchedSuppliers = 0
        var changedTotal = 0
        val fileIsCurrentWeek =
            WeekUtils.compare(central.year, central.week, iso.year, iso.week) == 0

        for (table in currentWeekTables) {
            val candidates = central.rollPricesBySupplier.entries
                .firstOrNull { (fileName, _) ->
                    fileName.equals(table.supplierName, ignoreCase = true) ||
                        supplierShortName(fileName)
                            .equals(supplierShortName(table.supplierName), ignoreCase = true)
                }?.value ?: continue
            matchedSuppliers++

            // Tabela salva antes das bitolas grandes (sem 150–1.000 mm²)
            // completa com a base embutida, sem mexer nos preços salvos;
            // assim o precos.json novo também alcança as bitolas novas.
            val currentPrices = DefaultSupplierData.embeddedPrices(table.supplierName) +
                JsonHelper.jsonToPrices(table.pricesJson)
            val finalPrices = currentPrices.toMutableMap()
            var previousFinalPrice = 0.0

            for (section in currentPrices.keys.sorted()) {
                val reference = currentPrices[section] ?: 0.0
                val candidateRoll = candidates[section]
                if (candidateRoll != null && candidateRoll.isFinite() && candidateRoll > 0) {
                    // Preço por metro com 2 casas, como o restante da tabela.
                    val candidateMeter = (candidateRoll / 100.0 * 100.0).roundToLong() / 100.0
                    val withinRange = reference <= 0 ||
                        (candidateMeter >= reference * 0.3 && candidateMeter <= reference * 3.0)
                    val withinChange = reference <= 0 ||
                        abs(candidateMeter - reference) <= reference * 0.30
                    val growsWithSection = candidateMeter > previousFinalPrice
                    if (candidateMeter > 0 && withinRange && withinChange && growsWithSection) {
                        if (candidateMeter != reference) changedTotal++
                        finalPrices[section] = candidateMeter
                    }
                    // Reprovado em qualquer trava: ignora e mantém o anterior.
                }
                previousFinalPrice = finalPrices[section] ?: previousFinalPrice
            }

            val updated = table.copy(
                pricesJson = JsonHelper.pricesToJson(finalPrices),
                startDate = if (fileIsCurrentWeek) central.startDate ?: iso.monday
                            else table.startDate,
                endDate = if (fileIsCurrentWeek) central.endDate ?: iso.sunday
                          else table.endDate,
                notes = central.note.ifBlank { table.notes },
                updatedAt = System.currentTimeMillis()
            )
            // Só grava se algo mudou (busca repetida do mesmo arquivo não
            // fica reescrevendo as tabelas).
            if (updated.pricesJson != table.pricesJson ||
                updated.startDate != table.startDate ||
                updated.endDate != table.endDate ||
                updated.notes != table.notes
            ) {
                repository.updateTableEntity(updated)
            }
        }
        return if (matchedSuppliers > 0) changedTotal else null
    }

    private companion object {
        const val PRECOS_JSON_URL =
            "https://viniciuscp147-web.github.io/Electric-Calculator/precos.json"
        const val TIMEOUT_MS = 8_000
        const val MAX_RESPONSE_BYTES = 1_000_000
    }
}
