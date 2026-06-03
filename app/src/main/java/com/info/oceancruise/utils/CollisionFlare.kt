package com.info.oceancruise.utils

import android.graphics.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * Çarpışma noktasında beliren lokalize kırmızı parlama efekti.
 * - Merkez flaş (beyaz → kırmızı geçiş)
 * - Genişleyen halkalar
 * - 12 yönde ışın
 */
class CollisionFlare(
    val x: Float,
    val y: Float,
    val tip: Tip = Tip.NORMAL
) {
    enum class Tip { NORMAL, BOSS, OFKELI_MERMI }

    private var yasam = 0f
    var bitti = false

    private val hiz = when (tip) {
        Tip.OFKELI_MERMI -> 0.06f
        Tip.BOSS         -> 0.055f
        Tip.NORMAL       -> 0.07f
    }

    // Renk: OFKELI_MERMI → turuncu-kırmızı, diğerleri → saf kırmızı
    private val anaR = 255
    private val anaG = when (tip) { Tip.OFKELI_MERMI -> 60; else -> 0 }
    private val anaB = 0

    // Işın sayısı ve boyutu
    private val isinSayisi = when (tip) { Tip.BOSS -> 16; else -> 12 }
    private val maxYaricap = when (tip) {
        Tip.BOSS         -> 140f
        Tip.OFKELI_MERMI -> 110f
        Tip.NORMAL       -> 85f
    }
    private val isınUzunluk = when (tip) {
        Tip.BOSS         -> 55f
        Tip.OFKELI_MERMI -> 42f
        Tip.NORMAL       -> 32f
    }

    // Her ışın için açı ve uzunluk çarpanı (biraz rastgele görünsün)
    private val isinAcilar = Array(isinSayisi) { i ->
        (i.toFloat() / isinSayisi) * (Math.PI * 2).toFloat()
    }
    private val isinCarpanlar = Array(isinSayisi) { i ->
        0.7f + (if (i % 3 == 0) 0.3f else if (i % 2 == 0) 0.15f else 0f)
    }

    private val paint = Paint().apply { isAntiAlias = true }

    fun guncelle() {
        yasam += hiz
        if (yasam >= 1f) bitti = true
    }

    fun ciz(canvas: Canvas) {
        if (bitti) return

        val tersYasam = 1f - yasam
        val easeOut = tersYasam * tersYasam  // ease-out eğrisi

        // ── Katman 1: Merkez beyaz flaş (sadece ilk %35'te) ──────────────
        if (yasam < 0.35f) {
            val flaşOran = 1f - (yasam / 0.35f)
            val flaşAlfa = (flaşOran * 255f).toInt()
            val flaşR    = (flaşOran * maxYaricap * 0.55f)

            // Dış beyaz hale
            paint.style = Paint.Style.FILL
            paint.color = Color.argb((flaşAlfa * 0.35f).toInt(), 255, 255, 255)
            canvas.drawCircle(x, y, flaşR * 1.8f, paint)

            // İç parlak merkez
            paint.color = Color.argb(flaşAlfa, 255, 255, 220)
            canvas.drawCircle(x, y, flaşR * 0.5f, paint)

            // Kırmızı/turuncu ara katman
            paint.color = Color.argb((flaşAlfa * 0.8f).toInt(), anaR, anaG + 80, anaB)
            canvas.drawCircle(x, y, flaşR, paint)
        }

        // ── Katman 2: Işınlar ─────────────────────────────────────────────
        // İlk %70'te görünür, sonra solar
        if (yasam < 0.70f) {
            val isinAlfa = when {
                yasam < 0.15f -> (yasam / 0.15f * 255f).toInt()   // fade in
                else          -> (((0.70f - yasam) / 0.55f) * 255f).toInt() // fade out
            }
            val isinUzunlukSimdi = isınUzunluk * (0.4f + yasam * 0.9f) // büyür

            paint.style      = Paint.Style.STROKE
            paint.strokeCap  = Paint.Cap.ROUND

            isinAcilar.forEachIndexed { i, aci ->
                val carpan  = isinCarpanlar[i]
                val iceBaslangic = maxYaricap * 0.18f * yasam
                val disaBitis   = iceBaslangic + isinUzunlukSimdi * carpan

                // Ana ışın (kalın, renk)
                paint.strokeWidth = when (tip) {
                    Tip.BOSS -> 4.5f; Tip.OFKELI_MERMI -> 3.5f; else -> 3f
                }
                paint.color = Color.argb(isinAlfa, anaR, anaG, anaB)
                canvas.drawLine(
                    x + cos(aci.toDouble()).toFloat() * iceBaslangic,
                    y + sin(aci.toDouble()).toFloat() * iceBaslangic,
                    x + cos(aci.toDouble()).toFloat() * disaBitis,
                    y + sin(aci.toDouble()).toFloat() * disaBitis,
                    paint
                )

                // İnce beyaz çekirdek (ışının içi)
                paint.strokeWidth = 1.5f
                paint.color = Color.argb((isinAlfa * 0.6f).toInt(), 255, 230, 200)
                canvas.drawLine(
                    x + cos(aci.toDouble()).toFloat() * iceBaslangic,
                    y + sin(aci.toDouble()).toFloat() * iceBaslangic,
                    x + cos(aci.toDouble()).toFloat() * (disaBitis * 0.75f),
                    y + sin(aci.toDouble()).toFloat() * (disaBitis * 0.75f),
                    paint
                )
            }
            paint.strokeCap = Paint.Cap.BUTT
        }

        // ── Katman 3: Genişleyen dış halka ───────────────────────────────
        val halkaYaricap = yasam * maxYaricap
        val halkaAlfa    = (easeOut * 220f).toInt().coerceIn(0, 255)

        paint.style       = Paint.Style.STROKE
        paint.strokeWidth = when (tip) { Tip.BOSS -> 5f; else -> 4f }
        paint.color       = Color.argb(halkaAlfa, anaR, anaG, anaB)
        canvas.drawCircle(x, y, halkaYaricap, paint)

        // İkinci, biraz gerideki halka
        if (yasam > 0.1f) {
            val halka2Yaricap = (yasam - 0.1f) * maxYaricap
            val halka2Alfa    = (easeOut * 140f).toInt().coerceIn(0, 255)
            paint.strokeWidth = 2.5f
            paint.color       = Color.argb(halka2Alfa, 255, anaG + 60, 0)
            canvas.drawCircle(x, y, halka2Yaricap, paint)
        }

        // ── Katman 4: Merkez koru (küçük dolgulu daire, hızla küçülür) ───
        if (yasam < 0.5f) {
            val koruOran    = 1f - (yasam / 0.5f)
            val koruYaricap = koruOran * maxYaricap * 0.22f
            val koruAlfa    = (koruOran * 255f).toInt()
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(koruAlfa, anaR, (anaG + 40).coerceAtMost(255), anaB)
            canvas.drawCircle(x, y, koruYaricap, paint)
        }

        paint.style = Paint.Style.FILL
    }
}
