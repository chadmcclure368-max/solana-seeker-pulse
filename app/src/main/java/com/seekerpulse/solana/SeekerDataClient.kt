package com.seekerpulse.solana

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class SeekerToken(
    val id: String,
    val symbol: String,
    val name: String,
    val priceUsd: Double,
    val marketCapUsd: Double,
    val volume24hUsd: Double,
    val change24hPct: Double,
    val change7dPct: Double,
    val sparkline: List<Double>,
)

data class SeekerDexPool(
    val address: String,
    val name: String,
    val dexId: String,
    val priceUsd: Double,
    val reserveUsd: Double,
    val volume24hUsd: Double,
    val change24hPct: Double,
    val buySharePct: Int,
)

data class MarketSnapshot(
    val tokens: List<SeekerToken>,
    val pools: List<SeekerDexPool>,
    val solanaSlot: Long?,
    val viaProxy: Boolean,
    val sourceLabel: String,
)

object SeekerDataClient {
    private val STABLES = setOf("USDT", "USDC", "USD1", "USDS", "FDUSD", "PYUSD", "DAI")
    private val NSFW = Regex("penis|p=nis|porn|fuck|nigg|shit|cum|cock|dick", RegexOption.IGNORE_CASE)

    fun gradePoolDepth(reserveUsd: Double): String = when {
        reserveUsd >= 500_000.0 -> "Deep Pool"
        reserveUsd >= 75_000.0 -> "Moderate Depth"
        else -> "Thin — Small Clips"
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 9000): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SeekerPulse-Android/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun rpcPost(rpcUrl: String, method: String, paramsJson: String = "[]"): JSONObject {
        val conn = (URL(rpcUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            OutputStreamWriter(conn.outputStream).use {
                it.write("""{"jsonrpc":"2.0","id":1,"method":"$method","params":$paramsJson}""")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            return JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseMarkets(jsonArray: JSONArray): List<SeekerToken> {
        val out = mutableListOf<SeekerToken>()
        for (i in 0 until jsonArray.length()) {
            val o = jsonArray.optJSONObject(i) ?: continue
            val symbol = o.optString("symbol", "").uppercase()
            if (symbol.isBlank() || symbol in STABLES) continue
            val sparkArr = o.optJSONObject("sparkline_in_7d")?.optJSONArray("price")
            val spark = mutableListOf<Double>()
            if (sparkArr != null) {
                for (k in 0 until sparkArr.length()) {
                    val v = sparkArr.optDouble(k, Double.NaN)
                    if (v.isFinite() && v > 0) spark.add(v)
                }
            }
            val price = o.optDouble("current_price", 0.0)
            if (price <= 0.0) continue
            out.add(
                SeekerToken(
                    id = o.optString("id", symbol.lowercase()),
                    symbol = symbol,
                    name = o.optString("name", symbol),
                    priceUsd = price,
                    marketCapUsd = o.optDouble("market_cap", 0.0),
                    volume24hUsd = o.optDouble("total_volume", 0.0),
                    change24hPct = o.optDouble("price_change_percentage_24h_in_currency", o.optDouble("price_change_percentage_24h", 0.0)),
                    change7dPct = o.optDouble("price_change_percentage_7d_in_currency", 0.0),
                    sparkline = spark,
                )
            )
        }
        return out
    }

    private fun parsePools(root: JSONObject): List<SeekerDexPool> {
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = mutableListOf<SeekerDexPool>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val a = item.optJSONObject("attributes") ?: continue
            val name = a.optString("name", "TOKEN / SOL")
            if (NSFW.containsMatchIn(name)) continue
            val dex = item.optJSONObject("relationships")?.optJSONObject("dex")?.optJSONObject("data")?.optString("id", "raydium") ?: "raydium"
            val vol = a.optJSONObject("volume_usd")?.optDouble("h24", 0.0) ?: 0.0
            val chg = a.optJSONObject("price_change_percentage")?.optDouble("h24", 0.0) ?: 0.0
            val h24Tx = a.optJSONObject("transactions")?.optJSONObject("h24")
            val buys = h24Tx?.optInt("buys", 50) ?: 50
            val sells = h24Tx?.optInt("sells", 50) ?: 50
            val total = (buys + sells).coerceAtLeast(1)
            out.add(
                SeekerDexPool(
                    address = a.optString("address", ""),
                    name = name,
                    dexId = dex,
                    priceUsd = a.optDouble("base_token_price_usd", 0.0),
                    reserveUsd = a.optDouble("reserve_in_usd", 0.0),
                    volume24hUsd = vol,
                    change24hPct = chg,
                    buySharePct = ((buys * 100.0) / total).toInt().coerceIn(0, 100),
                )
            )
        }
        return out.take(14)
    }

    suspend fun fetchLiveSnapshot(proxyBaseUrl: String, rpcUrl: String): MarketSnapshot = withContext(Dispatchers.IO) {
        val cleanProxy = proxyBaseUrl.trim().trimEnd('/')
        var viaProxy = false
        var tokens = emptyList<SeekerToken>()
        var pools = emptyList<SeekerDexPool>()

        // 1. Primary path: Backend CoinGecko Proxy (zero API keys bundled in APK!)
        if (cleanProxy.startsWith("http")) {
            runCatching {
                val mRaw = httpGet("$cleanProxy/api/solana/markets", timeoutMs = 4500)
                val parsed = parseMarkets(JSONArray(mRaw))
                if (parsed.isNotEmpty()) {
                    tokens = parsed
                    viaProxy = true
                }
            }
            runCatching {
                val pRaw = httpGet("$cleanProxy/api/solana/pools", timeoutMs = 4500)
                val parsed = parsePools(JSONObject(pRaw))
                if (parsed.isNotEmpty()) {
                    pools = parsed
                    viaProxy = true
                }
            }
        }

        // 2. Standalone device fallback: Public CoinGecko API (when running APK away from local dev proxy)
        if (tokens.isEmpty()) {
            runCatching {
                val raw = httpGet(
                    "https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&category=solana-ecosystem&order=volume_desc&per_page=25&page=1&sparkline=true&price_change_percentage=24h,7d",
                    timeoutMs = 10_000,
                )
                tokens = parseMarkets(JSONArray(raw))
            }
        }
        if (pools.isEmpty()) {
            runCatching {
                val raw = httpGet(
                    "https://api.geckoterminal.com/api/v2/networks/solana/trending_pools?page=1&include=dex",
                    timeoutMs = 10_000,
                )
                pools = parsePools(JSONObject(raw))
            }
        }

        val slot = runCatching {
            rpcPost(rpcUrl, "getSlot").optLong("result", 0L).takeIf { it > 0L }
        }.getOrNull()

        MarketSnapshot(
            tokens = tokens,
            pools = pools,
            solanaSlot = slot,
            viaProxy = viaProxy,
            sourceLabel = if (viaProxy) "CoinGecko Backend Proxy" else "CoinGecko Public API",
        )
    }

    suspend fun fetchSolBalance(pubkeyBase58: String, rpcUrl: String): Double? = withContext(Dispatchers.IO) {
        runCatching {
            val res = rpcPost(rpcUrl, "getBalance", """["$pubkeyBase58",{"commitment":"confirmed"}]""")
            val lamports = res.optJSONObject("result")?.optLong("value", -1L) ?: -1L
            if (lamports >= 0L) lamports / 1_000_000_000.0 else null
        }.getOrNull()
    }
}
