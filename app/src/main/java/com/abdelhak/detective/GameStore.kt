package com.abdelhak.detective

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ArchiveEntry(
    val caseTitle: String,
    val won: Boolean,
    val stars: Int,
    val roleLabel: String,
    val durationSec: Int,
    val timestampMs: Long
)

object GameStore {
    private const val PREF = "detective_dz_store_v1"

    private const val KEY_GEMS = "gems"
    private const val KEY_XP = "xp"
    private const val KEY_LEVEL = "level"
    private const val KEY_SOLVED = "solved_ids"
    private const val KEY_ROOMS = "unlocked_rooms"
    private const val KEY_DIALECT = "dialect"
    private const val KEY_TTS = "tts_enabled"
    private const val KEY_SFX = "sfx_enabled"
    private const val KEY_AI_VOICE = "ai_voice_enabled"
    private const val KEY_FAST_MODE = "fast_live_mode"
    private const val KEY_SILENCE_MS = "mic_silence_ms"
    private const val KEY_HINT_COST = "hint_cost"
    private const val KEY_AI_CASE_COST = "ai_case_cost"
    private const val KEY_MAX_Q = "max_questions"
    private const val KEY_LAWYER_OBJ = "lawyer_objections"
    private const val KEY_GEMINI_KEY = "gemini_api_key"
    private const val KEY_FIREBASE_ID = "firebase_project_id"
    private const val KEY_OWNER_PIN = "owner_pin"
    private const val KEY_PIN_MIGRATED_V13 = "pin_migrated_pazoka45"
    private const val KEY_CUSTOM_CASES = "custom_cases_json"
    private const val KEY_ARCHIVE = "archive_json"
    private const val KEY_TOTAL_PLAYED = "total_played"
    private const val KEY_TOTAL_WON = "total_won"
    private const val KEY_REPUTATION = "reputation_pct"
    private const val KEY_FEATURED_CASE = "featured_case_id"
    private const val KEY_PREFERRED_MODEL = "preferred_gemini_model"
    private const val KEY_DARIJA_LEVEL = "darija_level"
    private const val KEY_MIC_MANUAL = "mic_manual_send"
    private const val KEY_AMBIENCE = "ambience_enabled"
    private const val KEY_TYPEWRITER = "typewriter_sfx"
    private const val KEY_SHOW_LIE = "show_lie_detector"
    private const val KEY_SHOW_WHISPER = "show_whisper"
    private const val KEY_OWNER_REVEAL = "owner_reveal_culprit"
    private const val KEY_HARDCORE = "hardcore_no_hints"
    private const val KEY_LAB_COST = "lab_cost"
    private const val KEY_COUNTER_COST = "counter_ev_cost"
    private const val KEY_FREE_TEST = "free_test_mode"
    private const val KEY_NOTEBOOK = "case_notebook_json"
    private const val KEY_STAMPS = "suspect_stamps_json"
    private const val KEY_OWNER_UNLOCKED = "owner_session_unlocked"
    private const val KEY_BATCH_NUM = "ai_batch_counter"
    private const val KEY_TAPES = "rec_tapes_json"
    private const val KEY_CALL_WILAYA_CODE = "police_call_wilaya_code"
    private const val KEY_CALL_MODE = "police_call_mode"
    private const val KEY_CALL_CADENCE = "police_call_cadence"
    private const val KEY_CALL_SOLVED_COUNTER = "police_call_solved_counter"
    private const val KEY_DETECTIVE_NAME = "detective_player_name"
    private const val KEY_CALL_DISPATCHED = "police_call_dispatched_count"
    private const val KEY_MUGSHOTS = "mugshots_archive_json"
    private const val KEY_CALL_TONE = "police_call_tone"

    private const val DEFAULT_OWNER_PIN = "pazoka45"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun migrateOwnerPinIfNeeded(ctx: Context) {
        val prefs = sp(ctx)
        if (!prefs.getBoolean(KEY_PIN_MIGRATED_V13, false)) {
            val current = prefs.getString(KEY_OWNER_PIN, DEFAULT_OWNER_PIN) ?: DEFAULT_OWNER_PIN
            val editor = prefs.edit().putBoolean(KEY_PIN_MIGRATED_V13, true)
            if (current == "774499" || current.isBlank()) {
                editor.putString(KEY_OWNER_PIN, DEFAULT_OWNER_PIN)
            }
            editor.apply()
        }
    }

