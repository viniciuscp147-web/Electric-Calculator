package com.example.data

import com.example.model.BudgetItem
import com.example.model.CableColor
import com.example.model.SavedQuote
import com.example.model.SupplierWeeklyTable
import org.json.JSONArray
import org.json.JSONObject

object JsonHelper {
    fun pricesToJson(prices: Map<Double, Double>): String {
        val json = JSONObject()
        prices.forEach { (section, price) ->
            json.put(section.toString(), price)
        }
        return json.toString()
    }

    fun jsonToPrices(jsonStr: String): Map<Double, Double> {
        val map = mutableMapOf<Double, Double>()
        if (jsonStr.isBlank()) return map
        try {
            val json = JSONObject(jsonStr)
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val section = key.toDoubleOrNull() ?: continue
                val price = json.optDouble(key, 0.0)
                map[section] = price
            }
        } catch (_: Exception) {
            // fallback
        }
        return map
    }

    fun itemsToJson(items: List<BudgetItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("sectionMm2", item.sectionMm2)
            obj.put("color", item.color.name)
            obj.put("meters", item.meters)
            obj.put("unitPricePerMeter", item.unitPricePerMeter)
            obj.put("rollDiscountPercent", item.rollDiscountPercent)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun jsonToItems(jsonStr: String): List<BudgetItem> {
        val list = mutableListOf<BudgetItem>()
        if (jsonStr.isBlank()) return list
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val colorName = obj.optString("color", CableColor.BLACK.name)
                val color = try {
                    CableColor.valueOf(colorName)
                } catch (_: Exception) {
                    CableColor.BLACK
                }
                list.add(
                    BudgetItem(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        sectionMm2 = obj.optDouble("sectionMm2", 2.5),
                        color = color,
                        meters = obj.optDouble("meters", 100.0),
                        unitPricePerMeter = obj.optDouble("unitPricePerMeter", 4.60),
                        rollDiscountPercent = obj.optDouble("rollDiscountPercent", 5.0)
                    )
                )
            }
        } catch (_: Exception) {
            // fallback
        }
        return list
    }
}

object DefaultSupplierData {

    // Realistic baseline prices per meter in BRL (R$)
    val silPrices: Map<Double, Double> = mapOf(
        0.5 to 1.45,
        0.75 to 1.85,
        1.0 to 2.20,
        1.5 to 2.85,
        2.5 to 4.55,
        4.0 to 7.30,
        6.0 to 11.10,
        10.0 to 18.80,
        16.0 to 29.50,
        25.0 to 45.90,
        35.0 to 63.50,
        50.0 to 91.20,
        70.0 to 130.50,
        95.0 to 179.00,
        120.0 to 228.00,
        150.0 to 285.00,
        185.0 to 347.80,
        240.0 to 446.40,
        300.0 to 552.00,
        400.0 to 728.00,
        500.0 to 900.00,
        630.0 to 1121.40,
        800.0 to 1408.00,
        1000.0 to 1740.00
    )

    val cobrecomPrices: Map<Double, Double> = mapOf(
        0.5 to 1.42,
        0.75 to 1.80,
        1.0 to 2.15,
        1.5 to 2.78,
        2.5 to 4.48,
        4.0 to 7.15,
        6.0 to 10.90,
        10.0 to 18.40,
        16.0 to 28.90,
        25.0 to 45.20,
        35.0 to 62.10,
        50.0 to 89.80,
        70.0 to 128.00,
        95.0 to 175.00,
        120.0 to 224.00,
        150.0 to 280.00,
        185.0 to 342.00,
        240.0 to 439.00,
        300.0 to 542.00,
        400.0 to 715.00,
        500.0 to 884.00,
        630.0 to 1102.00,
        800.0 to 1383.00,
        1000.0 to 1710.00
    )

    val prysmianPrices: Map<Double, Double> = mapOf(
        0.5 to 1.55,
        0.75 to 1.95,
        1.0 to 2.35,
        1.5 to 3.05,
        2.5 to 4.85,
        4.0 to 7.70,
        6.0 to 11.65,
        10.0 to 19.60,
        16.0 to 30.80,
        25.0 to 47.90,
        35.0 to 66.00,
        50.0 to 94.50,
        70.0 to 135.00,
        95.0 to 185.00,
        120.0 to 235.00,
        150.0 to 294.00,
        185.0 to 359.00,
        240.0 to 460.00,
        300.0 to 569.00,
        400.0 to 750.00,
        500.0 to 928.00,
        630.0 to 1156.00,
        800.0 to 1451.00,
        1000.0 to 1793.00
    )

