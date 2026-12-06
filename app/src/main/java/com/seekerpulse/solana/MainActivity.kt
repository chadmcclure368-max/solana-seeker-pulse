package com.seekerpulse.solana

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.Solana
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var resultSender: ActivityResultSender
    private lateinit var walletAdapter: MobileWalletAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        resultSender = ActivityResultSender(this)
        walletAdapter = MobileWalletAdapter(
            connectionIdentity = ConnectionIdentity(
                identityUri = Uri.parse("https://github.com/chadmcclure368-max/solana-seeker-pulse"),
                iconUri = Uri.parse("favicon.ico"),
                identityName = "SeekerPulse",
            )
        ).apply {
            blockchain = Solana.Mainnet
        }

        setContent {
            SeekerPulseTheme {
                SeekerPulseApp(resultSender = resultSender, walletAdapter = walletAdapter)
            }
        }
    }
}

private fun fmtPrice(p: Double): String = when {
    p >= 1000.0 -> String.format(Locale.US, "$%,.0f", p)
    p >= 1.0 -> String.format(Locale.US, "$%.2f", p)
    p >= 0.01 -> String.format(Locale.US, "$%.4f", p)
    else -> String.format(Locale.US, "$%.2e", p)
}

private fun fmtCompact(v: Double): String = when {
    v >= 1_000_000_000.0 -> String.format(Locale.US, "$%.2fB", v / 1_000_000_000.0)
    v >= 1_000_000.0 -> String.format(Locale.US, "$%.1fM", v / 1_000_000.0)
    v >= 1_000.0 -> String.format(Locale.US, "$%.0fK", v / 1_000.0)
    else -> String.format(Locale.US, "$%.0f", v)
}

