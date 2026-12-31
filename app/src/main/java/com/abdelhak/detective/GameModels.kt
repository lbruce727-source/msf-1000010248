package com.abdelhak.detective

import androidx.compose.ui.graphics.Color

enum class PlayerRole(val label: String, val emoji: String, val desc: String) {
    DETECTIVE("المحقق", "🕵️", "استجوب المشتبه بهم، استخرج التناقضات والأدلة حتى ينتزع الاعتراف"),
    CULPRIT("المجرم", "🎭", "دافع عن نفسك أمام المحقق الذكي بمساعدة محاميك")
}

enum class DialectMode(val label: String, val speechLang: String) {
    DARIJA("الدارجة الجزائرية", "ar-DZ"),
    FUSHA("العربية الفصحى", "ar-SA")
}

enum class SuspectStamp(val label: String, val color: Color) {
    NONE("", Color.Transparent),
    PRIMARY("مشتبه رئيسي", Color(0xFFFF3B5C)),
    WATCH("تحت المراقبة", Color(0xFFF5B942)),
    CLEARED("مستبعد", Color(0xFF10D98D))
}

data class TapeRecord(
    val id: String,
    val caseTitle: String,
    val suspectName: String,
    val transcript: String,
    val timestampMs: Long
)

data class CaseNotebookEntry(
    val id: String,
    val caseId: String,
    val suspectName: String,
    val text: String,
    val isQuote: Boolean = false
)

enum class SuspectGender(val label: String, val emoji: String) {
    MALE("رجل", "👨"),
    FEMALE("امرأة", "👩")
}

enum class SuspectMood(val label: String, val color: Color) {
    CALM("هادئ 😐", Color(0xFF10D98D)),
    EVASIVE("مراوغ 🤨", Color(0xFFF5B942)),
    NERVOUS("متوتر 😰", Color(0xFFFF8A3D)),
    BROKEN("منهار 😳", Color(0xFFFF3B5C))
}

enum class SuspectEmotion(
    val code: String,
    val label: String,
    val emoji: String,
    val color: Color,
    val pitchDelta: Float,
    val rateDelta: Float,
    val voiceDirection: String
) {
    CALM("calm", "هادئ", "😌", Color(0xFF10D98D), 0.0f, -0.02f, "بنبرة هادئة وطبيعية واثقة"),
    MOCKING("mocking", "ساخر", "😏", Color(0xFFA78BFA), 0.04f, -0.04f, "بنبرة ساخرة خفيفة ومتعالية"),
    DEFENSIVE("defensive", "دفاعي", "😠", Color(0xFFF5B942), 0.03f, 0.06f, "بنبرة دفاعية حادة ومشدودة"),
    NERVOUS("nervous", "متوتر", "😰", Color(0xFFFF8A3D), 0.07f, 0.10f, "بنبرة متوترة مترددة فيها خوف واضح"),
    ANGRY("angry", "غاضب", "😡", Color(0xFFFF5A3D), -0.04f, 0.12f, "بنبرة غاضبة مرتفعة ومنفعلة"),
    SCARED("scared", "خائف", "😨", Color(0xFFFF4D6D), 0.09f, 0.14f, "بنبرة خائفة مرتجفة متقطعة"),
    BROKEN("broken", "منهار", "😳", Color(0xFFFF2E55), -0.05f, -0.08f, "بنبرة منهارة متعبة وعلى وشك الاعتراف"),
    CONFESSING("confessing", "يعترف", "😔", Color(0xFF38BDF8), -0.06f, -0.10f, "بنبرة حزينة منكسرة وهو يعترف بكل شيء");

    companion object {
        fun fromCode(raw: String?): SuspectEmotion {
            val k = raw?.trim()?.lowercase() ?: ""
            return entries.firstOrNull { it.code == k } ?: CALM
        }
    }
}

enum class InterrogationTactic(val label: String, val emoji: String, val desc: String, val promptHint: String) {
    SOFT("تليين", "🤝", "استدراج هادئ لبناء الثقة", "يتعامل المحقق بلطف وهدوء لاستدراجك."),
    SHARP("مواجهة", "⚡", "ضغط مباشر وكشف التناقض", "يضغط عليك المحقق بقوة ومباشرة لمحاصرتك."),
    SILENCE("استفزاز", "🧊", "نظرة باردة ترفع التوتر", "المحقق يطيل الصمت ويستفزك بنبرة باردة لتفقد أعصابك.")
}

data class SmartHintPack(
    val softTip: String,
    val suggestedQuestion: String,
    val contradictionSpot: String,
    val pressureStrategy: String,
    val fromAi: Boolean = false
)

data class InterrogationRoom(
    val id: String,
    val name: String,
    val emoji: String,
    val subtitle: String,
    val bgTop: Color,
    val bgBottom: Color,
    val accent: Color,
    val priceGems: Int = 0
)

