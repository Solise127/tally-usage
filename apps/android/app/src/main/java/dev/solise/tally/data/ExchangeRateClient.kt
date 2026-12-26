package dev.solise.tally.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Exact Android port of `packages/dashboard/src/lib/currency.ts` cloud FX calibration.
 * Fetches live USD -> CNY exchange rate from the same keyless public endpoint
 * (`https://open.er-api.com/v6/latest/USD`) with 12-hour freshness caching.
 */
class ExchangeRateClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    data class FetchedRate(
        val rate: Double,
        val updatedAtIso: String,
    )

    suspend fun fetchUsdToCny(): Result<FetchedRate> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(EXCHANGE_RATE_ENDPOINT)
                .header("Accept", "application/json")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val rates = root["rates"]?.jsonObject ?: error("缺少 rates 字段")
                val cny = rates["CNY"]?.jsonPrimitive?.doubleOrNull
                    ?.takeIf { it.isFinite() && it > 0.0 }
                    ?: error("缺少有效的 CNY 汇率")
                FetchedRate(
                    rate = cny,
                    updatedAtIso = Instant.now().toString(),
                )
            }
        }
    }

    companion object {
        const val EXCHANGE_RATE_ENDPOINT = "https://open.er-api.com/v6/latest/USD"
        const val DEFAULT_USD_CNY_RATE = 7.0
        const val EXCHANGE_RATE_MAX_AGE_MS = 12L * 60L * 60L * 1000L

        fun isFresh(updatedAtIso: String?, nowMs: Long = System.currentTimeMillis()): Boolean {
            if (updatedAtIso.isNullOrBlank()) return false
            val updatedMs = runCatching { Instant.parse(updatedAtIso).toEpochMilli() }.getOrNull() ?: return false
            return nowMs - updatedMs < EXCHANGE_RATE_MAX_AGE_MS
        }
    }
}