    fun getGems(ctx: Context): Int = sp(ctx).getInt(KEY_GEMS, 150)
    fun setGems(ctx: Context, value: Int) = sp(ctx).edit().putInt(KEY_GEMS, value.coerceAtLeast(0)).apply()
    fun addGems(ctx: Context, delta: Int): Int {
        val next = (getGems(ctx) + delta).coerceAtLeast(0)
        setGems(ctx, next)
        return next
    }

    fun getXp(ctx: Context): Int = sp(ctx).getInt(KEY_XP, 0)
    fun setXp(ctx: Context, value: Int) {
        val xp = value.coerceAtLeast(0)
        val lvl = (xp / 250) + 1
        sp(ctx).edit().putInt(KEY_XP, xp).putInt(KEY_LEVEL, lvl).apply()
    }
    fun addXp(ctx: Context, delta: Int) = setXp(ctx, getXp(ctx) + delta)

    fun getLevel(ctx: Context): Int = sp(ctx).getInt(KEY_LEVEL, 1).coerceAtLeast(1)
    fun setLevel(ctx: Context, lvl: Int) {
        val l = lvl.coerceIn(1, 99)
        sp(ctx).edit().putInt(KEY_LEVEL, l).putInt(KEY_XP, (l - 1) * 250).apply()
    }

    fun rankTitle(level: Int): String = when {
        level >= 15 -> "أسطورة التحقيق"
        level >= 10 -> "كبير المحققين"
        level >= 6 -> "عميد الشرطة"
        level >= 3 -> "مفتش محترف"
        else -> "محقق متدرب"
    }

    fun getSolvedIds(ctx: Context): Set<String> =
        sp(ctx).getStringSet(KEY_SOLVED, emptySet())?.toSet() ?: emptySet()

    fun markSolved(ctx: Context, caseId: String) {
        val s = getSolvedIds(ctx).toMutableSet()
        s.add(caseId)
        sp(ctx).edit().putStringSet(KEY_SOLVED, s).apply()
    }

    fun recordArchive(ctx: Context, entry: ArchiveEntry) {
        val played = sp(ctx).getInt(KEY_TOTAL_PLAYED, 0) + 1
        val won = sp(ctx).getInt(KEY_TOTAL_WON, 0) + (if (entry.won) 1 else 0)
        val arr = runCatching { JSONArray(sp(ctx).getString(KEY_ARCHIVE, "[]")) }.getOrDefault(JSONArray())
        val o = JSONObject().apply {
            put("title", entry.caseTitle)
            put("won", entry.won)
            put("stars", entry.stars)
            put("role", entry.roleLabel)
            put("sec", entry.durationSec)
            put("ts", entry.timestampMs)
        }
        val next = JSONArray()
        next.put(o)
        for (i in 0 until minOf(arr.length(), 29)) next.put(arr.get(i))
        sp(ctx).edit()
            .putInt(KEY_TOTAL_PLAYED, played)
            .putInt(KEY_TOTAL_WON, won)
            .putString(KEY_ARCHIVE, next.toString())
            .apply()
    }

    fun getStats(ctx: Context): Triple<Int, Int, Int> {
        val played = sp(ctx).getInt(KEY_TOTAL_PLAYED, 0)
        val won = sp(ctx).getInt(KEY_TOTAL_WON, 0)
        val rate = if (played > 0) (won * 100) / played else 0
        return Triple(played, won, rate)
    }

