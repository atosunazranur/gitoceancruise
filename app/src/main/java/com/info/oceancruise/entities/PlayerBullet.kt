package com.info.oceancruise.entities

import android.graphics.*
import java.util.ArrayDeque
import kotlin.math.sin

/**
 * Oyuncunun boss'a attığı HAVA BOMBASI.
 *
 * DEĞİŞİKLİKLER (hava saldırısı güncellemesi):
 *   • Görsel: dev daire + ateş/parlama efekti (eski küçük mermi yerine)
 *   • Boss ile fiziksel çarpışmadan hasar ALMAZ → BossYoneticisi.guncelle() içinde
 *     sadece boss.hitbox ile kesişince boss.hasarAl() çağrılır, oyuncuya hasar verilmez
 *   • Boyut: 42f (eski 14f'in 3 katı)
 *   • Renk: turuncu-sarı alev paleti
 *   • İz efekti: geride parlak hale bırakır
 */
class PlayerBullet(
    var x: Float,
    var y: Float,
    private val vx: Float,
    private val vy: Float
) {
    val hitbox = RectF()
    var ekranDisi = false

    // Bomba boyutu — eski 14f'den 3x büyük
    private val boyut = 42f

    private val paint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    // İz partikülleri için geçmiş konumlar
    private val izKonumlari = ArrayDeque<Pair<Float, Float>>(8)

    private val t0 = System.currentTimeMillis()

    fun guncelle() {
        // İz konumunu kaydet (her 2 karede bir)
        if (izKonumlari.size >= 7) izKonumlari.removeFirst()
        izKonumlari.addLast(Pair(x, y))

        x += vx
        y += vy
        hitbox.set(x - boyut, y - boyut, x + boyut, y + boyut)
        // Dünya dışına çıkınca sil (başlangıç noktası dünya dışından olduğu için
        // sınırları geniş tut — 1500px pay gerekli)
        if (x < -1500f || x > 9000f || y < -1500f || y > 7000f) ekranDisi = true
    }

    /**
     * Canvas zaten translate(-camX, -camY) uygulanmış durumda çağrılır.
     * Bu yüzden x/y doğrudan dünya koordinatı olarak kullanılır — camX/camY ÇIKARILMAZ.
     * camX/camY sadece görünürlük kontrolü için kullanılır.
     */
    fun ciz(canvas: Canvas, camX: Float, camY: Float) {
        // Görünürlük kontrolü: ekran dışındaysa çizme
        val ekranX = x - camX
        val ekranY = y - camY
        if (ekranX < -300f || ekranX > 4000f || ekranY < -300f || ekranY > 3000f) return

        val t = ((System.currentTimeMillis() - t0) % 500L).toFloat() / 500f
        val puls = (0.7f + 0.3f * sin(t * 2f * Math.PI.toFloat()))

        // ── İZ EFEKTİ — dünya koordinatında çiz ──────────────────────────
        izKonumlari.forEachIndexed { i, (ix, iy) ->
            val izOran = i.toFloat() / izKonumlari.size
            val izBoyut = boyut * (0.3f + izOran * 0.5f)
            val izAlfa = (izOran * 120f).toInt()

            paint.color = Color.argb(izAlfa, 255, 120, 0)
            paint.maskFilter = BlurMaskFilter(izBoyut * 1.5f, BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(ix, iy, izBoyut, paint)   // ix,iy = dünya koordinatı
            paint.maskFilter = null
        }

        // ── KATMAN 1: Dış dev parlama ─────────────────────────────────────
        paint.color = Color.argb((80 * puls).toInt(), 255, 80, 0)
        paint.maskFilter = BlurMaskFilter(boyut * 2.8f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawCircle(x, y, boyut * 2.2f, paint)
        paint.maskFilter = null

        // ── KATMAN 2: Orta alev halkası ───────────────────────────────────
        paint.color = Color.argb(200, 255, 140, 0)
        paint.maskFilter = BlurMaskFilter(boyut * 1.4f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawCircle(x, y, boyut * 1.4f, paint)
        paint.maskFilter = null

        // ── KATMAN 3: Ana bomba gövdesi ───────────────────────────────────
        paint.color = Color.argb(255, 255, (50 + 80 * puls).toInt().coerceIn(50, 130), 0)
        canvas.drawCircle(x, y, boyut, paint)

        // ── KATMAN 4: İç sarı çekirdek ────────────────────────────────────
        paint.color = Color.argb(255, 255, 240, 50)
        canvas.drawCircle(x, y, boyut * 0.45f, paint)

        // ── KATMAN 5: En iç beyaz nokta ───────────────────────────────────
        paint.color = Color.argb((230 * puls).toInt(), 255, 255, 240)
        canvas.drawCircle(x, y, boyut * 0.18f, paint)

        // ── KATMAN 6: Dış halka kenarlık ──────────────────────────────────
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.argb((180 * puls).toInt(), 255, 200, 0)
        canvas.drawCircle(x, y, boyut * 1.05f, paint)
        paint.style = Paint.Style.FILL
    }
}
