package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InputValidation
import com.example.model.PtBrNumbers
import com.example.model.StandardCableSections
import com.example.ui.components.NumberField
import com.example.viewmodel.CableViewModel

@Composable
fun SupplierTablesScreen(
    viewModel: CableViewModel,
    modifier: Modifier = Modifier
) {
    val activeTable by viewModel.activeTable.collectAsState()
    val allTables by viewModel.allTables.collectAsState()

    // Dialog States
    var showNewWeekDialog by remember { mutableStateOf(false) }
    var showCopperAdjustmentDialog by remember { mutableStateOf(false) }
    var editingSection by remember { mutableStateOf<Double?>(null) }
    var editingPriceText by remember { mutableStateOf("") }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    // Dialog for Editing Single Gauge Price
    if (editingSection != null) {
        val section = editingSection!!
        val priceError = InputValidation.positiveField(editingPriceText, "o preço por metro")

        AlertDialog(
            onDismissRequest = { editingSection = null },
            title = {
                Text("Editar Preço - Cabo ${PtBrNumbers.formatSection(section)}")
            },
            text = {
                Column {
                    Text(
                        text = "Fornecedor: ${activeTable?.supplierName ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    NumberField(
                        value = editingPriceText,
                        onValueChange = { editingPriceText = PtBrNumbers.sanitize(it) },
                        label = "Preço por metro",
                        suffix = "R$/m",
                        hint = "Ex.: 4,55",
                        error = priceError,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = priceError == null,
                    onClick = {
                        val newPrice = PtBrNumbers.parse(editingPriceText) ?: 0.0
                        activeTable?.let { table ->
                            viewModel.updateSectionPrice(table.id, section, newPrice)
                        }
                        editingSection = null
                    }
                ) {
                    Text("Salvar Preço")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSection = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Dialog for Quick Weekly Copper Adjustment (+/- %)
    if (showCopperAdjustmentDialog) {
        var percentInput by remember { mutableStateOf("2,5") }
        val percentError = InputValidation.percentField(
            percentInput, "a variação", min = -99.0, max = 500.0
        )

        AlertDialog(
            onDismissRequest = { showCopperAdjustmentDialog = false },
            title = { Text("Reajuste Semanal do Cobre") },
            text = {
                Column {
                    Text(
                        text = "Aplique uma variação percentual sobre todos os preços da tabela semanal ativa com base na oscilação da cotação do cobre:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    NumberField(
                        value = percentInput,
                        onValueChange = { percentInput = PtBrNumbers.sanitize(it, allowNegative = true) },
                        label = "Variação percentual",
                        suffix = "%",
                        placeholder = "Ex.: 2,5 ou -1,8",
                        hint = "Positivo aumenta os preços; negativo diminui",
                        error = percentError,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-2.0, -1.0, 1.5, 2.5, 3.5).forEach { p ->
                            FilledTonalButton(
                                onClick = { percentInput = PtBrNumbers.formatTrimmed(p) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(PtBrNumbers.formatPercent(p, withSign = true), fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = percentError == null,
                    onClick = {
                        val p = PtBrNumbers.parse(percentInput) ?: 0.0
                        activeTable?.let { table ->
                            viewModel.applyWeeklyCopperAdjustment(table.id, p)
                        }
                        showCopperAdjustmentDialog = false
                    }
                ) {
                    Text("Aplicar Reajuste")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCopperAdjustmentDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Dialog for Creating a New Weekly Table
    if (showNewWeekDialog) {
        var supplierName by remember { mutableStateOf(activeTable?.supplierName ?: "Sil Fios e Cabos") }
        var weekNum by remember { mutableStateOf(((activeTable?.weekNumber ?: 43) + 1).toString()) }
        var yearInput by remember { mutableStateOf((activeTable?.year ?: 2026).toString()) }
        var startDateInput by remember { mutableStateOf("26/10/2026") }
        var endDateInput by remember { mutableStateOf("01/11/2026") }
        var copperAdjustment by remember { mutableStateOf("0") }
        var discountInput by remember {
            mutableStateOf(PtBrNumbers.formatTrimmed(activeTable?.rollDiscountPercent ?: 5.0))
        }

        val supplierError = if (supplierName.isBlank()) "Informe o nome do fornecedor." else null
        val weekError = InputValidation.integerField(weekNum, "a semana", min = 1, max = 53)
        val yearError = InputValidation.integerField(yearInput, "o ano", min = 2000, max = 2100)
        val startDateError = InputValidation.dateField(startDateInput, "a data de início")
        val endDateError = InputValidation.dateField(endDateInput, "a data de término")
        val adjustmentError = InputValidation.percentField(
            copperAdjustment, "o reajuste", min = -99.0, max = 500.0
        )
        val discountError = InputValidation.percentField(
            discountInput, "o desconto do rolo", min = 0.0, max = 100.0
        )
        val formValid = listOf(
            supplierError, weekError, yearError, startDateError,
            endDateError, adjustmentError, discountError
        ).all { it == null }

        AlertDialog(
            onDismissRequest = { showNewWeekDialog = false },
            title = { Text("Nova Tabela Semanal") },
            text = {
                Column {
                    Text(
                        text = "Crie uma nova tabela para a próxima semana mantendo o histórico da anterior:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = supplierName,
                        onValueChange = { supplierName = it },
                        label = { Text("Nome do Fornecedor") },
                        isError = supplierError != null,
                        supportingText = { supplierError?.let { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(
                            value = weekNum,
                            onValueChange = { weekNum = it.filter { c -> c.isDigit() }.take(2) },
                            label = "Semana nº",
                            error = weekError,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                        NumberField(
                            value = yearInput,
                            onValueChange = { yearInput = it.filter { c -> c.isDigit() }.take(4) },
                            label = "Ano",
                            error = yearError,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startDateInput,
                            onValueChange = { startDateInput = it },
                            label = { Text("Início") },
                            placeholder = { Text("dd/MM/aaaa") },
                            isError = startDateError != null,
                            supportingText = { startDateError?.let { Text(it) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = endDateInput,
                            onValueChange = { endDateInput = it },
                            label = { Text("Término") },
                            placeholder = { Text("dd/MM/aaaa") },
                            isError = endDateError != null,
                            supportingText = { endDateError?.let { Text(it) } },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    NumberField(
                        value = copperAdjustment,
                        onValueChange = { copperAdjustment = PtBrNumbers.sanitize(it, allowNegative = true) },
                        label = "Reajuste do cobre sobre a anterior",
                        suffix = "%",
                        placeholder = "Ex.: 2,0 ou -1,5",
                        error = adjustmentError,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    NumberField(
                        value = discountInput,
                        onValueChange = { discountInput = PtBrNumbers.sanitize(it) },
                        label = "Desconto do rolo fechado (100 m)",
                        suffix = "%",
                        hint = "Desconto aplicado ao rolo inteiro",
                        error = discountError,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = formValid,
                    onClick = {
                    // Botão só fica habilitado com o formulário válido;
                    // os valores abaixo são apenas uma proteção extra.
                    val w = weekNum.toIntOrNull() ?: 0
                    val y = yearInput.toIntOrNull() ?: 0
                    val adj = PtBrNumbers.parse(copperAdjustment) ?: 0.0
                    val disc = PtBrNumbers.parse(discountInput) ?: 0.0

                    viewModel.createNewWeeklyTable(
                        baseTableId = activeTable?.id,
                        supplierName = supplierName.trim(),
                        weekNumber = w,
                        year = y,
                        startDate = startDateInput,
                        endDate = endDateInput,
                        copperAdjustmentPercent = adj,
                        rollDiscountPercent = disc,
                        notes = "Tabela da Semana $w/$y atualizada pelo usuário"
                    )
                    showNewWeekDialog = false
                    }
                ) {
                    Text("Criar Tabela")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewWeekDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Restaurar Tabelas Padrão?") },
            text = { Text("Isso restaurará as tabelas originais de Sil, Cobrecom e Prysmian.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetToDefaults()
                    showResetConfirmDialog = false
                }) {
                    Text("Restaurar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("supplier_tables_screen")
    ) {
        // Header
        item {
            Text(
                text = "Tabelas de Preços Semanais",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Atualize os preços por semana ou aplique variação da cotação do cobre",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Active Table Hero Card
        item {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "TABELA ATIVA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        val adj = activeTable?.copperAdjustmentPercent ?: 0.0
                        Surface(
                            color = if (adj >= 0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (adj >= 0) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                    contentDescription = null,
                                    tint = if (adj >= 0) Color(0xFF16A34A) else Color(0xFFDC2626),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${PtBrNumbers.formatPercent(adj, withSign = true)} Cobre",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (adj >= 0) Color(0xFF16A34A) else Color(0xFFDC2626)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = activeTable?.supplierName ?: "Carregando tabelas…",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )

                    Text(
                        text = activeTable?.weekTitle ?: "Aguarde um instante",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )

                    if (!activeTable?.notes.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activeTable!!.notes,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Buttons for weekly update
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showNewWeekDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nova Semana", fontSize = 12.sp)
                        }

                        FilledTonalButton(
                            onClick = { showCopperAdjustmentDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reajustar %", fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (allTables.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Nenhuma tabela de preços encontrada",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Se as tabelas não carregarem, restaure as tabelas padrão de Sil, Cobrecom e Prysmian.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(onClick = { showResetConfirmDialog = true }) {
                            Text("Restaurar tabelas padrão")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // Available Supplier Tables Carousel
        item {
            Text(
                text = "Alternar Fornecedor / Tabela",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(allTables) { table ->
                    val isActive = table.id == activeTable?.id
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.setActiveTable(table.id) },
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isActive) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Column {
                                Text(
                                    text = table.supplierName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                                Text(
                                    text = "Sem. ${table.weekNumber}/${table.year}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isActive) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }

        // Section Prices Table Title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Preços por Bitola (R$/m e R$/Rolo 100m)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = { showResetConfirmDialog = true }) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = "Restaurar padrões",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // List of all Gauges in active table
        items(StandardCableSections.ALL) { sec ->
            val pricePerMeter = activeTable?.getPrice(sec.sectionMm2) ?: 0.0
            val pricePerRoll = activeTable?.getRollPrice(sec.sectionMm2) ?: 0.0

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cabo Flexível ${sec.displayLabel}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Rolo 100m: ${viewModel.formatCurrency(pricePerRoll)} (com desc.)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${viewModel.formatCurrency(pricePerMeter)}/m",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {
                                editingSection = sec.sectionMm2
                                editingPriceText = PtBrNumbers.format(pricePerMeter)
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Editar Preço",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}