    fun loadArchive(ctx: Context): List<ArchiveEntry> {
        return runCatching {
            val arr = JSONArray(sp(ctx).getString(KEY_ARCHIVE, "[]"))
            val out = mutableListOf<ArchiveEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(
                    ArchiveEntry(
                        caseTitle = o.optString("title", "قضية"),
                        won = o.optBoolean("won", false),
                        stars = o.optInt("stars", 0),
                        roleLabel = o.optString("role", "المحقق"),
                        durationSec = o.optInt("sec", 0),
                        timestampMs = o.optLong("ts", 0L)
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    fun getUnlockedRooms(ctx: Context): Set<String> {
        val base = setOf("room_dark", "room_police")
        val saved = sp(ctx).getStringSet(KEY_ROOMS, emptySet()) ?: emptySet()
        return base + saved
    }

    fun unlockRoom(ctx: Context, roomId: String) {
        val next = getUnlockedRooms(ctx).toMutableSet()
        next.add(roomId)
        sp(ctx).edit().putStringSet(KEY_ROOMS, next).apply()
    }

    fun unlockAllRooms(ctx: Context) {
        sp(ctx).edit().putStringSet(KEY_ROOMS, GameCatalog.ROOMS.map { it.id }.toSet()).apply()
    }

    fun getDialect(ctx: Context): DialectMode {
        val v = sp(ctx).getString(KEY_DIALECT, DialectMode.DARIJA.name)
        return runCatching { DialectMode.valueOf(v ?: "") }.getOrDefault(DialectMode.DARIJA)
    }
    fun setDialect(ctx: Context, d: DialectMode) = sp(ctx).edit().putString(KEY_DIALECT, d.name).apply()

    fun isTtsEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_TTS, true)
    fun setTtsEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_TTS, v).apply()

    fun isSfxEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_SFX, true)
    fun setSfxEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_SFX, v).apply()

