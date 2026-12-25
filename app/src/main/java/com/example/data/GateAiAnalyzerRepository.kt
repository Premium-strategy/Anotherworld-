package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val AI_TAG = "GateAiAnalyzerRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GateAiAnalyzerRepository {

    private val frameAnalysisSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = listOf("VISITOR", "COURIER", "VEHICLE", "SUSPICIOUS"),
                description = "Görüntüdeki ana unsur kategorisi"
            ),
            "detectedPlate" to Schema.string(
                description = "Araç plakası görünüyorsa boşluksuz büyük harf plaka (örn 34ABC123), yoksa boş metin",
                nullable = true
            ),
            "personCount" to Schema.integer(
                description = "Görüntüde tespit edilen kişi sayısı"
            ),
            "courierOrContext" to Schema.string(
                description = "Kargo firması, paket, araç tipi veya ziyaret bağlamı",
                nullable = true
            ),
            "riskLevel" to Schema.enumeration(
                values = listOf("LOW", "MEDIUM", "HIGH"),
                description = "Güvenlik risk derecesi"
            ),
            "summaryTr" to Schema.string(
                description = "Daire sakinine ve yönetime gösterilecek net, kısa Türkçe özet (en fazla 2 cümle)"
            ),
            "recommendedAction" to Schema.string(
                description = "Önerilen güvenlik veya kapı aksiyonu (Türkçe, kısa)"
            )
        ),
        optionalProperties = listOf("detectedPlate", "courierOrContext")
    )

    private fun visionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = frameAnalysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textBriefingConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryVisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = visionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackVisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = visionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryBriefingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = textBriefingConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackBriefingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = textBriefingConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun downscaleForVision(source: Bitmap, maxDimension: Int = 1024): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDimension) return source
        val scale = maxDimension.toFloat() / largest.toFloat()
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    suspend fun analyzeGateFrame(
        bitmap: Bitmap,
        registeredPlates: List<VehiclePlate>
    ): AiFrameAnalysis {
        val scaledBitmap = downscaleForVision(bitmap)
        val prompt = content {
            image(scaledBitmap)
            text(
                """
                Sen bir modern konut sitesi girişindeki yapay zeka güvenlik kamerası analiz motorusun (Akıllı Spor TV).
                Bu görüntüyü incele:
                1) Eğer bir araç ve okunabilir plaka varsa category=VEHICLE yap ve plakayı boşluksuz büyük harfle detectedPlate alanına yaz (örnek: 34ABC123).
                2) Eğer kargo/kurye/paket taşıyan biri varsa category=COURIER yap ve kargo bağlamını courierOrContext alanına yaz.
                3) Eğer sıradan yaya misafir/ziyaretçi varsa category=VISITOR yap.
                4) Eğer gece karanlıkta yüzünü gizleme, zorlama, bariyeri aşmaya çalışma veya şüpheli davranış görünüyorsa category=SUSPICIOUS ve riskLevel=HIGH yap.
                5) Tüm metinleri (summaryTr, recommendedAction, courierOrContext) doğal, kısa ve profesyonel Türkçe yaz.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryVisionModel, fallbackVisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Yapay zeka boş analiz yanıtı döndürdü.")
        }

        val json = JSONObject(jsonText)
        val category = VisitorCategory.fromRaw(json.optString("category", "VISITOR"))
        val rawPlate = json.optString("detectedPlate", "").trim()
        val normalizedPlate = rawPlate.takeIf { it.isNotBlank() && it.lowercase() != "null" }
            ?.let { normalizePlate(it) }
            ?.takeIf { it.length >= 3 }
        val personCount = json.optInt("personCount", 0).coerceAtLeast(0)
        val courierContext = json.optString("courierOrContext", "").trim()
            .takeIf { it.isNotBlank() && it.lowercase() != "null" }
        val riskLevel = RiskLevel.fromRaw(json.optString("riskLevel", "LOW"))
        val summaryTr = json.optString("summaryTr", "Girişte yeni hareket algılandı.").trim()
            .ifBlank { "Girişte yeni hareket algılandı." }
        val recommendedAction = json.optString(
            "recommendedAction",
            "Daire sakininden onay alın."
        ).trim()

        val matched = normalizedPlate?.let { plate ->
            registeredPlates.firstOrNull { normalizePlate(it.plateNumber) == plate && it.autoOpen }
        }

        return AiFrameAnalysis(
            category = category,
            detectedPlate = normalizedPlate,
            personCount = personCount,
            courierOrContext = courierContext,
            riskLevel = riskLevel,
            summaryTr = summaryTr,
            recommendedAction = recommendedAction,
            matchedPlate = matched
        )
    }

    fun streamSecurityBriefing(
        logs: List<EntryLog>,
        pendingRequests: List<GateRequest>,
        registeredPlateCount: Int,
        apartmentCount: Int
    ): Flow<String> = flow {
        val recentLines = logs.take(20).joinToString("\n") { log ->
            "- [${log.eventType} | Risk:${log.riskLevel}] Daire ${log.apartmentUnit}: ${log.summary} (${log.plateOrCode ?: "-"})"
        }.ifBlank { "- Henüz giriş-çıkış kaydı bulunmuyor." }

        val pendingLines = pendingRequests.filter { it.status == RequestStatus.PENDING.name }
            .joinToString("\n") { req ->
                "- Bekleyen: Daire ${req.apartmentUnit}, ${req.visitorCategory}, Risk:${req.riskLevel} — ${req.aiSummary}"
            }.ifBlank { "- Şu an bekleyen kapı talebi yok." }

        val prompt = """
            Sen Akıllı Spor TV site yönetim sisteminin yapay zeka güvenlik direktörüsün.
            Aşağıdaki güncel site verilerine dayanarak site yöneticisi ve sakinler için kısa, net, maddeli bir Türkçe Güvenlik Özeti yaz (en fazla 160 kelime).
            Format:
            • Genel Güvenlik Durumu (1 cümle)
            • Öne Çıkan Hareketler (2-3 kısa madde)
            • Şüpheli Durum / Öneri (1-2 kısa madde)

            Kayıtlı Daire: $apartmentCount | Kayıtlı Plaka: $registeredPlateCount
            Bekleyen Kapı Talepleri:
            $pendingLines

            Son Giriş-Çıkış Kayıtları:
            $recentLines
        """.trimIndent()

        var streamedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val acc = StringBuilder()
                primaryBriefingModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        streamedAny = true
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
            if (streamedAny) return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (streamedAny) throw e
            Log.w(AI_TAG, "Briefing primary timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (streamedAny || !isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Briefing primary transient error; falling back", e)
        }

        withTimeout(FALLBACK_TIMEOUT_MS) {
            val acc = StringBuilder()
            fallbackBriefingModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    streamedAny = true
                    acc.append(delta)
                    emit(acc.toString())
                }
            }
        }
        if (!streamedAny) {
            throw IllegalStateException("Yapay zeka güvenlik özeti boş döndü.")
        }
    }
}
