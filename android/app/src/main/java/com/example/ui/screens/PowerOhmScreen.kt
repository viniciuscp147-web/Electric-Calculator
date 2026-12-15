package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InputValidation
import com.example.model.PowerCalcMode
import com.example.model.PtBrNumbers
import com.example.ui.components.InvalidInputsCard
import com.example.ui.components.NumberField
import com.example.model.PowerCalcResult
import com.example.model.StandardCableSections
import com.example.viewmodel.AppTab
import com.example.viewmodel.CableViewModel

@Composable
fun PowerOhmScreen(
    viewModel: CableViewModel,
    modifier: Modifier = Modifier
) {
    val powerMode by viewModel.powerMode.collectAsState()
    val powerWatts by viewModel.powerWatts.collectAsState()
    val powerVolts by viewModel.powerVolts.collectAsState()
    val powerCurrent by viewModel.powerCurrent.collectAsState()
    val powerFactor by viewModel.powerFactor.collectAsState()
    val isThreePhase by viewModel.powerIsThreePhase.collectAsState()

    // Validação conforme o modo: só os campos usados no cálculo são
    // exigidos, e o FP precisa ficar entre 0 e 1 (sem correção silenciosa).
    val wattsError = if (powerMode != PowerCalcMode.CALCULATE_POWER) {
        InputValidation.positiveField(powerWatts, "a potência")
    } else null
    val voltsError = if (powerMode != PowerCalcMode.CALCULATE_VOLTAGE) {
        InputValidation.positiveField(powerVolts, "a tensão")
    } else null
    val currentError = if (powerMode != PowerCalcMode.CALCULATE_CURRENT) {
        InputValidation.positiveField(powerCurrent, "a corrente")
    } else null
    val factorError = InputValidation.powerFactorField(powerFactor)
    val inputsValid = wattsError == null && voltsError == null &&
        currentError == null && factorError == null

    val result = viewModel.getPowerCalcResult()
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("power_ohm_screen")
    ) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            // DESKTOP TWO-COLUMN LAYOUT
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // LEFT PANE: Mode & Inputs
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .verticalScroll(scrollState)
                ) {
                    Text(
                        text = "Cálculos de Potência e Amperes",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Lei de Ohm e Potência Elétrica (P = V × I × FP)",
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    ModeTabs(powerMode = powerMode, onSelect = { viewModel.setPowerMode(it) })

                    Spacer(modifier = Modifier.height(14.dp))

                    ThreePhaseToggleCard(isThreePhase = isThreePhase, onToggle = { viewModel.setPowerIsThreePhase(it) })

                    Spacer(modifier = Modifier.height(14.dp))

                    PowerModeInputs(
                        powerMode = powerMode,
                        powerWatts = powerWatts,
                        onWattsChange = { viewModel.setPowerWatts(it) },
                        powerVolts = powerVolts,
                        onVoltsChange = { viewModel.setPowerVolts(it) },
                        powerCurrent = powerCurrent,
                        onCurrentChange = { viewModel.setPowerCurrent(it) },
                        powerFactor = powerFactor,
                        onFactorChange = { viewModel.setPowerFactor(it) },
                        wattsError = wattsError,
                        voltsError = voltsError,
                        currentError = currentError,
                        factorError = factorError
                    )
                }

                // RIGHT PANE: Results Card & Action
                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (inputsValid) {
                        PowerResultCard(
                        powerMode = powerMode,
                        result = result,
                        powerVolts = powerVolts,
                        onNavigateToVd = { currentVal, suitableSection ->
                            viewModel.setVdCurrent(PtBrNumbers.formatTrimmed(currentVal, maxDecimals = 1))
                            viewModel.setVdVoltage(powerVolts)
                            viewModel.setVdSection(suitableSection.sectionMm2)
                            viewModel.setTab(AppTab.VOLTAGE_DROP)
                        }
                        )
                    } else {
                        InvalidInputsCard()
                    }
                }
            }
        } else {
            // MOBILE SINGLE COLUMN VERTICAL LAYOUT
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Cálculos de Potência e Amperes",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Lei de Ohm e Potência Elétrica (P = V × I × FP)",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                Spacer(modifier = Modifier.height(14.dp))

                ModeTabs(powerMode = powerMode, onSelect = { viewModel.setPowerMode(it) })

                Spacer(modifier = Modifier.height(14.dp))

                ThreePhaseToggleCard(isThreePhase = isThreePhase, onToggle = { viewModel.setPowerIsThreePhase(it) })

                Spacer(modifier = Modifier.height(14.dp))

                PowerModeInputs(
                    powerMode = powerMode,
                    powerWatts = powerWatts,
                    onWattsChange = { viewModel.setPowerWatts(it) },
                    powerVolts = powerVolts,
                    onVoltsChange = { viewModel.setPowerVolts(it) },
                    powerCurrent = powerCurrent,
                    onCurrentChange = { viewModel.setPowerCurrent(it) },
                    powerFactor = powerFactor,
                    onFactorChange = { viewModel.setPowerFactor(it) },
                    wattsError = wattsError,
                    voltsError = voltsError,
                    currentError = currentError,
                    factorError = factorError
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (inputsValid) {
                    PowerResultCard(
                    powerMode = powerMode,
                    result = result,
                    powerVolts = powerVolts,
                    onNavigateToVd = { currentVal, suitableSection ->
                        viewModel.setVdCurrent(PtBrNumbers.formatTrimmed(currentVal, maxDecimals = 1))
                        viewModel.setVdVoltage(powerVolts)
                        viewModel.setVdSection(suitableSection.sectionMm2)
                        viewModel.setTab(AppTab.VOLTAGE_DROP)
                    }
                    )
                } else {
                    InvalidInputsCard()
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ModeTabs(
    powerMode: PowerCalcMode,
    onSelect: (PowerCalcMode) -> Unit
) {
    TabRow(
        selectedTabIndex = powerMode.ordinal,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
    ) {
        Tab(
            selected = powerMode == PowerCalcMode.CALCULATE_CURRENT,
            onClick = { onSelect(PowerCalcMode.CALCULATE_CURRENT) },
            text = { Text("Amperes (A)", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        )
        Tab(
            selected = powerMode == PowerCalcMode.CALCULATE_POWER,
            onClick = { onSelect(PowerCalcMode.CALCULATE_POWER) },
            text = { Text("Potência (W)", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        )
        Tab(
            selected = powerMode == PowerCalcMode.CALCULATE_VOLTAGE,
            onClick = { onSelect(PowerCalcMode.CALCULATE_VOLTAGE) },
            text = { Text("Tensão (V)", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        )
    }
}

@Composable
private fun ThreePhaseToggleCard(
    isThreePhase: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = if (isThreePhase) "Sistema Trifásico (√3 ≈ 1,732)" else "Sistema Monofásico / Bifásico",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (isThreePhase) "Fórmula com fator trifásico raiz de 3" else "Fórmula direta para 1 ou 2 fases",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
            Switch(checked = isThreePhase, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun PowerModeInputs(
    powerMode: PowerCalcMode,
    powerWatts: String,
    onWattsChange: (String) -> Unit,
    powerVolts: String,
    onVoltsChange: (String) -> Unit,
    powerCurrent: String,
    onCurrentChange: (String) -> Unit,
    powerFactor: String,
    onFactorChange: (String) -> Unit,
    wattsError: String?,
    voltsError: String?,
    currentError: String?,
    factorError: String?
) {
    Column {
        when (powerMode) {
            PowerCalcMode.CALCULATE_CURRENT -> {
                NumberField(
                    value = powerWatts,
                    onValueChange = onWattsChange,
                    label = "Potência da carga",
                    suffix = "W",
                    placeholder = "Ex.: 5500 ou 7500",
                    error = wattsError,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("1200", "3500", "5500", "7500").forEach { w ->
                        FilledTonalButton(
                            onClick = { onWattsChange(w) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("${w}W", fontSize = 11.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                NumberField(
                    value = powerVolts,
                    onValueChange = onVoltsChange,
                    label = "Tensão da rede",
                    suffix = "V",
                    error = voltsError,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("110", "127", "220", "380").forEach { v ->
                        FilledTonalButton(
                            onClick = { onVoltsChange(v) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("${v}V", fontSize = 11.sp)
                        }
                    }
                }
            }
            PowerCalcMode.CALCULATE_POWER -> {
                NumberField(
                    value = powerVolts,
                    onValueChange = onVoltsChange,
                    label = "Tensão da rede",
                    suffix = "V",
                    error = voltsError,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                NumberField(
                    value = powerCurrent,
                    onValueChange = onCurrentChange,
                    label = "Corrente",
                    suffix = "A",
                    error = currentError,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("10", "16", "20", "32", "40").forEach { a ->
                        FilledTonalButton(
                            onClick = { onCurrentChange(a) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("${a}A", fontSize = 11.sp)
                        }
                    }
                }
            }
            PowerCalcMode.CALCULATE_VOLTAGE -> {
                NumberField(
                    value = powerWatts,
                    onValueChange = onWattsChange,
                    label = "Potência da carga",
                    suffix = "W",
                    error = wattsError,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                NumberField(
                    value = powerCurrent,
                    onValueChange = onCurrentChange,
                    label = "Corrente",
                    suffix = "A",
                    error = currentError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        NumberField(
            value = powerFactor,
            onValueChange = onFactorChange,
            label = "Fator de potência (cos φ)",
            placeholder = "Ex.: 0,92",
            hint = "1,0 para carga resistiva (chuveiro); cerca de 0,92 para motores",
            error = factorError,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PowerResultCard(
    powerMode: PowerCalcMode,
    result: PowerCalcResult,
    powerVolts: String,
    onNavigateToVd: (Double, com.example.model.CableSectionInfo) -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("power_result_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = when (powerMode) {
                    PowerCalcMode.CALCULATE_CURRENT -> "Corrente Resultante (I)"
                    PowerCalcMode.CALCULATE_POWER -> "Potência Resultante (P)"
                    PowerCalcMode.CALCULATE_VOLTAGE -> "Tensão Resultante (V)"
                },
                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = result.formatted,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Fórmula Utilizada:", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = result.formulaUsed,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }

            if (powerMode == PowerCalcMode.CALCULATE_CURRENT && result.calculatedValue > 0) {
                val currentVal = result.calculatedValue
                val suitableSection = StandardCableSections.ALL.firstOrNull { it.nominalCurrentA >= currentVal }
                    ?: StandardCableSections.ALL.last()

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Dimensionamento Recomendado (NBR 5410):",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "• Cabo sugerido: ${suitableSection.displayLabel} (suporta até ${PtBrNumbers.formatTrimmed(suitableSection.nominalCurrentA)} A)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "• Disjuntor sugerido: ${suitableSection.recommendedBreakerA} A (Curva C)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { onNavigateToVd(currentVal, suitableSection) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Calcular Queda de Tensão para esta Corrente")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
