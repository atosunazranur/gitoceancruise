package com.info.oceancruise.entities

import android.graphics.*
import kotlin.math.*

class PetFish(
    var bmp: Bitmap,
    baslangicX: Float,
    baslangicY: Float
) {
    companion object {
        const val SPAWN_ESIGI      = 30
        const val BLOK_IHTIMALI    = 0.30
        const val SALDIRI_IHTIMALI = 0.30
    }

    var worldX = baslangicX
    var worldY = baslangicY

    private var yoRungeAcisi = 0f
    private val yoRungeCapi  = 140f
    private val yoRungeHizi  = 0.045f
    private var kuyruKAcisi  = 0f
    private var sagaBakiyor  = true

    var blokAnimBaslangic = 0L
    val blokAnimAktif get() = System.currentTimeMillis() - blokAnimBaslangic < 500L

    val rect = RectF()

    // ── Saldırı sistemi ───────────────────────────────────────────────────
    val mermiler           = mutableListOf<PetMermisi>()
    private var sonSaldiriZamani = 0L
    private val saldiriAraligi   = 2500L

    private val shieldPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val glowPaint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
    }

    fun blokAnimasyonuBaslat() {
        blokAnimBaslangic = System.currentTimeMillis()
    }

    fun mermiBloklaKontrolEt(mermiHitbox: RectF): Boolean {
        return RectF.intersects(rect, mermiHitbox)
    }

    fun guncelle(
        oyuncuX: Float,
        oyuncuY: Float,
        bossList: List<Boss> = emptyList()
    ) {
        yoRungeAcisi += yoRungeHizi

        val hedefX = oyuncuX + cos(yoRungeAcisi.toDouble()).toFloat() * yoRungeCapi
        val hedefY = oyuncuY + sin(yoRungeAcisi.toDouble()).toFloat() * yoRungeCapi * 0.6f

        worldX += (hedefX - worldX) * 0.12f
        worldY += (hedefY - worldY) * 0.12f

        sagaBakiyor = cos(yoRungeAcisi.toDouble()) > 0
        kuyruKAcisi += 0.18f

        val w = bmp.width  * 0.6f
        val h = bmp.height * 0.6f
        rect.set(worldX - w / 2f, worldY - h / 2f, worldX + w / 2f, worldY + h / 2f)

        // ── Boss'a saldırı ─────────────────────────────────────────────────
        val aktifBoss = bossList.firstOrNull { it.aktif }
        val simdi = System.currentTimeMillis()
        if (aktifBoss != null && simdi - sonSaldiriZamani > saldiriAraligi) {
            if (Math.random() < SALDIRI_IHTIMALI) {
                sonSaldiriZamani = simdi
                mermiAt(aktifBoss)
            }
        }

        // ── Mermileri güncelle ─────────────────────────────────────────────
        val iter = mermiler.iterator()
        while (iter.hasNext()) {
            val m = iter.next()
            m.guncelle()
            if (m.ekranDisi) iter.remove()
        }
    }

    // ── Mermi fırlatma ────────────────────────────────────────────────────
    private fun mermiAt(boss: Boss) {
        val bW = boss.bmpSolAl()?.width  ?: 100
        val bH = boss.bmpSolAl()?.height ?: 100
        val hedefX = boss.x + bW / 2f
        val hedefY = boss.y + bH / 2f

        val dx = hedefX - worldX
        val dy = hedefY - worldY
        val uzunluk = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (uzunluk <= 0f) return

        val hiz = 10f
        mermiler.add(PetMermisi(worldX, worldY, (dx / uzunluk) * hiz, (dy / uzunluk) * hiz))
    }

    // ── Ana çizim ─────────────────────────────────────────────────────────
    fun ciz(canvas: Canvas, camX: Float, camY: Float, drawPaint: Paint) {
        val ekranX = worldX - camX
        val ekranY = worldY - camY

        // Blok animasyonu
        if (blokAnimAktif) {
            val gecen   = (System.currentTimeMillis() - blokAnimBaslangic).toFloat() / 500f
            val patlama = sin(gecen * Math.PI.toFloat()).toFloat()
            val yaricap = 40f + patlama * 30f
            val alfa    = ((1f - gecen) * 200).toInt()

            glowPaint.color = Color.argb(alfa / 3, 100, 200, 255)
            glowPaint.maskFilter = BlurMaskFilter(yaricap * 1.2f, BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(ekranX, ekranY, yaricap * 1.5f, glowPaint)
            glowPaint.maskFilter = null

            shieldPaint.color = Color.argb(alfa, 80, 180, 255)
            shieldPaint.strokeWidth = 4f * patlama
            canvas.drawCircle(ekranX, ekranY, yaricap, shieldPaint)

            shieldPaint.color = Color.argb(alfa / 2, 180, 230, 255)
            shieldPaint.strokeWidth = 2f
            canvas.drawCircle(ekranX, ekranY, 24f + patlama * 50f, shieldPaint)
        }

        // Sürekli parlama
        val puls = (0.5f + 0.5f * sin(System.currentTimeMillis() / 600.0)).toFloat()
        glowPaint.color = Color.argb((30 + 20 * puls).toInt(), 0, 200, 255)
        glowPaint.maskFilter = BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawCircle(ekranX, ekranY, 22f, glowPaint)
        glowPaint.maskFilter = null

        canvas.save()
        canvas.translate(ekranX, ekranY)
        canvas.scale(0.6f, 0.6f)
        if (sagaBakiyor) canvas.scale(-1f, 1f)
        canvas.rotate(sin(kuyruKAcisi.toDouble()).toFloat() * 5f)

        val petPaint = Paint(drawPaint).apply {
            colorFilter = PorterDuffColorFilter(
                Color.argb(60, 0, 200, 255), PorterDuff.Mode.SRC_ATOP
            )
        }
        canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, petPaint)
        canvas.restore()

        // Pet mermi çizimi (kamera-bağımsız, dünya koordinatında)
        mermiler.forEach { it.ciz(canvas, camX, camY) }
    }

    // ════════════════════════════════════════════════════════════════════
    // PET MERMİSİ
    // ════════════════════════════════════════════════════════════════════

    inner class PetMermisi(
        var x: Float,
        var y: Float,
        private val vx: Float,
        private val vy: Float
    ) {
        val hitbox   = RectF()
        var ekranDisi = false
        private val boyut = 10f
        private val t0    = System.currentTimeMillis()

        private val paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }

        fun guncelle() {
            x += vx
            y += vy
            hitbox.set(x - boyut, y - boyut, x + boyut, y + boyut)
            if (x < -500f || x > 9000f || y < -500f || y > 7000f) ekranDisi = true
        }

        fun ciz(canvas: Canvas, camX: Float, camY: Float) {
            val ekranX = x - camX
            val ekranY = y - camY
            if (ekranX < -100f || ekranX > 3000f || ekranY < -100f || ekranY > 2000f) return

            val t    = ((System.currentTimeMillis() - t0) % 400L).toFloat() / 400f
            val puls = (0.7f + 0.3f * sin(t * 2f * Math.PI.toFloat()))

            // Dış parlama
            paint.color      = Color.argb((70 * puls).toInt(), 0, 200, 255)
            paint.maskFilter = BlurMaskFilter(boyut * 2f, BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(ekranX, ekranY, boyut * 1.8f, paint)
            paint.maskFilter = null

            // Ana gövde
            paint.color = Color.argb(255, 0, 220, 255)
            canvas.drawCircle(ekranX, ekranY, boyut, paint)

            // Çekirdek
            paint.color = Color.argb((230 * puls).toInt(), 200, 255, 255)
            canvas.drawCircle(ekranX, ekranY, boyut * 0.4f, paint)
        }
    }
}