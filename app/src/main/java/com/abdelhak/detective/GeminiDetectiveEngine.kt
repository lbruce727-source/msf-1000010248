package com.abdelhak.detective

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

enum class LieStatus(val label: String) {
    TRUTHFUL("✅ متماسك"),
    EVASIVE("⚠️ مراوغة محتملة"),
    CONTRADICTION("🚨 تناقض واضح!")
}

data class AiReplyResult(
    val text: String,
    val stressDelta: Int = 0,
    val lawyerObjection: String? = null,
    val lieStatus: LieStatus = LieStatus.TRUTHFUL,
    val emotion: SuspectEmotion = SuspectEmotion.CALM,
    val confessed: Boolean = false,
    val liveWhisper: String? = null,
    val usedAi: Boolean = false,
    val modelUsed: String = ""
)


data class PoliceCallBriefing(
    val openingLine: String,
    val crimeTitle: String,
    val victimSummary: String,
    val locationDetail: String,
    val emotion: SuspectEmotion
)


data class CctvFrameEvent(
    val timeLabel: String,
    val cameraCode: String,
    val caption: String,
    val suspectX: Float,
    val suspectY: Float,
    val suspicious: Boolean
)

object GeminiDetectiveEngine {
    // Active December 2026 models ordered for speed vs depth
    private val FAST_MODELS = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.8-flash"
    )
    private val DEEP_MODELS = listOf(
        "gemini-3.8-flash",
        "gemini-3.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite"
    )

    @Volatile
    private var cachedDynamicModel: String? = null

    @Volatile
    private var lastErrorMsg: String = ""

    @Volatile
    var lastLatencyMs: Long = 0L

    @Volatile
    var preferredModelOverride: String = ""

    @Volatile
    var darijaLevel: Int = 2

    private val recentOfflineLines = mutableListOf<String>()

    fun getLastError(): String = lastErrorMsg

    private fun fixArabicTypos(raw: String): String {
        return raw
            .replace("شرقت ", "سُرقت ")
            .replace("شرقتها", "سرقتها")
            .replace("الشّرقة", "السرقة")
            .replace("تُعثر على", "عُثر على")
            .replace("تعثر على", "عُثر على")
            .replace("أسرار د دفينة", "أسرار دفينة")
            .replace("  ", " ")
            .trim()
    }

    private fun discoverAvailableModel(apiKey: String): String? {
        return runCatching {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                lastErrorMsg = "ListModels HTTP $code"
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(body).optJSONArray("models") ?: return null
            var fallback: String? = null
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                val supportsGen = (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                if (!supportsGen) continue
                val rawName = m.optString("name", "").removePrefix("models/")
                if (rawName.contains("flash", ignoreCase = true) &&
                    !rawName.contains("live", ignoreCase = true) &&
                    !rawName.contains("image", ignoreCase = true) &&
                    !rawName.contains("tts", ignoreCase = true)
                ) {
                    return rawName
                }
                if (fallback == null && rawName.contains("gemini", ignoreCase = true) && !rawName.contains("tts", ignoreCase = true)) {
                    fallback = rawName
                }
            }
            fallback
        }.getOrNull()
    }

    private fun postGemini(
        apiKey: String,
        prompt: String,
        fastMode: Boolean = true,
        jsonMode: Boolean = false,
        timeoutMs: Int = 10000,
        temperature: Double = 0.85
    ): Pair<String?, String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            lastErrorMsg = "لم يتم إدخال مفتاح Gemini"
            return null to ""
        }
        val baseList = if (fastMode) FAST_MODELS else DEEP_MODELS
        val candidates = buildList {
            if (preferredModelOverride.isNotBlank()) add(preferredModelOverride.trim())
            if (!fastMode) cachedDynamicModel?.let { add(it) }
            addAll(baseList)
            if (fastMode) cachedDynamicModel?.let { add(it) }
        }.distinct()

        for (model in candidates) {
            val tStart = System.currentTimeMillis()
            val res = callModel(cleanKey, model, prompt, timeoutMs, jsonMode, temperature)
            if (res != null) lastLatencyMs = System.currentTimeMillis() - tStart
            if (res != null) {
                cachedDynamicModel = model
                lastErrorMsg = ""
                return res to model
            }
        }
        val discovered = discoverAvailableModel(cleanKey)
        if (!discovered.isNullOrBlank() && discovered !in candidates) {
            val res = callModel(cleanKey, discovered, prompt, timeoutMs, jsonMode, temperature)
            if (res != null) {
                cachedDynamicModel = discovered
                lastErrorMsg = ""
                return res to discovered
            }
        }
        return null to ""
    }

    private fun callModel(
        apiKey: String,
        model: String,
        prompt: String,
        timeoutMs: Int,
        jsonMode: Boolean,
        temperature: Double
    ): String? {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = timeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val genCfg = JSONObject().apply {
                put("temperature", temperature)
                if (jsonMode) put("responseMimeType", "application/json")
            }
            val payload = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                ))
                put("generationConfig", genCfg)
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } ?: "" }.getOrDefault("")
                lastErrorMsg = "$model → HTTP $code ${errBody.take(90)}"
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            JSONObject(body)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text", "")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            lastErrorMsg = "$model → ${e.message?.take(80) ?: "خطأ شبكة"}"
            null
        }
    }

    suspend fun testApiKey(apiKey: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val (reply, model) = postGemini(apiKey, "رد بكلمة واحدة فقط: متصل", fastMode = true, timeoutMs = 8000, temperature = 0.1)
        val ms = System.currentTimeMillis() - t0
        if (!reply.isNullOrBlank()) {
            true to "نجح الاتصال السريع (${ms}ms)! النموذج النشط: $model ✅"
        } else {
            false to "فشل الاتصال: ${lastErrorMsg.ifBlank { "تحقق من المفتاح أو الإنترنت" }}"
        }
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull()
    }

    suspend fun generateInfiniteCase(apiKey: String, dialect: DialectMode): CrimeCase = withContext(Dispatchers.IO) {
        val cities = listOf("الجزائر العاصمة", "وهران", "قسنطينة", "تلمسان", "عنابة", "بجاية", "المشرية", "غرداية", "سطيف", "البليدة")
        val city = cities.random()
        val langNote = if (dialect == DialectMode.DARIJA) {
            "اكتب القصة والأدلة بعربية فصحى سليمة وخالية تماماً من الأخطاء الإملائية (مثل سُرقت وليس شرقت) مع أسماء وأجواء جزائرية أصيلة."
        } else {
            "اكتب القصة والأدلة بالعربية الفصحى السليمة والخالية من الأخطاء الإملائية."
        }
        val prompt = """
            أنت كاتب روايات تحقيق جنائي محترف (غير دموية، أسلوب أجاثا كريستي).
            أنشئ قضية جديدة ومبتكرة في مدينة $city.
            $langNote
            أرجع JSON فقط بهذا الشكل الدقيق (مع 5 أدلة عميقة و4 مشتبهين: رجلان وامرأتان):
            {
              "title": "عنوان مثير للقضية",
              "difficulty": "متوسط",
              "summary": "ملخص القصة في جملتين دقيقتين وسليمتين إملائياً",
              "victim": "اسم الضحية ودوره",
              "timeWindow": "مثال: 21:00 - 21:30",
              "motive": "الدافع الحقيقي",
              "solution": "شرح الحل الكامل ومن الفاعل وكيف نفذ",
              "culpritIndex": 0,
              "clues": [
                {"title": "عنوان دليل 1", "detail": "تفصيل محكم", "exposesIndex": 0},
                {"title": "عنوان دليل 2", "detail": "تفصيل محكم", "exposesIndex": 0},
                {"title": "عنوان دليل 3", "detail": "تفصيل محكم", "exposesIndex": 0},
                {"title": "عنوان دليل 4", "detail": "تفصيل محكم", "exposesIndex": 1},
                {"title": "عنوان دليل 5", "detail": "تفصيل محكم", "exposesIndex": 2}
              ],
              "suspects": [
                {"name": "اسم رجل جزائري", "gender": "M", "age": 40, "role": "المهنة", "alibi": "أين كان", "secret": "سره", "lawyer": "الأستاذ فاروق"},
                {"name": "اسم امرأة جزائرية", "gender": "F", "age": 33, "role": "المهنة", "alibi": "أين كانت", "secret": "سرها", "lawyer": "الأستاذة مريم"},
                {"name": "اسم رجل جزائري", "gender": "M", "age": 52, "role": "المهنة", "alibi": "أين كان", "secret": "سره", "lawyer": "الأستاذ سمير"},
                {"name": "اسم امرأة جزائرية", "gender": "F", "age": 28, "role": "المهنة", "alibi": "أين كانت", "secret": "سرها", "lawyer": "الأستاذ ياسين"}
              ]
            }
        """.trimIndent()

        // Fast mode + strict JSON + 10s read timeout so UI never stalls
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, jsonMode = true, timeoutMs = 10000, temperature = 0.8)
        val obj = raw?.let { extractJsonObject(it) }
        if (obj != null) {
            val malePortraits = listOf("karim", "rachid")
            val femalePortraits = listOf("salma", "nadia")
            val femaleNames = listOf("سلمى", "نادية", "أمينة", "مريم", "فاطمة", "ليلى", "ياسمين", "حنان", "سارة", "نسرين", "إيمان", "هدى", "خديجة", "سميرة", "نورة", "زينب")
            var maleUsed = 0
            var femaleUsed = 0
            val culpritIdx = obj.optInt("culpritIndex", 0).coerceIn(0, 3)
            val sArr = obj.optJSONArray("suspects") ?: JSONArray()
            val suspects = mutableListOf<Suspect>()
            val usedPortraits = mutableSetOf<String>()
            for (i in 0 until minOf(4, sArr.length())) {
                val so = sArr.optJSONObject(i) ?: continue
                val cleanName = fixArabicTypos(so.optString("name", "مشتبه به ${i + 1}"))
                val rawG = so.optString("gender", "").trim().uppercase()
                val isFem = when {
                    rawG.startsWith("F") -> true
                    rawG.startsWith("M") -> false
                    femaleNames.any { cleanName.startsWith(it) || cleanName.contains(" $it") } -> true
                    else -> false
                }
                val pKey = PortraitLibrary.pickUnique(isFem, so.optInt("age", 35), usedPortraits)
                suspects.add(
                    Suspect(
                        id = "s_$i",
                        name = cleanName,
                        age = so.optInt("age", 35),
                        role = fixArabicTypos(so.optString("role", "شاهد")),
                        portraitKey = pKey,
                        alibi = fixArabicTypos(so.optString("alibi", "كنت في منزلي")),
                        secret = fixArabicTypos(so.optString("secret", "يخفي خلافاً قديماً")),
                        lawyerName = fixArabicTypos(so.optString("lawyer", "الأستاذ فاروق")),
                        isCulprit = (i == culpritIdx),
                        baseStress = if (i == culpritIdx) 34 else Random.nextInt(15, 28),
                        explicitGender = if (isFem) "F" else "M"
                    )
                )
            }
            if (suspects.size >= 2) {
                val cArr = obj.optJSONArray("clues") ?: JSONArray()
                val clues = mutableListOf<CaseClue>()
                for (i in 0 until cArr.length()) {
                    val co = cArr.optJSONObject(i) ?: continue
                    val exIdx = co.optInt("exposesIndex", 0).coerceIn(0, suspects.lastIndex)
                    clues.add(
                        CaseClue(
                            id = "ai_c_$i",
                            title = fixArabicTypos(co.optString("title", "دليل ${i + 1}")),
                            detail = fixArabicTypos(co.optString("detail", "")),
                            exposesSuspectId = suspects[exIdx].id
                        )
                    )
                }
                return@withContext CrimeCase(
                    id = "ai_${System.currentTimeMillis()}",
                    title = fixArabicTypos(obj.optString("title", "قضية $city الغامضة")),
                    city = city,
                    difficulty = fixArabicTypos(obj.optString("difficulty", "متوسط")),
                    summary = fixArabicTypos(obj.optString("summary", "قضية جديدة مولّدة بالذكاء الاصطناعي.")),
                    victim = fixArabicTypos(obj.optString("victim", "مجهول")),
                    timeWindow = obj.optString("timeWindow", "21:00 - 21:30"),
                    motive = fixArabicTypos(obj.optString("motive", "مكاسب مالية")),
                    solution = fixArabicTypos(obj.optString("solution", "تم كشف الفاعل عبر التناقض في الأدلة.")),
                    clues = clues,
                    suspects = suspects,
                    rewardGems = 55,
                    rewardXp = 175,
                    isAiGenerated = true
                )
            }
        }
        buildOfflineProceduralCase(city)
    }

    private fun buildOfflineProceduralCase(city: String): CrimeCase {
        val scenarios = listOf(
            Triple("اختفاء لوحة أثرية من المتحف", "مدير المتحف", "سرقة اللوحة قبل مزاد دولي"),
            Triple("توقف سيرفر البنك المركزي", "المهندس الرئيسي", "إخفاء ثغرة أمنية قديمة"),
            Triple("سرقة مفتاح الخزنة القديمة", "صاحب المتجر", "سداد دين عاجل قبل الصباح"),
            Triple("تزوير توقيع عقد العقار", "المحامي المتقاعد", "الاستحواذ على قطعة أرض ثمينة"),
            Triple("اختفاء مخطوطة نادرة من المكتبة", "أمين المكتبة", "بيعها لهاوٍ خارج البلاد")
        )
        val sc = scenarios.random()
        val culpritIdx = Random.nextInt(0, 4)
        val offMaleNames = listOf("كريم بن علي", "رشيد منصوري", "يوسف بوزيد", "طارق حمداني", "الحاج مصطفى", "بلال سليمي", "د. عمر بن يوسف", "أمين شرقي")
        val offFemaleNames = listOf("سلمى قاسي", "نادية بوعلام", "د. فتيحة مراد", "إيمان بلقاسم", "مريم تواتي", "خالتي زهرة", "ليندة عمارة", "سامية بن سالم")
        val offMaleRoles = listOf("شريك تجاري", "حارس الأمن الليلي", "طالب جامعي", "رجل أعمال", "حرفي متقاعد", "تقني صيانة", "طبيب", "صحفي")
        val offFemaleRoles = listOf("مستشارة فنية", "المحاسِبة", "طبيبة", "مديرة بنك", "صحفية", "مالكة المتجر", "مصممة مجوهرات", "مهندسة معمارية")
        val mPick = (0..7).shuffled().take(2)
        val fPick = (0..7).shuffled().take(2)
        val baseSuspects = listOf(
            Triple(offMaleNames[mPick[0]], offMaleRoles[mPick[0]], PortraitLibrary.MALE_KEYS[mPick[0]]),
            Triple(offFemaleNames[fPick[0]], offFemaleRoles[fPick[0]], PortraitLibrary.FEMALE_KEYS[fPick[0]]),
            Triple(offMaleNames[mPick[1]], offMaleRoles[mPick[1]], PortraitLibrary.MALE_KEYS[mPick[1]]),
            Triple(offFemaleNames[fPick[1]], offFemaleRoles[fPick[1]], PortraitLibrary.FEMALE_KEYS[fPick[1]])
        ).mapIndexed { i, (name, role, pKey) ->
            Suspect(
                id = "off_$i",
                name = name,
                age = 29 + i * 7,
                role = role,
                portraitKey = pKey,
                alibi = if (i == culpritIdx) "كنت قرب المدخل الخلفي لكنني لم أرَ شيئاً." else "كنت مع زميلي في الطابق العلوي.",
                secret = if (i == culpritIdx) "يملك الدافع الحقيقي وظهر في الكاميرا متأخراً." else "يخفي خلافاً بسيطاً لكنه بريء.",
                lawyerName = listOf("الأستاذ فاروق", "الأستاذة مريم", "الأستاذ سمير", "الأستاذ ياسين")[i],
                isCulprit = i == culpritIdx,
                baseStress = if (i == culpritIdx) 36 else 18 + i * 2,
                explicitGender = if (i % 2 == 1) "F" else "M"
            )
        }
        val culprit = baseSuspects[culpritIdx]
        return CrimeCase(
            id = "proc_${System.currentTimeMillis()}",
            title = "${sc.first} ($city)",
            city = city,
            difficulty = listOf("سهل", "متوسط", "صعب").random(),
            summary = "وقعت الحادثة في $city بين الساعة 20:30 و21:15. جميع الأبواب كانت مغلقة من الداخل.",
            victim = sc.second,
            timeWindow = "20:30 - 21:15 مساءً",
            motive = sc.third,
            solution = "الفاعل هو ${culprit.name} (${culprit.role}) لأنه خالف شهادته حول مكانه وترك دليلاً حاسماً.",
            clues = listOf(
                CaseClue("pc1", "تسجيل كاميرا الممر", "التُقطت حركة مريبة تطابق أوصاف ${culprit.name} عند 20:52.", culprit.id),
                CaseClue("pc2", "رسالة محذوفة", "محادثة تتحدث عن ${sc.third} قبل الحادثة بيوم.", culprit.id),
                CaseClue("pc3", "كشف زمني للبوابة", "يثبت وجود دخول متأخر برمز ${culprit.name}.", culprit.id),
                CaseClue("pc4", "إيصال قديم", "يثبت أن أحد الشهود كان خارج المبنى وقتها.", baseSuspects[(culpritIdx + 1) % 4].id)
            ),
            suspects = baseSuspects,
            rewardGems = 45,
            rewardXp = 140,
            isAiGenerated = true
        )
    }

    suspend fun askCharacter(
        apiKey: String,
        role: PlayerRole,
        dialect: DialectMode,
        crimeCase: CrimeCase,
        suspect: Suspect,
        userMessage: String,
        presentedClue: CaseClue?,
        currentStress: Int,
        tactic: InterrogationTactic,
        fastMode: Boolean,
        historySnippet: String
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val dialectInstruction = if (dialect == DialectMode.DARIJA) {
            """
            ${when (darijaLevel) {
                1 -> "تكلّم بدارجة جزائرية خفيفة ومفهومة جداً، قريبة من كلام الناس المثقفين في الجزائر."
                3 -> "تكلّم بدارجة جزائرية شعبية أصيلة وحية جداً كما يتحدث الناس في الشارع الجزائري باحترام وواقعية!"
                else -> "تكلّم بدارجة جزائرية يومية طبيعية تماماً مثل إنسان جزائري حقيقي يتحدث مباشرة في مكالمة حية!"
            }}
            أمثلة للأسلوب المطلوب (لا تنسخها حرفياً، قلّد طبيعتها فقط):
            - "والله غير راك غالط يا سي المحقق، أنا ما شفت والو، واش جابني لهاد الشي؟"
            - "اسمعني مليح، وقت اللي طفى الضو كنت نهدر في التليفون، شوف إذا ما تصدقنيش!"
            - "آه... استنى دقيقة... صح كنت متقلق شوية بصح ماشي أنا اللي درتها!"
            ممنوع تماماً: الفصحى الجامدة، اللهجة الشامية أو المصرية، الأسلوب الروبوتي، أو الأخطاء الإملائية.
            """.trimIndent()
        } else {
            """
            تكلّم بالعربية الفصحى الحية والسلسة مثل إنسان حقيقي من لحم ودم، بمشاعر طبيعية ومباشرة وبدون أي أسلوب روبوتي أو تكرار.
            """.trimIndent()
        }
        val clueText = presentedClue?.let { "واجهك المحقق الآن بهذا الدليل القوي: «${it.title}» — ${it.detail}." } ?: ""
        val genderWord = if (suspect.isFemale) "امرأة" else "رجل"
        val maxSentences = if (fastMode) "جملة إلى جملتين طبيعيتين وسريعتين" else "جملتين إلى 3 جمل مشحونة بالمشاعر"

        val prompt = if (role == PlayerRole.DETECTIVE) {
            """
            أنت ممثل محترف تؤدي صوت وشخصية $genderWord اسمها "${suspect.name}" (${suspect.role}, ${suspect.age} سنة) في غرفة استجواب جنائي.
            القضية: ${crimeCase.title} — ${crimeCase.summary}
            ذريعتك: ${suspect.alibi}
            سرك الخفي: ${suspect.secret}
            هل أنت الفاعل؟ ${if (suspect.isCulprit) "نعم، أنت المذنب الحقيقي! أنكر بذكاء بالبداية، لكن إذا وصل توترك لـ 80% أو واجهك المحقق بدليل قاطع متكرر، انهار واعترف بالتفاصيل كاملة بحزن وندم!" else "لا، أنت بريء من الجريمة لكن تخفي سراً جانبياً يسبب توترك."}
            أسلوب المحقق الآن: ${tactic.promptHint}
            مستوى توترك الحالي: $currentStress/100.
            $clueText
            آخر الحوار: $historySnippet
            كلام المحقق لك الآن: "$userMessage"
            $dialectInstruction
            أجب في $maxSentences فقط حتى تكون الاستجابة فورية وطبيعية مثل كلام البشر في المكالمات الحية.
            في آخر سطر أضف هذه الوسوم بالضبط:
            [STRESS:+N] (رقم بين -5 و +28)
            [LIE:T] متماسك أو [LIE:E] مراوغة أو [LIE:C] تناقض واضح
            [EMO:calm|mocking|defensive|nervous|angry|scared|broken|confessing]
            [CONFESS:Y] فقط إذا انهار الفاعل واعترف الآن، وإلا [CONFESS:N]
            [WHISPER:ملاحظة قصيرة جداً للمحقق إذا وُجد تناقض أو ثغرة يمكن استغلالها، أو فارغ]
            """.trimIndent()
        } else {
            """
            أنت محقق جزائري ذكي جداً وحاد الملاحظة وتستجوب اللاعب الذي يلعب دور "${suspect.name}" في القضية: ${crimeCase.title}.
            $clueText
            آخر الحوار: $historySnippet
            دفاع اللاعب الآن: "$userMessage"
            $dialectInstruction
            رد في $maxSentences فقط.
            في آخر سطر أضف: [STRESS:+N] [LIE:T|E|C] [EMO:calm|mocking|defensive|nervous|angry] [CONFESS:N] [WHISPER:]
            """.trimIndent()
        }

        val (raw, modelUsed) = postGemini(
            apiKey = apiKey,
            prompt = prompt,
            fastMode = fastMode,
            timeoutMs = if (fastMode) 9000 else 14000,
            temperature = 0.92
        )
        if (!raw.isNullOrBlank()) {
            val stressRx = Regex("\\[STRESS:([+-]?\\d+)\\]")
            val lieRx = Regex("\\[LIE:([TEC])\\]")
            val emoRx = Regex("\\[EMO:([a-zA-Z]+)\\]")
            val confRx = Regex("\\[CONFESS:([YN])\\]")
            val whispRx = Regex("\\[WHISPER:([^\\]]*)\\]")

            val delta = stressRx.find(raw)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(-10, 28)
                ?: if (presentedClue != null) 18 else when (tactic) {
                    InterrogationTactic.SHARP -> 11
                    InterrogationTactic.SILENCE -> 9
                    InterrogationTactic.SOFT -> 5
                }
            val lieCode = lieRx.find(raw)?.groupValues?.get(1) ?: if (presentedClue != null) "C" else if (delta >= 12) "E" else "T"
            val lieStatus = when (lieCode) {
                "C" -> LieStatus.CONTRADICTION
                "E" -> LieStatus.EVASIVE
                else -> LieStatus.TRUTHFUL
            }
            val emo = SuspectEmotion.fromCode(emoRx.find(raw)?.groupValues?.get(1))
            val confessed = (confRx.find(raw)?.groupValues?.get(1) == "Y" && suspect.isCulprit) ||
                (suspect.isCulprit && currentStress + delta >= 92 && presentedClue != null)
            val whisper = whispRx.find(raw)?.groupValues?.get(1)?.trim()?.takeIf { it.length >= 6 }

            val clean = fixArabicTypos(
                raw.replace(stressRx, "")
                    .replace(lieRx, "")
                    .replace(emoRx, "")
                    .replace(confRx, "")
                    .replace(whispRx, "")
                    .trim()
            )
            val lawyerNote = if ((presentedClue != null && delta >= 16) || lieStatus == LieStatus.CONTRADICTION) {
                "${suspect.lawyerName}: اعتراض! أطلب إثباتاً رسمياً قبل مواصلة هذا الضغط!"
            } else null

            return@withContext AiReplyResult(
                text = clean,
                stressDelta = delta,
                lawyerObjection = lawyerNote,
                lieStatus = lieStatus,
                emotion = if (confessed) SuspectEmotion.CONFESSING else emo,
                confessed = confessed,
                liveWhisper = whisper,
                usedAi = true,
                modelUsed = modelUsed
            )
        }

        offlineReply(role, dialect, crimeCase, suspect, userMessage, presentedClue, currentStress, tactic)
    }

    suspend fun generateSmartHints(
        apiKey: String,
        dialect: DialectMode,
        crimeCase: CrimeCase,
        suspect: Suspect,
        lastReply: String,
        currentStress: Int,
        hintRound: Int
    ): SmartHintPack = withContext(Dispatchers.IO) {
        val cluesSummary = crimeCase.clues.joinToString(" | ") { "${it.title}: ${it.detail}" }
        val lang = if (dialect == DialectMode.DARIJA) "الدارجة الجزائرية الطبيعية" else "العربية الفصحى السلسة"
        val prompt = """
            أنت مساعد تحقيق ذكي محترف يهمس في أذن المحقق أثناء استجواب "${suspect.name}" (${suspect.role}).
            القضية: ${crimeCase.title}
            التوقيت: ${crimeCase.timeWindow}
            إفادة المشتبه به: ${suspect.alibi}
            مستوى التوتر الحالي: $currentStress/100
            الأدلة المتاحة: $cluesSummary
            آخر كلام قاله المشتبه به: "$lastReply"
            رقم الجولة التكتيكية: $hintRound (غيّر الزاوية تماماً عن التلميحات السابقة ولا تكرر!).
            أرجع JSON فقط بهذا الشكل الدقيق:
            {
              "softTip": "تلميح خفيف ومفيد بدون حرق الحل مباشرة",
              "suggestedQuestion": "سؤال مباشر ومحرج باللغة $lang يضعه المحقق الآن للضغط عليه",
              "contradictionSpot": "نقطة الشك أو التناقض في كلامه مقارنة بالتوقيت أو الأدلة",
              "pressureStrategy": "خطة ضغط عملية: أي دليل يخرجه الآن أو أي أسلوب يستعمله (تليين/مواجهة/استفزاز)"
            }
        """.trimIndent()

        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, jsonMode = true, timeoutMs = 8500, temperature = 0.95)
        val obj = raw?.let { extractJsonObject(it) }
        if (obj != null) {
            return@withContext SmartHintPack(
                softTip = fixArabicTypos(obj.optString("softTip", "ركّز على التوقيت الدقيق قبل وبعد وقوع الحادثة.")),
                suggestedQuestion = fixArabicTypos(obj.optString("suggestedQuestion", "وين كنت بالضبط دقيقة بدقيقة وقت ${crimeCase.timeWindow}؟")),
                contradictionSpot = fixArabicTypos(obj.optString("contradictionSpot", "إفادته عامة وتنقصها تفاصيل يمكن التحقق منها.")),
                pressureStrategy = fixArabicTypos(obj.optString("pressureStrategy", "ابدأ بمواجهة هادئة ثم أظهر أقوى دليل لديك.")),
                fromAi = true
            )
        }

        // Rich rotating offline tactical hints so user always gets fresh tips
        val matchingClue = crimeCase.clues.firstOrNull { it.exposesSuspectId == suspect.id } ?: crimeCase.clues.firstOrNull()
        val offlinePool = listOf(
            SmartHintPack(
                softTip = "لاحظ كم كان رد ${suspect.name} سريعاً أو عاماً بخصوص توقيت ${crimeCase.timeWindow}.",
                suggestedQuestion = if (dialect == DialectMode.DARIJA)
                    "سمعني مليح يا ${suspect.name}، قلتلي «${suspect.alibi}» — شكون يقدر يحلف ويأكد هذا التوقيت بالضبط؟"
                else
                    "أخبرني بدقة يا ${suspect.name}، من يستطيع تأكيد إفادتك خلال ${crimeCase.timeWindow}؟",
                contradictionSpot = "الإفادة تفتقر إلى شاهد محايد يؤكد وجود ${suspect.name} طوال الفترة الحرجة.",
                pressureStrategy = "استعمل أسلوب «⚡ مواجهة» ثم ارمِ دليل: ${matchingClue?.title ?: "كشف الوقت"}."
            ),
            SmartHintPack(
                softTip = "جرّب سحب الكلام بهدوء أولاً قبل إظهار الدليل، الناس تكشف تفاصيل أكثر وهي مرتاحة.",
                suggestedQuestion = if (dialect == DialectMode.DARIJA)
                    "قولي بصراحة، واش كان بينك وبين الضحية قبل الحادثة بيومين؟ ما تخبيش عليا."
                else
                    "بصراحة، ما طبيعة خلافك أو آخر تواصل لك مع الضحية قبل الحادثة؟",
                contradictionSpot = "قد يخفي ${suspect.name} دافعاً شخصياً أو سراً جانبياً يفسّر توتره الحالي ($currentStress%).",
                pressureStrategy = "استعمل أسلوب «🤝 تليين» للاستدراج، ثم فاجئه بطلب دليل مضاد جديد."
            ),
            SmartHintPack(
                softTip = "اطلب منه إعادة روايته من الأخير للأول! من يكذب يتعثر دائماً في الترتيب العكسي.",
                suggestedQuestion = if (dialect == DialectMode.DARIJA)
                    "عاودلي القصة بالعكس من ساعة اكتشاف الجريمة حتى قبلها بساعة... دقيقة بدقيقة."
                else
                    "أعد سرد تحركاتك بترتيب زمني عكسي، من لحظة اكتشاف الحادثة حتى ساعة قبلها.",
                contradictionSpot = "المذنب عادة يركّز على التبرير وليس على تسلسل الأحداث الطبيعي.",
                pressureStrategy = "بعد رده، اضغط زر «🔍 دليل مضاد» لكسر إنكاره فوراً."
            ),
            SmartHintPack(
                softTip = "قارن بين مكان ${suspect.name} ومكان الحارس أو باقي الشهود في لوحة الأدلة.",
                suggestedQuestion = if (dialect == DialectMode.DARIJA)
                    "إذا سقسيت باقي الموجودين دروك، واش راح يقولولي عليك وقت ${crimeCase.timeWindow}؟"
                else
                    "إذا واجهتك بشهادات باقي الموجودين الآن، هل ستطابق روايتك حرفياً؟",
                contradictionSpot = if (suspect.isCulprit) "توقيت تحرك ${suspect.name} يتقاطع مع أقوى دليل في ملف القضية." else "قد يملك ${suspect.name} معلومة رأى بها الفاعل الحقيقي.",
                pressureStrategy = "اضغط بـ «🧊 استفزاز» لرفع التوتر، وإذا تعدّى 75% أخرج الدليل القاطع."
            )
        )
        offlinePool[hintRound % offlinePool.size]
    }

    suspend fun generateCounterEvidence(
        apiKey: String,
        crimeCase: CrimeCase,
        suspect: Suspect,
        lastReply: String
    ): CaseClue = withContext(Dispatchers.IO) {
        val prompt = """
            أنت خبير أدلة جنائية في لعبة تحقيق (غير دموية).
            القضية: ${crimeCase.title} (${crimeCase.timeWindow})
            المشتبه به المستجوب حالياً: "${suspect.name}" (${suspect.role}) — هل هو الفاعل: ${if (suspect.isCulprit) "نعم" else "لا"}
            آخر كلام قاله المشتبه به: "$lastReply"
            اخترع دليلاً جنائياً جديداً وواقعياً يرد مباشرة على كلامه (مثل: رسالة محذوفة، تفريغ كاميرا، إيصال، بصمة، شهادة تقنية).
            أرجع JSON فقط:
            {"title": "عنوان الدليل (3-5 كلمات)", "detail": "وصف قصير ومقنع للدليل في جملة واحدة"}
        """.trimIndent()

        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, jsonMode = true, timeoutMs = 8000, temperature = 0.85)
        val obj = raw?.let { extractJsonObject(it) }
        if (obj != null) {
            return@withContext CaseClue(
                id = "ai_ev_${System.currentTimeMillis()}",
                title = fixArabicTypos(obj.optString("title", "تفريغ كاميرا إضافي")),
                detail = fixArabicTypos(obj.optString("detail", "تم رصد نشاط مطابق لتوقيت ${crimeCase.timeWindow} يتعارض مع أقوال ${suspect.name}.")),
                exposesSuspectId = if (suspect.isCulprit) suspect.id else crimeCase.suspects.firstOrNull { it.isCulprit }?.id ?: suspect.id,
                isAiGenerated = true
            )
        }

        val templates = listOf(
            "سجل مكالمات محذوفة" to "أظهر الفحص التقني اتصالاً مشفراً قبل ${crimeCase.timeWindow} بدقائق يُناقض رواية ${suspect.name}.",
            "لقطة كاميرا الشارع المقابل" to "التُقطت حركة سريعة مطابقة لملابس ${suspect.name} قرب المدخل الخلفي وقت الحادثة.",
            "أثر رقمي على الهاتف" to "تم العثور على ملاحظة مؤقتة محذوفة تذكر التوقيت الحقيقي للحادثة.",
            "شهادة عامل النظافة" to "أكد شاهد إضافي سماعه خطوات متوترة وصوت إغلاق باب أثناء انقطاع الهدوء."
        )
        val picked = templates.random()
        CaseClue(
            id = "ai_ev_${System.currentTimeMillis()}",
            title = picked.first,
            detail = picked.second,
            exposesSuspectId = if (suspect.isCulprit) suspect.id else crimeCase.suspects.firstOrNull { it.isCulprit }?.id ?: suspect.id,
            isAiGenerated = true
        )
    }

    private fun pickFresh(options: List<String>): String {
        val available = options.filterNot { it in recentOfflineLines }
        val chosen = (available.ifEmpty { options }).random()
        recentOfflineLines.add(chosen)
        if (recentOfflineLines.size > 8) recentOfflineLines.removeAt(0)
        return chosen
    }

    private fun offlineReply(
        role: PlayerRole,
        dialect: DialectMode,
        crimeCase: CrimeCase,
        suspect: Suspect,
        msg: String,
        clue: CaseClue?,
        stress: Int,
        tactic: InterrogationTactic
    ): AiReplyResult {
        val darija = dialect == DialectMode.DARIJA
        if (role == PlayerRole.CULPRIT) {
            val reply = if (darija) pickFresh(listOf(
                "يا خويا كلامك ما يقنعش بزاف، وين كنت بالضبط وقت ${crimeCase.timeWindow}؟",
                "همم... صح هدرتك منظمة، بصح كاين تناقض مع التوقيت. شكون يقدر يشهدلك؟",
                "راك تهرب من السؤال الرئيسي! عطيني تفاصيل دقيقة وما تلفّش وتدور."
            )) else pickFresh(listOf(
                "إجابتك مقتضبة جداً، أين كنت تحديداً خلال ${crimeCase.timeWindow}؟",
                "روايتك تبدو متماسكة ظاهرياً، لكن هناك ثغرة واضحة في التوقيت. من يؤكد كلامك؟",
                "لا تحاول المراوغة، أجبني مباشرة عن موقعك وقت وقوع الحادثة."
            ))
            return AiReplyResult(
                text = reply,
                stressDelta = if (msg.length < 15) 14 else 6,
                lieStatus = if (msg.length < 15) LieStatus.EVASIVE else LieStatus.TRUTHFUL,
                emotion = if (msg.length < 15) SuspectEmotion.DEFENSIVE else SuspectEmotion.CALM,
                usedAi = false
            )
        }

        if (clue != null) {
            val hits = clue.exposesSuspectId == suspect.id
            if (hits) {
                val willConfess = suspect.isCulprit && stress >= 75
                val txt = if (willConfess) {
                    if (darija) "خلاص... تعبت! ما قدرتش نكذب أكثر! أنا اللي درتها... ${crimeCase.solution}"
                    else "توقف... لقد انتهى الأمر، سأعترف بكل شيء... ${crimeCase.solution}"
                } else if (darija) {
                    if (suspect.isCulprit) "آه... استنى شوية! هاد الدليل (${clue.title}) ماشي كيما راك فاهم! صح كنت تحت ضغط كبير بصح..."
                    else "والله يا سي المحقق، هاد الدليل (${clue.title}) صدمتني بيه! صح كنت مخبي عليك: ${suspect.secret}"
                } else {
                    if (suspect.isCulprit) "انتظر لحظة... هذا الدليل (${clue.title}) أُسيء فهمه! أعترف أن ظروفي كانت صعبة، لكنني..."
                    else "أعتذر أيها المحقق، سأقول الحقيقة كاملة بخصوص (${clue.title}): ${suspect.secret}"
                }
                val objection = if (!willConfess) "${suspect.lawyerName}: اعتراض! أطلب التحقق من مصدر هذا الدليل قبل توجيه أي اتهام." else null
                return AiReplyResult(
                    text = txt,
                    stressDelta = if (suspect.isCulprit) 26 else 16,
                    lawyerObjection = objection,
                    lieStatus = LieStatus.CONTRADICTION,
                    emotion = if (willConfess) SuspectEmotion.CONFESSING else SuspectEmotion.SCARED,
                    confessed = willConfess,
                    liveWhisper = if (!willConfess && suspect.isCulprit) "انتبه! ارتبك بشدة أمام «${clue.title}» — اضغط عليه أكثر ليعترف!" else null,
                    usedAi = false
                )
            } else {
                val txt = if (darija) "هاد الدليل (${clue.title}) ما عندو حتى علاقة بيا يا سي المحقق، روح شوف غيري."
                else "هذا الدليل (${clue.title}) لا يخصني إطلاقاً أيها المحقق."
                return AiReplyResult(txt, 2, null, LieStatus.TRUTHFUL, SuspectEmotion.MOCKING, usedAi = false)
            }
        }

        val tacticBoost = when (tactic) {
            InterrogationTactic.SHARP -> 10
            InterrogationTactic.SILENCE -> 8
            InterrogationTactic.SOFT -> 5
        }
        val low = msg.lowercase()
        val hasPressure = listOf("لاطراس", "تغلط", "غلط", "خايف", "كذب", "كدب", "اعترف", "سر", "دليل", "باين", "تتكاكى", "فضح", "تناقض").any { low.contains(it) }
        if (hasPressure || tactic != InterrogationTactic.SOFT) {
            val emo = when {
                stress >= 72 -> SuspectEmotion.BROKEN
                stress >= 50 -> SuspectEmotion.NERVOUS
                tactic == InterrogationTactic.SHARP -> SuspectEmotion.DEFENSIVE
                else -> SuspectEmotion.MOCKING
            }
            val txt = if (darija) {
                if (stress >= 68) pickFresh(listOf(
                    "خلاص ما تزيدش تضغط عليّ! صح كاين حاجة ما قلتهاش: ${suspect.secret}",
                    "يا خويا راني متوتر بزاف... اسمعني مليح، الحقيقة هي أن: ${suspect.secret}",
                    "أنا ماشي مرتاح من هاد الأسئلة... ${suspect.secret}، بصح هاد الشي ما يثبتش أنني الفاعل!"
                )) else pickFresh(listOf(
                    "علاش راك تشك فيّا بالذات؟ الناس الكل تغلط، بصح أنا ما خليت حتى لاطراس!",
                    "يا سي المحقق راك تحاول تطيحني بالكلام، وأنا عارف روحي مليح واش درت!",
                    "ما عندكش حق تتهمني غير بالتخمين، إذا صح عندك حاجة ملموسة جيبها!"
                ))
            } else pickFresh(listOf(
                "أنت تضغط عليّ بدون برهان قاطع! الحقيقة أن ${if (stress >= 68) suspect.secret else "موقفي سليم تماماً."}",
                "لا أحاول إخفاء شيء، لكن طريقتك في الاستجواب تزيد توتري."
            ))
            return AiReplyResult(
                text = txt,
                stressDelta = if (suspect.isCulprit) tacticBoost + 6 else tacticBoost,
                lieStatus = if (stress >= 65) LieStatus.CONTRADICTION else LieStatus.EVASIVE,
                emotion = emo,
                liveWhisper = if (stress >= 60) "ممتاز! توتره ارتفع — استعمل «🔍 دليل مضاد» أو «💡 تلميحات AI» لكسر إنكاره!" else null,
                usedAi = false
            )
        }

        val txt = if (darija) pickFresh(listOf(
            "قتلك من الأول: ${suspect.alibi}، وهادا كل واش نعرف.",
            "أنا غير ${suspect.role} نخدم على روحي، علاش ندخّل روحي في هاد المشكل؟",
            "والله يا سي المحقق، الليلة هذيك كانت عادية عندي حتى انطفى الضو وسمعنا الفوضى.",
            "شوف باقي الناس اللي كانوا حاضرين، أنا كنت بعيد وما شفت والو."
        )) else pickFresh(listOf(
            "أكرر ما قلته سابقاً: ${suspect.alibi}.",
            "بصفتي ${suspect.role} ليس لي أي دافع للتورط في هذه القضية.",
            "ليلة الحادثة كانت طبيعية تماماً بالنسبة لي حتى سمعت بالخبر."
        ))
        return AiReplyResult(txt, tacticBoost, null, if (stress >= 60) LieStatus.EVASIVE else LieStatus.TRUTHFUL, SuspectEmotion.CALM, usedAi = false)
    }

    fun getLawyerAdvice(role: PlayerRole, dialect: DialectMode, suspect: Suspect, clueCount: Int): String {
        return if (role == PlayerRole.CULPRIT) {
            if (dialect == DialectMode.DARIJA) "${suspect.lawyerName}: ابقى هادي وما تتناقضش في الوقت (${suspect.alibi}). إذا ضغط عليك قله يجيب دليل رسمي!"
            else "${suspect.lawyerName}: التزم الهدوء وتمسك بإفادتك الأولى (${suspect.alibi}) واطلب دليلاً ملموساً."
        } else {
            if (dialect == DialectMode.DARIJA) "${suspect.lawyerName}: موكلي مش مجبر يرد على أسئلة بدون دليل. عندك $clueCount أدلة، استعملها بحذر!"
            else "${suspect.lawyerName}: موكلي يتمتع بحق الصمت تجاه الاتهامات غير المدعومة بدليل رسمي."
        }
    }

    suspend fun generateCaseBatch(
        apiKey: String,
        dialect: DialectMode,
        batchSize: Int = 4,
        batchTag: String
    ): List<CrimeCase> = withContext(Dispatchers.IO) {
        val out = mutableListOf<CrimeCase>()
        for (i in 0 until batchSize) {
            val c = generateInfiniteCase(apiKey, dialect).copy(
                id = "batch_${System.currentTimeMillis()}_$i",
                batchTag = batchTag
            )
            out.add(c)
        }
        out
    }

    suspend fun askAiPartnerQuestion(
        apiKey: String,
        dialect: DialectMode,
        crimeCase: CrimeCase,
        suspect: Suspect,
        lastReply: String,
        currentStress: Int
    ): String = withContext(Dispatchers.IO) {
        val lang = if (dialect == DialectMode.DARIJA) "بالدارجة الجزائرية الطبيعية الحادة والمحترفة" else "بالعربية الفصحى المباشرة"
        val prompt = """
            أنت المحقق المساعد الذكي بجانب المحقق الرئيسي، تستجوب "${suspect.name}" (${suspect.role}).
            القضية: ${crimeCase.title} (${crimeCase.timeWindow}).
            إفادته: ${suspect.alibi}.
            توتره الحالي: $currentStress/100.
            آخر كلام قاله: "$lastReply".
            اطرح سؤالاً واحداً ذكياً ومحرجاً مباشرة على المتهم لكشف التناقض أو الضغط عليه للاعتراف ($lang). أرجع السؤال فقط بدون أي مقدمات.
        """.trimIndent()
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, timeoutMs = 8000, temperature = 0.85)
        if (!raw.isNullOrBlank()) return@withContext fixArabicTypos(raw.replace("\"", "").trim())
        if (dialect == DialectMode.DARIJA) {
            "اسمعني يا ${suspect.name}، التوقيت اللي قلته (${crimeCase.timeWindow}) ما يركبش مع كاميرات الممر! شكون يأكدلك بالضبط وين كنت؟"
        } else {
            "يا ${suspect.name}، روايتك حول التوقيت (${crimeCase.timeWindow}) لا تتطابق مع تسجيلات الممر. من يؤكد وجودك بدقة؟"
        }
    }

    private fun emotionFromCode(raw: String): SuspectEmotion = when (raw.trim().lowercase()) {
        "nervous", "urgent", "worried" -> SuspectEmotion.NERVOUS
        "defensive", "angry", "tense" -> SuspectEmotion.DEFENSIVE
        "mocking" -> SuspectEmotion.MOCKING
        else -> SuspectEmotion.CALM
    }

    suspend fun generatePoliceCallOpening(
        apiKey: String,
        wilaya: AlgerianWilaya,
        detectiveName: String,
        dialect: DialectMode
    ): PoliceCallBriefing = withContext(Dispatchers.IO) {
        val lang = if (dialect == DialectMode.DARIJA) {
            "بالدارجة الجزائرية المحترفة الواقعية (كضابط شرطة جزائري حقيقي يتكلم في الهاتف)"
        } else {
            "بالعربية الفصحى السلسة والواقعية (كضابط شرطة حقيقي يتكلم في الهاتف)"
        }
        val prompt = buildString {
            append("أنت ضابط مناوبة في ${wilaya.stationTitle} (ولاية رقم ${wilaya.formattedCode}: ${wilaya.nameAr}، الجزائر).\n")
            append("تتصل الآن هاتفياً بالمحقق الرئيسي باسمه: \"$detectiveName\".\n")
            append("اكتب استدعاءً هاتفياً واقعياً جداً ومشحوناً بالمشاعر الحقيقية ($lang) بأسلوب ضابط شرطة جزائري يتصل على عجل بلا كلام آلي أو رسميات مصطنعة، ويبدأ بالنداء باسمه: \"ألو أيها المحقق $detectiveName، ...\".\n")
            append("أرجع JSON فقط بهذا الشكل الدقيق:\n")
            append("{\"opening\":\"جملة قصيرة وطبيعية ومباشرة (2 إلى 3 جمل) تشرح الاستدعاء العاجل\",\"title\":\"عنوان القضية الجذّاب في ${wilaya.nameAr}\",\"victim\":\"وصف قصير للضحية أو المسروقات\",\"location\":\"حي أو معلم داخل ${wilaya.nameAr}\",\"emotion\":\"nervous|defensive|calm\"}")
        }
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, timeoutMs = 10000, temperature = 0.85)
        val obj = raw?.let { extractJsonObject(it) }
        if (obj != null) {
            val opening = fixArabicTypos(obj.optString("opening", "")).trim()
            if (opening.isNotBlank()) {
                return@withContext PoliceCallBriefing(
                    openingLine = opening,
                    crimeTitle = fixArabicTypos(obj.optString("title", "قضية عاجلة في ${wilaya.nameAr}")).ifBlank { "قضية عاجلة في ${wilaya.nameAr}" },
                    victimSummary = fixArabicTypos(obj.optString("victim", "مواطن معروف في المدينة")).ifBlank { "مواطن معروف في المدينة" },
                    locationDetail = fixArabicTypos(obj.optString("location", "وسط مدينة ${wilaya.nameAr}")).ifBlank { "وسط مدينة ${wilaya.nameAr}" },
                    emotion = emotionFromCode(obj.optString("emotion", "nervous"))
                )
            }
        }
        val fallbackOpening = if (dialect == DialectMode.DARIJA) {
            "ألو أيها المحقق $detectiveName، معك ضابط المناوبة في أمن ولاية ${wilaya.nameAr}. سامحنا على الإزعاج بصح عندنا قضية خطيرة وحبّيناك تكون حاضر معنا اليوم، كاين اختفاء غامض ولقينا خيوط متناقضة فالمكان!"
        } else {
            "ألو أيها المحقق $detectiveName، معك ضابط المناوبة في أمن ولاية ${wilaya.nameAr}. نحتاج إلى حضورك العاجل لتولي قضية غامضة وقعت قبل قليل وسط الولاية، والشهود يدلون بروايات متضاربة."
        }
        PoliceCallBriefing(
            openingLine = fallbackOpening,
            crimeTitle = "لغز الليلة في ${wilaya.nameAr}",
            victimSummary = "شخصية محلية معروفة في ${wilaya.nameAr}",
            locationDetail = "وسط مدينة ${wilaya.nameAr}",
            emotion = SuspectEmotion.NERVOUS
        )
    }

    suspend fun replyAsPoliceDispatcher(
        apiKey: String,
        wilaya: AlgerianWilaya,
        detectiveName: String,
        briefing: PoliceCallBriefing,
        history: List<Pair<String, String>>,
        userMessage: String,
        dialect: DialectMode
    ): Pair<String, SuspectEmotion> = withContext(Dispatchers.IO) {
        val lang = if (dialect == DialectMode.DARIJA) {
            "بالدارجة الجزائرية الطبيعية الواثقة (بدون أخطاء وبدون أسلوب روبوت)"
        } else {
            "بالعربية الفصحى المباشرة والطبيعية"
        }
        val histText = history.takeLast(6).joinToString("\n") { (who, msg) -> "$who: $msg" }
        val prompt = buildString {
            append("أنت ضابط مناوبة حقيقي في ${wilaya.stationTitle} (${wilaya.nameAr}) تتحدث هاتفياً مع المحقق \"$detectiveName\".\n")
            append("القضية: ${briefing.crimeTitle} | المكان: ${briefing.locationDetail} | الضحية: ${briefing.victimSummary}.\n")
            if (histText.isNotBlank()) append("سياق المكالمة:\n$histText\n")
            append("قال لك المحقق الآن: \"$userMessage\".\n")
            append("رد عليه مباشرة كشخص حقيقي بمشاعر واضحة ومناسبة للموقف ($lang)، بجملتين قصيرتين ومفيدتين.\n")
            append("أرجع JSON فقط:\n{\"reply\":\"الرد المباشر\",\"emotion\":\"nervous|defensive|calm\"}")
        }
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, timeoutMs = 9000, temperature = 0.85)
        val obj = raw?.let { extractJsonObject(it) }
        if (obj != null) {
            val reply = fixArabicTypos(obj.optString("reply", "")).trim()
            if (reply.isNotBlank()) {
                return@withContext reply to emotionFromCode(obj.optString("emotion", "nervous"))
            }
        }
        val q = userMessage.lowercase()
        val fallback = if (dialect == DialectMode.DARIJA) {
            when {
                q.contains("ضحية") || q.contains("شكون") -> "حسب المعلومات الأولية، ${briefing.victimSummary}، والمكان راهو مؤمّن عند ${briefing.locationDetail}. لازم تجي تشوف بنفسك!"
                q.contains("وين") || q.contains("مكان") -> "المكان بالضبط في ${briefing.locationDetail}، ولاية ${wilaya.nameAr}. رانا ننتظروك عند المدخل الرئيسي."
                q.contains("جاي") || q.contains("نقبل") || q.contains("ابعث") -> "يعطيك الصحة يا سي $detectiveName! راني نبعثلك الملف الكامل الآن، بالتوفيق."
                else -> "الوضع حساس شوية يا سي $detectiveName، عندنا قضية ${briefing.crimeTitle} والمشتبهين راهم ينتظروا في غرفة التحقيق."
            }
        } else {
            when {
                q.contains("ضحية") || q.contains("من") -> "الضحية حسب المعطيات الأولية: ${briefing.victimSummary}، والمسرح مؤمّن حالياً في ${briefing.locationDetail}."
                q.contains("أين") || q.contains("مكان") -> "موقع القضية هو ${briefing.locationDetail} بولاية ${wilaya.nameAr}. فريقنا بانتظارك."
                q.contains("قادم") || q.contains("أقبل") || q.contains("أرسل") -> "بارك الله فيك يا محقق $detectiveName! أرسل لك الملف الكامل فوراً."
                else -> "القضية هي ${briefing.crimeTitle} بولاية ${wilaya.nameAr}، ولدينا أربعة مشتبه بهم بانتظار الاستجواب."
            }
        }
        fallback to SuspectEmotion.NERVOUS
    }

    suspend fun generateCaseForWilaya(
        apiKey: String,
        wilaya: AlgerianWilaya,
        briefing: PoliceCallBriefing,
        dialect: DialectMode
    ): CrimeCase = withContext(Dispatchers.IO) {
        val base = generateInfiniteCase(apiKey, dialect)
        base.copy(
            id = "call_${wilaya.formattedCode}_${System.currentTimeMillis()}",
            title = if (briefing.crimeTitle.isNotBlank()) briefing.crimeTitle else base.title,
            city = "${wilaya.formattedCode} · ${wilaya.nameAr}",
            difficulty = "استدعاء رسمي",
            summary = if (base.summary.contains(wilaya.nameAr)) base.summary else "في ولاية ${wilaya.nameAr} (${briefing.locationDetail}): ${base.summary}",
            batchTag = "استدعاء ${wilaya.formattedCode}",
            rewardGems = maxOf(base.rewardGems, 75),
            rewardXp = maxOf(base.rewardXp, 240)
        )
    }

    suspend fun generateCctvTimeline(
        apiKey: String,
        crimeCase: CrimeCase,
        suspect: Suspect
    ): List<CctvFrameEvent> = withContext(Dispatchers.IO) {
        val baseTime = crimeCase.timeWindow.take(5).ifBlank { "19:00" }
        val prompt = buildString {
            append("أنت محلل تسجيلات كاميرات مراقبة في الشرطة العلمية الجزائرية.\n")
            append("القضية: ${crimeCase.title} في ${crimeCase.city} | التوقيت: ${crimeCase.timeWindow}.\n")
            append("المشتبه: ${suspect.name} (${suspect.role}) | الدافع المحتمل: ${crimeCase.motive}.\n")
            append("أكتب 4 لحظات زمنية قصيرة ومتسلسلة للمقطع تظهر حركة حقيقية متطابقة مع القضية.\n")
            append("أرجع JSON فقط بهذا الشكل:\n")
            append("{\"frames\":[{\"time\":\"$baseTime:04\",\"cam\":\"CAM-01\",\"caption\":\"...\",\"sus\":false},{\"time\":\"$baseTime:12\",\"cam\":\"CAM-02\",\"caption\":\"...\",\"sus\":false},{\"time\":\"$baseTime:21\",\"cam\":\"CAM-04\",\"caption\":\"...\",\"sus\":true},{\"time\":\"$baseTime:29\",\"cam\":\"CAM-02\",\"caption\":\"...\",\"sus\":true}]}")
        }
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, timeoutMs = 8000, temperature = 0.75)
        val obj = raw?.let { extractJsonObject(it) }
        val arr = obj?.optJSONArray("frames")
        if (arr != null && arr.length() >= 3) {
            val positions = listOf(0.18f to 0.56f, 0.42f to 0.54f, 0.66f to 0.52f, 0.84f to 0.55f)
            val parsed = buildList {
                for (i in 0 until minOf(4, arr.length())) {
                    val o = arr.optJSONObject(i) ?: continue
                    val (px, py) = positions[i]
                    add(
                        CctvFrameEvent(
                            timeLabel = o.optString("time", "$baseTime:0${i * 8 + 4}"),
                            cameraCode = o.optString("cam", if (i == 2) "CAM-04" else "CAM-0${(i % 2) + 1}"),
                            caption = fixArabicTypos(o.optString("caption", "حركة مرصودة في الممر")),
                            suspectX = px,
                            suspectY = py,
                            suspicious = o.optBoolean("sus", i >= 2)
                        )
                    )
                }
            }
            if (parsed.size >= 3) return@withContext parsed
        }
        listOf(
            CctvFrameEvent("$baseTime:04", "CAM-01", "رصد دخول شخص يطابق بنية ${suspect.name} من المدخل الرئيسي في ${crimeCase.city}.", 0.16f, 0.58f, false),
            CctvFrameEvent("$baseTime:13", "CAM-02", "التفات سريع نحو الكاميرا قبل التوجه مباشرة نحو موقع الجريمة.", 0.41f, 0.54f, false),
            CctvFrameEvent("$baseTime:22", "CAM-04", "توقّف مريب قرب النقطة الحساسة رغم إنكار ${suspect.name} وجوده هنا!", 0.68f, 0.52f, true),
            CctvFrameEvent("$baseTime:31", "CAM-02", "مغادرة سريعة عبر الممر الخلفي مع إخفاء شيء تحت المعطف.", 0.86f, 0.56f, true)
        )
    }

    suspend fun askSecretInformant(
        apiKey: String,
        dialect: DialectMode,
        crimeCase: CrimeCase,
        suspect: Suspect
    ): String = withContext(Dispatchers.IO) {
        val lang = if (dialect == DialectMode.DARIJA) "بالدارجة الجزائرية الخافتة والواقعية كمخبر سري في اتصال مشفر" else "بالعربية الفصحى الهادئة والغامضة كمخبر سري"
        val hintTarget = crimeCase.suspects.firstOrNull { it.isCulprit } ?: suspect
        val prompt = """
            أنت مخبر سري تتصل بالمحقق عبد الحق بلهاشمي على خط مشفر في قضية "${crimeCase.title}" (${crimeCase.city}).
            الدافع الحقيقي: ${crimeCase.motive}.
            أعطِ المحقق تلميحاً ذكياً ومثيراً من جملتين فقط عن الشخص الأقرب للحقيقة (${hintTarget.role}) بدون ذكر أنه الفاعل مباشرة ($lang).
        """.trimIndent()
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, timeoutMs = 8000, temperature = 0.85)
        if (!raw.isNullOrBlank()) return@withContext fixArabicTypos(raw.replace("\"", "").trim())
        if (dialect == DialectMode.DARIJA) {
            "اسمعني مليح وما تطوّلش في الخط: ركّز على (${hintTarget.role})، راهو عندو علاقة مباشرة بـ «${crimeCase.motive.take(45)}» وكاين حاجة ما قالهاش على وقت ${crimeCase.timeWindow}."
        } else {
            "استمع جيداً فالخط غير آمن طويلاً: ركّز على (${hintTarget.role})، فهناك صلة مخفية بدافع «${crimeCase.motive.take(45)}» وتناقض في توقيت ${crimeCase.timeWindow}."
        }
    }

    suspend fun generateShowdownDialogue(
        apiKey: String,
        dialect: DialectMode,
        crimeCase: CrimeCase,
        s1: Suspect,
        s2: Suspect
    ): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val lang = if (dialect == DialectMode.DARIJA) "بالدارجة الجزائرية الطبيعية الساخنة والمشحونة" else "بالعربية الفصحى الدرامية السريعة"
        val prompt = buildString {
            append("أنت كاتب دراما بوليسية. ضع المشتبهين التاليين في مواجهة مباشرة وجهاً لوجه داخل غرفة التحقيق:\n")
            append("1) ${s1.name} (${s1.role}): إفادته «${s1.alibi}».\n")
            append("2) ${s2.name} (${s2.role}): إفادته «${s2.alibi}».\n")
            append("القضية: ${crimeCase.title} (${crimeCase.city}) | التوقيت: ${crimeCase.timeWindow}.\n")
            append("اكتب 4 جمل قصيرة متبادلة ومشحونة يتّهم فيها كل واحد الآخر ($lang). أرجع JSON فقط:\n")
            append("{\"lines\":[{\"who\":\"${s1.name}\",\"msg\":\"...\"},{\"who\":\"${s2.name}\",\"msg\":\"...\"},{\"who\":\"${s1.name}\",\"msg\":\"...\"},{\"who\":\"${s2.name}\",\"msg\":\"...\"}]}")
        }
        val (raw, _) = postGemini(apiKey, prompt, fastMode = true, timeoutMs = 10000, temperature = 0.9)
        val obj = raw?.let { extractJsonObject(it) }
        val arr = obj?.optJSONArray("lines")
        if (arr != null && arr.length() >= 2) {
            val out = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val who = fixArabicTypos(o.optString("who", if (i % 2 == 0) s1.name else s2.name))
                    val msg = fixArabicTypos(o.optString("msg", ""))
                    if (msg.isNotBlank()) add(who to msg)
                }
            }
            if (out.size >= 2) return@withContext out
        }
        if (dialect == DialectMode.DARIJA) {
            listOf(
                s1.name to "يا ${s2.name} علاش تكذب على المحقق؟ أنا شفتك قرب المكان على ${crimeCase.timeWindow.take(5)}!",
                s2.name to "اسكت وما ترميش عليا الباطل! أنت اللي كان عندك مشكل مع الضحية وما تبغيش تعترف!",
                s1.name to "عندي شهود على كلامي، بصح أنت وين كنت بالضبط كي صرات الواقعة؟",
                s2.name to "قول للمحقق علاش ما حكيتلوش على «${s1.secret.take(35)}»؟"
            )
        } else {
            listOf(
                s1.name to "يا ${s2.name}، لماذا تنكر وجودك؟ لقد رأيتك قرب المكان عند ${crimeCase.timeWindow.take(5)}!",
                s2.name to "لا ترمِ التهمة عليّ! أنت صاحب الدافع الحقيقي وتخفي علاقتك بالقضية!",
                s1.name to "أملك حجة غياب واضحة، لكن أين كنت أنت تحديداً وقت الحادثة؟",
                s2.name to "اسأله أيها المحقق عن سره الذي يخفيه: «${s1.secret.take(35)}»!"
            )
        }
    }
}