    fun isAiVoiceEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_AI_VOICE, true)
    fun setAiVoiceEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_AI_VOICE, v).apply()

    fun isFastMode(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_FAST_MODE, true)
    fun setFastMode(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_FAST_MODE, v).apply()

    fun getSilenceTimeoutMs(ctx: Context): Int = sp(ctx).getInt(KEY_SILENCE_MS, 2600).coerceIn(1500, 4500)
    fun setSilenceTimeoutMs(ctx: Context, ms: Int) = sp(ctx).edit().putInt(KEY_SILENCE_MS, ms.coerceIn(1500, 4500)).apply()

    fun getHintCost(ctx: Context): Int = sp(ctx).getInt(KEY_HINT_COST, 10)
    fun setHintCost(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_HINT_COST, v.coerceAtLeast(0)).apply()

    fun getAiCaseCost(ctx: Context): Int = sp(ctx).getInt(KEY_AI_CASE_COST, 15)
    fun setAiCaseCost(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_AI_CASE_COST, v.coerceAtLeast(0)).apply()

    fun getMaxQuestions(ctx: Context): Int = sp(ctx).getInt(KEY_MAX_Q, 16)
    fun setMaxQuestions(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_MAX_Q, v.coerceIn(4, 40)).apply()

    fun getLawyerObjections(ctx: Context): Int = sp(ctx).getInt(KEY_LAWYER_OBJ, 3)
    fun setLawyerObjections(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_LAWYER_OBJ, v.coerceIn(0, 10)).apply()

    fun getGeminiKey(ctx: Context): String = sp(ctx).getString(KEY_GEMINI_KEY, "") ?: ""
    fun setGeminiKey(ctx: Context, key: String) = sp(ctx).edit().putString(KEY_GEMINI_KEY, key.trim()).apply()

    fun getFirebaseProjectId(ctx: Context): String = sp(ctx).getString(KEY_FIREBASE_ID, "") ?: ""
    fun setFirebaseProjectId(ctx: Context, id: String) = sp(ctx).edit().putString(KEY_FIREBASE_ID, id.trim()).apply()

    fun getOwnerPin(ctx: Context): String {
        migrateOwnerPinIfNeeded(ctx)
        return sp(ctx).getString(KEY_OWNER_PIN, DEFAULT_OWNER_PIN) ?: DEFAULT_OWNER_PIN
    }

    fun setOwnerPin(ctx: Context, pin: String) {
        if (pin.trim().length >= 4) {
            sp(ctx).edit().putString(KEY_OWNER_PIN, pin.trim()).putBoolean(KEY_PIN_MIGRATED_V13, true).apply()
        }
    }

    fun verifyOwnerPin(ctx: Context, input: String): Boolean = input.trim() == getOwnerPin(ctx)

    fun loadCustomCases(ctx: Context): List<CrimeCase> {
        val raw = sp(ctx).getString(KEY_CUSTOM_CASES, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<CrimeCase>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(caseFromJson(o))
            }
            list
        }.getOrDefault(emptyList())
    }

    fun saveCustomCases(ctx: Context, cases: List<CrimeCase>) {
        val arr = JSONArray()
        for (c in cases) arr.put(caseToJson(c))
        sp(ctx).edit().putString(KEY_CUSTOM_CASES, arr.toString()).apply()
    }

    fun addCustomCase(ctx: Context, c: CrimeCase) {
        val list = loadCustomCases(ctx).toMutableList()
        list.add(0, c)
        saveCustomCases(ctx, list)
    }

    fun deleteCustomCase(ctx: Context, caseId: String) {
        val list = loadCustomCases(ctx).filterNot { it.id == caseId }
        saveCustomCases(ctx, list)
    }

    fun resetProgress(ctx: Context) {
        sp(ctx).edit()
            .putInt(KEY_GEMS, 150)
            .putInt(KEY_XP, 0)
            .putInt(KEY_LEVEL, 1)
            .putStringSet(KEY_SOLVED, emptySet())
            .putStringSet(KEY_ROOMS, emptySet())
            .putString(KEY_ARCHIVE, "[]")
            .putInt(KEY_TOTAL_PLAYED, 0)
            .putInt(KEY_TOTAL_WON, 0)
            .apply()
    }

    fun exportBackupJson(ctx: Context): String {
        val o = JSONObject()
        o.put("gems", getGems(ctx))
        o.put("xp", getXp(ctx))
        o.put("level", getLevel(ctx))
        o.put("solved", JSONArray(getSolvedIds(ctx).toList()))
        o.put("rooms", JSONArray(getUnlockedRooms(ctx).toList()))
        o.put("dialect", getDialect(ctx).name)
        o.put("tts", isTtsEnabled(ctx))
        o.put("sfx", isSfxEnabled(ctx))
        o.put("aiVoice", isAiVoiceEnabled(ctx))
        o.put("fastMode", isFastMode(ctx))
        o.put("silenceMs", getSilenceTimeoutMs(ctx))
        o.put("hintCost", getHintCost(ctx))
        o.put("aiCaseCost", getAiCaseCost(ctx))
        o.put("maxQ", getMaxQuestions(ctx))
        o.put("lawyerObj", getLawyerObjections(ctx))
        o.put("firebaseId", getFirebaseProjectId(ctx))
        val cArr = JSONArray()
        for (c in loadCustomCases(ctx)) cArr.put(caseToJson(c))
        o.put("customCases", cArr)
        return o.toString()
    }

    fun importBackupJson(ctx: Context, raw: String): Boolean = runCatching {
        val o = JSONObject(raw.trim())
        if (o.has("gems")) setGems(ctx, o.optInt("gems", 150))
        if (o.has("xp")) setXp(ctx, o.optInt("xp", 0))
        if (o.has("dialect")) runCatching { setDialect(ctx, DialectMode.valueOf(o.optString("dialect"))) }
        if (o.has("tts")) setTtsEnabled(ctx, o.optBoolean("tts", true))
        if (o.has("sfx")) setSfxEnabled(ctx, o.optBoolean("sfx", true))
        if (o.has("aiVoice")) setAiVoiceEnabled(ctx, o.optBoolean("aiVoice", true))
        if (o.has("fastMode")) setFastMode(ctx, o.optBoolean("fastMode", true))
        if (o.has("silenceMs")) setSilenceTimeoutMs(ctx, o.optInt("silenceMs", 2600))
        if (o.has("hintCost")) setHintCost(ctx, o.optInt("hintCost", 10))
        if (o.has("aiCaseCost")) setAiCaseCost(ctx, o.optInt("aiCaseCost", 15))
        if (o.has("maxQ")) setMaxQuestions(ctx, o.optInt("maxQ", 16))
        if (o.has("lawyerObj")) setLawyerObjections(ctx, o.optInt("lawyerObj", 3))
        if (o.has("firebaseId")) setFirebaseProjectId(ctx, o.optString("firebaseId", ""))
        val cArr = o.optJSONArray("customCases")
        if (cArr != null) {
            val list = mutableListOf<CrimeCase>()
            for (i in 0 until cArr.length()) {
                cArr.optJSONObject(i)?.let { list.add(caseFromJson(it)) }
            }
            saveCustomCases(ctx, list)
        }
        true
    }.getOrDefault(false)

    private fun caseToJson(c: CrimeCase): JSONObject {
        val o = JSONObject()
        o.put("id", c.id)
        o.put("title", c.title)
        o.put("city", c.city)
        o.put("difficulty", c.difficulty)
        o.put("summary", c.summary)
        o.put("victim", c.victim)
        o.put("timeWindow", c.timeWindow)
        o.put("motive", c.motive)
        o.put("solution", c.solution)
        o.put("rewardGems", c.rewardGems)
        o.put("rewardXp", c.rewardXp)
        o.put("isAi", c.isAiGenerated)
        o.put("isCustom", c.isCustomOwner)
        o.put("batchTag", c.batchTag)
        val cl = JSONArray()
        for (x in c.clues) {
            val xo = JSONObject()
            xo.put("id", x.id)
            xo.put("title", x.title)
            xo.put("detail", x.detail)
            xo.put("exposes", x.exposesSuspectId)
            xo.put("isAi", x.isAiGenerated)
            cl.put(xo)
        }
        o.put("clues", cl)
        val su = JSONArray()
        for (s in c.suspects) {
            val so = JSONObject()
            so.put("id", s.id)
            so.put("name", s.name)
            so.put("age", s.age)
            so.put("role", s.role)
            so.put("portrait", s.portraitKey)
            so.put("alibi", s.alibi)
            so.put("secret", s.secret)
            so.put("lawyer", s.lawyerName)
            so.put("culprit", s.isCulprit)
            so.put("stress", s.baseStress)
            so.put("gender", s.explicitGender)
            su.put(so)
        }
        o.put("suspects", su)
        return o
    }

    private fun caseFromJson(o: JSONObject): CrimeCase {
        val clues = mutableListOf<CaseClue>()
        val clArr = o.optJSONArray("clues") ?: JSONArray()
        for (i in 0 until clArr.length()) {
            val xo = clArr.optJSONObject(i) ?: continue
            clues.add(
                CaseClue(
                    id = xo.optString("id", "cl_$i"),
                    title = xo.optString("title", "دليل"),
                    detail = xo.optString("detail", ""),
                    exposesSuspectId = xo.optString("exposes", ""),
                    isAiGenerated = xo.optBoolean("isAi", false)
                )
            )
        }
        val suspects = mutableListOf<Suspect>()
        val suArr = o.optJSONArray("suspects") ?: JSONArray()
        for (i in 0 until suArr.length()) {
            val so = suArr.optJSONObject(i) ?: continue
            suspects.add(
                Suspect(
                    id = so.optString("id", "su_$i"),
                    name = so.optString("name", "مشتبه به"),
                    age = so.optInt("age", 35),
                    role = so.optString("role", "شاهد"),
                    portraitKey = so.optString("portrait", listOf("karim", "salma", "rachid", "nadia")[i % 4]),
                    alibi = so.optString("alibi", ""),
                    secret = so.optString("secret", ""),
                    lawyerName = so.optString("lawyer", "الأستاذ فاروق"),
                    isCulprit = so.optBoolean("culprit", false),
                    baseStress = so.optInt("stress", 20),
                    explicitGender = so.optString("gender", "")
                )
            )
        }
        return CrimeCase(
            id = o.optString("id", "case_${System.currentTimeMillis()}"),
            title = o.optString("title", "قضية غامضة"),
            city = o.optString("city", "الجزائر"),
            difficulty = o.optString("difficulty", "متوسط"),
            summary = o.optString("summary", ""),
            victim = o.optString("victim", "مجهول"),
            timeWindow = o.optString("timeWindow", "المساء"),
            motive = o.optString("motive", ""),
            solution = o.optString("solution", ""),
            clues = clues,
            suspects = suspects.ifEmpty { GameCatalog.STARTER_CASES.first().suspects },
            rewardGems = o.optInt("rewardGems", 50),
            rewardXp = o.optInt("rewardXp", 150),
            isAiGenerated = o.optBoolean("isAi", false),
            isCustomOwner = o.optBoolean("isCustom", false),
            batchTag = o.optString("batchTag", "")
        )
    }

    // --- v2.0 Reputation, Owner Controls, Notebook & Stamps ---
    fun getReputation(ctx: Context): Int = sp(ctx).getInt(KEY_REPUTATION, 50).coerceIn(0, 100)
    fun setReputation(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_REPUTATION, v.coerceIn(0, 100)).apply()
    fun addReputation(ctx: Context, delta: Int) = setReputation(ctx, getReputation(ctx) + delta)

    fun getFeaturedCaseId(ctx: Context): String = sp(ctx).getString(KEY_FEATURED_CASE, "") ?: ""
    fun setFeaturedCaseId(ctx: Context, id: String) = sp(ctx).edit().putString(KEY_FEATURED_CASE, id.trim()).apply()

    fun getPreferredModel(ctx: Context): String = sp(ctx).getString(KEY_PREFERRED_MODEL, "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
    fun setPreferredModel(ctx: Context, m: String) = sp(ctx).edit().putString(KEY_PREFERRED_MODEL, m.trim()).apply()

    fun getDarijaLevel(ctx: Context): Int = sp(ctx).getInt(KEY_DARIJA_LEVEL, 2).coerceIn(1, 3)
    fun setDarijaLevel(ctx: Context, lvl: Int) = sp(ctx).edit().putInt(KEY_DARIJA_LEVEL, lvl.coerceIn(1, 3)).apply()

    fun isMicManualSend(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_MIC_MANUAL, true)
    fun setMicManualSend(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_MIC_MANUAL, v).apply()

    fun isAmbienceEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_AMBIENCE, true)
    fun setAmbienceEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_AMBIENCE, v).apply()

    fun isTypewriterSfxEnabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_TYPEWRITER, true)
    fun setTypewriterSfxEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_TYPEWRITER, v).apply()

    fun isShowLieDetector(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_SHOW_LIE, true)
    fun setShowLieDetector(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_SHOW_LIE, v).apply()

    fun isShowWhisper(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_SHOW_WHISPER, true)
    fun setShowWhisper(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_SHOW_WHISPER, v).apply()

    fun isOwnerRevealCulprit(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_OWNER_REVEAL, false)
    fun setOwnerRevealCulprit(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_OWNER_REVEAL, v).apply()

    fun isHardcoreNoHints(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_HARDCORE, false)
    fun setHardcoreNoHints(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_HARDCORE, v).apply()

    fun getLabCost(ctx: Context): Int = sp(ctx).getInt(KEY_LAB_COST, 15)
    fun setLabCost(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_LAB_COST, v.coerceAtLeast(0)).apply()

    fun getCounterEvCost(ctx: Context): Int = sp(ctx).getInt(KEY_COUNTER_COST, 10)
    fun setCounterEvCost(ctx: Context, v: Int) = sp(ctx).edit().putInt(KEY_COUNTER_COST, v.coerceAtLeast(0)).apply()

    fun isFreeTestMode(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_FREE_TEST, false)
    fun setFreeTestMode(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_FREE_TEST, v).apply()

    fun loadNotebook(ctx: Context, caseId: String): List<CaseNotebookEntry> = runCatching {
        val arr = JSONArray(sp(ctx).getString(KEY_NOTEBOOK, "[]"))
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("caseId") == caseId) {
                    add(CaseNotebookEntry(
                        id = o.optString("id", "n_$i"),
                        caseId = caseId,
                        suspectName = o.optString("suspect", "عام"),
                        text = o.optString("text", ""),
                        isQuote = o.optBoolean("isQuote", false)
                    ))
                }
            }
        }
    }.getOrDefault(emptyList())

    fun addNotebookEntry(ctx: Context, entry: CaseNotebookEntry) {
        val arr = runCatching { JSONArray(sp(ctx).getString(KEY_NOTEBOOK, "[]")) }.getOrDefault(JSONArray())
        val o = JSONObject().apply {
            put("id", entry.id)
            put("caseId", entry.caseId)
            put("suspect", entry.suspectName)
            put("text", entry.text)
            put("isQuote", entry.isQuote)
        }
        val next = JSONArray()
        next.put(o)
        for (i in 0 until minOf(arr.length(), 79)) next.put(arr.get(i))
        sp(ctx).edit().putString(KEY_NOTEBOOK, next.toString()).apply()
    }

    fun getSuspectStamp(ctx: Context, caseId: String, suspectId: String): SuspectStamp = runCatching {
        val obj = JSONObject(sp(ctx).getString(KEY_STAMPS, "{}"))
        val raw = obj.optString("$caseId:$suspectId", SuspectStamp.NONE.name)
        SuspectStamp.valueOf(raw)
    }.getOrDefault(SuspectStamp.NONE)

    fun setSuspectStamp(ctx: Context, caseId: String, suspectId: String, stamp: SuspectStamp) {
        val obj = runCatching { JSONObject(sp(ctx).getString(KEY_STAMPS, "{}")) }.getOrDefault(JSONObject())
        obj.put("$caseId:$suspectId", stamp.name)
        sp(ctx).edit().putString(KEY_STAMPS, obj.toString()).apply()
    }

    fun clearBoardNotesAndStamps(ctx: Context) {
        sp(ctx).edit().putString(KEY_NOTEBOOK, "[]").putString(KEY_STAMPS, "{}").apply()
    }

    fun exportSingleCaseJson(c: CrimeCase): String = caseToJson(c).toString()
    fun importSingleCaseJson(ctx: Context, raw: String): Boolean = runCatching {
        val c = caseFromJson(JSONObject(raw.trim())).copy(id = "imp_${System.currentTimeMillis()}", isCustomOwner = true)
        addCustomCase(ctx, c)
        true
    }.getOrDefault(false)

    fun isOwnerUnlocked(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_OWNER_UNLOCKED, false)
    fun setOwnerUnlocked(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean(KEY_OWNER_UNLOCKED, v).apply()

    fun nextBatchTag(ctx: Context): String {
        val next = sp(ctx).getInt(KEY_BATCH_NUM, 0) + 1
        sp(ctx).edit().putInt(KEY_BATCH_NUM, next).apply()
        return "الدفعة #$next"
    }

    fun saveTapeRecord(ctx: Context, rec: TapeRecord) {
        val arr = runCatching { JSONArray(sp(ctx).getString(KEY_TAPES, "[]")) }.getOrDefault(JSONArray())
        val o = JSONObject().apply {
            put("id", rec.id)
            put("title", rec.caseTitle)
            put("suspect", rec.suspectName)
            put("text", rec.transcript.take(2800))
            put("ts", rec.timestampMs)
        }
        val next = JSONArray()
        next.put(o)
        for (i in 0 until minOf(arr.length(), 14)) next.put(arr.get(i))
        sp(ctx).edit().putString(KEY_TAPES, next.toString()).apply()
    }

    fun loadTapeRecords(ctx: Context): List<TapeRecord> = runCatching {
        val arr = JSONArray(sp(ctx).getString(KEY_TAPES, "[]"))
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(TapeRecord(
                    id = o.optString("id", "t_$i"),
                    caseTitle = o.optString("title", "تسجيل"),
                    suspectName = o.optString("suspect", "مشتبه به"),
                    transcript = o.optString("text", ""),
                    timestampMs = o.optLong("ts", 0L)
                ))
            }
        }
    }.getOrDefault(emptyList())

    // ── Police Dispatch Calls (69 Wilayas) ──
    fun getCallWilayaCode(ctx: Context): Int = sp(ctx).getInt(KEY_CALL_WILAYA_CODE, 1).coerceIn(1, AlgeriaWilayas.ALL.size)
    fun setCallWilayaCode(ctx: Context, code: Int) = sp(ctx).edit().putInt(KEY_CALL_WILAYA_CODE, code.coerceIn(1, AlgeriaWilayas.ALL.size)).apply()
    fun getNextCallWilaya(ctx: Context): AlgerianWilaya = AlgeriaWilayas.byCode(getCallWilayaCode(ctx))

    fun getCallMode(ctx: Context): String = sp(ctx).getString(KEY_CALL_MODE, "sequential") ?: "sequential"
    fun setCallMode(ctx: Context, mode: String) = sp(ctx).edit().putString(KEY_CALL_MODE, mode).apply()

    fun getCallCadence(ctx: Context): Int = sp(ctx).getInt(KEY_CALL_CADENCE, 2).coerceIn(0, 5)
    fun setCallCadence(ctx: Context, everyNSolved: Int) = sp(ctx).edit().putInt(KEY_CALL_CADENCE, everyNSolved.coerceIn(0, 5)).apply()

    fun getDetectiveName(ctx: Context): String = (sp(ctx).getString(KEY_DETECTIVE_NAME, "عبد الحق بلهاشمي") ?: "عبد الحق بلهاشمي").ifBlank { "عبد الحق بلهاشمي" }
    fun setDetectiveName(ctx: Context, name: String) = sp(ctx).edit().putString(KEY_DETECTIVE_NAME, name.trim().ifBlank { "عبد الحق بلهاشمي" }).apply()

    fun getCallDispatchedCount(ctx: Context): Int = sp(ctx).getInt(KEY_CALL_DISPATCHED, 0)

    fun advanceCallWilaya(ctx: Context): AlgerianWilaya {
        val current = getCallWilayaCode(ctx)
        val nextCode = if (getCallMode(ctx) == "random") {
            val pool = AlgeriaWilayas.ALL.map { it.code }.filter { it != current }
            pool.randomOrNull() ?: 1
        } else {
            AlgeriaWilayas.nextSequentialCode(current)
        }
        val dispatched = getCallDispatchedCount(ctx) + 1
        sp(ctx).edit()
            .putInt(KEY_CALL_WILAYA_CODE, nextCode)
            .putInt(KEY_CALL_DISPATCHED, dispatched)
            .putInt(KEY_CALL_SOLVED_COUNTER, 0)
            .apply()
        return AlgeriaWilayas.byCode(nextCode)
    }

    fun recordSolvedCaseForCall(ctx: Context): Boolean {
        val cadence = getCallCadence(ctx)
        if (cadence <= 0) return false
        val count = sp(ctx).getInt(KEY_CALL_SOLVED_COUNTER, 0) + 1
        return if (count >= cadence) {
            sp(ctx).edit().putInt(KEY_CALL_SOLVED_COUNTER, 0).apply()
            true
        } else {
            sp(ctx).edit().putInt(KEY_CALL_SOLVED_COUNTER, count).apply()
            false
        }
    }

    fun resetCallSolvedCounter(ctx: Context) {
        sp(ctx).edit().putInt(KEY_CALL_SOLVED_COUNTER, 0).apply()
    }

    fun getCallTone(ctx: Context): String = sp(ctx).getString(KEY_CALL_TONE, "مستعجل") ?: "مستعجل"
    fun setCallTone(ctx: Context, tone: String) = sp(ctx).edit().putString(KEY_CALL_TONE, tone).apply()

    fun saveMugshot(ctx: Context, rec: MugshotRecord) {
        val arr = runCatching { JSONArray(sp(ctx).getString(KEY_MUGSHOTS, "[]")) }.getOrDefault(JSONArray())
        val o = JSONObject().apply {
            put("caseId", rec.caseId)
            put("title", rec.caseTitle)
            put("city", rec.city)
            put("name", rec.culpritName)
            put("role", rec.role)
            put("portrait", rec.portraitKey)
            put("ts", rec.timestampMs)
        }
        val next = JSONArray()
        next.put(o)
        for (i in 0 until arr.length()) {
            val existing = arr.optJSONObject(i) ?: continue
            if (existing.optString("caseId") != rec.caseId && next.length() < 40) {
                next.put(existing)
            }
        }
        sp(ctx).edit().putString(KEY_MUGSHOTS, next.toString()).apply()
    }

    fun loadMugshots(ctx: Context): List<MugshotRecord> = runCatching {
        val arr = JSONArray(sp(ctx).getString(KEY_MUGSHOTS, "[]"))
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    MugshotRecord(
                        caseId = o.optString("caseId", "m_$i"),
                        caseTitle = o.optString("title", "قضية"),
                        city = o.optString("city", "الجزائر"),
                        culpritName = o.optString("name", "مجهول"),
                        role = o.optString("role", "مشتبه به"),
                        portraitKey = o.optString("portrait", "karim"),
                        timestampMs = o.optLong("ts", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    fun clearMugshots(ctx: Context) {
        sp(ctx).edit().putString(KEY_MUGSHOTS, "[]").apply()
    }
}
