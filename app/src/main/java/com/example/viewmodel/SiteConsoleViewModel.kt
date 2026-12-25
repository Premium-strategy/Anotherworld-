package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiFrameAnalysis
import com.example.data.Apartment
import com.example.data.EntryEventType
import com.example.data.EntryLog
import com.example.data.GateAiAnalyzerRepository
import com.example.data.GateRequest
import com.example.data.GuestPass
import com.example.data.PassStatus
import com.example.data.PassType
import com.example.data.RequestStatus
import com.example.data.RiskLevel
import com.example.data.SiteAccessRepository
import com.example.data.StreamState
import com.example.data.VehiclePlate
import com.example.data.VisitorCategory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VM_TAG = "SiteConsoleViewModel"

sealed interface AiScanUiState {
    data object Idle : AiScanUiState
    data object Analyzing : AiScanUiState
    data class Result(
        val analysis: AiFrameAnalysis,
        val autoOpened: Boolean,
        val requestSent: Boolean = false
    ) : AiScanUiState
    data class Error(val message: String) : AiScanUiState
}

sealed interface AiBriefingUiState {
    data object Idle : AiBriefingUiState
    data object Loading : AiBriefingUiState
    data class Streaming(val text: String) : AiBriefingUiState
    data class Success(val text: String) : AiBriefingUiState
    data class Error(val message: String) : AiBriefingUiState
}

data class PinValidationResult(
    val success: Boolean,
    val message: String
)

data class ConsoleUiState(
    val barrierOpen: Boolean = false,
    val barrierStatusTitle: String = "BARİYER KAPALI • SİSTEM AKTİF",
    val barrierDetail: String = "Yapay zeka kamera giriş hattını izliyor",
    val selectedTargetUnit: String = "A-12",
    val activeResidentUnit: String = "TÜMÜ",
    val aiScanState: AiScanUiState = AiScanUiState.Idle,
    val aiBriefingState: AiBriefingUiState = AiBriefingUiState.Idle,
    val pinFeedback: PinValidationResult? = null,
    val latestCreatedPass: GuestPass? = null,
    val actionMessage: String? = null,
    val isBusy: Boolean = false
)

