package com.abdelhak.detective

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private val TBg = Color(0xFF090E16)
private val TCard = Color(0xFF101826)
private val TCyan = Color(0xFF22D3EE)
private val TBlue = Color(0xFF0EA5E9)
private val TCrimson = Color(0xFFFF2E51)
private val TEmerald = Color(0xFF10D98D)
private val TPaper = Color(0xFFEFF6FF)
private val TAsh = Color(0xFF94A3B8)

@Composable
fun TwoSuspectShowdownDialog(
    crimeCase: CrimeCase,
    dialect: DialectMode,
    portraitResolver: (String) -> Int,
    onAddClue: (CaseClue) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val suspects = crimeCase.suspects
    var firstIdx by remember { mutableIntStateOf(0) }
    var secondIdx by remember { mutableIntStateOf(if (suspects.size > 1) 1 else 0) }
    var lines by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    val s1 = suspects.getOrNull(firstIdx) ?: suspects.first()
    val s2 = suspects.getOrNull(secondIdx) ?: suspects.last()

    fun startShowdown() {
        if (s1.id == s2.id) return
        loading = true
        scope.launch {
            lines = GeminiDetectiveEngine.generateShowdownDialogue(
                GameStore.getGeminiKey(ctx), dialect, crimeCase, s1, s2
            )
            loading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.84f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .clip(RoundedCornerShape(18.dp))
                .background(TBg)
                .border(1.5.dp, TCyan.copy(0.7f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("مواجهة حيّة وجهاً لوجه", color = TCyan, fontWeight = FontWeight.Black, fontSize = 15.5.sp)
                    Text("ضع مشتبهَين في نفس الغرفة لكشف التناقضات", color = TAsh, fontSize = 10.5.sp)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = TPaper) }
            }

            // Pickers
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TCard)
                        .border(1.dp, TCyan, RoundedCornerShape(12.dp))
                        .clickable { firstIdx = (firstIdx + 1) % suspects.size }
                        .padding(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(painterResource(portraitResolver(s1.portraitKey)), s1.name, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(CircleShape))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s1.name, color = TPaper, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("اضغط للتغيير", color = TCyan, fontSize = 9.sp)
                        }
                    }
                }
                Text("VS", color = TCrimson, fontWeight = FontWeight.Black, fontSize = 13.sp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TCard)
                        .border(1.dp, TCrimson, RoundedCornerShape(12.dp))
                        .clickable { secondIdx = (secondIdx + 1) % suspects.size }
                        .padding(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(painterResource(portraitResolver(s2.portraitKey)), s2.name, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(CircleShape))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s2.name, color = TPaper, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("اضغط للتغيير", color = TCrimson, fontSize = 9.sp)
                        }
                    }
                }
            }

            Button(
                onClick = { startShowdown() },
                enabled = !loading && s1.id != s2.id,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TCrimson, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (loading) "جاري بدء المواجهة..." else "ابدأ المواجهة بينهما الآن!", fontWeight = FontWeight.Black, fontSize = 12.sp)
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF060A11))
                    .border(0.8.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (lines.isEmpty() && !loading) {
                    item {
                        Text("اختر مشتبهَين واضغط «ابدأ المواجهة» لمشاهدة جدالهما المباشر أمامك!", color = TAsh, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
                    }
                }
                items(lines) { (speaker, msg) ->
                    val isFirst = speaker.contains(s1.name.substringBefore(" "))
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = if (isFirst) Alignment.Start else Alignment.End) {
                        Text(speaker, color = if (isFirst) TCyan else TCrimson, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .widthIn(max = 285.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isFirst) Color(0xFF0E2233) else Color(0xFF2B111B))
                                .border(0.8.dp, if (isFirst) TCyan.copy(0.6f) else TCrimson.copy(0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(msg, color = TPaper, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
            }

            if (lines.isNotEmpty()) {
                Button(
                    onClick = {
                        val culpritId = if (s1.isCulprit) s1.id else if (s2.isCulprit) s2.id else s1.id
                        onAddClue(
                            CaseClue(
                                id = "showdown_${System.currentTimeMillis()}",
                                title = "تناقض مواجهة (${s1.name.substringBefore(" ")} × ${s2.name.substringBefore(" ")})",
                                detail = lines.last().second.take(120),
                                exposesSuspectId = culpritId
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TEmerald, contentColor = Color(0xFF041A12)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("اعتماد التناقض كدليل في الملف!", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun PlotTwistOverlayDialog(
    crimeCase: CrimeCase,
    twistText: String,
    onAcceptTwist: () -> Unit
) {
    val inf = rememberInfiniteTransition(label = "twistPulse")
    val a by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")

    Dialog(
        onDismissRequest = onAcceptTwist,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF280912), Color(0xFF0B0E17))))
                .border(2.dp, TCrimson.copy(a), RoundedCornerShape(18.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(TCrimson)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("عاجل · انقلاب مفاجئ في القضية!", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
            Text("وصل بلاغ جديد من المختبر الجنائي", color = TPaper, fontWeight = FontWeight.Black, fontSize = 16.sp, textAlign = TextAlign.Center)
            Text(
                text = twistText,
                color = Color(0xFFE2E8F0),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(0.35f))
                    .padding(12.dp)
            )
            Text("تمت إضافة خيط جديد مباشرة إلى ملف الأدلة.", color = TCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = onAcceptTwist,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TCrimson, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("متابعة التحقيق بالمعطيات الجديدة", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun VictimPhoneUnlockDialog(
    crimeCase: CrimeCase,
    onUnlocked: (CaseClue) -> Unit,
    onDismiss: () -> Unit
) {
    val targetPin = remember(crimeCase.id) {
        val digits = crimeCase.timeWindow.filter { it.isDigit() }
        if (digits.length >= 4) digits.take(4) else "1945"
    }
    var entered by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var wrongFlash by remember { mutableStateOf(false) }
    var hintShown by remember { mutableIntStateOf(0) }
    val culprit = remember(crimeCase) { crimeCase.suspects.firstOrNull { it.isCulprit } ?: crimeCase.suspects.first() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF070C14))
                .border(1.5.dp, if (unlocked) TEmerald else if (wrongFlash) TCrimson else TCyan, RoundedCornerShape(22.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (unlocked) "هاتف الضحية — مفتوح" else "فك قفل هاتف الضحية", color = if (unlocked) TEmerald else TCyan, fontWeight = FontWeight.Black, fontSize = 15.sp)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = TPaper) }
            }

            if (!unlocked) {
                Text("أدخل رمز الـ 4 أرقام المستخرج من توقيت القضية", color = TAsh, fontSize = 11.sp, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    repeat(4) { i ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TCard)
                                .border(1.2.dp, if (i < entered.length) TCyan else Color(0xFF334155), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (i < entered.length) entered[i].toString() else "•", color = TPaper, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                if (wrongFlash) Text("رمز خاطئ! جرّب الاستعانة بالتلميح.", color = TCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (hintShown >= 1) Text("تلميح 1: الرمز مأخوذ من بداية التوقيت الحرج (${crimeCase.timeWindow.take(5)}).", color = TCyan, fontSize = 10.5.sp)
                if (hintShown >= 2) Text("تلميح 2: أول رقمين هما ${targetPin.take(2)} وباقي الرمز ${targetPin.takeLast(2)}.", color = TEmerald, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)

                val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", "✓"))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { key ->
                                Box(
                                    modifier = Modifier
                                        .size(64.dp, 46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (key == "✓") TCyan else TCard)
                                        .border(0.8.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                                        .clickable {
                                            wrongFlash = false
                                            when (key) {
                                                "C" -> entered = ""
                                                "✓" -> {
                                                    if (entered == targetPin) {
                                                        unlocked = true
                                                    } else {
                                                        wrongFlash = true
                                                        entered = ""
                                                    }
                                                }
                                                else -> if (entered.length < 4) entered += key
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(key, color = if (key == "✓") Color(0xFF04131A) else TPaper, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { hintShown = (hintShown + 1).coerceAtMost(2) }) {
                    Text("إظهار تلميح (${hintShown}/2)", color = TCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TCard).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("رسائل سرية مستعادة من الهاتف:", color = TEmerald, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
                    Text("• رسالة 1: «لا تتأخر اليوم عند ${crimeCase.city}، لازم ننهي الموضوع قبل ${crimeCase.timeWindow.take(5)}.»", color = TPaper, fontSize = 11.5.sp)
                    Text("• رسالة 2: «${culprit.role} هدّدني بكشف كل شيء إذا ما سكتّش!»", color = Color(0xFFFFB4B4), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("• رسالة 3: «الدافع كامل مكتوب في الملف: ${crimeCase.motive.take(65)}.»", color = TPaper, fontSize = 11.5.sp)
                }
                Button(
                    onClick = {
                        onUnlocked(
                            CaseClue(
                                id = "phone_${crimeCase.id}",
                                title = "رسائل هاتف الضحية",
                                detail = "تُثبت الرسائل تهديداً مباشراً من (${culprit.role}) قبل وقت الجريمة!",
                                exposesSuspectId = culprit.id
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TEmerald, contentColor = Color(0xFF041A12)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("إضافة الرسائل كدليل قاطع وإغلاق", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun NewspaperHeadlineDialog(
    crimeCase: CrimeCase,
    verdict: VerdictResult,
    culprit: Suspect,
    portraitRes: Int,
    onContinue: () -> Unit
) {
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFFECE4D2))
                .border(2.5.dp, Color(0xFF1F2937), RoundedCornerShape(16.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("جريدة التحقيق الوطني · عدد خاص", color = Color(0xFF111827), fontWeight = FontWeight.Black, fontSize = 13.sp)
            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF111827)))
            Text(
                text = if (verdict.won) "سقوط الجاني في ${crimeCase.city}!" else "تطوّر مثير: فرار الفاعل في ${crimeCase.city}!",
                color = if (verdict.won) Color(0xFF991B1B) else Color(0xFF111827),
                fontWeight = FontWeight.Black,
                fontSize = 19.sp,
                textAlign = TextAlign.Center
            )
            Box(modifier = Modifier.size(116.dp)) {
                Image(
                    painter = painterResource(portraitRes),
                    contentDescription = culprit.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).border(1.5.dp, Color(0xFF111827), RoundedCornerShape(8.dp))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .rotate(-14f)
                        .border(2.dp, if (verdict.won) TCrimson else Color(0xFF334155), RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(0.6f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(if (verdict.won) "تم القبض" else "مشتبه حر", color = if (verdict.won) TCrimson else Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
            Text(verdict.title, color = Color(0xFF111827), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text(verdict.explanation, color = Color(0xFF374151), fontSize = 12.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
            Text("+${verdict.earnedGems} جواهر  ·  +${verdict.earnedXp} XP", color = Color(0xFF047857), fontWeight = FontWeight.Black, fontSize = 13.5.sp)
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F172A), contentColor = TCyan),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("العودة إلى لوحة التحقيق", fontWeight = FontWeight.Black)
            }
        }
    }
}
