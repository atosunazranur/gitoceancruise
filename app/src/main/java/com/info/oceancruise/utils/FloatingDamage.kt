package com.info.oceancruise.utils
data class FloatingDamage(
    var x: Float,
    var y: Float,
    val text: String,
    val renk: Int = android.graphics.Color.GREEN,
    var alpha: Int = 255,
    val baslangicZamani: Long = System.currentTimeMillis(),

    // ── Yeni alanlar ────────────────────────────────────────────────────
    /** Yazı büyüklük çarpanı. 1.0f = varsayılan ~45px. Boss hasarı için 1.5-2.0f önerilir. */
    val textScale: Float = 1.0f,

    /** Dikey yükseliş hızı (px/kare). Artık OyunMekanigiYoneticisi her kare bu değeri kullanacak. */
    val velY: Float = 2.0f,

    /** Yatay titreme genliği (px). 0f = titreme yok. Çarpma olaylarında 8-12f kullanın. */
    val shakeX: Float = 0f,

    /** Alpha azalma hızı (0-255/kare). Küçük = uzun süre görünür, büyük = hızlı solar. */
    val fadeSpeed: Int = 5,

    /** true ise sinüs ile yatayda hafifçe sallanır — skor yazıları için hoş efekt. */
    val wobble: Boolean = false
)