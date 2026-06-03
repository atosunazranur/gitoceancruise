package com.info.oceancruise.data

enum class PowerUpType(
    val baslik: String,
    val emoji: String,
    val surems: Long,
    val aciklama: String,
    val renk: Int = android.graphics.Color.WHITE
) {
    MIKNATIZ(
        baslik   = "Mıknatıs",
        emoji    = "🧲",
        surems   = 5_000L,
        aciklama = "Yakındaki balıklar sana gelir!",
        renk     = android.graphics.Color.parseColor("#FFD700")
    ),
    BUZ(
        baslik   = "Buz",
        emoji    = "❄️",
        surems   = 5_000L,
        aciklama = "Tüm engeller ve denizanaları donar!",
        renk     = android.graphics.Color.parseColor("#00CFFF")
    ),
    HAYALET(
        baslik   = "Hayalet",
        emoji    = "👻",
        surems   = 5_000L,
        aciklama = "Engellerden ve denizanalarından hasar almazsın!",
        renk     = android.graphics.Color.parseColor("#CC88FF")
    ),
    CIFT_SKOR(
        baslik   = "Çift Skor",
        emoji    = "⚡",
        surems   = 5_000L,
        aciklama = "Tüm skorlar 2 katı!",
        renk     = android.graphics.Color.parseColor("#FF8800")
    )
}