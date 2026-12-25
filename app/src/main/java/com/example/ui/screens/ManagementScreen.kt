package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Apartment
import com.example.data.EntryEventType
import com.example.data.EntryLog
import com.example.data.RiskLevel
import com.example.data.VehiclePlate
import com.example.ui.components.ConsoleCard
import com.example.ui.components.StatusPill
import com.example.ui.components.eventColors
import com.example.ui.components.formatTimestampTr
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepInputSurface
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnPrimary
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiBriefingUiState

private enum class LogFilter(val label: String) {
    ALL("Tümü"),
    AUTO_PLATE("Otomatik Plaka"),
    APPROVED("Onay & PIN"),
    ALERTS("Şüpheli & Red")
}

@Composable
fun ManagementScreen(
    apartments: List<Apartment>,
    vehiclePlates: List<VehiclePlate>,
    entryLogs: List<EntryLog>,
    aiBriefingState: AiBriefingUiState,
    isBusy: Boolean,
    onGenerateBriefing: () -> Unit,
    onAddApartment: (String, String, String, String) -> Unit,
    onDeleteApartment: (String) -> Unit,
    onSeedStarterData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }
    var showAddApartmentDialog by remember { mutableStateOf(false) }

    val suspiciousCount = remember(entryLogs) {
        entryLogs.count {
            it.eventType == EntryEventType.SUSPICIOUS_ALERT.name || it.riskLevel == RiskLevel.HIGH.name
        }
    }

    val filteredLogs = remember(entryLogs, selectedFilter) {
        when (selectedFilter) {
            LogFilter.ALL -> entryLogs
            LogFilter.AUTO_PLATE -> entryLogs.filter { it.eventType == EntryEventType.AUTO_PLATE.name }
            LogFilter.APPROVED -> entryLogs.filter {
                it.eventType == EntryEventType.RESIDENT_APPROVED.name ||
                    it.eventType == EntryEventType.PIN_PASS.name ||
                    it.eventType == EntryEventType.DROP_AT_DOOR.name
            }
            LogFilter.ALERTS -> entryLogs.filter {
                it.eventType == EntryEventType.SUSPICIOUS_ALERT.name ||
                    it.eventType == EntryEventType.DENIED.name ||
                    it.riskLevel == RiskLevel.HIGH.name
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + KPI Telemetry Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Yönetim & Güvenlik Merkezi",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = "DAİRE",
                        value = apartments.size.toString(),
                        accent = TelemetryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "PLAKA",
                        value = vehiclePlates.size.toString(),
                        accent = EmeraldSignal,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "GİRİŞ",
                        value = entryLogs.size.toString(),
                        accent = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "UYARI",
                        value = suspiciousCount.toString(),
                        accent = if (suspiciousCount > 0) CrimsonAlert else EmeraldSignal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Optional Quick Starter Setup card when workspace is brand new
        if (apartments.isEmpty() && vehiclePlates.isEmpty()) {
            item {
                ConsoleCard(
                    borderColor = EmeraldSignal.copy(alpha = 0.5f),
                    containerColor = EmeraldContainer.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.RocketLaunch, null, tint = EmeraldSignal, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Hızlı Site Başlangıç Kurulumu",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldSignal
                            )
                        }
                        Text(
                            text = "Site toplantısında hemen test etmek için 3 örnek daire (A-12, B-04, C-08) ve 2 kayıtlı araç plakasını tek dokunuşla oluşturabilir veya aşağıdan kendi dairelerinizi ekleyebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Button(
                            onClick = onSeedStarterData,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("seed_starter_data_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSignal,
                                contentColor = EmeraldOnPrimary
                            )
                        ) {
                            Text("Örnek Site Rehberini Yükle", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // AI Security Summary Card (Streaming Gemini)
        item {
            ConsoleCard(borderColor = TelemetryCyan.copy(alpha = 0.55f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = TelemetryCyan, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Yapay Zeka Güvenlik Özeti",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        StatusPill(
                            text = "GEMINI AI",
                            accentColor = TelemetryCyan,
                            containerColor = CyanContainer
                        )
                    }

                    when (aiBriefingState) {
                        AiBriefingUiState.Idle -> {
                            Text(
                                text = "Son giriş-çıkış kayıtları, bekleyen talepler ve şüpheli hareketleri analiz ederek site yönetimi için anlık Türkçe güvenlik brifingi oluşturun.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        AiBriefingUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = TelemetryCyan,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Güvenlik kayıtları analiz ediliyor...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TelemetryCyan
                                )
                            }
                        }

                        is AiBriefingUiState.Streaming -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DeepInputSurface,
                                border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = aiBriefingState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        is AiBriefingUiState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DeepInputSurface,
                                border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = aiBriefingState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        is AiBriefingUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CrimsonContainer,
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.ErrorOutline, null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = aiBriefingState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onGenerateBriefing,
                        enabled = aiBriefingState !is AiBriefingUiState.Loading && aiBriefingState !is AiBriefingUiState.Streaming,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_ai_briefing_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TelemetryCyan,
                            contentColor = ObsidianCanvas
                        )
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Günlük AI Güvenlik Özeti Oluştur", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section: Entry Logs & Suspicious Alerts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.History, null, tint = EmeraldSignal, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Canlı Giriş-Çıkış & Uyarı Günlüğü",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LogFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                ConsoleCard {
                    Text(
                        text = "Bu filtrede henüz giriş-çıkış kaydı bulunmuyor. Kapı Monitöründen plaka taraması, PIN girişi veya sakin onayı yaptığınızda tüm olaylar buraya kaydedilir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredLogs.take(25), key = { it.id }) { log ->
                EntryLogCard(log = log)
            }
        }

        // Section: Apartment Directory
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Apartment, null, tint = TelemetryCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Site Daire Rehberi",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                OutlinedButton(
                    onClick = { showAddApartmentDialog = true },
                    modifier = Modifier.testTag("add_apartment_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Filled.Add, null, tint = TelemetryCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Daire Ekle", color = TelemetryCyan)
                }
            }
        }

        if (apartments.isEmpty()) {
            item {
                ConsoleCard {
                    Text(
                        text = "Henüz kayıtlı daire bulunmuyor. 'Daire Ekle' ile blok ve sakin bilgilerini ekleyin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(apartments, key = { it.id }) { apt ->
                ConsoleCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CyanContainer
                        ) {
                            Text(
                                text = apt.unitLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = MonoFontFamily,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = apt.residentName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = listOf(apt.blockName, apt.contactLabel)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteApartment(apt.id) }) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddApartmentDialog) {
        AddApartmentDialog(
            onDismiss = { showAddApartmentDialog = false },
            onConfirm = { unit, name, block, contact ->
                onAddApartment(unit, name, block, contact)
                showAddApartmentDialog = false
            }
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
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
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = MonoFontFamily,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun EntryLogCard(log: EntryLog) {
    val eventType = EntryEventType.fromRaw(log.eventType)
    val risk = RiskLevel.fromRaw(log.riskLevel)
    val (accent, container) = eventColors(eventType)

    ConsoleCard(
        borderColor = if (risk == RiskLevel.HIGH) CrimsonAlert.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (risk == RiskLevel.HIGH) {
                        Icon(Icons.Filled.WarningAmber, null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                    }
                    StatusPill(
                        text = eventType.labelTr.uppercase(),
                        accentColor = accent,
                        containerColor = container
                    )
                    Text(
                        text = log.apartmentUnit,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = formatTimestampTr(log.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Text(
                text = log.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!log.plateOrCode.isNullOrBlank()) {
                Text(
                    text = "Kayıt Referansı: ${log.plateOrCode}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = TelemetryCyan
                )
            }
        }
    }
}

@Composable
private fun AddApartmentDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit
) {
    var unit by remember { mutableStateOf("") }
    var residentName by remember { mutableStateOf("") }
    var blockName by remember { mutableStateOf("A Blok") }
    var contactLabel by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Daire Kaydı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.uppercase().take(20) },
                    label = { Text("Daire No (örn. A-15)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apartment_unit_input")
                )
                OutlinedTextField(
                    value = residentName,
                    onValueChange = { residentName = it.take(60) },
                    label = { Text("Daire Sakini Adı Soyadı") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apartment_resident_input")
                )
                OutlinedTextField(
                    value = blockName,
                    onValueChange = { blockName = it.take(20) },
                    label = { Text("Blok (örn. A Blok)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contactLabel,
                    onValueChange = { contactLabel = it.take(40) },
                    label = { Text("İnterkom / Etiket (Opsiyonel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(unit, residentName, blockName, contactLabel) },
                enabled = unit.isNotBlank() && residentName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSignal,
                    contentColor = EmeraldOnPrimary
                )
            ) {
                Text("Kaydet", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}
