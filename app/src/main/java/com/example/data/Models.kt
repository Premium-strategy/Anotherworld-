package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VisitorCategory(val labelTr: String) {
    VISITOR("Ziyaretçi"),
    COURIER("Kargo / Kurye"),
    VEHICLE("Araç"),
    SUSPICIOUS("Şüpheli Durum");

    companion object {
        fun fromRaw(raw: String?): VisitorCategory =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: VISITOR
    }
}

enum class RiskLevel(val labelTr: String) {
    LOW("Düşük Risk"),
    MEDIUM("Orta Risk"),
    HIGH("Yüksek Risk");

    companion object {
        fun fromRaw(raw: String?): RiskLevel =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: LOW
    }
}

enum class RequestStatus(val labelTr: String) {
    PENDING("Onay Bekliyor"),
    APPROVED("Kapı Açıldı"),
    DROP_AT_DOOR("Kapıya Bırak"),
    DENIED("Reddedildi");

    companion object {
        fun fromRaw(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: PENDING
    }
}

enum class PassType(val labelTr: String) {
    GUEST("Misafir"),
    COURIER("Kurye"),
    SERVICE("Teknik Servis");

    companion object {
        fun fromRaw(raw: String?): PassType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: GUEST
    }
}

enum class PassStatus(val labelTr: String) {
    ACTIVE("Aktif"),
    USED("Kullanıldı"),
    REVOKED("İptal Edildi");

    companion object {
        fun fromRaw(raw: String?): PassStatus =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: ACTIVE
    }
}

enum class EntryEventType(val labelTr: String) {
    AUTO_PLATE("Otomatik Plaka"),
    RESIDENT_APPROVED("Sakin Onayı"),
    DROP_AT_DOOR("Kapıya Bırakma"),
    PIN_PASS("PIN / QR Girişi"),
    DENIED("Reddedildi"),
    SUSPICIOUS_ALERT("Şüpheli Uyarı");

    companion object {
        fun fromRaw(raw: String?): EntryEventType =
            entries.firstOrNull { it.name == raw?.uppercase() } ?: RESIDENT_APPROVED
    }
}

@Keep
@IgnoreExtraProperties
data class Apartment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitLabel: String = "",
    val residentName: String = "",
    val blockName: String = "",
    val contactLabel: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VehiclePlate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val plateNumber: String = "",
    val apartmentUnit: String = "",
    val vehicleLabel: String = "",
    val autoOpen: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GateRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val apartmentUnit: String = "",
    val visitorCategory: String = VisitorCategory.VISITOR.name,
    val aiSummary: String = "",
    val detectedPlate: String? = null,
    val courierNote: String? = null,
    val residentNote: String? = null,
    val riskLevel: String = RiskLevel.LOW.name,
    val status: String = RequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GuestPass(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pinCode: String = "",
    val qrToken: String = "",
    val guestName: String = "",
    val apartmentUnit: String = "",
    val passType: String = PassType.GUEST.name,
    val validHours: Long = 6L,
    val status: String = PassStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EntryLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = EntryEventType.RESIDENT_APPROVED.name,
    val apartmentUnit: String = "",
    val summary: String = "",
    val plateOrCode: String? = null,
    val riskLevel: String = RiskLevel.LOW.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AiFrameAnalysis(
    val category: VisitorCategory,
    val detectedPlate: String?,
    val personCount: Int,
    val courierOrContext: String?,
    val riskLevel: RiskLevel,
    val summaryTr: String,
    val recommendedAction: String,
    val matchedPlate: VehiclePlate? = null
)

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

fun normalizePlate(raw: String): String =
    raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(20)