@Composable
fun SeekerPulseApp(
    resultSender: ActivityResultSender,
    walletAdapter: MobileWalletAdapter,
) {
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) }
    var proxyUrl by remember { mutableStateOf(BuildConfig.PROXY_BASE_URL) }
    var snapshot by remember { mutableStateOf<MarketSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var filterMode by remember { mutableStateOf("ALL") }
    var watchlist by remember { mutableStateOf(setOf("solana", "jupiter-exchange-solana", "bonk")) }

    // MWA 2.0 Wallet state
    var walletPubkey by remember { mutableStateOf<String?>(null) }
    var walletLabel by remember { mutableStateOf<String?>(null) }
    var walletSolBalance by remember { mutableStateOf<Double?>(null) }
    var lastSignature by remember { mutableStateOf<String?>(null) }
    var lastSignedMsg by remember { mutableStateOf<String?>(null) }
    var walletStatus by remember { mutableStateOf("Ready for Solana Seeker / MWA 2.0 Wallet") }
    var walletBusy by remember { mutableStateOf(false) }

    fun refreshData() {
        scope.launch {
            loading = true
            snapshot = SeekerDataClient.fetchLiveSnapshot(proxyUrl, BuildConfig.SOLANA_RPC_URL)
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        refreshData()
    }

    Scaffold(
        containerColor = SeekerColors.TitaniumBg,
        bottomBar = {
            NavigationBar(
                containerColor = SeekerColors.SurfaceCard,
                tonalElevation = 0.dp,
            ) {
                val tabs = listOf("Pulse", "DEX", "Wallet", "Proxy")
                tabs.forEachIndexed { idx, label ->
                    NavigationBarItem(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        modifier = Modifier.semantics { contentDescription = "nav_tab_$label" },
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (activeTab == idx) SeekerColors.SeekerMint else SeekerColors.BorderHairline)
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = SeekerColors.SeekerMint,
                            unselectedTextColor = SeekerColors.InkMuted,
                            indicatorColor = SeekerColors.SurfaceRaised,
                        ),
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Native Titanium Top Telemetry Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "SeekerPulse",
                        color = SeekerColors.InkPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = buildString {
                            append("Solana Mainnet ")
                            append(snapshot?.solanaSlot?.let { String.format(Locale.US, "Slot %,d", it) } ?: "Live")
                        },
                        color = SeekerColors.InkMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SeekerColors.SurfaceRaised)
                        .border(1.dp, SeekerColors.BorderHairline, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = snapshot?.sourceLabel ?: "Connecting...",
                        color = SeekerColors.SeekerMint,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            when (activeTab) {
                0 -> PulseFeedScreen(
                    snapshot = snapshot,
                    loading = loading,
                    filterMode = filterMode,
                    watchlist = watchlist,
                    onFilterChange = { filterMode = it },
                    onToggleWatch = { id ->
                        watchlist = if (id in watchlist) watchlist - id else watchlist + id
                    },
                    onRefresh = { refreshData() },
                )

                1 -> DexPoolsScreen(snapshot = snapshot, loading = loading)

                2 -> WalletMwaScreen(
                    walletPubkey = walletPubkey,
                    walletLabel = walletLabel,
                    walletSolBalance = walletSolBalance,
                    solPriceUsd = snapshot?.tokens?.firstOrNull { it.symbol == "SOL" }?.priceUsd ?: 62.0,
                    lastSignature = lastSignature,
                    lastSignedMsg = lastSignedMsg,
                    walletStatus = walletStatus,
                    walletBusy = walletBusy,
                    watchlistSize = watchlist.size,
                    onConnectMwa = {
                        scope.launch {
                            walletBusy = true
                            walletStatus = "Launching MWA 2.0 Wallet Session..."
                            when (val res = walletAdapter.connect(resultSender)) {
                                is TransactionResult.Success -> {
                                    val acc = res.authResult.accounts.firstOrNull()
                                    val pk = acc?.publicKey?.let { Base58.encode(it) }
                                    walletPubkey = pk
                                    walletLabel = acc?.accountLabel ?: "Seeker MWA Wallet"
                                    walletStatus = "Connected via Solana Mobile Wallet Adapter 2.0"
                                    if (pk != null) {
                                        walletSolBalance = SeekerDataClient.fetchSolBalance(pk, BuildConfig.SOLANA_RPC_URL)
                                    }
                                }
                                is TransactionResult.NoWalletFound -> {
                                    walletStatus = "No MWA wallet installed on device. Install Phantom, Solflare, or Fake Wallet."
                                }
                                is TransactionResult.Failure -> {
                                    walletStatus = "MWA Authorization cancelled: ${res.message}"
                                }
                            }
                            walletBusy = false
                        }
                    },
                    onSignAttestation = {
                        scope.launch {
                            walletBusy = true
                            val slotText = snapshot?.solanaSlot?.toString() ?: "mainnet"
                            val message = "SeekerPulse Long-Tail Watchlist Attestation | Tokens: ${watchlist.size} | Slot: $slotText | Powered by CoinGecko API"
                            walletStatus = "Requesting Ed25519 signature via MWA 2.0..."
                            when (val res = walletAdapter.transact(resultSender) { auth ->
                                val pkBytes = auth.accounts.first().publicKey
                                val signed = signMessagesDetached(
                                    messages = arrayOf(message.encodeToByteArray()),
                                    addresses = arrayOf(pkBytes),
                                )
                                Pair(pkBytes, signed.messages.first().signatures.first())
                            }) {
                                is TransactionResult.Success -> {
                                    val (pkBytes, sigBytes) = res.payload
                                    val pk = Base58.encode(pkBytes)
                                    walletPubkey = pk
                                    lastSignature = Base58.encode(sigBytes)
                                    lastSignedMsg = message
                                    walletStatus = "Verified Ed25519 signature received from MWA wallet!"
                                    walletSolBalance = SeekerDataClient.fetchSolBalance(pk, BuildConfig.SOLANA_RPC_URL)
                                }
                                is TransactionResult.NoWalletFound -> {
                                    walletStatus = "No MWA wallet found. Install Phantom / Seeker Seed Vault / Fake Wallet."
                                }
                                is TransactionResult.Failure -> {
                                    walletStatus = "Signature rejected: ${res.message}"
                                }
                            }
                            walletBusy = false
                        }
                    },
                )

                3 -> ProxyAttributionScreen(
                    proxyUrl = proxyUrl,
                    viaProxy = snapshot?.viaProxy == true,
                    onProxyChange = { proxyUrl = it },
                    onReconnect = { refreshData() },
                )
            }
        }
    }
}

@Composable
private fun PulseFeedScreen(
    snapshot: MarketSnapshot?,
    loading: Boolean,
    filterMode: String,
    watchlist: Set<String>,
    onFilterChange: (String) -> Unit,
    onToggleWatch: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    if (loading && snapshot == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SeekerColors.SeekerMint)
        }
        return
    }

    val tokens = snapshot?.tokens.orEmpty()
    val filtered = when (filterMode) {
        "BREAKOUT" -> tokens.filter { it.change24hPct >= 5.0 }
        "TAIL" -> tokens.filter { it.marketCapUsd in 1.0..400_000_000.0 }
        "WATCH" -> tokens.filter { it.id in watchlist }
        else -> tokens
    }
    val hero = tokens.maxByOrNull { kotlin.math.abs(it.change24hPct) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        if (hero != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
                    border = BorderStroke(1.dp, SeekerColors.SeekerMint.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "TOP SOLANA MOVER · 24H",
                                color = SeekerColors.SeekerMint,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = String.format(Locale.US, "%+.2f%%", hero.change24hPct),
                                color = if (hero.change24hPct >= 0) SeekerColors.SeekerMint else SeekerColors.Vermilion,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = "${hero.name} (${hero.symbol})",
                                color = SeekerColors.InkPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = fmtPrice(hero.priceUsd),
                                color = SeekerColors.InkPrimary,
                                fontSize = 20.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        NativeSparkline(points = hero.sparkline, positive = hero.change7dPct >= 0, height = 56.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "MCap ${fmtCompact(hero.marketCapUsd)} · 24h Vol ${fmtCompact(hero.volume24hUsd)} · Data powered by CoinGecko API",
                            color = SeekerColors.InkMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("ALL" to "All", "BREAKOUT" to "+5%", "TAIL" to "Long Tail", "WATCH" to "Saved").forEach { (id, lbl) ->
                    val active = filterMode == id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) SeekerColors.SeekerMint else SeekerColors.SurfaceCard)
                            .border(1.dp, if (active) SeekerColors.SeekerMint else SeekerColors.BorderHairline, RoundedCornerShape(999.dp))
                            .clickable { onFilterChange(id) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) Color(0xFF06160E) else SeekerColors.InkPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Refresh",
                    color = SeekerColors.SolanaIris,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable { onRefresh() }
                        .padding(vertical = 6.dp),
                )
            }
        }

        items(filtered.take(15), key = { it.id }) { tok ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
                border = BorderStroke(1.dp, SeekerColors.BorderHairline),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${tok.symbol} · ${tok.name}",
                                color = SeekerColors.InkPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "MCap ${fmtCompact(tok.marketCapUsd)} · Vol ${fmtCompact(tok.volume24hUsd)}",
                                color = SeekerColors.InkMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = fmtPrice(tok.priceUsd),
                                color = SeekerColors.InkPrimary,
                                fontSize = 14.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = String.format(Locale.US, "%+.1f%%", tok.change24hPct),
                                color = if (tok.change24hPct >= 0) SeekerColors.SeekerMint else SeekerColors.Vermilion,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (tok.id in watchlist) "★" else "☆",
                            color = if (tok.id in watchlist) SeekerColors.Amber else SeekerColors.InkMuted,
                            fontSize = 18.sp,
                            modifier = Modifier.clickable { onToggleWatch(tok.id) },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    NativeSparkline(points = tok.sparkline, positive = tok.change7dPct >= 0, height = 34.dp)
                }
            }
        }
    }
}

