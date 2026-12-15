package com.example

import com.example.data.DefaultSupplierData
import com.example.model.StandardCableSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Preços de referência: 24 bitolas × 3 fornecedores, até 1.000 mm². */
class PricesTest {

    private val suppliers = listOf(
        DefaultSupplierData.silPrices,
        DefaultSupplierData.cobrecomPrices,
        DefaultSupplierData.prysmianPrices
    )

    @Test
    fun `24 bitolas com preco positivo nos tres fornecedores`() {
        val sections = StandardCableSections.ALL.map { it.sectionMm2 }
        assertEquals(24, sections.size)
        for (prices in suppliers) {
            assertEquals(sections.toSet(), prices.keys)
            for (section in sections) {
                assertTrue("preço de $section mm² deve ser positivo",
                    (prices[section] ?: 0.0) > 0.0)
            }
        }
    }

    @Test
    fun `preco por metro cresce com a bitola`() {
        val sections = StandardCableSections.ALL.map { it.sectionMm2 }
        for (prices in suppliers) {
            for (i in 1 until sections.size) {
                assertTrue(
                    "${sections[i]} mm² deve custar mais que ${sections[i - 1]} mm²",
                    prices.getValue(sections[i]) > prices.getValue(sections[i - 1])
                )
            }
        }
    }

    @Test
    fun `orcamento com bitola acima de 120 calcula`() {
        // 10 m de 240 mm² na tabela Sil: 10 × R$ 446,40/m.
        val unit = DefaultSupplierData.silPrices.getValue(240.0)
        assertEquals(4464.0, unit * 10.0, 0.001)
        // Tabela antiga (só até 120) completa com a base embutida.
        val old = DefaultSupplierData.silPrices.filterKeys { it <= 120.0 }
        val completed = DefaultSupplierData.embeddedPrices("Sil Fios e Cabos") + old
        assertEquals(24, completed.size)
        assertEquals(1740.0, completed.getValue(1000.0), 0.001)
    }
}
