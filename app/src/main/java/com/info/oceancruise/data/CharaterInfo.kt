package com.info.oceancruise.data


// Veri katmanı: Menüde gösterilen karakter bilgileri burada tutulur

/**
 * Menü ekranında her karakterin gösterge kartında kullanılan veri modeli.
 *
 * type              → Karakterin oyun içi tipi (CharacterType enum)
 * resId             → Menüde gösterilecek karakter görseli (drawable resource ID)
 * price             → Karakteri satın almak için gereken altın miktarı (0 = ücretsiz)
 * name              → Karakterin ekranda görünen adı
 * description       → Karakteri tanıtan kısa metin
 * speedStars        → Hız yıldız puanı (1–5 arası)
 * intelligenceStars → Zeka yıldız puanı (1–5 arası)
 */
data class CharacterInfo(
    val type: CharacterType,
    val resId: Int,
    val price: Int,
    val name: String,
    val speedStars: Int,
    val intelligenceStars: Int
)