data class CaseClue(
    val id: String,
    val title: String,
    val detail: String,
    val exposesSuspectId: String = "",
    val isAiGenerated: Boolean = false
)

data class Suspect(
    val id: String,
    val name: String,
    val age: Int,
    val role: String,
    val portraitKey: String,
    val alibi: String,
    val secret: String,
    val lawyerName: String,
    val isCulprit: Boolean = false,
    val baseStress: Int = 18,
    val explicitGender: String = ""
) {
    val gender: SuspectGender
        get() {
            if (explicitGender.equals("F", ignoreCase = true) || explicitGender.equals("female", ignoreCase = true)) return SuspectGender.FEMALE
            if (explicitGender.equals("M", ignoreCase = true) || explicitGender.equals("male", ignoreCase = true)) return SuspectGender.MALE
            val pk = portraitKey.lowercase()
            if (pk.contains("salma") || pk.contains("nadia") || pk.contains("female") || pk.contains("woman") || pk in setOf("f3", "f4", "f5", "f6", "f7", "f8")) {
                return SuspectGender.FEMALE
            }
            if (pk.contains("karim") || pk.contains("rachid") || pk.contains("male") || pk.contains("man") || pk in setOf("m3", "m4", "m5", "m6", "m7", "m8")) {
                return SuspectGender.MALE
            }
            val n = name.trim()
            val femaleNames = listOf(
                "سلمى", "نادية", "أمينة", "مريم", "فاطمة", "ليلى", "ياسمين",
                "حنان", "سارة", "نسرين", "إيمان", "هدى", "خديجة", "رشيدة",
                "جميلة", "سميرة", "نورة", "عائشة", "صفاء", "منى", "آمال", "أحلام", "زينب"
            )
            return if (femaleNames.any { n.startsWith(it) || n.contains(" $it") }) SuspectGender.FEMALE else SuspectGender.MALE
        }

    val isFemale: Boolean get() = gender == SuspectGender.FEMALE
}

data class CrimeCase(
    val id: String,
    val title: String,
    val city: String,
    val difficulty: String,
    val summary: String,
    val victim: String,
    val timeWindow: String,
    val motive: String,
    val solution: String,
    val clues: List<CaseClue>,
    val suspects: List<Suspect>,
    val rewardGems: Int = 40,
    val rewardXp: Int = 120,
    val isAiGenerated: Boolean = false,
    val isCustomOwner: Boolean = false,
    val isSecretCase: Boolean = false,
    val batchTag: String = ""
)

data class ChatEntry(
    val id: String,
    val sender: String,
    val text: String,
    val isUser: Boolean,
    val isLawyer: Boolean = false,
    val isClueTag: Boolean = false,
    val isSystem: Boolean = false,
    val emotion: SuspectEmotion = SuspectEmotion.CALM
)

data class VerdictResult(
    val won: Boolean,
    val stars: Int,
    val title: String,
    val explanation: String,
    val earnedGems: Int,
    val earnedXp: Int
)

object GameCatalog {
    val ROOMS = listOf(
        InterrogationRoom(
            id = "room_dark",
            name = "غرفة الاستجواب المظلمة",
            emoji = "💡",
            subtitle = "مصباح علوي ودخان كلاسيكي",
            bgTop = Color(0xFF0A0D12),
            bgBottom = Color(0xFF1A1410),
            accent = Color(0xFFF5B942),
            priceGems = 0
        ),
        InterrogationRoom(
            id = "room_police",
            name = "مكتب الشرطة الكلاسيكي",
            emoji = "🏢",
            subtitle = "ملفات ورقية وطاولة خشبية",
            bgTop = Color(0xFF0C1622),
            bgBottom = Color(0xFF122336),
            accent = Color(0xFF38BDF8),
            priceGems = 0
        ),
        InterrogationRoom(
            id = "room_court",
            name = "قاعة المحكمة الرسمية",
            emoji = "⚖️",
            subtitle = "هيبة القضاء والمرافعة",
            bgTop = Color(0xFF1B120C),
            bgBottom = Color(0xFF2B1C11),
            accent = Color(0xFFD4AF37),
            priceGems = 80
        ),
        InterrogationRoom(
            id = "room_villa",
            name = "فيلا مسرح الجريمة",
            emoji = "🌙",
            subtitle = "تحقيق ميداني ليلي",
            bgTop = Color(0xFF0D1418),
            bgBottom = Color(0xFF1F1016),
            accent = Color(0xFFFF3B5C),
            priceGems = 120
        ),
        InterrogationRoom(
            id = "room_cell",
            name = "زنزانة الاستجواب السريع",
            emoji = "🔒",
            subtitle = "ضغط نفسي عالٍ",
            bgTop = Color(0xFF0A0F14),
            bgBottom = Color(0xFF151C24),
            accent = Color(0xFF10D98D),
            priceGems = 150
        )
    )