    /** Preços embutidos do fornecedor (para completar tabela antiga). */
    fun embeddedPrices(supplierName: String): Map<Double, Double> = when {
        supplierName.contains("cobrecom", ignoreCase = true) -> cobrecomPrices
        supplierName.contains("prysmian", ignoreCase = true) -> prysmianPrices
        else -> silPrices
    }

    /**
     * Tabelas iniciais (Sil, Cobrecom, Prysmian) já na semana ISO atual.
     * São preços de referência até o precos.json central ser aplicado.
     * A ativa inicial é a mais barata (Cobrecom na base atual); o
     * atualizador semanal confirma o fornecedor ativo ao abrir o app.
     */
    fun getDefaultEntities(isoWeek: WeekUtils.IsoWeek = WeekUtils.currentIsoWeek()): List<PriceTableEntity> {
        val currentMillis = System.currentTimeMillis()
        val notes = "Preços de referência. Confira antes de fechar o orçamento."

        fun entity(
            key: String,
            supplierName: String,
            prices: Map<Double, Double>,
            discount: Double,
            active: Boolean
        ) = PriceTableEntity(
            id = "table_${key}_w${isoWeek.week}_${isoWeek.year}",
            supplierName = supplierName,
            weekNumber = isoWeek.week,
            year = isoWeek.year,
            startDate = isoWeek.monday,
            endDate = isoWeek.sunday,
            isActive = active,
            copperAdjustmentPercent = 0.0,
            pricesJson = JsonHelper.pricesToJson(prices),
            rollDiscountPercent = discount,
            updatedAt = currentMillis,
            notes = notes
        )

        return listOf(
            entity("sil", "Sil Fios e Cabos", silPrices, 5.0, active = false),
            entity("cobrecom", "Cobrecom Cabos Elétricos", cobrecomPrices, 6.0, active = true),
            entity("prysmian", "Prysmian Group (Superastic)", prysmianPrices, 4.0, active = false)
        )
    }

    fun PriceTableEntity.toDomain(): SupplierWeeklyTable {
        return SupplierWeeklyTable(
            id = id,
            supplierName = supplierName,
            weekNumber = weekNumber,
            year = year,
            startDate = startDate,
            endDate = endDate,
            isActive = isActive,
            copperAdjustmentPercent = copperAdjustmentPercent,
            prices = JsonHelper.jsonToPrices(pricesJson),
            rollDiscountPercent = rollDiscountPercent,
            updatedAt = updatedAt,
            notes = notes
        )
    }

    fun SupplierWeeklyTable.toEntity(): PriceTableEntity {
        return PriceTableEntity(
            id = id,
            supplierName = supplierName,
            weekNumber = weekNumber,
            year = year,
            startDate = startDate,
            endDate = endDate,
            isActive = isActive,
            copperAdjustmentPercent = copperAdjustmentPercent,
            pricesJson = JsonHelper.pricesToJson(prices),
            rollDiscountPercent = rollDiscountPercent,
            updatedAt = updatedAt,
            notes = notes
        )
    }

    fun SavedQuoteEntity.toDomain(): SavedQuote {
        return SavedQuote(
            id = id,
            clientName = clientName,
            projectName = projectName,
            createdAt = createdAt,
            supplierName = supplierName,
            weekRef = weekRef,
            items = JsonHelper.jsonToItems(itemsJson),
            discountPercent = discountPercent,
            marginPercent = marginPercent,
            notes = notes
        )
    }

    fun SavedQuote.toEntity(): SavedQuoteEntity {
        return SavedQuoteEntity(
            id = id,
            clientName = clientName,
            projectName = projectName,
            createdAt = createdAt,
            supplierName = supplierName,
            weekRef = weekRef,
            itemsJson = JsonHelper.itemsToJson(items),
            discountPercent = discountPercent,
            marginPercent = marginPercent,
            notes = notes
        )
    }
}
