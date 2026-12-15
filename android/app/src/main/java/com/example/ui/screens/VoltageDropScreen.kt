package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CircuitType
import com.example.model.SectionUsability
import com.example.model.InputValidation
import com.example.model.PtBrNumbers
import com.example.ui.components.InvalidInputsCard
import com.example.ui.components.NumberField
import com.example.ui.theme.StatusBothProblems
import com.example.ui.theme.StatusBothProblemsBorderDark
import com.example.ui.theme.StatusBothProblemsContainerDark
import com.example.ui.theme.StatusBothProblemsContainerLight
import com.example.ui.theme.StatusBothProblemsOn
import com.example.ui.theme.StatusBothProblemsOnContainerDark
import com.example.ui.theme.StatusBothProblemsOnContainerLight
import com.example.ui.theme.StatusCompliant
import com.example.ui.theme.StatusNonCompliant
import com.example.ui.theme.StatusWarning
import com.example.model.StandardCableSections
import com.example.model.VoltageDropCalculator
import com.example.model.VoltageDropResult
import com.example.model.VoltageDropStatus
import com.example.viewmodel.AppTab
import com.example.viewmodel.CableViewModel

@Composable
fun VoltageDropScreen(
    viewModel: CableViewModel,
    modifier: Modifier = Modifier
) {
    val distance by viewModel.vdDistance.collectAsState()
    val section by viewModel.vdSection.collectAsState()
    val current by viewModel.vdCurrent.collectAsState()
    val voltage by viewModel.vdVoltage.collectAsState()
    val circuitType by viewModel.vdCircuitType.collectAsState()

    // Validação por campo: erro aparece no próprio campo e o resultado
    // só é exibido quando os três valores estão válidos.
    val distanceError = InputValidation.positiveField(distance, "a distância")
    val currentError = InputValidation.positiveField(current, "a corrente")
    val voltageError = InputValidation.positiveField(voltage, "a tensão nominal")
    val inputsValid = distanceError == null && currentError == null && voltageError == null

    // Resultado calculado a partir do estado coletado acima: trocar a
    // seção (ou qualquer campo) recompõe a tela e refaz a conta na hora.
    val result = VoltageDropCalculator.calculate(
        distanceMeters = PtBrNumbers.parse(distance) ?: 0.0,
        sectionMm2 = section,
        currentAmperes = PtBrNumbers.parse(current) ?: 0.0,
        nominalVoltageVolts = PtBrNumbers.parse(voltage) ?: 0.0,
        circuitType = circuitType
    )
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("voltage_drop_screen")
    ) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            // DESKTOP / TABLET TWO-COLUMN SIDE-BY-SIDE LAYOUT
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // LEFT PANE: Inputs Form
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .verticalScroll(scrollState)
                ) {
                    Text(
                        text = "Cálculo de Queda de Tensão",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Dimensionamento por perda máxima admissível conforme NBR 5410",
                        style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    CircuitTypeSelector(circuitType = circuitType, onSelect = { viewModel.setVdCircuitType(it) })

                    Spacer(modifier = Modifier.height(16.dp))

                    DistanceAndCurrentInputs(
                        distance = distance,
                        distanceError = distanceError,
                        onDistanceChange = { viewModel.setVdDistance(it) },
                        current = current,
                        currentError = currentError,
                        onCurrentChange = { viewModel.setVdCurrent(it) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    VoltageInput(voltage = voltage, voltageError = voltageError, onVoltageChange = { viewModel.setVdVoltage(it) })

                    Spacer(modifier = Modifier.height(16.dp))

                    SectionSelector(
                        selectedSection = section,
                        onSectionSelect = { viewModel.setVdSection(it) },
                        distanceMeters = PtBrNumbers.parse(distance) ?: 0.0,
                        currentAmperes = PtBrNumbers.parse(current) ?: 0.0,
                        nominalVoltageVolts = PtBrNumbers.parse(voltage) ?: 0.0,
                        circuitType = circuitType,
                        inputsValid = inputsValid
                    )
                }

                // RIGHT PANE: Results Card & Action
                Column(
                    modifier = Modifier
                        .weight(0.9f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (inputsValid) {
                        if (inputsValid) {
                    VoltageDropResultCard(result = result)
                } else {
                    InvalidInputsCard()
                }
                    } else {
                        InvalidInputsCard()
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        enabled = inputsValid,
                        onClick = {
                            viewModel.selectSection(section)
                            viewModel.setMetersInput(distance)
                            viewModel.setTab(AppTab.CABLE_PRICES)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ver Preço e Tabela desta Bitola (${PtBrNumbers.formatSection(section)})")
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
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
                    text = "Cálculo de Queda de Tensão",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Dimensionamento por perda máxima admissível conforme NBR 5410",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                Spacer(modifier = Modifier.height(14.dp))

                CircuitTypeSelector(circuitType = circuitType, onSelect = { viewModel.setVdCircuitType(it) })

                Spacer(modifier = Modifier.height(14.dp))

                DistanceAndCurrentInputs(
                    distance = distance,
                    distanceError = distanceError,
                    onDistanceChange = { viewModel.setVdDistance(it) },
                    current = current,
                    currentError = currentError,
                    onCurrentChange = { viewModel.setVdCurrent(it) }
                )

                Spacer(modifier = Modifier.height(10.dp))

                VoltageInput(voltage = voltage, voltageError = voltageError, onVoltageChange = { viewModel.setVdVoltage(it) })

                Spacer(modifier = Modifier.height(14.dp))

                SectionSelector(
                    selectedSection = section,
                    onSectionSelect = { viewModel.setVdSection(it) },
                    distanceMeters = PtBrNumbers.parse(distance) ?: 0.0,
                    currentAmperes = PtBrNumbers.parse(current) ?: 0.0,
                    nominalVoltageVolts = PtBrNumbers.parse(voltage) ?: 0.0,
                    circuitType = circuitType,
                    inputsValid = inputsValid
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (inputsValid) {
                    VoltageDropResultCard(result = result)
                } else {
                    InvalidInputsCard()
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    enabled = inputsValid,
                    onClick = {
                        viewModel.selectSection(section)
                        viewModel.setMetersInput(distance)
                        viewModel.setTab(AppTab.CABLE_PRICES)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Ver Preço e Tabela desta Bitola (${PtBrNumbers.formatSection(section)})")
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
internal fun CircuitTypeSelector(
    circuitType: CircuitType,
    onSelect: (CircuitType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelect(CircuitType.SINGLE_OR_TWO_PHASE) },
            color = if (circuitType == CircuitType.SINGLE_OR_TWO_PHASE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Monofásico/Bifásico",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (circuitType == CircuitType.SINGLE_OR_TWO_PHASE) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "2 condutores, K = 2",
                    fontSize = 10.sp,
                    color = if (circuitType == CircuitType.SINGLE_OR_TWO_PHASE) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelect(CircuitType.THREE_PHASE) },
            color = if (circuitType == CircuitType.THREE_PHASE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Trifásico equilibrado",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (circuitType == CircuitType.THREE_PHASE) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "3/4 condutores, K = √3",
                    fontSize = 10.sp,
                    color = if (circuitType == CircuitType.THREE_PHASE) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun DistanceAndCurrentInputs(
    distance: String,
    distanceError: String?,
    onDistanceChange: (String) -> Unit,
    current: String,
    currentError: String?,
    onCurrentChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NumberField(
            value = distance,
            onValueChange = onDistanceChange,
            label = "Distância",
            suffix = "m",
            hint = "(total)",
            error = distanceError,
            modifier = Modifier.weight(1f),
            testTag = "distance_input"
        )

        NumberField(
            value = current,
            onValueChange = onCurrentChange,
            label = "Corrente da carga",
            suffix = "A",
            error = currentError,
            modifier = Modifier.weight(1f),
            testTag = "current_input"
        )
    }
}

@Composable
private fun VoltageInput(
    voltage: String,
    voltageError: String?,
    onVoltageChange: (String) -> Unit
) {
    Column {
        NumberField(
            value = voltage,
            onValueChange = onVoltageChange,
            label = "Tensão nominal da rede",
            suffix = "V",
            error = voltageError,
            modifier = Modifier.fillMaxWidth(),
            testTag = "voltage_input"
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("127", "220", "380", "440").forEach { v ->
                FilledTonalButton(
                    onClick = { onVoltageChange(v) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 2.dp, horizontal = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("${v}V", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SectionSelector(
    selectedSection: Double,
    onSectionSelect: (Double) -> Unit,
    distanceMeters: Double,
    currentAmperes: Double,
    nominalVoltageVolts: Double,
    circuitType: CircuitType,
    inputsValid: Boolean
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Seção do Cabo (mm²):",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "${PtBrNumbers.formatSection(selectedSection)} selecionado",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Cor de cada quadradinho nas condições atuais: vermelho = só não
        // aguenta a corrente; laranja = só a queda passa de 4%; roxo = os
        // dois problemas juntos. Só pinta, nunca troca a seção escolhida.
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(StandardCableSections.ALL) { sec ->
                val isSelected = sec.sectionMm2 == selectedSection
                val usability = if (inputsValid) {
                    VoltageDropCalculator.sectionUsability(
                        sec.sectionMm2, distanceMeters, currentAmperes,
                        nominalVoltageVolts, circuitType
                    )
                } else {
                    SectionUsability.OK
                }
                val scheme = MaterialTheme.colorScheme
                // Tema escuro detectado pelo fundo (vale também no tema manual).
                val darkTheme = scheme.background.luminance() < 0.5f
                val (container, content, borderColor) = when (usability) {
                    SectionUsability.OVER_CURRENT_AND_DROP -> Triple(
                        if (isSelected) StatusBothProblems
                        else if (darkTheme) StatusBothProblemsContainerDark
                        else StatusBothProblemsContainerLight,
                        if (isSelected) StatusBothProblemsOn
                        else if (darkTheme) StatusBothProblemsOnContainerDark
                        else StatusBothProblemsOnContainerLight,
                        if (darkTheme) StatusBothProblemsBorderDark else StatusBothProblems
                    )
                    SectionUsability.OVER_CURRENT -> Triple(
                        if (isSelected) scheme.error else scheme.errorContainer,
                        if (isSelected) scheme.onError else scheme.onErrorContainer,
                        StatusNonCompliant
                    )
                    SectionUsability.DROP_OVER_LIMIT -> Triple(
                        if (isSelected) scheme.tertiary else scheme.primaryContainer,
                        if (isSelected) scheme.onTertiary else scheme.onPrimaryContainer,
                        StatusWarning
                    )
                    SectionUsability.OK -> Triple(
                        if (isSelected) scheme.primary else scheme.surfaceVariant,
                        if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
                        scheme.primary
                    )
                }
                val description = when (usability) {
                    SectionUsability.OVER_CURRENT_AND_DROP ->
                        "${sec.displayLabel}, não aguenta esta corrente e a queda passa de 4%"
                    SectionUsability.OVER_CURRENT -> "${sec.displayLabel}, não aguenta esta corrente"
                    SectionUsability.DROP_OVER_LIMIT ->
                        "${sec.displayLabel}, aguenta a corrente, mas a queda passa de 4%"
                    SectionUsability.OK -> sec.displayLabel
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSectionSelect(sec.sectionMm2) }
                        .semantics { contentDescription = description }
                        .testTag("vd_section_${sec.sectionMm2}"),
                    color = container,
                    contentColor = content,
                    // Selecionado ganha borda grossa na cor do texto da tela,
                    // para continuar óbvio mesmo pintado de vermelho/laranja/roxo.
                    border = when {
                        isSelected -> BorderStroke(2.dp, scheme.onSurface)
                        usability != SectionUsability.OK -> BorderStroke(1.5.dp, borderColor)
                        else -> null
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (usability == SectionUsability.OVER_CURRENT ||
                            usability == SectionUsability.OVER_CURRENT_AND_DROP
                        ) {
                            "${sec.displayLabel} (!)"
                        } else {
                            sec.displayLabel
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = content
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VoltageDropResultCard(result: VoltageDropResult) {
    // Vermelho = só não aguenta a corrente; laranja = só a queda passa de
    // 4%; roxo = os dois problemas juntos na seção selecionada.
    val dropOverLimit = result.status != VoltageDropStatus.COMPLIANT
    val bothProblems = result.overCurrent && dropOverLimit
    val statusColor = when {
        bothProblems -> StatusBothProblems
        result.overCurrent -> StatusNonCompliant
        dropOverLimit -> StatusWarning
        else -> StatusCompliant
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voltage_drop_result_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (result.status.isCompliant) Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                bothProblems -> "Não aguenta a corrente e queda acima de 4%"
                                result.overCurrent -> "Cabo não aguenta a corrente"
                                else -> result.status.title
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = statusColor
                        )
                    }
                }

                Text(
                    text = "Limite NBR: 4,0%",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (result.overCurrent) {
                    "Este cabo não suporta a corrente da carga. " +
                        "Ele suporta no máximo ${PtBrNumbers.formatTrimmed(result.sectionAmpacityA)} A."
                } else {
                    result.status.description
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Perda de Tensão (%)",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Text(
                        text = "${PtBrNumbers.format(result.voltageDropPercent)}%",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Black,
                            color = statusColor
                        )
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Queda em Volts (ΔV)",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                    Text(
                        text = "${PtBrNumbers.format(result.voltageDropVolts)} V",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val progress = (result.voltageDropPercent / 10.0).toFloat().coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Tensão restante na Carga:", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "${PtBrNumbers.format(result.finalVoltageAtLoad)} V",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Potência dissipada no cabo:", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "${PtBrNumbers.format(result.totalPowerLossWatts, decimals = 1)} W",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            // Avisos acompanham a seção selecionada: roxo (os dois
            // problemas) mostra os dois avisos, cada um na sua cor.
            if (result.overCurrent) {
                Spacer(modifier = Modifier.height(10.dp))
                VoltageDropWarningBanner(
                    text = if (result.suggestedSectionMeetsLimit) {
                        "Este cabo não suporta a corrente da carga. " +
                            "Escolha uma seção maior: no mínimo ${PtBrNumbers.formatSection(result.suggestedSectionMm2)}."
                    } else {
                        "Este cabo não suporta a corrente da carga. " +
                            "Nem a maior bitola padrão (120 mm²) resolve neste circuito. " +
                            "Divida a carga, aproxime o quadro ou use um alimentador dedicado."
                    },
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    iconTint = MaterialTheme.colorScheme.error
                )
            }
            if (dropOverLimit) {
                Spacer(modifier = Modifier.height(10.dp))
                VoltageDropWarningBanner(
                    text = if (result.suggestedSectionMeetsLimit) {
                        "A queda de tensão passa do limite de 4%. " +
                            "Escolha uma seção maior: no mínimo ${PtBrNumbers.formatSection(result.suggestedSectionMm2)}."
                    } else {
                        "A queda de tensão passa do limite de 4%. " +
                            "Nem a maior bitola padrão (120 mm²) mantém a queda em até 4% neste circuito. " +
                            "Divida a carga, aproxime o quadro ou use um alimentador dedicado."
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    iconTint = StatusWarning
                )
            }
        }
    }
}

@Composable
private fun VoltageDropWarningBanner(
    text: String,
    containerColor: Color,
    contentColor: Color,
    iconTint: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
            )
        }
    }
}
