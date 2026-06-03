package com.info.oceancruise.data

// ════════════════════════════════════════════════════════════════════════
// PET TİPİ — 5 sabit pet, yalnızca oyun içi altınla alınır
// ════════════════════════════════════════════════════════════════════════

enum class PetType(
    val petAdi: String,
    val emoji: String,
    val aciklama: String,
    val ozellikAciklamasi: String,
    val fiyat: Int,
    val drawableAdi: String   // R.drawable.{drawableAdi}
) {
    KOPEKBALIGI(
        petAdi            = "Gölge Köpek",
        emoji             = "🦈",
        aciklama          = "Boss katili",
        ozellikAciklamasi = "Boss aktifken her 2sn'de %6 hasar verir",
        fiyat             = 3000,
        drawableAdi       = "balik"            // kendi sprite ile değiştir
    ),
    KAPLUMBAGA(
        petAdi            = "Demir Kabuk",
        emoji             = "🛡️",
        aciklama          = "Canlı kalkan",
        ozellikAciklamasi = "Mermileri %40 bloklar, engel hasarını %20 azaltır",
        fiyat             = 1500,
        drawableAdi       = "kaplumbaga"
    ),
    AHTAPOT(
        petAdi            = "Mürekkep Ustası",
        emoji             = "🐙",
        aciklama          = "Düşman dondurucu",
        ozellikAciklamasi = "Her 8sn'de denizanalarını 5sn dondurur",
        fiyat             = 1000,
        drawableAdi       = "ahtapot"
    ),
    MUREKKEPBALIGI(
        petAdi            = "Altın Avcı",
        emoji             = "🦑",
        aciklama          = "Hazine toplayıcı",
        ozellikAciklamasi = "Nadir balıkları çeker, powerup dolumunu 2x hızlandırır",
        fiyat             = 2500,
        drawableAdi       = "sarimbalik"       // kendi sprite ile değiştir
    ),
    YUNUS(
        petAdi            = "Zeki Dost",
        emoji             = "🐬",
        aciklama          = "Soru bonusu",
        ozellikAciklamasi = "Doğru cevapta +50 bonus skor ve skillere +10 şarj",
        fiyat             = 700,
        drawableAdi       = "yuunusbaligi"
    );

    companion object {
        fun hepsiniGetir(): List<PetType> = values().toList()
    }
}