package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class SiteAccessRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Firestore erişimi için Google ile giriş yapılmalıdır.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeUserCollection(
        collectionName: String,
        orderByField: String = "createdAt",
        direction: Query.Direction = Query.Direction.DESCENDING
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .orderBy(orderByField, direction)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeApartments(): Flow<List<Apartment>> =
        observeUserCollection("apartments", "unitLabel", Query.Direction.ASCENDING)

    fun observeVehiclePlates(): Flow<List<VehiclePlate>> =
        observeUserCollection("vehicle_plates", "createdAt", Query.Direction.DESCENDING)

    fun observeGateRequests(): Flow<List<GateRequest>> =
        observeUserCollection("gate_requests", "createdAt", Query.Direction.DESCENDING)

    fun observeGuestPasses(): Flow<List<GuestPass>> =
        observeUserCollection("guest_passes", "createdAt", Query.Direction.DESCENDING)

    fun observeEntryLogs(): Flow<List<EntryLog>> =
        observeUserCollection("entry_logs", "createdAt", Query.Direction.DESCENDING)

    suspend fun addApartment(
        unitLabel: String,
        residentName: String,
        blockName: String,
        contactLabel: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/apartments"
        return try {
            val uid = requireUserId()
            val cleanUnit = unitLabel.trim().uppercase().take(20)
            val cleanName = residentName.trim().take(60)
            val cleanBlock = blockName.trim().ifBlank { "A Blok" }.take(20)
            val cleanContact = contactLabel.trim().take(40)
            require(cleanUnit.isNotBlank()) { "Daire numarası boş olamaz." }
            require(cleanName.isNotBlank()) { "Sakin adı boş olamaz." }

            val docRef = userRoot(uid).collection("apartments").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "unitLabel" to cleanUnit,
                "residentName" to cleanName,
                "blockName" to cleanBlock,
                "contactLabel" to cleanContact,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteApartment(apartmentId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/apartments/$apartmentId"
        return try {
            val uid = requireUserId()
            require(apartmentId.isNotBlank()) { "Geçersiz daire kimliği." }
            val docRef = userRoot(uid).collection("apartments").document(apartmentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addVehiclePlate(
        plateNumber: String,
        apartmentUnit: String,
        vehicleLabel: String,
        autoOpen: Boolean = true
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/vehicle_plates"
        return try {
            val uid = requireUserId()
            val normalized = normalizePlate(plateNumber)
            val cleanUnit = apartmentUnit.trim().uppercase().take(20)
            val cleanVehicle = vehicleLabel.trim().ifBlank { "Sakin Aracı" }.take(60)
            require(normalized.length in 3..20) { "Plaka en az 3 karakter olmalıdır (örn. 34ABC123)." }
            require(cleanUnit.isNotBlank()) { "Bağlı daire numarası boş olamaz." }

            val docRef = userRoot(uid).collection("vehicle_plates").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "plateNumber" to normalized,
                "apartmentUnit" to cleanUnit,
                "vehicleLabel" to cleanVehicle,
                "autoOpen" to autoOpen,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePlateAutoOpen(plateId: String, autoOpen: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/vehicle_plates/$plateId"
        return try {
            val uid = requireUserId()
            require(plateId.isNotBlank()) { "Geçersiz plaka kimliği." }
            val docRef = userRoot(uid).collection("vehicle_plates").document(plateId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "autoOpen" to autoOpen,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVehiclePlate(plateId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/vehicle_plates/$plateId"
        return try {
            val uid = requireUserId()
            require(plateId.isNotBlank()) { "Geçersiz plaka kimliği." }
            val docRef = userRoot(uid).collection("vehicle_plates").document(plateId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createGateRequest(
        apartmentUnit: String,
        category: VisitorCategory,
        aiSummary: String,
        detectedPlate: String?,
        courierNote: String?,
        riskLevel: RiskLevel
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/gate_requests"
        return try {
            val uid = requireUserId()
            val cleanUnit = apartmentUnit.trim().uppercase().ifBlank { "A-12" }.take(20)
            val cleanSummary = aiSummary.trim().ifBlank { "Girişte yeni ziyaretçi tespit edildi." }.take(500)
            val cleanPlate = detectedPlate?.let { normalizePlate(it) }?.takeIf { it.isNotBlank() }
            val cleanCourier = courierNote?.trim()?.take(120)?.takeIf { it.isNotBlank() }

            val docRef = userRoot(uid).collection("gate_requests").document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "apartmentUnit" to cleanUnit,
                "visitorCategory" to category.name,
                "aiSummary" to cleanSummary,
                "detectedPlate" to cleanPlate,
                "courierNote" to cleanCourier,
                "riskLevel" to riskLevel.name,
                "status" to RequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun respondToGateRequest(
        request: GateRequest,
        newStatus: RequestStatus,
        residentNote: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/gate_requests/${request.id}"
        return try {
            val uid = requireUserId()
            require(request.id.isNotBlank()) { "Geçersiz talep kimliği." }
            require(newStatus != RequestStatus.PENDING) { "Talep sonlandırılmalıdır." }

            val reqRef = userRoot(uid).collection("gate_requests").document(request.id)
            docPath = reqRef.path
            val updateMap = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            residentNote?.trim()?.take(200)?.takeIf { it.isNotBlank() }?.let {
                updateMap["residentNote"] = it
            }
            reqRef.update(updateMap).await()

            val eventType = when (newStatus) {
                RequestStatus.APPROVED -> EntryEventType.RESIDENT_APPROVED
                RequestStatus.DROP_AT_DOOR -> EntryEventType.DROP_AT_DOOR
                RequestStatus.DENIED -> EntryEventType.DENIED
                RequestStatus.PENDING -> EntryEventType.RESIDENT_APPROVED
            }
            val noteSuffix = residentNote?.takeIf { it.isNotBlank() }?.let { " — Not: $it" } ?: ""
            addEntryLog(
                eventType = eventType,
                apartmentUnit = request.apartmentUnit,
                summary = "${newStatus.labelTr}: ${request.aiSummary}$noteSuffix",
                plateOrCode = request.detectedPlate,
                riskLevel = RiskLevel.fromRaw(request.riskLevel)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createGuestPass(
        guestName: String,
        apartmentUnit: String,
        passType: PassType,
        validHours: Int
    ): Result<GuestPass> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/guest_passes"
        return try {
            val uid = requireUserId()
            val cleanGuest = guestName.trim().take(60)
            val cleanUnit = apartmentUnit.trim().uppercase().take(20)
            require(cleanGuest.isNotBlank()) { "Misafir veya kurye adı boş olamaz." }
            require(cleanUnit.isNotBlank()) { "Daire numarası boş olamaz." }
            val boundedHours = validHours.coerceIn(1, 168)
            val pin = Random.nextInt(100000, 1000000).toString()
            val cleanUnitToken = cleanUnit.replace(Regex("[^A-Z0-9]"), "")
            val qrToken = "AKP-$pin-${cleanUnitToken.ifBlank { "SITE" }}-${Random.nextInt(100, 999)}"

            val docRef = userRoot(uid).collection("guest_passes").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "pinCode" to pin,
                "qrToken" to qrToken,
                "guestName" to cleanGuest,
                "apartmentUnit" to cleanUnit,
                "passType" to passType.name,
                "validHours" to boundedHours,
                "status" to PassStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                GuestPass(
                    id = docRef.id,
                    userId = uid,
                    pinCode = pin,
                    qrToken = qrToken,
                    guestName = cleanGuest,
                    apartmentUnit = cleanUnit,
                    passType = passType.name,
                    validHours = boundedHours.toLong(),
                    status = PassStatus.ACTIVE.name
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun consumeOrRevokeGuestPass(
        pass: GuestPass,
        targetStatus: PassStatus
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/guest_passes/${pass.id}"
        return try {
            val uid = requireUserId()
            require(pass.id.isNotBlank()) { "Geçersiz geçiş kimliği." }
            val docRef = userRoot(uid).collection("guest_passes").document(pass.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to targetStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (targetStatus == PassStatus.USED) {
                addEntryLog(
                    eventType = EntryEventType.PIN_PASS,
                    apartmentUnit = pass.apartmentUnit,
                    summary = "${PassType.fromRaw(pass.passType).labelTr} geçişi doğrulandı: ${pass.guestName} (PIN ${pass.pinCode})",
                    plateOrCode = pass.pinCode,
                    riskLevel = RiskLevel.LOW
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addEntryLog(
        eventType: EntryEventType,
        apartmentUnit: String,
        summary: String,
        plateOrCode: String? = null,
        riskLevel: RiskLevel = RiskLevel.LOW
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/entry_logs"
        return try {
            val uid = requireUserId()
            val cleanUnit = apartmentUnit.trim().uppercase().ifBlank { "ANA KAPI" }.take(20)
            val cleanSummary = summary.trim().take(500)
            val cleanCode = plateOrCode?.trim()?.take(30)?.takeIf { it.isNotBlank() }

            val docRef = userRoot(uid).collection("entry_logs").document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "eventType" to eventType.name,
                "apartmentUnit" to cleanUnit,
                "summary" to cleanSummary,
                "plateOrCode" to cleanCode,
                "riskLevel" to riskLevel.name,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterSiteConfig(): Result<Unit> {
        return try {
            addApartment("A-12", "Ahmet Yılmaz", "A Blok", "İnterkom 12").getOrThrow()
            addApartment("B-04", "Zeynep Demir", "B Blok", "İnterkom 24").getOrThrow()
            addApartment("C-08", "Murat Kaya", "C Blok", "İnterkom 38").getOrThrow()
            addVehiclePlate("34AKP012", "A-12", "Siyah Elektrikli SUV", true).getOrThrow()
            addVehiclePlate("34BKT404", "B-04", "Beyaz Sedan", true).getOrThrow()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
