package com.abdelhak.detective

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val NoirBg = Color(0xFF0C0A08)
private val NoirSurface = Color(0xFF17130F)
private val NoirCard = Color(0xFF1F1913)
private val NoirGold = Color(0xFFD9A441)
private val NoirCrimson = Color(0xFFC9303E)
private val NoirEmerald = Color(0xFF10D98D)
private val NoirCyan = Color(0xFF38BDF8)
private val NoirPurple = Color(0xFFA78BFA)
private val NoirPaper = Color(0xFFE7DAC0)
private val NoirAsh = Color(0xFFB8A994)

private enum class AppScreen { HOME, BRIEFING, GAME }
private enum class HomeTab(val label: String, val iconKey: String) {
    BOARD("الرئيسية", "board"),
    CASES("القضايا", "cases"),
    LAB("المختبر", "lab"),
    SHOP("المتجر", "shop"),
    PROFILE("الملف", "profile")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GameStore.migrateOwnerPinIfNeeded(this)
        GeminiDetectiveEngine.preferredModelOverride = GameStore.getPreferredModel(this)
        GeminiDetectiveEngine.darijaLevel = GameStore.getDarijaLevel(this)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = NoirGold,
                        secondary = NoirCyan,
                        background = NoirBg,
                        surface = NoirSurface,
                        onPrimary = Color(0xFF120E0A),
                        onBackground = Color.White,
                        onSurface = Color.White
                    )
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), color = NoirBg) {
                        DetectiveDzApp()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        GeminiNeuralVoicePlayer.stop()
        super.onDestroy()
    }
}

private fun portraitDrawable(key: String): Int = when (key.lowercase()) {
    "karim" -> R.drawable.suspect_karim
    "salma" -> R.drawable.suspect_salma
    "rachid" -> R.drawable.suspect_rachid
    "nadia" -> R.drawable.suspect_nadia
    "m3" -> R.drawable.suspect_m3
    "m4" -> R.drawable.suspect_m4
    "m5" -> R.drawable.suspect_m5
    "m6" -> R.drawable.suspect_m6
    "m7" -> R.drawable.suspect_m7
    "m8" -> R.drawable.suspect_m8
    "f3" -> R.drawable.suspect_f3
    "f4" -> R.drawable.suspect_f4
    "f5" -> R.drawable.suspect_f5
    "f6" -> R.drawable.suspect_f6
    "f7" -> R.drawable.suspect_f7
    "f8" -> R.drawable.suspect_f8
    else -> R.drawable.suspect_karim
}

