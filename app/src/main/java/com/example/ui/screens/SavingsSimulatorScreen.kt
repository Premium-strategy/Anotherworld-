package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.ConsoleCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnPrimary
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.SavingsSimulatorState
import kotlin.math.roundToInt

@Composable
fun SavingsSimulatorScreen(
    state: SavingsSimulatorState,
    onUpdateApartments: (Int) -> Unit,
    onUpdateGuards: (Int) -> Unit,
    onUpdateGuardCost: (Int) -> Unit,
    onUpdateAiOpsCost: (Int) -> Unit,
    onUpdateSetupCost: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = "SEÇİM KAMPANYASI SUNUM ARACI",
                    accentColor = EmeraldSignal,
                    containerColor = EmeraldContainer
                )
                Text(
                    text = "Aidat & Güvenlik Tasarruf Simülatörü",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Fiziksel güvenlik vardiyaları yerine Akıllı Spor TV AI sistemine geçildiğinde sitenizin ve her dairenin net kazancını canlı hesaplayın.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Hero KPI Summary Card
        item {
            ConsoleCard(
                borderColor = EmeraldSignal.copy(alpha = 0.65f),
                containerColor = EmeraldContainer.copy(alpha = 0.5f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "YILLIK NET SİTE TASARRUFU",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSignal
                            )
                            Text(
                                text = state.formatTry(state.annualNetSavings),
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = MonoFontFamily,
                                color = EmeraldSignal
                            )
                        }
                        StatusPill(
                            text = "%${state.savingsPercentage} DÜŞÜŞ",
                            accentColor = EmeraldSignal,
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SavingsHighlightBox(
                            title = "Aylık Net Tasarruf",
                            value = state.formatTry(state.monthlyNetSavings),
                            accent = TelemetryCyan,
                            modifier = Modifier.weight(1f)
                        )
                        SavingsHighlightBox(
                            title = "Daire Başı Aidat İndirimi",
                            value = "${state.formatTry(state.monthlySavingsPerApartment)}/ay",
                            accent = EmeraldSignal,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SavingsHighlightBox(
                            title = "Yıllık Daire Kazancı",
                            value = state.formatTry(state.annualSavingsPerApartment),
                            accent = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        SavingsHighlightBox(
                            title = "Kurulum Amortismanı",
                            value = if (state.paybackMonths > 0) "${state.paybackMonths} ay" else "—",
                            accent = TelemetryCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Visual Comparative Cost Chart (Compose Canvas)
        item {
            ConsoleCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Savings, null, tint = TelemetryCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Aylık Maliyet Karşılaştırması",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    CostComparisonBars(
                        currentMonthly = state.currentMonthlyTotal,
                        aiMonthly = state.aiMonthlyOpsCostTry.toLong(),
                        currentLabel = "Mevcut Güvenlik (${state.guardCount} kişi): ${state.formatTry(state.currentMonthlyTotal)} / ay",
                        aiLabel = "Akıllı Spor TV AI İşletme: ${state.formatTry(state.aiMonthlyOpsCostTry.toLong())} / ay"
                    )

                    Text(
                        text = "Daire başı güvenlik yükü ayda ${state.formatTry(state.currentMonthlyPerApartment)} yerine yalnızca ${state.formatTry(state.aiMonthlyPerApartment)} seviyesine iner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Interactive Sliders Card
        item {
            ConsoleCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Campaign, null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Site Parametrelerini Özelleştirin",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    ParameterSlider(
                        label = "Sitedeki Toplam Daire Sayısı",
                        valueLabel = "${state.apartmentCount} daire",
                        value = state.apartmentCount.toFloat(),
                        valueRange = 12f..300f,
                        accent = TelemetryCyan,
                        onValueChange = { onUpdateApartments(it.roundToInt()) }
                    )

                    ParameterSlider(
                        label = "Mevcut Güvenlik Personeli (7/24 Vardiya)",
                        valueLabel = "${state.guardCount} personel",
                        value = state.guardCount.toFloat(),
                        valueRange = 1f..10f,
                        accent = CrimsonAlert,
                        onValueChange = { onUpdateGuards(it.roundToInt()) }
                    )

                    ParameterSlider(
                        label = "Personel Başı Aylık Maliyet (Maaş + SGK)",
                        valueLabel = state.formatTry(state.monthlyCostPerGuardTry.toLong()),
                        value = state.monthlyCostPerGuardTry.toFloat(),
                        valueRange = 25_000f..85_000f,
                        accent = CrimsonAlert,
                        onValueChange = { onUpdateGuardCost((it / 1000f).roundToInt() * 1000) }
                    )

                    ParameterSlider(
                        label = "Akıllı Spor TV Aylık Bulut & Bakım Gideri",
                        valueLabel = state.formatTry(state.aiMonthlyOpsCostTry.toLong()),
                        value = state.aiMonthlyOpsCostTry.toFloat(),
                        valueRange = 2_000f..20_000f,
                        accent = EmeraldSignal,
                        onValueChange = { onUpdateAiOpsCost((it / 500f).roundToInt() * 500) }
                    )

                    ParameterSlider(
                        label = "Tek Seferlik Donanım Kurulum Bedeli",
                        valueLabel = state.formatTry(state.initialSetupCostTry.toLong()),
                        value = state.initialSetupCostTry.toFloat(),
                        valueRange = 50_000f..400_000f,
                        accent = AmberWarning,
                        onValueChange = { onUpdateSetupCost((it / 5000f).roundToInt() * 5000) }
                    )
                }
            }
        }

        // Share Campaign Summary CTA
        item {
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Akıllı Spor TV Site Aidat Tasarruf Raporu")
                        putExtra(Intent.EXTRA_TEXT, state.buildCampaignShareText())
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Kampanya Raporunu Paylaş"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("share_campaign_savings_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSignal,
                    contentColor = EmeraldOnPrimary
                )
            ) {
                Icon(Icons.Filled.Share, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Seçim Sunumu & Aidat Raporunu Paylaş",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SavingsHighlightBox(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    ConsoleCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun CostComparisonBars(
    currentMonthly: Long,
    aiMonthly: Long,
    currentLabel: String,
    aiLabel: String
) {
    val maxVal = maxOf(currentMonthly, aiMonthly, 1L).toFloat()
    val currentRatio = (currentMonthly / maxVal).coerceIn(0.05f, 1f)
    val aiRatio = (aiMonthly / maxVal).coerceIn(0.05f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelMedium,
                color = CrimsonAlert
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    size = size,
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
                drawRoundRect(
                    color = CrimsonAlert,
                    topLeft = Offset.Zero,
                    size = Size(size.width * currentRatio, size.height),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = aiLabel,
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldSignal
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                drawRoundRect(
                    color = Color(0xFF1E293B),
                    size = size,
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
                drawRoundRect(
                    color = EmeraldSignal,
                    topLeft = Offset.Zero,
                    size = Size(size.width * aiRatio, size.height),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun ParameterSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF263549)
            )
        )
    }
}