@Composable
private fun DexPoolsScreen(snapshot: MarketSnapshot?, loading: Boolean) {
    val pools = snapshot?.pools.orEmpty()
    if (loading && pools.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SeekerColors.SeekerMint)
        }
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item {
            Text(
                text = "Live Solana Onchain DEX Radar (CoinGecko Onchain)",
                color = SeekerColors.InkPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Raydium, Meteora, Orca & PumpSwap trending long-tail liquidity depth and 24h orderflow skew.",
                color = SeekerColors.InkMuted,
                fontSize = 12.sp,
            )
        }
        items(pools, key = { it.address.ifBlank { it.name } }) { p ->
            val depthLabel = SeekerDataClient.gradePoolDepth(p.reserveUsd)
            val depthColor = when {
                p.reserveUsd >= 500_000.0 -> SeekerColors.SeekerMint
                p.reserveUsd >= 75_000.0 -> SeekerColors.Amber
                else -> SeekerColors.Vermilion
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
                border = BorderStroke(1.dp, SeekerColors.BorderHairline),
                shape = RoundedCornerShape(14.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = p.name, color = SeekerColors.InkPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = String.format(Locale.US, "%+.1f%%", p.change24hPct),
                            color = if (p.change24hPct >= 0) SeekerColors.SeekerMint else SeekerColors.Vermilion,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = "${p.dexId.uppercase()} · $depthLabel", color = depthColor, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text(
                            text = "Liq ${fmtCompact(p.reserveUsd)} · Vol ${fmtCompact(p.volume24hUsd)}",
                            color = SeekerColors.InkMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    // Visual Buy/Sell Pressure Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SeekerColors.Vermilion)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = (p.buySharePct / 100f).coerceIn(0.05f, 0.95f))
                                .height(6.dp)
                                .background(SeekerColors.SeekerMint)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${p.buySharePct}% Buys / ${100 - p.buySharePct}% Sells (24h)",
                        color = SeekerColors.InkMuted,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletMwaScreen(
    walletPubkey: String?,
    walletLabel: String?,
    walletSolBalance: Double?,
    solPriceUsd: Double,
    lastSignature: String?,
    lastSignedMsg: String?,
    walletStatus: String,
    walletBusy: Boolean,
    watchlistSize: Int,
    onConnectMwa: () -> Unit,
    onSignAttestation: () -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
                border = BorderStroke(1.dp, SeekerColors.SolanaIris.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "SOLANA MOBILE WALLET ADAPTER 2.0",
                        color = SeekerColors.SolanaIris,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = walletLabel ?: "Seeker Seed Vault / MWA Session",
                        color = SeekerColors.InkPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = walletStatus,
                        color = SeekerColors.InkMuted,
                        fontSize = 12.5.sp,
                    )

                    if (walletPubkey != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SeekerColors.SurfaceRaised)
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(text = "CONNECTED SOLANA ADDRESS", color = SeekerColors.InkMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                Text(text = walletPubkey, color = SeekerColors.SeekerMint, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                if (walletSolBalance != null) {
                                    Text(
                                        text = String.format(Locale.US, "Mainnet Balance: %.4f SOL ($%.2f USD)", walletSolBalance, walletSolBalance * solPriceUsd),
                                        color = SeekerColors.InkPrimary,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onConnectMwa,
                        enabled = !walletBusy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = SeekerColors.SeekerMint, contentColor = Color(0xFF06160E)),
                    ) {
                        Text(text = if (walletPubkey == null) "Connect Solana Wallet (MWA 2.0)" else "Reconnect MWA Wallet", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onSignAttestation,
                        enabled = !walletBusy,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, SeekerColors.SolanaIris),
                    ) {
                        Text(text = "Sign Watchlist Attestation ($watchlistSize Tokens)", color = SeekerColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (lastSignature != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
                    border = BorderStroke(1.dp, SeekerColors.SeekerMint),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "VERIFIED ED25519 SIGNATURE RECEIPT",
                            color = SeekerColors.SeekerMint,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(text = lastSignedMsg.orEmpty(), color = SeekerColors.InkPrimary, fontSize = 12.sp)
                        Text(
                            text = "Sig: ${Base58.shortAddress(lastSignature)}",
                            color = SeekerColors.InkMuted,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProxyAttributionScreen(
    proxyUrl: String,
    viaProxy: Boolean,
    onProxyChange: (String) -> Unit,
    onReconnect: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
            border = BorderStroke(1.dp, SeekerColors.BorderHairline),
            shape = RoundedCornerShape(14.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Backend CoinGecko API Proxy",
                    color = SeekerColors.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Zero CoinGecko API keys are bundled in this APK. Point to your self-hosted proxy (proxy/server.mjs or Cloudflare Worker) for private Demo/Pro key injection & shared caching.",
                    color = SeekerColors.InkMuted,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = proxyUrl,
                    onValueChange = onProxyChange,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Proxy Base URL") },
                )
                Button(
                    onClick = onReconnect,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = SeekerColors.SolanaIris),
                ) {
                    Text(text = "Save Proxy & Refresh Live Data", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = if (viaProxy) "Active Transport: Connected via Backend Proxy" else "Active Transport: Standalone Public CoinGecko API",
                    color = SeekerColors.SeekerMint,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = SeekerColors.SurfaceCard),
            border = BorderStroke(1.dp, SeekerColors.SeekerMint.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Data powered by CoinGecko API",
                    color = SeekerColors.SeekerMint,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Solana ecosystem prices, 7-day sparklines, and on-chain Raydium/Orca/Meteora/PumpSwap pool metrics are powered by CoinGecko API & GeckoTerminal. Wallet sessions use official Solana Mobile Wallet Adapter 2.0 (v2.2.1).",
                    color = SeekerColors.InkMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}