@Composable
private fun DetectiveDzApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf(AppScreen.HOME) }
    var homeTab by remember { mutableStateOf(HomeTab.BOARD) }
    var refreshTick by remember { mutableIntStateOf(0) }

    val gems = remember(refreshTick) { GameStore.getGems(ctx) }
    val xp = remember(refreshTick) { GameStore.getXp(ctx) }
    val level = remember(refreshTick) { GameStore.getLevel(ctx) }
    val reputation = remember(refreshTick) { GameStore.getReputation(ctx) }
    val solvedIds = remember(refreshTick) { GameStore.getSolvedIds(ctx) }
    val unlockedRooms = remember(refreshTick) { GameStore.getUnlockedRooms(ctx) }
    val dialect = remember(refreshTick) { GameStore.getDialect(ctx) }
    val customCases = remember(refreshTick) { GameStore.loadCustomCases(ctx) }
    val stats = remember(refreshTick) { GameStore.getStats(ctx) }
    val archiveEntries = remember(refreshTick) { GameStore.loadArchive(ctx) }
    val revealCulprit = remember(refreshTick) { GameStore.isOwnerRevealCulprit(ctx) }
    val freeTest = remember(refreshTick) { GameStore.isFreeTestMode(ctx) }
    val featuredId = remember(refreshTick) { GameStore.getFeaturedCaseId(ctx) }

    val allCases = remember(customCases) { customCases + GameCatalog.STARTER_CASES }
    val featuredCase = remember(allCases, featuredId) {
        allCases.firstOrNull { it.id == featuredId } ?: allCases.first()
    }
    var selectedRole by remember { mutableStateOf(PlayerRole.DETECTIVE) }
    var selectedRoom by remember { mutableStateOf(GameCatalog.ROOMS.first()) }
    var activeCase by remember { mutableStateOf(allCases.first()) }
    var speedMode by remember { mutableStateOf(false) }

    var generatingCase by remember { mutableStateOf(false) }
    var caseGenJob by remember { mutableStateOf<Job?>(null) }

    var showOwnerPinGate by remember { mutableStateOf(false) }
    var showOwnerPanel by remember { mutableStateOf(false) }
    var showLabDialog by remember { mutableStateOf(false) }
    var showOnlineDialog by remember { mutableStateOf(false) }
    var showPoliceCall by remember { mutableStateOf(false) }
    var showMugshotsDialog by remember { mutableStateOf(false) }
    val nextCallWilaya = remember(refreshTick) { GameStore.getNextCallWilaya(ctx) }
    val detectiveName = remember(refreshTick) { GameStore.getDetectiveName(ctx) }
    var titleTaps by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    Box(modifier = Modifier.fillMaxSize()) {
    when (screen) {
        AppScreen.HOME -> CaseboardHomeScreen(
            homeTab = homeTab,
            onTabChange = {
                if (it == HomeTab.LAB) showLabDialog = true else homeTab = it
            },
            gems = gems,
            xp = xp,
            level = level,
            reputation = reputation,
            stats = stats,
            archiveEntries = archiveEntries,
            dialect = dialect,
            selectedRole = selectedRole,
            selectedRoom = selectedRoom,
            unlockedRooms = unlockedRooms,
            solvedIds = solvedIds,
            allCases = allCases,
            featuredCase = featuredCase,
            revealCulprit = revealCulprit,
            freeTest = freeTest,
            generatingCase = generatingCase,
            onTitleTap = {
                val now = System.currentTimeMillis()
                if (now - lastTapMs > 1800) titleTaps = 0
                lastTapMs = now
                titleTaps++
                if (titleTaps >= 5) {
                    titleTaps = 0
                    if (GameStore.isOwnerUnlocked(ctx)) {
                        showOwnerPanel = true
                    } else {
                        showOwnerPinGate = true
                    }
                }
            },
            onOpenOnline = { showOnlineDialog = true },
            onSelectRole = { selectedRole = it },
            onToggleDialect = { d ->
                GameStore.setDialect(ctx, d)
                refreshTick++
            },
            onSelectRoom = { room ->
                if (room.id in unlockedRooms || room.priceGems == 0 || freeTest) {
                    selectedRoom = room
                    if (room.id !in unlockedRooms && freeTest) GameStore.unlockRoom(ctx, room.id)
                    refreshTick++
                } else if (gems >= room.priceGems) {
                    GameStore.addGems(ctx, -room.priceGems)
                    GameStore.unlockRoom(ctx, room.id)
                    selectedRoom = room
                    refreshTick++
                    Toast.makeText(ctx, "تم فتح ${room.name} بنجاح!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(ctx, "تحتاج ${room.priceGems} جوهرة لفتح هذه الغرفة.", Toast.LENGTH_SHORT).show()
                }
            },
            onGenerateAiCase = {
                val cost = if (freeTest) 0 else GameStore.getAiCaseCost(ctx)
                if (gems < cost) {
                    Toast.makeText(ctx, "تحتاج $cost جوهرة لتوليد قائمة قضايا جديدة.", Toast.LENGTH_SHORT).show()
                    return@CaseboardHomeScreen
                }
                generatingCase = true
                caseGenJob = scope.launch {
                    val tag = GameStore.nextBatchTag(ctx)
                    val batch = GeminiDetectiveEngine.generateCaseBatch(GameStore.getGeminiKey(ctx), dialect, 4, tag)
                    if (cost > 0) GameStore.addGems(ctx, -cost)
                    batch.reversed().forEach { GameStore.addCustomCase(ctx, it) }
                    generatingCase = false
                    refreshTick++
                    Toast.makeText(ctx, "تمت إضافة ${batch.size} قضايا جديدة ($tag) إلى القائمة!", Toast.LENGTH_LONG).show()
                }
            },
            onCancelGenerate = {
                caseGenJob?.cancel()
                generatingCase = false
            },
            onOpenCase = { c ->
                activeCase = c
                speedMode = false
                screen = AppScreen.BRIEFING
            },
            onOpenLab = { showLabDialog = true },
            nextWilayaLabel = "${nextCallWilaya.formattedCode} · ${nextCallWilaya.nameAr}",
            onOpenMugshots = { showMugshotsDialog = true },
            onTriggerPoliceCall = {
                GameStore.resetCallSolvedCounter(ctx)
                showPoliceCall = true
            },
            onRefresh = { refreshTick++ }
        )

        AppScreen.BRIEFING -> CaseBriefingScreen(
            crimeCase = activeCase,
            role = selectedRole,
            room = selectedRoom,
            revealCulprit = revealCulprit,
            onBack = { screen = AppScreen.HOME },
            onStartNormal = {
                speedMode = false
                screen = AppScreen.GAME
            },
            onStartSpeed = {
                speedMode = true
                screen = AppScreen.GAME
            }
        )

        AppScreen.GAME -> InterrogationScreen(
            crimeCase = activeCase,
            role = selectedRole,
            room = selectedRoom,
            dialect = dialect,
            speedChallenge = speedMode,
            revealCulprit = revealCulprit,
            freeTest = freeTest,
            onCaseUpdated = { updated -> activeCase = updated },
            onBack = {
                GeminiNeuralVoicePlayer.stop()
                refreshTick++
                screen = AppScreen.HOME
            },
            onFinished = {
                GeminiNeuralVoicePlayer.stop()
                val triggerCall = GameStore.recordSolvedCaseForCall(ctx)
                refreshTick++
                screen = AppScreen.HOME
                if (triggerCall) {
                    showPoliceCall = true
                }
            }
        )
    }

    if (showLabDialog) {
        val labCost = if (freeTest) 0 else GameStore.getLabCost(ctx)
        ForensicsLabDialog(
            crimeCase = featuredCase,
            labCost = labCost,
            onRunAnalysis = { _, clue ->
                if (labCost > 0 && gems < labCost) {
                    Toast.makeText(ctx, "تحتاج $labCost جوهرة للفحص المخبري.", Toast.LENGTH_SHORT).show()
                } else {
                    if (labCost > 0) GameStore.addGems(ctx, -labCost)
                    activeCase = featuredCase.copy(clues = featuredCase.clues + clue)
                    showLabDialog = false
                    refreshTick++
                    Toast.makeText(ctx, "تمت إضافة تقرير المختبر لملف القضية!", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showLabDialog = false }
        )
    }

    if (showOwnerPinGate) {
        OwnerPinGateDialog(
            onDismiss = { showOwnerPinGate = false },
            onUnlocked = {
                showOwnerPinGate = false
                showOwnerPanel = true
            }
        )
    }

    if (showOwnerPanel) {
        OwnerControlPanelDialog(
            onDismiss = { showOwnerPanel = false },
            onDataChanged = { refreshTick++ },
            onTestPoliceCall = {
                showOwnerPanel = false
                refreshTick++
                showPoliceCall = true
            }
        )
    }

    if (showPoliceCall) {
        IncomingPoliceCallDialog(
            wilaya = nextCallWilaya,
            detectiveName = detectiveName,
            dialect = dialect,
            onDecline = {
                showPoliceCall = false
                refreshTick++
            },
            onAcceptCase = { newCase ->
                GameStore.addCustomCase(ctx, newCase)
                GameStore.advanceCallWilaya(ctx)
                activeCase = newCase
                speedMode = false
                showPoliceCall = false
                refreshTick++
                screen = AppScreen.BRIEFING
                Toast.makeText(ctx, "تم استلام ملف ولاية ${nextCallWilaya.nameAr} ✅", Toast.LENGTH_LONG).show()
            }
        )
    }

    if (showMugshotsDialog) {
        MugshotsArchiveDialog(
            mugshots = remember(refreshTick) { GameStore.loadMugshots(ctx) },
            portraitResolver = ::portraitDrawable,
            onDismiss = { showMugshotsDialog = false }
        )
    }

    if (showOnlineDialog) {
        OnlineRoomsLobbyDialog(
            onDismiss = { showOnlineDialog = false }
        )
    }
    }
}

@Composable
private fun CaseboardHomeScreen(
    homeTab: HomeTab,
    onTabChange: (HomeTab) -> Unit,
    gems: Int,
    xp: Int,
    level: Int,
    reputation: Int,
    stats: Triple<Int, Int, Int>,
    archiveEntries: List<ArchiveEntry>,
    dialect: DialectMode,
    selectedRole: PlayerRole,
    selectedRoom: InterrogationRoom,
    unlockedRooms: Set<String>,
    solvedIds: Set<String>,
    allCases: List<CrimeCase>,
    featuredCase: CrimeCase,
    revealCulprit: Boolean,
    freeTest: Boolean,
    generatingCase: Boolean,
    onTitleTap: () -> Unit,
    onOpenOnline: () -> Unit,
    onSelectRole: (PlayerRole) -> Unit,
    onToggleDialect: (DialectMode) -> Unit,
    onSelectRoom: (InterrogationRoom) -> Unit,
    onGenerateAiCase: () -> Unit,
    onCancelGenerate: () -> Unit,
    onOpenCase: (CrimeCase) -> Unit,
    onOpenLab: () -> Unit,
    nextWilayaLabel: String,
    onOpenMugshots: () -> Unit,
    onTriggerPoliceCall: () -> Unit,
    onRefresh: () -> Unit
) {
    val ctx = LocalContext.current
    val aiCost = if (freeTest) 0 else GameStore.getAiCaseCost(ctx)
    val hasKey = GameStore.getGeminiKey(ctx).isNotBlank()

    Box(modifier = Modifier.fillMaxSize().background(NoirBg)) {
        // Real Noir Corkboard & Tungsten Lamp Background
        Image(
            painter = painterResource(R.drawable.thriller_caseboard_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.72f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(0.68f),
                        0.45f to Color.Black.copy(0.18f),
                        1f to Color.Black.copy(0.84f)
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Top Brass Game HUD Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable(onClick = onTitleTap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeveloperLogoMark(size = 34.dp, gold = NoirGold)
                    Column {
                        Text("المحقق DZ", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text("رتبة $level · سمعة $reputation% · ${if (hasKey) "AI متصل" else "أوفلاين"}", color = NoirPaper.copy(0.85f), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E1710))
                            .border(1.dp, NoirGold.copy(0.65f), RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenOnline)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Text("أونلاين", color = NoirGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF261D10))
                            .border(1.dp, NoirGold, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        NoirNavIcon("shop", NoirGold, 14.dp)
                        Text("$gems", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                    }
                }
            }

            // Main Content by Selected Tab
            Box(modifier = Modifier.weight(1f)) {
                when (homeTab) {
                    HomeTab.BOARD -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Caseboard Plaque
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1A140E).copy(0.92f))
                                    .border(1.2.dp, NoirGold.copy(0.8f), RoundedCornerShape(8.dp))
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("لوحة التحقيق", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                Text("اضغط على المسمار لختم أي مشتبه به", color = NoirAsh, fontSize = 9.5.sp)
                            }
                        }

                        // Periodic Police Dispatch Call Button (69 Wilayas)
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF21170E).copy(0.95f))
                                    .border(1.dp, NoirGold.copy(0.75f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onTriggerPoliceCall)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NoirNavIcon("phone", NoirEmerald, 18.dp)
                                    Column {
                                        Text("خط الطوارئ · 69 ولاية", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                                        Text("الاتصال القادم: $nextWilayaLabel", color = NoirPaper.copy(0.85f), fontSize = 10.sp)
                                    }
                                }
                                Text("اتصال عاجل", color = NoirEmerald, fontWeight = FontWeight.ExtraBold, fontSize = 10.5.sp)
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1A1412).copy(0.92f))
                                    .border(1.dp, NoirCrimson.copy(0.55f), RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenMugshots)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("ألبوم القبض (صور المدانين بختم الإدانة)", color = NoirPaper, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("عرض", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                            }
                        }

                        // Real Red-String Interactive Caseboard
                        item {
                            InteractiveRedStringBoard(
                                crimeCase = featuredCase,
                                revealCulprit = revealCulprit,
                                portraitProvider = ::portraitDrawable,
                                onOpenCase = { onOpenCase(featuredCase) },
                                onStampChanged = onRefresh
                            )
                        }

                        // Brass Embossed Hero Play Row (mirrors Design A!)
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1B1510))
                                        .border(1.dp, NoirGold.copy(0.55f), RoundedCornerShape(10.dp))
                                        .clickable(onClick = onOpenLab),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    NoirNavIcon("lab", NoirGold, 20.dp)
                                    Text("المختبر", color = NoirGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1.7f)
                                        .height(66.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.verticalGradient(listOf(Color(0xFF9E7023), Color(0xFF5D3E10))))
                                        .border(1.6.dp, Color(0xFFF3CF7A), RoundedCornerShape(12.dp))
                                        .clickable { onOpenCase(featuredCase) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("ابدأ التحقيق", color = Color(0xFFFFF3D1), fontWeight = FontWeight.Black, fontSize = 18.sp)
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1B1510))
                                        .border(1.dp, NoirGold.copy(0.55f), RoundedCornerShape(10.dp))
                                        .clickable { onTabChange(HomeTab.CASES) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    NoirNavIcon("cases", NoirGold, 20.dp)
                                    Text("القضايا", color = NoirGold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Compact Role + Dialect Switcher
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlayerRole.entries.forEach { r ->
                                    val sel = r == selectedRole
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (sel) NoirGold.copy(0.22f) else NoirSurface.copy(0.85f))
                                            .border(0.9.dp, if (sel) NoirGold else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                                            .clickable { onSelectRole(r) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(r.label, color = if (sel) NoirGold else NoirAsh, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                DialectMode.entries.forEach { d ->
                                    val sel = d == dialect
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (sel) NoirEmerald.copy(0.22f) else NoirSurface.copy(0.85f))
                                            .border(0.9.dp, if (sel) NoirEmerald else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                                            .clickable { onToggleDialect(d) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(if (d == DialectMode.DARIJA) "دارجة" else "فصحى", color = if (sel) NoirEmerald else NoirAsh, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    HomeTab.CASES -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF3E2C12), Color(0xFF1F170F))))
                                    .border(1.3.dp, NoirGold, RoundedCornerShape(12.dp))
                                    .clickable(enabled = !generatingCase, onClick = onGenerateAiCase)
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("توليد قائمة قضايا جديدة (4 قضايا AI)", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                                    Text("تُضاف كاملة لقائمتك · حلها ثم ولّد دفعة جديدة", color = NoirPaper.copy(0.8f), fontSize = 10.sp)
                                }
                                Box(
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(NoirGold).padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(if (aiCost == 0) "مجاناً" else "$aiCost", color = Color(0xFF14100D), fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                                }
                            }
                        }

                        items(allCases, key = { it.id }) { c ->
                            val solved = c.id in solvedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NoirPaper)
                                    .border(1.2.dp, if (solved) NoirEmerald else Color(0xFF7D6B52), RoundedCornerShape(12.dp))
                                    .clickable { onOpenCase(c) }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.crime_scene_banner),
                                    contentDescription = c.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.width(86.dp).height(66.dp).clip(RoundedCornerShape(6.dp))
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${if (c.batchTag.isNotBlank()) "${c.batchTag} · " else ""}${c.city} · ${c.difficulty}", color = Color(0xFF5A4A38), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                        if (solved) Text("مُغلقة", color = Color(0xFF0E7A52), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                    }
                                    Text(c.title, color = Color(0xFF1E1711), fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(c.summary, color = Color(0xFF4A3D2E), fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    HomeTab.SHOP -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item { Text("غرف الاستجواب", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 16.sp) }
                        items(GameCatalog.ROOMS, key = { it.id }) { room ->
                            val open = room.id in unlockedRooms || room.priceGems == 0 || freeTest
                            val sel = room.id == selectedRoom.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NoirSurface.copy(0.92f))
                                    .border(1.2.dp, if (sel) NoirGold else Color.White.copy(0.14f), RoundedCornerShape(12.dp))
                                    .clickable { onSelectRoom(room) }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(room.name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                                    Text(room.subtitle, color = NoirAsh, fontSize = 10.5.sp)
                                }
                                Text(
                                    when {
                                        sel -> "مختارة"
                                        open -> "اختيار"
                                        else -> "${room.priceGems}"
                                    },
                                    color = if (sel) NoirGold else if (open) NoirEmerald else NoirGold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    HomeTab.PROFILE -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Branded Developer Signature Card (Abdelhak Belhachmi)
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF231A10), Color(0xFF130F0B))))
                                    .border(1.4.dp, NoirGold, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                DeveloperLogoMark(size = 54.dp, gold = NoirGold)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("عبد الحق بلهاشمي", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                    Text("Abdelhak Belhachmi · @kasim335", color = NoirPaper, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text("تطوير وإصدار خاص · المحقق DZ v2.0.0", color = NoirAsh, fontSize = 10.sp)
                                }
                            }
                        }

                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatBox("القضايا", "${stats.first}", Color.White, Modifier.weight(1f))
                                StatBox("الناجحة", "${stats.second}", NoirEmerald, Modifier.weight(1f))
                                StatBox("السمعة", "$reputation%", NoirGold, Modifier.weight(1f))
                            }
                        }
                        item {
                            var showTapes by remember { mutableStateOf(false) }
                            Button(
                                onClick = { showTapes = true },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF241C13), contentColor = NoirGold),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NoirGold.copy(0.6f))
                            ) {
                                Text("أرشيف أشرطة التسجيل (REC · TAPE)", fontWeight = FontWeight.Black)
                            }
                            if (showTapes) {
                                TapeRecordDialog(
                                    tapes = remember { GameStore.loadTapeRecords(ctx) },
                                    onDismiss = { showTapes = false }
                                )
                            }
                        }

                        if (archiveEntries.isEmpty()) {
                            item { Text("لا توجد تحقيقات مكتملة في الأرشيف بعد.", color = NoirAsh, fontSize = 12.sp) }
                        } else {
                            items(archiveEntries) { e ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NoirSurface.copy(0.9f))
                                        .border(0.8.dp, NoirGold.copy(0.3f), RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(e.caseTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("${e.roleLabel} · ${e.durationSec} ثانية", color = NoirAsh, fontSize = 9.5.sp)
                                    }
                                    Text(if (e.won) "ناجحة" else "خاطئة", color = if (e.won) NoirEmerald else NoirCrimson, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    HomeTab.LAB -> {}
                }
            }

            // Bottom Brass Vector Navigation Dock (Design A exact layout!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF14100C))
                    .border(BorderStroke(0.9.dp, NoirGold.copy(0.35f)))
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeTab.entries.forEach { t ->
                    val sel = t == homeTab
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onTabChange(t) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        NoirNavIcon(t.iconKey, if (sel) NoirGold else NoirAsh, 21.dp)
                        Text(t.label, color = if (sel) NoirGold else NoirAsh, fontSize = 9.5.sp, fontWeight = if (sel) FontWeight.Black else FontWeight.Medium)
                    }
                }
            }
        }

        if (generatingCase) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(0.76f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(NoirSurface)
                        .border(1.4.dp, NoirGold, RoundedCornerShape(16.dp))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = NoirGold, strokeWidth = 3.dp)
                    Text("جاري إعداد ملف القضية الجديدة...", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    TextButton(onClick = onCancelGenerate) { Text("إلغاء", color = NoirCrimson, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NoirSurface.copy(0.92f))
            .border(0.9.dp, NoirGold.copy(0.35f), RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text(label, color = NoirAsh, fontSize = 10.sp)
    }
}

@Composable
private fun CaseBriefingScreen(
    crimeCase: CrimeCase,
    role: PlayerRole,
    room: InterrogationRoom,
    revealCulprit: Boolean,
    onBack: () -> Unit,
    onStartNormal: () -> Unit,
    onStartSpeed: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(NoirBg)) {
        Image(painter = painterResource(R.drawable.thriller_caseboard_bg), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.42f))
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", tint = Color.White) }
                Text("ملف القضية السري", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
                Text(crimeCase.city, color = NoirPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NoirPaper).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(crimeCase.title, color = Color(0xFF1E1711), fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text(crimeCase.summary, color = Color(0xFF3E3326), fontSize = 12.sp, lineHeight = 18.sp)
                        Text("الضحية: ${crimeCase.victim} · الوقت: ${crimeCase.timeWindow}", color = NoirCrimson, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                item { TimelineStripView(crimeCase) }
                items(crimeCase.suspects, key = { "br_${it.id}" }) { s ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NoirSurface.copy(0.92f)).border(0.8.dp, NoirGold.copy(0.35f), RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(painter = painterResource(portraitDrawable(s.portraitKey)), contentDescription = s.name, contentScale = ContentScale.Crop, modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${s.name} (${s.gender.label})${if (revealCulprit && s.isCulprit) " · الفاعل ★" else ""}", color = if (revealCulprit && s.isCulprit) NoirCrimson else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            Text("${s.role} · ${s.lawyerName}", color = NoirGold, fontSize = 10.sp)
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStartNormal, modifier = Modifier.weight(1.5f).height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = NoirGold, contentColor = Color(0xFF14100D)), shape = RoundedCornerShape(10.dp)) {
                    Text("ابدأ الاستجواب", fontWeight = FontWeight.Black, fontSize = 14.sp)
                }
                OutlinedButton(onClick = onStartSpeed, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.2.dp, NoirCrimson)) {
                    Text("تحدي 3د ×2", color = NoirCrimson, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun InterrogationScreen(
    crimeCase: CrimeCase,
    role: PlayerRole,
    room: InterrogationRoom,
    dialect: DialectMode,
    speedChallenge: Boolean,
    revealCulprit: Boolean,
    freeTest: Boolean,
    onCaseUpdated: (CrimeCase) -> Unit,
    onBack: () -> Unit,
    onFinished: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val maxQuestions = remember { GameStore.getMaxQuestions(ctx) }
    val hintCost = remember { if (freeTest) 0 else GameStore.getHintCost(ctx) }
    val counterEvCost = remember { if (freeTest) 0 else GameStore.getCounterEvCost(ctx) }
    val sfxEnabled = remember { GameStore.isSfxEnabled(ctx) }
    val aiVoiceEnabled = remember { GameStore.isAiVoiceEnabled(ctx) }
    val fastMode = remember { GameStore.isFastMode(ctx) }
    val micManualSend = remember { GameStore.isMicManualSend(ctx) }
    val silenceMs = remember { GameStore.getSilenceTimeoutMs(ctx) }
    val showLie = remember { GameStore.isShowLieDetector(ctx) }
    val showWhisp = remember { GameStore.isShowWhisper(ctx) }
    val hardcore = remember { GameStore.isHardcoreNoHints(ctx) }

    var ttsEnabled by remember { mutableStateOf(GameStore.isTtsEnabled(ctx)) }
    var activeSuspect by remember { mutableStateOf(crimeCase.suspects.first()) }
    var activeTactic by remember { mutableStateOf(InterrogationTactic.SHARP) }
    var currentEmotion by remember { mutableStateOf(SuspectEmotion.CALM) }
    var lastLieStatus by remember { mutableStateOf(LieStatus.TRUTHFUL) }
    var usedAiLive by remember { mutableStateOf(GameStore.getGeminiKey(ctx).isNotBlank()) }
    var liveWhisper by remember { mutableStateOf<String?>(null) }
    var lastSpokenReply by remember { mutableStateOf("") }

    var stressMap by remember { mutableStateOf(crimeCase.suspects.associate { it.id to it.baseStress }) }
    val currentStress = stressMap[activeSuspect.id] ?: activeSuspect.baseStress

    var messages by remember {
        mutableStateOf(
            listOf(
                ChatEntry(
                    id = "intro",
                    sender = activeSuspect.name,
                    text = if (dialect == DialectMode.DARIJA)
                        "اسمعني مليح يا سي المحقق، أنا ${activeSuspect.role}. ${activeSuspect.alibi} عندك دليل حقيقي وريهولي."
                    else
                        "أيها المحقق، بصفتي ${activeSuspect.role}: ${activeSuspect.alibi}. إن كان لديك دليل فقدّمه.",
                    isUser = false,
                    emotion = SuspectEmotion.CALM
                )
            )
        )
    }

    var input by remember { mutableStateOf("") }
    var accumulatedVoice by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var liveCallMode by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var questionsAsked by remember { mutableIntStateOf(0) }
    var remainingSec by remember { mutableIntStateOf(if (speedChallenge) 180 else 0) }
    val startMs = remember { System.currentTimeMillis() }

    var showCluesDialog by remember { mutableStateOf(false) }
    var showBoardDialog by remember { mutableStateOf(false) }
    var showNotebookDialog by remember { mutableStateOf(false) }
    var showAccuseDialog by remember { mutableStateOf(false) }
    var showHintsDialog by remember { mutableStateOf(false) }
    var showCctvDialog by remember { mutableStateOf(false) }
    var showDossierDialog by remember { mutableStateOf(false) }
    var showHotspotsDialog by remember { mutableStateOf(false) }
    var showInformantDialog by remember { mutableStateOf(false) }
    var showShowdownDialog by remember { mutableStateOf(false) }
    var showVictimPhoneDialog by remember { mutableStateOf(false) }
    var showPlotTwist by remember { mutableStateOf(false) }
    var twistTriggered by remember { mutableStateOf(false) }
    var showCriticalDialog by remember { mutableStateOf(false) }
    var showCrossDialog by remember { mutableStateOf(false) }
    var partnerBusy by remember { mutableStateOf(false) }
    var hintLoading by remember { mutableStateOf(false) }
    var hintPack by remember { mutableStateOf<SmartHintPack?>(null) }
    var hintRound by remember { mutableIntStateOf(0) }
    var creatingEvidence by remember { mutableStateOf(false) }
    var verdict by remember { mutableStateOf<VerdictResult?>(null) }

    val inf = rememberInfiniteTransition(label = "bg")
    val breathScale by inf.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isSpeaking) 1.055f else 1.02f,
        animationSpec = infiniteRepeatable(tween(if (isSpeaking) 900 else 3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )

    LaunchedEffect(speedChallenge, verdict) {
        if (speedChallenge && verdict == null) {
            while (remainingSec > 0 && verdict == null) { delay(1000); remainingSec-- }
            if (remainingSec <= 0 && verdict == null) {
                DetectiveSfx.verdictLose(sfxEnabled)
                verdict = VerdictResult(false, 1, "انتهى الوقت!", "انتهى تحدي الثلاث دقائق.", 5, 25)
            }
        }
    }

    val ttsRef = remember { arrayOfNulls<TextToSpeech>(1) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) engine?.language = Locale.forLanguageTag(dialect.speechLang)
        }
        ttsRef[0] = engine
        onDispose { GeminiNeuralVoicePlayer.stop(); engine?.stop(); engine?.shutdown() }
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(ctx)) SpeechRecognizer.createSpeechRecognizer(ctx) else null
    }
    DisposableEffect(speechRecognizer) { onDispose { speechRecognizer?.destroy() } }

    fun interruptSpeaking() {
        GeminiNeuralVoicePlayer.stop()
        ttsRef[0]?.stop()
        isSpeaking = false
    }

    fun startListeningInternal() {
        if (speechRecognizer == null || verdict != null) return
        interruptSpeaking()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, dialect.speechLang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, silenceMs.toLong())
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, silenceMs.toLong())
        }
        isListening = true
        runCatching { speechRecognizer.startListening(intent) }
    }

    fun speakSmart(text: String, suspect: Suspect, emotion: SuspectEmotion) {
        lastSpokenReply = text
        if (!ttsEnabled) {
            if (liveCallMode) scope.launch { delay(500); startListeningInternal() }
            return
        }
        isSpeaking = true
        val apiKey = GameStore.getGeminiKey(ctx)
        val profile = VoiceProfiles.forSuspect(suspect.portraitKey, suspect.isFemale)
        scope.launch {
            var playedNeural = false
            if (aiVoiceEnabled && apiKey.isNotBlank()) {
                playedNeural = GeminiNeuralVoicePlayer.trySpeak(ctx, apiKey, text, profile.geminiVoice, emotion, dialect) {
                    isSpeaking = false
                    if (liveCallMode && verdict == null) startListeningInternal()
                }
            }
            if (!playedNeural) {
                val tts = ttsRef[0]
                if (tts != null) {
                    VoiceProfiles.applyGenderVoice(tts, suspect.portraitKey, suspect.isFemale, emotion, dialect)
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            scope.launch {
                                isSpeaking = false
                                if (liveCallMode && verdict == null) startListeningInternal()
                            }
                        }
                        @Deprecated("Deprecated")
                        override fun onError(utteranceId: String?) { scope.launch { isSpeaking = false } }
                    })
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "dz_${System.currentTimeMillis()}")
                } else isSpeaking = false
            }
        }
    }

    fun sendQuery(text: String, clue: CaseClue? = null) {
        val clean = text.trim()
        if (clean.isEmpty() || thinking || verdict != null) return
        interruptSpeaking()
        input = ""
        accumulatedVoice = ""
        questionsAsked++
        messages = messages + ChatEntry(
            id = "u_${System.currentTimeMillis()}",
            sender = if (role == PlayerRole.DETECTIVE) "أنت (المحقق)" else "أنت (${activeSuspect.name})",
            text = if (clue != null) "[${clue.title}] $clean" else clean,
            isUser = true,
            isClueTag = clue != null
        )
        if (clue != null) DetectiveSfx.clueChime(sfxEnabled)
        thinking = true
        val historySnippet = messages.takeLast(6).joinToString(" | ") { "${it.sender}: ${it.text}" }
        scope.launch {
            val res = GeminiDetectiveEngine.askCharacter(
                apiKey = GameStore.getGeminiKey(ctx),
                role = role,
                dialect = dialect,
                crimeCase = crimeCase,
                suspect = activeSuspect,
                userMessage = clean,
                presentedClue = clue,
                currentStress = currentStress,
                tactic = activeTactic,
                fastMode = fastMode,
                historySnippet = historySnippet
            )
            thinking = false
            usedAiLive = res.usedAi
            lastLieStatus = res.lieStatus
            currentEmotion = res.emotion
            liveWhisper = if (showWhisp) res.liveWhisper else null
            val nextStress = (currentStress + res.stressDelta).coerceIn(0, 100)
            stressMap = stressMap + (activeSuspect.id to nextStress)
            if (res.lieStatus == LieStatus.CONTRADICTION) DetectiveSfx.lieAlert(sfxEnabled)
            messages = messages + ChatEntry(
                id = "a_${System.currentTimeMillis()}",
                sender = if (role == PlayerRole.DETECTIVE) activeSuspect.name else "المحقق DZ",
                text = res.text,
                isUser = false,
                emotion = res.emotion
            )
            if (res.lawyerObjection != null) {
                DetectiveSfx.lawyerObjection(sfxEnabled)
                messages = messages + ChatEntry("l_${System.currentTimeMillis()}", "اعتراض المحامي", res.lawyerObjection, isUser = false, isLawyer = true)
            }
            speakSmart(res.text, activeSuspect, res.emotion)
            if (res.confessed && activeSuspect.isCulprit) {
                DetectiveSfx.confessionFanfare(sfxEnabled)
                val mult = if (speedChallenge) 2 else 1
                val earnedG = crimeCase.rewardGems * mult + 20
                val earnedX = crimeCase.rewardXp * mult + 50
                GameStore.addGems(ctx, earnedG)
                GameStore.addXp(ctx, earnedX)
                GameStore.addReputation(ctx, 10)
                GameStore.markSolved(ctx, crimeCase.id)
                run {
                    val realCulprit = crimeCase.suspects.firstOrNull { it.isCulprit } ?: activeSuspect
                    GameStore.saveMugshot(ctx, MugshotRecord(crimeCase.id, crimeCase.title, crimeCase.city, realCulprit.name, realCulprit.role, realCulprit.portraitKey, System.currentTimeMillis()))
                }
                val dur = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
                GameStore.recordArchive(ctx, ArchiveEntry(crimeCase.title, true, 3, role.label, dur, System.currentTimeMillis()))
                verdict = VerdictResult(true, 3, "انتزعت الاعتراف الكامل!", "انهار ${activeSuspect.name} واعترف بكل شيء!\n${crimeCase.solution}", earnedG, earnedX)
            }
        }
    }

    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListeningInternal()
        else Toast.makeText(ctx, "اسمح بصلاحية الميكروفون للتحدث بصوتك.", Toast.LENGTH_SHORT).show()
    }

    // Smart Accumulating Recognition Listener (prevents OPPO early cut-off!)
    LaunchedEffect(speechRecognizer, micManualSend) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotBlank()) {
                    if (micManualSend && !liveCallMode) {
                        accumulatedVoice = if (accumulatedVoice.isBlank()) spoken else "$accumulatedVoice $spoken"
                        input = accumulatedVoice
                    } else if (liveCallMode) {
                        sendQuery(spoken)
                    } else {
                        input = spoken
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (p.isNotBlank()) {
                    input = if (accumulatedVoice.isBlank()) p else "$accumulatedVoice $p"
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    fun requestHint(refresh: Boolean) {
        if (hardcore) {
            Toast.makeText(ctx, "الوضع الصعب مفعّل من لوحة المالك (التلميحات معطلة).", Toast.LENGTH_SHORT).show()
            return
        }
        if (refresh && hintCost > 0 && GameStore.getGems(ctx) < hintCost) {
            Toast.makeText(ctx, "تحتاج $hintCost جوهرة لتلميحات جديدة.", Toast.LENGTH_SHORT).show()
            return
        }
        if (refresh && hintCost > 0) GameStore.addGems(ctx, -hintCost)
        showHintsDialog = true
        hintLoading = true
        val lastReply = messages.lastOrNull { !it.isUser && !it.isLawyer }?.text ?: activeSuspect.alibi
        scope.launch {
            hintPack = GeminiDetectiveEngine.generateSmartHints(GameStore.getGeminiKey(ctx), dialect, crimeCase, activeSuspect, lastReply, currentStress, hintRound++)
            hintLoading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(NoirBg)) {
        Image(
            painter = painterResource(R.drawable.thriller_room_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().alpha(0.88f)
        )
        Image(
            painter = painterResource(portraitDrawable(activeSuspect.portraitKey)),
            contentDescription = activeSuspect.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 128.dp)
                .size(164.dp)
                .scale(breathScale)
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, currentEmotion.color.copy(0.85f), RoundedCornerShape(14.dp))
                .alpha(0.95f)
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.0f to NoirBg.copy(0.84f),
                    0.32f to currentEmotion.color.copy(0.10f),
                    0.62f to NoirBg.copy(0.68f),
                    1.0f to NoirBg.copy(0.97f)
                )
            )
        )

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = {
                    liveCallMode = false
                    interruptSpeaking()
                    if (messages.size > 1) {
                        val tr = messages.joinToString("\n") { "${it.sender}: ${it.text}" }
                        GameStore.saveTapeRecord(ctx, TapeRecord("tp_${System.currentTimeMillis()}", crimeCase.title, activeSuspect.name, tr, System.currentTimeMillis()))
                    }
                    onBack()
                }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(crimeCase.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${if (usedAiLive) "AI حي" else "أوفلاين"} · ${questionsAsked}/$maxQuestions${if (speedChallenge) " · ${remainingSec}ث" else ""}",
                        color = if (usedAiLive) NoirEmerald else NoirGold,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (lastSpokenReply.isNotBlank()) {
                    Text(
                        "عيد كلامك",
                        color = NoirGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NoirGold.copy(0.16f))
                            .clickable { speakSmart(lastSpokenReply, activeSuspect, currentEmotion) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                Text(
                    if (ttsEnabled) "صوت" else "صامت",
                    color = if (ttsEnabled) NoirEmerald else NoirAsh,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { ttsEnabled = !ttsEnabled; GameStore.setTtsEnabled(ctx, ttsEnabled); if (!ttsEnabled) interruptSpeaking() }.padding(6.dp)
                )
            }

            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(crimeCase.suspects, key = { it.id }) { s ->
                    val sel = s.id == activeSuspect.id
                    val st = stressMap[s.id] ?: s.baseStress
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) NoirGold.copy(0.24f) else NoirBg.copy(0.68f))
                            .border(1.1.dp, if (sel) NoirGold else Color.White.copy(0.18f), RoundedCornerShape(999.dp))
                            .clickable {
                                if (s.id != activeSuspect.id) {
                                    interruptSpeaking()
                                    activeSuspect = s
                                    currentEmotion = if (st >= 70) SuspectEmotion.NERVOUS else SuspectEmotion.CALM
                                }
                            }
                            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Image(painter = painterResource(portraitDrawable(s.portraitKey)), contentDescription = s.name, contentScale = ContentScale.Crop, modifier = Modifier.size(28.dp).clip(CircleShape))
                        Text(
                            "${s.name.substringBefore(" ")} (${s.gender.label}) $st%${if (revealCulprit && s.isCulprit) " ★" else ""}",
                            color = if (revealCulprit && s.isCulprit) NoirCrimson else if (sel) NoirGold else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrassPolygraphMeter(stress = currentStress, emotionLabel = currentEmotion.label)
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(activeSuspect.name, color = NoirGold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    if (showLie) {
                        Text(lastLieStatus.label, color = if (lastLieStatus == LieStatus.CONTRADICTION) NoirCrimson else if (lastLieStatus == LieStatus.EVASIVE) NoirGold else NoirEmerald, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                    if (isSpeaking) {
                        Text("إيقاف الصوت", color = NoirCrimson, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { interruptSpeaking() })
                    }
                }
            }

            AnimatedVisibility(visible = showWhisp && !liveWhisper.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(10.dp)).background(NoirPurple.copy(0.24f)).border(0.8.dp, NoirPurple.copy(0.7f), RoundedCornerShape(10.dp)).clickable { liveWhisper = null }.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("همس المساعد: ${liveWhisper ?: ""}", color = Color(0xFFF3E8FF), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(messages, key = { it.id }) { m ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (m.isUser) Arrangement.End else Arrangement.Start) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 295.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (m.isLawyer) NoirCrimson.copy(0.32f) else if (m.isUser) Color(0xFF2B2116).copy(0.92f) else NoirPaper.copy(0.95f))
                                .border(0.8.dp, if (m.isLawyer) NoirCrimson.copy(0.65f) else if (m.isUser) NoirGold.copy(0.55f) else m.emotion.color.copy(0.45f), RoundedCornerShape(14.dp))
                                .clickable {
                                    if (!m.isUser && !m.isLawyer) {
                                        GameStore.addNotebookEntry(ctx, CaseNotebookEntry("q_${System.currentTimeMillis()}", crimeCase.id, m.sender, m.text, true))
                                        Toast.makeText(ctx, "تم حفظ العبارة في مفكرة المحقق", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(if (!m.isUser && !m.isLawyer) "${m.sender} · ${m.emotion.label}" else m.sender, color = if (m.isLawyer) NoirCrimson else if (m.isUser) NoirGold else m.emotion.color, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            Text(m.text, color = if (!m.isUser && !m.isLawyer) Color(0xFF1E1711) else Color.White, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                }
                if (thinking) item { Text("${activeSuspect.name} يتردد ويفكّر...", color = NoirGold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(6.dp)) }
            }

            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InterrogationTactic.entries.forEach { t ->
                    val sel = t == activeTactic
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(999.dp)).background(if (sel) NoirCyan.copy(0.24f) else NoirBg.copy(0.65f)).border(0.8.dp, if (sel) NoirCyan else Color.White.copy(0.14f), RoundedCornerShape(999.dp)).clickable { activeTactic = t }.padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(t.label, color = if (sel) NoirCyan else NoirAsh, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }

            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!hardcore) item { ActionPill("تلميحات AI", NoirGold) { requestHint(refresh = hintPack != null) } }
                item {
                    ActionPill(if (creatingEvidence) "فحص..." else "دليل مضاد", NoirPurple) {
                        if (creatingEvidence) return@ActionPill
                        if (counterEvCost > 0 && GameStore.getGems(ctx) < counterEvCost) {
                            Toast.makeText(ctx, "تحتاج $counterEvCost جوهرة.", Toast.LENGTH_SHORT).show()
                            return@ActionPill
                        }
                        if (counterEvCost > 0) GameStore.addGems(ctx, -counterEvCost)
                        creatingEvidence = true
                        val lastR = messages.lastOrNull { !it.isUser }?.text ?: activeSuspect.alibi
                        scope.launch {
                            val newClue = GeminiDetectiveEngine.generateCounterEvidence(GameStore.getGeminiKey(ctx), crimeCase, activeSuspect, lastR)
                            onCaseUpdated(crimeCase.copy(clues = crimeCase.clues + newClue))
                            creatingEvidence = false
                            DetectiveSfx.clueChime(sfxEnabled)
                            sendQuery("واجهتك بهذا الدليل الجديد: ${newClue.detail}", newClue)
                        }
                    }
                }
                item {
                    ActionPill(if (partnerBusy) "المساعد..." else "المحقق المساعد", NoirEmerald) {
                        if (partnerBusy || thinking) return@ActionPill
                        partnerBusy = true
                        val lastR = messages.lastOrNull { !it.isUser && !it.isLawyer }?.text ?: activeSuspect.alibi
                        scope.launch {
                            val partnerQ = GeminiDetectiveEngine.askAiPartnerQuestion(
                                GameStore.getGeminiKey(ctx), dialect, crimeCase, activeSuspect, lastR, currentStress
                            )
                            partnerBusy = false
                            sendQuery("[المحقق المساعد] $partnerQ")
                        }
                    }
                }
                item { ActionPill("كاميرا المراقبة", NoirCrimson) { showCctvDialog = true } }
                item { ActionPill("الهوية", NoirGold) { showDossierDialog = true } }
                item { ActionPill("المسرح", NoirEmerald) { showHotspotsDialog = true } }
                item { ActionPill("مخبر سري", NoirCyan) { showInformantDialog = true } }
                item { ActionPill("مواجهة حيّة", NoirCrimson) { showShowdownDialog = true } }
                item { ActionPill("هاتف الضحية", Color(0xFF22D3EE)) { showVictimPhoneDialog = true } }
                item { ActionPill("مواجهة 2", NoirGold) { showCrossDialog = true } }
                item { ActionPill("الدقيقة الحاسمة", NoirPurple) { showCriticalDialog = true } }
                item { ActionPill("أدلة (${crimeCase.clues.size})", NoirCyan) { showCluesDialog = true } }
                item { ActionPill("اللوحة", NoirEmerald) { showBoardDialog = true } }
                item { ActionPill("المفكرة", NoirPaper) { showNotebookDialog = true } }
                item { ActionPill("اتهام", NoirCrimson) { showAccuseDialog = true } }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(NoirBg.copy(0.92f)).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isListening) NoirCrimson else NoirCard)
                        .border(1.dp, if (isListening) NoirCrimson else NoirGold.copy(0.6f), RoundedCornerShape(10.dp))
                        .clickable {
                            interruptSpeaking()
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                if (isListening) speechRecognizer?.stopListening() else startListeningInternal()
                            } else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        .padding(horizontal = 11.dp, vertical = 11.dp)
                ) {
                    Text(if (isListening) "استماع..." else "تحدث", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; accumulatedVoice = it },
                    placeholder = { Text(if (micManualSend) "تحدث براحتك ثم اضغط إرسال" else "اسأل بالدارجة أو الفصحى...", fontSize = 11.sp, color = NoirAsh) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NoirGold,
                        unfocusedBorderColor = Color.White.copy(0.18f),
                        focusedContainerColor = NoirCard,
                        unfocusedContainerColor = NoirCard
                    )
                )

                IconButton(
                    onClick = { sendQuery(input) },
                    enabled = input.isNotBlank() && !thinking,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(NoirGold)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "إرسال", tint = Color(0xFF14100D), modifier = Modifier.size(19.dp))
                }
            }
        }
    }

    if (showHintsDialog) {
        SmartHintsDialog(
            suspectName = activeSuspect.name,
            hintPack = hintPack,
            loading = hintLoading,
            hintCost = hintCost,
            onRefresh = { requestHint(refresh = true) },
            onSendQuestion = { q -> showHintsDialog = false; sendQuery(q) },
            onDismiss = { showHintsDialog = false }
        )
    }

    if (showBoardDialog) EvidenceBoardDialog(crimeCase = crimeCase, onDismiss = { showBoardDialog = false })
    if (showCctvDialog) {
        CctvFootageDialog(
            crimeCase = crimeCase,
            suspect = activeSuspect,
            onConfront = { q, clue ->
                showCctvDialog = false
                onCaseUpdated(crimeCase.copy(clues = crimeCase.clues + clue))
                sendQuery(q, clue)
            },
            onDismiss = { showCctvDialog = false }
        )
    }
    if (showCriticalDialog) {
        CriticalMinuteDialog(
            crimeCase = crimeCase,
            suspect = activeSuspect,
            onResult = { correct, msg ->
                showCriticalDialog = false
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                if (correct) {
                    val boosted = (currentStress + 30).coerceIn(0, 100)
                    stressMap = stressMap + (activeSuspect.id to boosted)
                    DetectiveSfx.lieAlert(sfxEnabled)
                    sendQuery("تم كشف الثغرة القاتلة في توقيتك (${crimeCase.timeWindow})! لا يمكنك الإنكار بعد الآن!")
                }
            },
            onDismiss = { showCriticalDialog = false }
        )
    }
    if (showCrossDialog) {
        CrossInterrogationDialog(
            crimeCase = crimeCase,
            activeSuspect = activeSuspect,
            onSelectSecond = { second ->
                showCrossDialog = false
                sendQuery("أحضرت ${second.name} أمامك الآن! هي/هو يقول: «${second.alibi}». كلامك يتناقض معه، من يكذب فيكما؟")
            },
            onDismiss = { showCrossDialog = false }
        )
    }
    if (showNotebookDialog) NotebookDialog(caseId = crimeCase.id, suspectName = activeSuspect.name, onDismiss = { showNotebookDialog = false })
    if (showDossierDialog) SuspectDossierDialog(
        suspect = activeSuspect,
        crimeCase = crimeCase,
        stress = currentStress,
        stamp = GameStore.getSuspectStamp(ctx, crimeCase.id, activeSuspect.id),
        portraitRes = portraitDrawable(activeSuspect.portraitKey),
        onDismiss = { showDossierDialog = false }
    )
    if (showHotspotsDialog) CrimeSceneHotspotsDialog(
        crimeCase = crimeCase,
        onClueFound = { clue ->
            if (crimeCase.clues.none { it.id == clue.id }) {
                onCaseUpdated(crimeCase.copy(clues = crimeCase.clues + clue))
                DetectiveSfx.clueChime(sfxEnabled)
            }
        },
        onDismiss = { showHotspotsDialog = false }
    )
    if (showShowdownDialog) TwoSuspectShowdownDialog(
        crimeCase = crimeCase,
        dialect = dialect,
        portraitResolver = ::portraitDrawable,
        onAddClue = { clue ->
            onCaseUpdated(crimeCase.copy(clues = crimeCase.clues + clue))
            DetectiveSfx.clueChime(sfxEnabled)
            sendQuery("واجهتك بنتيجة المواجهة المباشرة: ${clue.detail}", clue)
        },
        onDismiss = { showShowdownDialog = false }
    )
    if (showVictimPhoneDialog) VictimPhoneUnlockDialog(
        crimeCase = crimeCase,
        onUnlocked = { clue ->
            if (crimeCase.clues.none { it.id == clue.id }) {
                onCaseUpdated(crimeCase.copy(clues = crimeCase.clues + clue))
                DetectiveSfx.clueChime(sfxEnabled)
            }
            sendQuery("فتحت هاتف الضحية ووجدت رسائلك السرية! ${clue.detail}", clue)
        },
        onDismiss = { showVictimPhoneDialog = false }
    )
    if (showPlotTwist) {
        val realCulprit = crimeCase.suspects.firstOrNull { it.isCulprit } ?: activeSuspect
        val twistMsg = "تحليل جديد للمعمل الجنائي في ${crimeCase.city}: البصمة على مقبض الباب لا تطابق الفرضية الأولى، بل تشير إلى صلة خفية بالدافع «${crimeCase.motive.take(65)}» قرب وقت ${crimeCase.timeWindow}!"
        PlotTwistOverlayDialog(
            crimeCase = crimeCase,
            twistText = twistMsg,
            onAcceptTwist = {
                val twistClue = CaseClue(
                    id = "twist_${crimeCase.id}",
                    title = "بلاغ المختبر العاجل (انقلاب)",
                    detail = twistMsg,
                    exposesSuspectId = realCulprit.id
                )
                if (crimeCase.clues.none { it.id == twistClue.id }) {
                    onCaseUpdated(crimeCase.copy(clues = crimeCase.clues + twistClue))
                }
                showPlotTwist = false
                DetectiveSfx.lieAlert(sfxEnabled)
            }
        )
    }
    if (showInformantDialog) SecretInformantDialog(
        crimeCase = crimeCase,
        activeSuspect = activeSuspect,
        dialect = dialect,
        onDismiss = { showInformantDialog = false }
    )

    if (showCluesDialog) {
        Dialog(onDismissRequest = { showCluesDialog = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                modifier = Modifier.fillMaxWidth(0.94f).clip(RoundedCornerShape(16.dp)).background(NoirSurface).border(1.2.dp, NoirGold, RoundedCornerShape(16.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("اختر دليلاً لمواجهة ${activeSuspect.name}", color = NoirGold, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(crimeCase.clues, key = { it.id }) { cl ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NoirPaper).clickable { showCluesDialog = false; sendQuery("كيف تفسّر هذا الدليل؟ ${cl.detail}", cl) }.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(cl.title, color = Color(0xFF1E1711), fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                            Text(cl.detail, color = Color(0xFF4A3D2E), fontSize = 11.sp)
                        }
                    }
                }
                TextButton(onClick = { showCluesDialog = false }, modifier = Modifier.align(Alignment.End)) { Text("إغلاق", color = NoirAsh) }
            }
        }
    }

    if (showAccuseDialog) {
        Dialog(onDismissRequest = { showAccuseDialog = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NoirSurface).border(1.2.dp, NoirCrimson, RoundedCornerShape(16.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("توجيه الاتهام الرسمي", color = NoirCrimson, fontWeight = FontWeight.Black, fontSize = 16.sp)
                crimeCase.suspects.forEach { s ->
                    Button(
                        onClick = {
                            showAccuseDialog = false
                            val won = s.isCulprit
                            val mult = if (speedChallenge) 2 else 1
                            val earnedG = if (won) crimeCase.rewardGems * mult else 10
                            val earnedX = if (won) crimeCase.rewardXp * mult else 30
                            val stars = if (won) (if (questionsAsked <= 6) 3 else 2) else 1
                            GameStore.addGems(ctx, earnedG)
                            GameStore.addXp(ctx, earnedX)
                            GameStore.addReputation(ctx, if (won) 8 else -5)
                            if (won) { GameStore.markSolved(ctx, crimeCase.id)
                run {
                    val realCulprit = crimeCase.suspects.firstOrNull { it.isCulprit } ?: activeSuspect
                    GameStore.saveMugshot(ctx, MugshotRecord(crimeCase.id, crimeCase.title, crimeCase.city, realCulprit.name, realCulprit.role, realCulprit.portraitKey, System.currentTimeMillis()))
                }; DetectiveSfx.verdictWin(sfxEnabled) } else DetectiveSfx.verdictLose(sfxEnabled)
                            val dur = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
                            GameStore.recordArchive(ctx, ArchiveEntry(crimeCase.title, won, stars, role.label, dur, System.currentTimeMillis()))
                            verdict = VerdictResult(won, stars, if (won) "قضية محلولة ببراعة!" else "اتهام خاطئ!", if (won) crimeCase.solution else "الفاعل ليس ${s.name}. الحل الحقيقي: ${crimeCase.solution}", earnedG, earnedX)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NoirCard, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("اتهام ${s.name} (${s.role})", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    verdict?.let { v ->
        val realCulprit = crimeCase.suspects.firstOrNull { it.isCulprit } ?: activeSuspect
        NewspaperHeadlineDialog(
            crimeCase = crimeCase,
            verdict = v,
            culprit = realCulprit,
            portraitRes = portraitDrawable(realCulprit.portraitKey),
            onContinue = onFinished
        )
    }
}

@Composable
private fun ActionPill(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(0.18f))
            .border(0.9.dp, accent.copy(0.75f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(label, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}
