package com.example.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil

data class SavingsSimulatorState(
    val siteName: String = "Sitemiz",
    val apartmentCount: Int = 80,
    val guardCount: Int = 4,
    val monthlyCostPerGuardTry: Int = 48_000,
    val aiMonthlyOpsCostTry: Int = 6_500,
    val initialSetupCostTry: Int = 145_000
) {
    val currentMonthlyTotal: Long
        get() = guardCount.toLong() * monthlyCostPerGuardTry.toLong()

    val currentAnnualTotal: Long
        get() = currentMonthlyTotal * 12L

    val aiAnnualTotal: Long
        get() = aiMonthlyOpsCostTry.toLong() * 12L

    val monthlyNetSavings: Long
        get() = (currentMonthlyTotal - aiMonthlyOpsCostTry.toLong()).coerceAtLeast(0L)

    val annualNetSavings: Long
        get() = monthlyNetSavings * 12L

    val monthlySavingsPerApartment: Long
        get() = if (apartmentCount > 0) monthlyNetSavings / apartmentCount else 0L

    val annualSavingsPerApartment: Long
        get() = monthlySavingsPerApartment * 12L

    val currentMonthlyPerApartment: Long
        get() = if (apartmentCount > 0) currentMonthlyTotal / apartmentCount else 0L

    val aiMonthlyPerApartment: Long
        get() = if (apartmentCount > 0) aiMonthlyOpsCostTry.toLong() / apartmentCount else 0L

    val paybackMonths: Int
        get() = if (monthlyNetSavings > 0) {
            ceil(initialSetupCostTry.toDouble() / monthlyNetSavings.toDouble()).toInt().coerceAtLeast(1)
        } else {
            0
        }

    val savingsPercentage: Int
        get() = if (currentMonthlyTotal > 0) {
            ((monthlyNetSavings.toDouble() / currentMonthlyTotal.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else {
            0
        }

    fun formatTry(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("tr-TR"))
        return "₺${formatter.format(amount)}"
    }

    fun buildCampaignShareText(): String = buildString {
        appendLine("Akıllı Spor TV — Site Yönetimi Dijital Dönüşüm & Aidat Tasarruf Raporu")
        appendLine("--------------------------------------------------")
        appendLine("• Daire Sayısı: $apartmentCount daire")
        appendLine("• Mevcut Güvenlik ($guardCount personel): ${formatTry(currentMonthlyTotal)} / ay (${formatTry(currentMonthlyPerApartment)} / daire)")
        appendLine("• Akıllı Spor TV AI Sistem İşletmesi: ${formatTry(aiMonthlyOpsCostTry.toLong())} / ay (${formatTry(aiMonthlyPerApartment)} / daire)")
        appendLine("")
        appendLine("HESAPLANAN NET TASARRUF (%$savingsPercentage düşüş):")
        appendLine("• Aylık Toplam Tasarruf: ${formatTry(monthlyNetSavings)}")
        appendLine("• Yıllık Toplam Tasarruf: ${formatTry(annualNetSavings)}")
        appendLine("• Daire Başı Aylık Aidat İndirimi: ${formatTry(monthlySavingsPerApartment)}")
        appendLine("• Daire Başı Yıllık Aidat Tasarrufu: ${formatTry(annualSavingsPerApartment)}")
        if (paybackMonths > 0) {
            appendLine("• İlk Kurulum (${formatTry(initialSetupCostTry.toLong())}) Amortisman Süresi: ~$paybackMonths ay")
        }
        appendLine("")
        appendLine("7/24 AI Plaka Tanıma + Ziyaretçi/Kargo Daire Onayı + Misafir QR/PIN ile daha şeffaf, daha ekonomik yönetim!")
    }
}

class SavingsSimulatorViewModel : ViewModel() {
    private val _state = MutableStateFlow(SavingsSimulatorState())
    val state: StateFlow<SavingsSimulatorState> = _state.asStateFlow()

    fun updateApartmentCount(count: Int) {
        _state.update { it.copy(apartmentCount = count.coerceIn(8, 400)) }
    }

    fun updateGuardCount(count: Int) {
        _state.update { it.copy(guardCount = count.coerceIn(1, 12)) }
    }

    fun updateMonthlyCostPerGuard(cost: Int) {
        _state.update { it.copy(monthlyCostPerGuardTry = cost.coerceIn(20_000, 100_000)) }
    }

    fun updateAiMonthlyOpsCost(cost: Int) {
        _state.update { it.copy(aiMonthlyOpsCostTry = cost.coerceIn(1_000, 30_000)) }
    }

    fun updateInitialSetupCost(cost: Int) {
        _state.update { it.copy(initialSetupCostTry = cost.coerceIn(30_000, 500_000)) }
    }
}
