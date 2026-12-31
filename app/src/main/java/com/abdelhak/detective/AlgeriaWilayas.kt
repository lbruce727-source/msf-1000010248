package com.abdelhak.detective

data class AlgerianWilaya(
    val code: Int,
    val nameAr: String,
    val stationTitle: String = "أمن ولاية $nameAr"
) {
    val formattedCode: String get() = code.toString().padStart(2, '0')
    val displayLabel: String get() = "$formattedCode - $nameAr"
}

/**
 * التقسيم الإداري الرسمي للجزائر لسنة 2026 (69 ولاية)
 * القانون 26-06 والمرسوم الرئاسي 26-206 (الولايات 59 إلى 69).
 */
object AlgeriaWilayas {
    val ALL: List<AlgerianWilaya> = listOf(
        AlgerianWilaya(1, "أدرار"),
        AlgerianWilaya(2, "الشلف"),
        AlgerianWilaya(3, "الأغواط"),
        AlgerianWilaya(4, "أم البواقي"),
        AlgerianWilaya(5, "باتنة"),
        AlgerianWilaya(6, "بجاية"),
        AlgerianWilaya(7, "بسكرة"),
        AlgerianWilaya(8, "بشار"),
        AlgerianWilaya(9, "البليدة"),
        AlgerianWilaya(10, "البويرة"),
        AlgerianWilaya(11, "تمنراست"),
        AlgerianWilaya(12, "تبسة"),
        AlgerianWilaya(13, "تلمسان"),
        AlgerianWilaya(14, "تيارت"),
        AlgerianWilaya(15, "تيزي وزو"),
        AlgerianWilaya(16, "الجزائر"),
        AlgerianWilaya(17, "الجلفة"),
        AlgerianWilaya(18, "جيجل"),
        AlgerianWilaya(19, "سطيف"),
        AlgerianWilaya(20, "سعيدة"),
        AlgerianWilaya(21, "سكيكدة"),
        AlgerianWilaya(22, "سيدي بلعباس"),
        AlgerianWilaya(23, "عنابة"),
        AlgerianWilaya(24, "قالمة"),
        AlgerianWilaya(25, "قسنطينة"),
        AlgerianWilaya(26, "المدية"),
        AlgerianWilaya(27, "مستغانم"),
        AlgerianWilaya(28, "المسيلة"),
        AlgerianWilaya(29, "معسكر"),
        AlgerianWilaya(30, "ورقلة"),
        AlgerianWilaya(31, "وهران"),
        AlgerianWilaya(32, "البيض"),
        AlgerianWilaya(33, "إليزي"),
        AlgerianWilaya(34, "برج بوعريريج"),
        AlgerianWilaya(35, "بومرداس"),
        AlgerianWilaya(36, "الطارف"),
        AlgerianWilaya(37, "تندوف"),
        AlgerianWilaya(38, "تيسمسيلت"),
        AlgerianWilaya(39, "الوادي"),
        AlgerianWilaya(40, "خنشلة"),
        AlgerianWilaya(41, "سوق أهراس"),
        AlgerianWilaya(42, "تيبازة"),
        AlgerianWilaya(43, "ميلة"),
        AlgerianWilaya(44, "عين الدفلى"),
        AlgerianWilaya(45, "النعامة"),
        AlgerianWilaya(46, "عين تموشنت"),
        AlgerianWilaya(47, "غرداية"),
        AlgerianWilaya(48, "غليزان"),
        AlgerianWilaya(49, "تيميمون"),
        AlgerianWilaya(50, "برج باجي مختار"),
        AlgerianWilaya(51, "أولاد جلال"),
        AlgerianWilaya(52, "بني عباس"),
        AlgerianWilaya(53, "إن صالح"),
        AlgerianWilaya(54, "إن قزام"),
        AlgerianWilaya(55, "تقرت"),
        AlgerianWilaya(56, "جانت"),
        AlgerianWilaya(57, "المغير"),
        AlgerianWilaya(58, "المنيعة"),
        // الولايات الـ 11 المستحدثة سنة 2026
        AlgerianWilaya(59, "آفلو"),
        AlgerianWilaya(60, "بريكة"),
        AlgerianWilaya(61, "القنطرة"),
        AlgerianWilaya(62, "بئر العاتر"),
        AlgerianWilaya(63, "العريشة"),
        AlgerianWilaya(64, "قصر الشلالة"),
        AlgerianWilaya(65, "عين وسارة"),
        AlgerianWilaya(66, "مسعد"),
        AlgerianWilaya(67, "قصر البخاري"),
        AlgerianWilaya(68, "بوسعادة"),
        AlgerianWilaya(69, "الأبيض سيدي الشيخ")
    )

    fun byCode(code: Int): AlgerianWilaya {
        val safe = code.coerceIn(1, ALL.size)
        return ALL.firstOrNull { it.code == safe } ?: ALL.first()
    }

    fun nextSequentialCode(currentCode: Int): Int {
        val next = currentCode + 1
        return if (next > ALL.size) 1 else next
    }
}