    val STARTER_CASES = listOf(
        CrimeCase(
            id = "case_oran_diamond",
            title = "سرقة الماسة في ليلة انقطاع الكهرباء",
            city = "وهران",
            difficulty = "متوسط",
            summary = "اختفت ماسة نادرة من خزنة فيلا التاجر الكبير في وهران أثناء انقطاع مفاجئ للكهرباء بين 21:00 و21:20.",
            victim = "التاجر مراد (مالك الفيلا)",
            timeWindow = "21:00 - 21:20 مساءً",
            motive = "تغطية ديون ضخمة قبل اجتماع الغد البنكي.",
            solution = "كريم (الشريك التجاري) هو من أطفأ القاطع الكهربائي قبل دقائق من الموعد المتفق عليه، واستغل أن رشيد كان في الطابق الأرضي لفتح الخزنة برمز سبق أن رآه أثناء جلسة سابقة.",
            rewardGems = 50,
            rewardXp = 150,
            clues = listOf(
                CaseClue(
                    id = "c1",
                    title = "سجل القاطع الكهربائي",
                    detail = "الكهرباء قُطعت يدوياً من غرفة التخزين الخلفية وليس بسبب عطل من الحي، وذلك عند 20:58.",
                    exposesSuspectId = "karim"
                ),
                CaseClue(
                    id = "c2",
                    title = "رسالة هاتفية محذوفة",
                    detail = "رسالة وصلت لكريم من بنك أجنبي تهدده بالحجز على شركته غداً صباحاً.",
                    exposesSuspectId = "karim"
                ),
                CaseClue(
                    id = "c3",
                    title = "بصمة على كوب القهوة",
                    detail = "وُجد كوب قهوة سلمى داخل المكتبة قبل 21:00 بعشر دقائق، مما يؤكد أنها كانت هناك فعلاً.",
                    exposesSuspectId = "salma"
                ),
                CaseClue(
                    id = "c4",
                    title = "مفاتيح الحارس",
                    detail = "مفاتيح غرفة الخزنة لم تغادر جيب رشيد، مما يثبت أن الفاعل استخدم رمز الفتح الرقمي.",
                    exposesSuspectId = "rachid"
                )
            ),
            suspects = listOf(
                Suspect(
                    id = "karim",
                    name = "كريم بن علي",
                    age = 42,
                    role = "شريك تجاري",
                    portraitKey = "karim",
                    alibi = "كنت في الشرفة أتحدث في الهاتف طوال وقت انقطاع الكهرباء.",
                    secret = "غارق في ديون بنكية ضخمة ويملك معرفة مسبقة برمز الخزنة.",
                    lawyerName = "الأستاذ فاروق",
                    isCulprit = true,
                    baseStress = 34
                ),
                Suspect(
                    id = "salma",
                    name = "سلمى قاسي",
                    age = 34,
                    role = "مستشارة فنية",
                    portraitKey = "salma",
                    alibi = "كنت في المكتبة أراجع صور الماسة قبل انقطاع النور.",
                    secret = "تخفي خلافاً شخصياً مع التاجر حول عمولتها لكنها لم تقترب من الخزنة.",
                    lawyerName = "الأستاذة مريم",
                    isCulprit = false,
                    baseStress = 20
                ),
                Suspect(
                    id = "rachid",
                    name = "رشيد منصوري",
                    age = 55,
                    role = "حارس الأمن",
                    portraitKey = "rachid",
                    alibi = "كنت عند البوابة الرئيسية أحاول تشغيل المولّد الاحتياطي.",
                    secret = "تأخر في تشغيل المولّد لأنه غفا 5 دقائق لكنه لم يسرق شيئاً.",
                    lawyerName = "الأستاذ سمير",
                    isCulprit = false,
                    baseStress = 26
                ),
                Suspect(
                    id = "nadia",
                    name = "نادية بوعلام",
                    age = 29,
                    role = "المحاسِبة",
                    portraitKey = "nadia",
                    alibi = "كنت في المكتب العلوي أنظم فواتير الشهر.",
                    secret = "لاحظت ديون كريم مؤخراً لكنها كانت خائفة من الإبلاغ عنه.",
                    lawyerName = "الأستاذ ياسين",
                    isCulprit = false,
                    baseStress = 22
                )
            )
        ),
        CrimeCase(
            id = "case_algiers_letter",
            title = "الوثيقة المحترقة في مكتب المحاسبة",
            city = "الجزائر العاصمة",
            difficulty = "صعب",
            summary = "اختفى عقد شراكة بملايين الدينارات ووُجدت بقاياه محترقة داخل سلة مهملات مكتب في وسط العاصمة بعد الساعة 18:00.",
            victim = "الشركة التجارية (خسارة عقد رئيسي)",
            timeWindow = "18:00 - 18:45 مساءً",
            motive = "إخفاء تحويل مالي غير قانوني وُثّق في ملحق العقد.",
            solution = "نادية (المحاسِبة) أحرقت ملحق العقد بعد أن اكتشفت أن توقيعها يظهر على تحويل مشبوه، ثم حاولت إلصاق التهمة بكريم عبر ترك قداحة فارغة قرب مكتبه.",
            rewardGems = 65,
            rewardXp = 200,
            clues = listOf(
                CaseClue(
                    id = "c21",
                    title = "بقايا حبر أزرق نادر",
                    detail = "الملحق المحترق كُتب بقلم حبر أزرق خاص لا تستخدمه إلا المحاسِبة نادية.",
                    exposesSuspectId = "nadia"
                ),
                CaseClue(
                    id = "c22",
                    title = "كاميرا المصعد",
                    detail = "تُظهر الكاميرا عودة نادية إلى المكتب الساعة 18:22 رغم أنها قالت إنها غادرت عند 17:50.",
                    exposesSuspectId = "nadia"
                ),
                CaseClue(
                    id = "c23",
                    title = "فاتورة عشاء",
                    detail = "كريم كان في مطعم يبعد 4 كيلومترات الساعة 18:15 مع زبون آخر.",
                    exposesSuspectId = "karim"
                )
            ),
            suspects = listOf(
                Suspect(
                    id = "nadia",
                    name = "نادية بوعلام",
                    age = 29,
                    role = "المحاسِبة",
                    portraitKey = "nadia",
                    alibi = "غادرت المكتب الساعة 17:50 ولم أعد أبداً.",
                    secret = "عادت لإحراق ملحق العقد الذي يكشف تحويلات غير قانونية.",
                    lawyerName = "الأستاذ ياسين",
                    isCulprit = true,
                    baseStress = 36
                ),
                Suspect(
                    id = "karim",
                    name = "كريم بن علي",
                    age = 42,
                    role = "المدير التنفيذي",
                    portraitKey = "karim",
                    alibi = "خرجت لمقابلة زبون في مطعم وسط المدينة.",
                    secret = "كان متوتراً بسبب تراجع الأرباح لكنه بريء من حرق العقد.",
                    lawyerName = "الأستاذ فاروق",
                    isCulprit = false,
                    baseStress = 24
                ),
                Suspect(
                    id = "salma",
                    name = "سلمى قاسي",
                    age = 34,
                    role = "المستشارة القانونية",
                    portraitKey = "salma",
                    alibi = "كنت في اجتماع عبر الإنترنت من مكتبي.",
                    secret = "حذّرت الإدارة سابقاً من أخطاء في العقود.",
                    lawyerName = "الأستاذة مريم",
                    isCulprit = false,
                    baseStress = 18
                ),
                Suspect(
                    id = "rachid",
                    name = "رشيد منصوري",
                    age = 55,
                    role = "حارس المبنى",
                    portraitKey = "rachid",
                    alibi = "كنت أراقب المدخل السفلي طوال المساء.",
                    secret = "سمح لنادية بالدخول متأخراً بدافع الثقة ولم يسجّل اسمها في الدفتر.",
                    lawyerName = "الأستاذ سمير",
                    isCulprit = false,
                    baseStress = 28
                )
            )
        )
    )
}


