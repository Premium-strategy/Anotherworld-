package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Apartment
import com.example.data.GateRequest
import com.example.data.GuestPass
import com.example.data.PassStatus
import com.example.data.PassType
import com.example.data.RequestStatus
import com.example.data.RiskLevel
import com.example.data.VehiclePlate
import com.example.data.VisitorCategory
import com.example.ui.components.ConsoleCard
import com.example.ui.components.GuestPassQrMatrix
import com.example.ui.components.LicensePlateBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestampTr
import com.example.ui.components.riskColors
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnPrimary
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TextSecondary

@Composable
fun ResidentScreen(
    selectedUnitFilter: String,
    apartments: List<Apartment>,
    gateRequests: List<GateRequest>,
    guestPasses: List<GuestPass>,
    vehiclePlates: List<VehiclePlate>,
    latestCreatedPass: GuestPass?,
    onSelectUnitFilter: (String) -> Unit,
    onRespondToRequest: (GateRequest, RequestStatus, String?) -> Unit,
    onCreateGuestPass: (String, String, PassType, Int) -> Unit,
    onRevokeGuestPass: (GuestPass) -> Unit,
    onDismissLatestPass: () -> Unit,
    onAddPlate: (String, String, String) -> Unit,
    onTogglePlateAutoOpen: (VehiclePlate) -> Unit,
    onDeletePlate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showPassDialog by remember { mutableStateOf(false) }
    var showPlateDialog by remember { mutableStateOf(false) }

    val unitChoices = remember(apartments) {
        val base = apartments.map { it.unitLabel }.distinct()
        listOf("TÜMÜ") + (if (base.isEmpty()) listOf("A-12", "B-04", "C-08") else base)
    }

    val pendingRequests = remember(gateRequests, selectedUnitFilter) {
        gateRequests.filter { req ->
            req.status == RequestStatus.PENDING.name &&
                (selectedUnitFilter == "TÜMÜ" || req.apartmentUnit == selectedUnitFilter)
        }
    }

    val filteredPasses = remember(guestPasses, selectedUnitFilter) {
        guestPasses.filter { pass ->
            selectedUnitFilter == "TÜMÜ" || pass.apartmentUnit == selectedUnitFilter
        }
    }

    val filteredPlates = remember(vehiclePlates, selectedUnitFilter) {
        vehiclePlates.filter { plate ->
            selectedUnitFilter == "TÜMÜ" || plate.apartmentUnit == selectedUnitFilter
        }
    }

    fun sharePass(pass: GuestPass) {
        val text = buildString {
            appendLine("Akıllı Spor TV Dijital Misafir Geçişi")
            appendLine("Daire: ${pass.apartmentUnit} • ${pass.guestName}")
            appendLine("6 Haneli Giriş PIN Kodu: ${pass.pinCode}")
            appendLine("QR Doğrulama Kodu: ${pass.qrToken}")
            appendLine("Geçerlilik: ${pass.validHours} saat (Tek kullanımlık)")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Geçiş Kodunu Paylaş"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Apartment filter row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Daire Sakini Kontrol Paneli",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(unitChoices) { unit ->
                        FilterChip(
                            selected = unit == selectedUnitFilter,
                            onClick = { onSelectUnitFilter(unit) },
                            label = {
                                Text(
                                    text = if (unit == "TÜMÜ") "Tüm Daireler" else "Daire $unit",
                                    fontFamily = if (unit == "TÜMÜ") MaterialTheme.typography.labelLarge.fontFamily else MonoFontFamily
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = EmeraldSignal
                            )
                        )
                    }
                }
            }
        }

        // Section 1: Pending Gate Approval Requests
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
                    Icon(Icons.Filled.NotificationsActive, null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Bekleyen Kapı Onayları",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                StatusPill(
                    text = "${pendingRequests.size} BEKLEYEN",
                    accentColor = if (pendingRequests.isNotEmpty()) AmberWarning else EmeraldSignal,
                    containerColor = if (pendingRequests.isNotEmpty()) AmberContainer else EmeraldContainer
                )
            }
        }

        if (pendingRequests.isEmpty()) {
            item {
                ConsoleCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Şu an kapıda onay bekleyen ziyaretçi yok",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Kapı Monitörü sekmesinden bir kare tarandığında veya zil çalındığında anlık onay kartı burada belirir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(pendingRequests, key = { it.id }) { req ->
                PendingGateRequestCard(
                    request = req,
                    onApprove = { onRespondToRequest(req, RequestStatus.APPROVED, "Sakin tarafından onaylandı") },
                    onDropAtDoor = { onRespondToRequest(req, RequestStatus.DROP_AT_DOOR, "Paketi kapı girişine bırakın") },
                    onDeny = { onRespondToRequest(req, RequestStatus.DENIED, "Giriş reddedildi") }
                )
            }
        }

        // Section 2: Guest QR / PIN Passes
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
                    Icon(Icons.Filled.QrCode2, null, tint = TelemetryCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Misafir & Kurye QR / PIN",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Button(
                    onClick = { showPassDialog = true },
                    modifier = Modifier.testTag("create_guest_pass_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelemetryCyan,
                        contentColor = ObsidianCanvas
                    )
                ) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Geçiş Üret", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (filteredPasses.isEmpty()) {
            item {
                ConsoleCard {
                    Text(
                        text = "Henüz misafir geçişi oluşturulmadı. 'Geçiş Üret' ile tek kullanımlık QR ve 6 haneli PIN hazırlayabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredPasses.take(8), key = { it.id }) { pass ->
                GuestPassCard(
                    pass = pass,
                    onShare = { sharePass(pass) },
                    onRevoke = { onRevokeGuestPass(pass) }
                )
            }
        }

        // Section 3: Registered Vehicle Plates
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
                    Icon(Icons.Filled.DirectionsCar, null, tint = EmeraldSignal, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Kayıtlı Araç Plakaları",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                OutlinedButton(
                    onClick = { showPlateDialog = true },
                    modifier = Modifier.testTag("add_plate_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Filled.Add, null, tint = EmeraldSignal, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Plaka Ekle", color = EmeraldSignal)
                }
            }
        }

        if (filteredPlates.isEmpty()) {
            item {
                ConsoleCard {
                    Text(
                        text = "Kayıtlı araç plakası bulunmuyor. Plaka ekleyerek AI kameranın bariyeri otomatik açmasını sağlayın.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredPlates, key = { it.id }) { plate ->
                VehiclePlateCard(
                    plate = plate,
                    onToggleAutoOpen = { onTogglePlateAutoOpen(plate) },
                    onDelete = { onDeletePlate(plate.id) }
                )
            }
        }
    }

    if (showPassDialog) {
        CreateGuestPassDialog(
            defaultUnit = if (selectedUnitFilter == "TÜMÜ") {
                apartments.firstOrNull()?.unitLabel ?: "A-12"
            } else {
                selectedUnitFilter
            },
            onDismiss = { showPassDialog = false },
            onConfirm = { name, unit, type, hours ->
                onCreateGuestPass(name, unit, type, hours)
                showPassDialog = false
            }
        )
    }

    if (showPlateDialog) {
        AddVehiclePlateDialog(
            defaultUnit = if (selectedUnitFilter == "TÜMÜ") {
                apartments.firstOrNull()?.unitLabel ?: "A-12"
            } else {
                selectedUnitFilter
            },
            onDismiss = { showPlateDialog = false },
            onConfirm = { plateNum, unit, vehicleLabel ->
                onAddPlate(plateNum, unit, vehicleLabel)
                showPlateDialog = false
            }
        )
    }

    if (latestCreatedPass != null) {
        AlertDialog(
            onDismissRequest = onDismissLatestPass,
            title = {
                Text("Misafir QR & PIN Hazır", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GuestPassQrMatrix(
                        token = latestCreatedPass.qrToken,
                        contentDesc = stringResource(R.string.cd_qr_code),
                        size = 168.dp
                    )
                    Text(
                        text = latestCreatedPass.pinCode.chunked(3).joinToString(" "),
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = MonoFontFamily,
                        color = TelemetryCyan
                    )
                    Text(
                        text = "${latestCreatedPass.guestName} • Daire ${latestCreatedPass.apartmentUnit} (${latestCreatedPass.validHours} saat geçerli)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        sharePass(latestCreatedPass)
                        onDismissLatestPass()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSignal,
                        contentColor = EmeraldOnPrimary
                    )
                ) {
                    Icon(Icons.Filled.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Paylaş")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissLatestPass) {
                    Text("Kapat")
                }
            }
        )
    }
}

@Composable
private fun PendingGateRequestCard(
    request: GateRequest,
    onApprove: () -> Unit,
    onDropAtDoor: () -> Unit,
    onDeny: () -> Unit
) {
    val risk = RiskLevel.fromRaw(request.riskLevel)
    val category = VisitorCategory.fromRaw(request.visitorCategory)
    val (riskAccent, riskBg) = riskColors(risk)
    val borderAccent = if (risk == RiskLevel.HIGH) CrimsonAlert else AmberWarning

    ConsoleCard(borderColor = borderAccent.copy(alpha = 0.75f)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        text = "DAİRE ${request.apartmentUnit}",
                        accentColor = AmberWarning,
                        containerColor = AmberContainer
                    )
                    StatusPill(
                        text = category.labelTr.uppercase(),
                        accentColor = TelemetryCyan,
                        containerColor = CyanContainer,
                        showDot = false
                    )
                }
                Text(
                    text = formatTimestampTr(request.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Text(
                text = request.aiSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!request.detectedPlate.isNullOrBlank()) {
                    LicensePlateBadge(plate = request.detectedPlate)
                }
                if (risk != RiskLevel.LOW) {
                    StatusPill(
                        text = risk.labelTr.uppercase(),
                        accentColor = riskAccent,
                        containerColor = riskBg
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApprove,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("approve_gate_request_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSignal,
                        contentColor = EmeraldOnPrimary
                    )
                ) {
                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kapıyı Aç", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onDropAtDoor,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Filled.Inventory2, null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kapıya Bırak", color = AmberWarning, style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = onDeny,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("deny_gate_request_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = "Reddet", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun GuestPassCard(
    pass: GuestPass,
    onShare: () -> Unit,
    onRevoke: () -> Unit
) {
    val status = PassStatus.fromRaw(pass.status)
    val isActive = status == PassStatus.ACTIVE
    val accent = when (status) {
        PassStatus.ACTIVE -> TelemetryCyan
        PassStatus.USED -> EmeraldSignal
        PassStatus.REVOKED -> CrimsonAlert
    }
    val container = when (status) {
        PassStatus.ACTIVE -> CyanContainer
        PassStatus.USED -> EmeraldContainer
        PassStatus.REVOKED -> CrimsonContainer
    }

    ConsoleCard(borderColor = if (isActive) TelemetryCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isActive) {
                GuestPassQrMatrix(
                    token = pass.qrToken,
                    contentDesc = stringResource(R.string.cd_qr_code),
                    size = 76.dp
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = pass.guestName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(
                        text = status.labelTr.uppercase(),
                        accentColor = accent,
                        containerColor = container,
                        showDot = isActive
                    )
                }
                Text(
                    text = "PIN: ${pass.pinCode.chunked(3).joinToString(" ")}",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = MonoFontFamily,
                    color = if (isActive) TelemetryCyan else TextSecondary
                )
                Text(
                    text = "Daire ${pass.apartmentUnit} • ${PassType.fromRaw(pass.passType).labelTr} • ${pass.validHours} sa",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (isActive) {
                Column(horizontalAlignment = Alignment.End) {
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.cd_share),
                            tint = TelemetryCyan
                        )
                    }
                    IconButton(onClick = onRevoke) {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = "Geçişi iptal et",
                            tint = CrimsonAlert
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VehiclePlateCard(
    plate: VehiclePlate,
    onToggleAutoOpen: () -> Unit,
    onDelete: () -> Unit
) {
    ConsoleCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LicensePlateBadge(plate = plate.plateNumber)
                Text(
                    text = "Daire ${plate.apartmentUnit} • ${plate.vehicleLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = plate.autoOpen,
                    onCheckedChange = { onToggleAutoOpen() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = EmeraldOnPrimary,
                        checkedTrackColor = EmeraldSignal
                    )
                )
                Text(
                    text = if (plate.autoOpen) "Oto Geçiş" else "Pasif",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (plate.autoOpen) EmeraldSignal else TextSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun CreateGuestPassDialog(
    defaultUnit: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, PassType, Int) -> Unit
) {
    var guestName by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(defaultUnit) }
    var passType by remember { mutableStateOf(PassType.GUEST) }
    var validHours by remember { mutableIntStateOf(6) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni Misafir QR / PIN Geçişi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = guestName,
                    onValueChange = { guestName = it.take(60) },
                    label = { Text("Misafir / Kurye Adı") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_name_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.uppercase().take(20) },
                    label = { Text("Daire No (örn. A-12)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PassType.entries.forEach { type ->
                        FilterChip(
                            selected = passType == type,
                            onClick = { passType = type },
                            label = { Text(type.labelTr, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 6, 24).forEach { hrs ->
                        FilterChip(
                            selected = validHours == hrs,
                            onClick = { validHours = hrs },
                            label = { Text("$hrs saat") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(guestName, unit, passType, validHours) },
                enabled = guestName.isNotBlank() && unit.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSignal,
                    contentColor = EmeraldOnPrimary
                )
            ) {
                Text("PIN & QR Üret", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Vazgeç") }
        }
    )
}

@Composable
private fun AddVehiclePlateDialog(
    defaultUnit: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var plate by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(defaultUnit) }
    var vehicleLabel by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Otomatik Geçiş Plakası Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it.uppercase().take(15) },
                    label = { Text("Araç Plakası (örn. 34 ABC 123)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plate_number_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.uppercase().take(20) },
                    label = { Text("Daire No (örn. A-12)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vehicleLabel,
                    onValueChange = { vehicleLabel = it.take(60) },
                    label = { Text("Araç Açıklaması (örn. Beyaz SUV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(plate, unit, vehicleLabel) },
                enabled = plate.replace(Regex("[^A-Za-z0-9]"), "").length >= 3 && unit.isNotBlank(),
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