class SiteConsoleViewModel(
    private val repository: SiteAccessRepository,
    private val aiRepository: GateAiAnalyzerRepository
) : ViewModel() {

    private fun <T> Flow<List<T>>.toStreamState(fallbackMsg: String): StateFlow<StreamState<List<T>>> =
        this.map<List<T>, StreamState<List<T>>> { StreamState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(StreamState.Error(rootError.message ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = StreamState.Loading
            )

    val apartmentsState: StateFlow<StreamState<List<Apartment>>> =
        repository.observeApartments().toStreamState("Daire listesi yüklenemedi.")

    val vehiclePlatesState: StateFlow<StreamState<List<VehiclePlate>>> =
        repository.observeVehiclePlates().toStreamState("Kayıtlı plakalar yüklenemedi.")

    val gateRequestsState: StateFlow<StreamState<List<GateRequest>>> =
        repository.observeGateRequests().toStreamState("Kapı talepleri yüklenemedi.")

    val guestPassesState: StateFlow<StreamState<List<GuestPass>>> =
        repository.observeGuestPasses().toStreamState("Misafir geçişleri yüklenemedi.")

    val entryLogsState: StateFlow<StreamState<List<EntryLog>>> =
        repository.observeEntryLogs().toStreamState("Giriş kayıtları yüklenemedi.")

    private val _uiState = MutableStateFlow(ConsoleUiState())
    val uiState: StateFlow<ConsoleUiState> = _uiState.asStateFlow()

    private var barrierAutoCloseJob: Job? = null

    fun selectTargetUnit(unit: String) {
        _uiState.update { it.copy(selectedTargetUnit = unit) }
    }

    fun selectActiveResidentUnit(unit: String) {
        _uiState.update { it.copy(activeResidentUnit = unit) }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clearPinFeedback() {
        _uiState.update { it.copy(pinFeedback = null) }
    }

    fun clearLatestCreatedPass() {
        _uiState.update { it.copy(latestCreatedPass = null) }
    }

    fun resetAiScan() {
        _uiState.update { it.copy(aiScanState = AiScanUiState.Idle) }
    }

    private fun openBarrierTemporarily(title: String, detail: String) {
        barrierAutoCloseJob?.cancel()
        _uiState.update {
            it.copy(
                barrierOpen = true,
                barrierStatusTitle = title,
                barrierDetail = detail
            )
        }
        barrierAutoCloseJob = viewModelScope.launch {
            delay(8_000L)
            _uiState.update {
                it.copy(
                    barrierOpen = false,
                    barrierStatusTitle = "BARİYER KAPALI • SİSTEM AKTİF",
                    barrierDetail = "Yapay zeka kamera giriş hattını izliyor"
                )
            }
        }
    }

    fun analyzeCameraFrame(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(aiScanState = AiScanUiState.Analyzing, pinFeedback = null) }
            try {
                val plates = (vehiclePlatesState.value as? StreamState.Success)?.data.orEmpty()
                val analysis = aiRepository.analyzeGateFrame(bitmap, plates)

                if (analysis.matchedPlate != null) {
                    val matched = analysis.matchedPlate
                    repository.addEntryLog(
                        eventType = EntryEventType.AUTO_PLATE,
                        apartmentUnit = matched.apartmentUnit,
                        summary = "Kayıtlı plaka ${matched.plateNumber} (${matched.vehicleLabel}) AI kamera tarafından tanındı ve bariyer otomatik açıldı.",
                        plateOrCode = matched.plateNumber,
                        riskLevel = RiskLevel.LOW
                    )
                    openBarrierTemporarily(
                        title = "OTOMATİK GEÇİŞ • ${matched.plateNumber}",
                        detail = "Daire ${matched.apartmentUnit} (${matched.vehicleLabel}) doğrulandı"
                    )
                    _uiState.update {
                        it.copy(
                            aiScanState = AiScanUiState.Result(
                                analysis = analysis,
                                autoOpened = true,
                                requestSent = false
                            ),
                            actionMessage = "${matched.plateNumber} plakası doğrulandı, bariyer açıldı."
                        )
                    }
                } else if (analysis.category == VisitorCategory.SUSPICIOUS || analysis.riskLevel == RiskLevel.HIGH) {
                    val unit = _uiState.value.selectedTargetUnit
                    repository.addEntryLog(
                        eventType = EntryEventType.SUSPICIOUS_ALERT,
                        apartmentUnit = "ANA KAPI",
                        summary = "Şüpheli durum algılandı: ${analysis.summaryTr}",
                        plateOrCode = analysis.detectedPlate,
                        riskLevel = RiskLevel.HIGH
                    )
                    repository.createGateRequest(
                        apartmentUnit = unit,
                        category = VisitorCategory.SUSPICIOUS,
                        aiSummary = analysis.summaryTr,
                        detectedPlate = analysis.detectedPlate,
                        courierNote = analysis.courierOrContext,
                        riskLevel = RiskLevel.HIGH
                    )
                    _uiState.update {
                        it.copy(
                            aiScanState = AiScanUiState.Result(
                                analysis = analysis,
                                autoOpened = false,
                                requestSent = true
                            ),
                            actionMessage = "Şüpheli durum tespit edildi ve yönetim kaydına işlendi!"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            aiScanState = AiScanUiState.Result(
                                analysis = analysis,
                                autoOpened = false,
                                requestSent = false
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "AI vision analysis timed out", e)
                _uiState.update {
                    it.copy(
                        aiScanState = AiScanUiState.Error(
                            "Yapay zeka analizi zaman aşımına uğradı. Lütfen tekrar deneyin."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI vision analysis failed", e)
                _uiState.update {
                    it.copy(
                        aiScanState = AiScanUiState.Error(
                            e.localizedMessage ?: "Kamera karesi analiz edilemedi."
                        )
                    )
                }
            }
        }
    }

    fun sendGateRequestFromAnalysis(targetUnit: String, analysis: AiFrameAnalysis) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val result = repository.createGateRequest(
                apartmentUnit = targetUnit,
                category = analysis.category,
                aiSummary = analysis.summaryTr,
                detectedPlate = analysis.detectedPlate,
                courierNote = analysis.courierOrContext,
                riskLevel = analysis.riskLevel
            )
            result.onSuccess {
                _uiState.update { state ->
                    val currentScan = state.aiScanState
                    state.copy(
                        isBusy = false,
                        aiScanState = if (currentScan is AiScanUiState.Result) {
                            currentScan.copy(requestSent = true)
                        } else {
                            currentScan
                        },
                        actionMessage = "Daire $targetUnit için anlık onay bildirimi gönderildi."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        actionMessage = "Talep gönderilemedi: ${err.localizedMessage ?: "Hata"}"
                    )
                }
            }
        }
    }

    fun sendQuickIntercomRequest(targetUnit: String, category: VisitorCategory, note: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val summary = note.trim().ifBlank {
                "Kapı monitöründen ${category.labelTr.lowercase()} giriş onayı talep ediyor."
            }
            val result = repository.createGateRequest(
                apartmentUnit = targetUnit,
                category = category,
                aiSummary = summary,
                detectedPlate = null,
                courierNote = if (category == VisitorCategory.COURIER) note.trim().take(120) else null,
                riskLevel = RiskLevel.LOW
            )
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        actionMessage = "Daire $targetUnit ziline bildirim iletildi."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        actionMessage = "İnterkom bildirimi başarısız: ${err.localizedMessage ?: "Hata"}"
                    )
                }
            }
        }
    }

    fun verifyPinOrQr(rawInput: String) {
        val cleaned = rawInput.trim().uppercase()
        if (cleaned.isBlank()) {
            _uiState.update {
                it.copy(pinFeedback = PinValidationResult(false, "Lütfen 6 haneli PIN veya QR kodu girin."))
            }
            return
        }
        viewModelScope.launch {
            val passes = (guestPassesState.value as? StreamState.Success)?.data.orEmpty()
            val matchedPass = passes.firstOrNull { pass ->
                pass.status == PassStatus.ACTIVE.name &&
                    (pass.pinCode == cleaned || pass.qrToken.uppercase() == cleaned)
            }
            if (matchedPass == null) {
                _uiState.update {
                    it.copy(
                        pinFeedback = PinValidationResult(
                            success = false,
                            message = "Geçersiz veya daha önce kullanılmış geçiş kodu: $cleaned"
                        )
                    )
                }
                return@launch
            }
            val result = repository.consumeOrRevokeGuestPass(matchedPass, PassStatus.USED)
            result.onSuccess {
                openBarrierTemporarily(
                    title = "MİSAFİR GEÇİŞİ ONAYLANDI",
                    detail = "${matchedPass.guestName} • Daire ${matchedPass.apartmentUnit} (PIN ${matchedPass.pinCode})"
                )
                _uiState.update {
                    it.copy(
                        pinFeedback = PinValidationResult(
                            success = true,
                            message = "${matchedPass.guestName} (Daire ${matchedPass.apartmentUnit}) için kapı açıldı."
                        ),
                        actionMessage = "PIN/QR doğrulandı, kapı açıldı."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        pinFeedback = PinValidationResult(
                            success = false,
                            message = "Doğrulama kaydedilemedi: ${err.localizedMessage ?: "Hata"}"
                        )
                    )
                }
            }
        }
    }

    fun respondToGateRequest(request: GateRequest, decision: RequestStatus, note: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val result = repository.respondToGateRequest(request, decision, note)
            result.onSuccess {
                if (decision == RequestStatus.APPROVED) {
                    openBarrierTemporarily(
                        title = "SAKİN ONAYI • KAPI AÇILDI",
                        detail = "Daire ${request.apartmentUnit} girişe izin verdi"
                    )
                }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        actionMessage = "Daire ${request.apartmentUnit}: ${decision.labelTr}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        actionMessage = "İşlem başarısız: ${err.localizedMessage ?: "Hata"}"
                    )
                }
            }
        }
    }

    fun createGuestPass(guestName: String, apartmentUnit: String, passType: PassType, validHours: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val result = repository.createGuestPass(guestName, apartmentUnit, passType, validHours)
            result.onSuccess { pass ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        latestCreatedPass = pass,
                        actionMessage = "Misafir PIN kodu oluşturuldu: ${pass.pinCode}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        actionMessage = "Geçiş oluşturulamadı: ${err.localizedMessage ?: "Hata"}"
                    )
                }
            }
        }
    }

    fun revokeGuestPass(pass: GuestPass) {
        viewModelScope.launch {
            val result = repository.consumeOrRevokeGuestPass(pass, PassStatus.REVOKED)
            result.onSuccess {
                _uiState.update { it.copy(actionMessage = "Geçiş kodu iptal edildi.") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(actionMessage = "İptal başarısız: ${err.localizedMessage ?: "Hata"}")
                }
            }
        }
    }

    fun addApartment(unitLabel: String, residentName: String, blockName: String, contactLabel: String) {
        viewModelScope.launch {
            val result = repository.addApartment(unitLabel, residentName, blockName, contactLabel)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        selectedTargetUnit = unitLabel.trim().uppercase(),
                        actionMessage = "Daire ${unitLabel.trim().uppercase()} kaydedildi."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(actionMessage = "Daire eklenemedi: ${err.localizedMessage ?: "Hata"}")
                }
            }
        }
    }

    fun deleteApartment(apartmentId: String) {
        viewModelScope.launch {
            repository.deleteApartment(apartmentId)
                .onSuccess { _uiState.update { it.copy(actionMessage = "Daire kaydı silindi.") } }
                .onFailure { err ->
                    _uiState.update { it.copy(actionMessage = err.localizedMessage ?: "Silinemedi.") }
                }
        }
    }

    fun addVehiclePlate(plateNumber: String, apartmentUnit: String, vehicleLabel: String) {
        viewModelScope.launch {
            val result = repository.addVehiclePlate(plateNumber, apartmentUnit, vehicleLabel, true)
            result.onSuccess {
                _uiState.update { it.copy(actionMessage = "Araç plakası kaydedildi.") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(actionMessage = "Plaka eklenemedi: ${err.localizedMessage ?: "Hata"}")
                }
            }
        }
    }

    fun togglePlateAutoOpen(plate: VehiclePlate) {
        viewModelScope.launch {
            repository.togglePlateAutoOpen(plate.id, !plate.autoOpen)
                .onFailure { err ->
                    _uiState.update { it.copy(actionMessage = err.localizedMessage ?: "Güncellenemedi.") }
                }
        }
    }

    fun deleteVehiclePlate(plateId: String) {
        viewModelScope.launch {
            repository.deleteVehiclePlate(plateId)
                .onSuccess { _uiState.update { it.copy(actionMessage = "Plaka silindi.") } }
                .onFailure { err ->
                    _uiState.update { it.copy(actionMessage = err.localizedMessage ?: "Silinemedi.") }
                }
        }
    }

    fun seedStarterSiteConfig() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            repository.seedStarterSiteConfig()
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            actionMessage = "Örnek 3 daire ve 2 araç plakası site rehberine eklendi."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            actionMessage = "Kurulum hatası: ${err.localizedMessage ?: "Hata"}"
                        )
                    }
                }
        }
    }

    fun generateSecurityBriefing() {
        viewModelScope.launch {
            _uiState.update { it.copy(aiBriefingState = AiBriefingUiState.Loading) }
            try {
                val logs = (entryLogsState.value as? StreamState.Success)?.data.orEmpty()
                val requests = (gateRequestsState.value as? StreamState.Success)?.data.orEmpty()
                val plates = (vehiclePlatesState.value as? StreamState.Success)?.data.orEmpty()
                val apartments = (apartmentsState.value as? StreamState.Success)?.data.orEmpty()

                var finalText = ""
                aiRepository.streamSecurityBriefing(
                    logs = logs,
                    pendingRequests = requests,
                    registeredPlateCount = plates.size,
                    apartmentCount = apartments.size
                ).collect { accumulated ->
                    finalText = accumulated
                    _uiState.update { it.copy(aiBriefingState = AiBriefingUiState.Streaming(accumulated)) }
                }
                if (finalText.isNotBlank()) {
                    _uiState.update { it.copy(aiBriefingState = AiBriefingUiState.Success(finalText)) }
                } else {
                    _uiState.update {
                        it.copy(aiBriefingState = AiBriefingUiState.Error("Özet oluşturulamadı."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Briefing timed out", e)
                _uiState.update {
                    it.copy(
                        aiBriefingState = AiBriefingUiState.Error(
                            "Güvenlik özeti zaman aşımına uğradı. Lütfen tekrar deneyin."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Briefing failed", e)
                _uiState.update {
                    it.copy(
                        aiBriefingState = AiBriefingUiState.Error(
                            e.localizedMessage ?: "Yapay zeka güvenlik özeti alınamadı."
                        )
                    )
                }
            }
        }
    }
}