data class MugshotRecord(
    val caseId: String,
    val caseTitle: String,
    val city: String,
    val culpritName: String,
    val role: String,
    val portraitKey: String,
    val timestampMs: Long
)

object PortraitLibrary {
    val MALE_KEYS = listOf("karim", "rachid", "m3", "m4", "m5", "m6", "m7", "m8")
    val FEMALE_KEYS = listOf("salma", "nadia", "f3", "f4", "f5", "f6", "f7", "f8")

    fun pickUnique(isFemale: Boolean, age: Int, used: MutableSet<String>): String {
        val pool = if (isFemale) FEMALE_KEYS else MALE_KEYS
        val preferred = if (isFemale) {
            when {
                age < 28 -> listOf("f5", "nadia", "f7", "salma")
                age >= 52 -> listOf("f6", "f3", "salma", "f4")
                else -> listOf("f4", "f8", "f3", "f7", "salma", "nadia")
            }
        } else {
            when {
                age < 28 -> listOf("m3", "m8", "karim", "m6")
                age >= 56 -> listOf("m5", "rachid", "m4", "m7")
                else -> listOf("m4", "m7", "m8", "m6", "karim", "rachid")
            }
        }
        val chosen = preferred.firstOrNull { it !in used }
            ?: pool.firstOrNull { it !in used }
            ?: pool.random()
        used.add(chosen)
        return chosen
    }
}
