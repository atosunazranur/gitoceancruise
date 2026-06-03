package com.info.oceancruise.entities

import android.graphics.*
import com.info.oceancruise.data.CharacterType
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.PI

class Character(
    var bmp: Bitmap,
    var worldX: Float,
    var worldY: Float,
    var type: CharacterType
) {
    var savruluyor: Boolean = false
        private set
    private var savrulmaZamanlayici = 0L
    var vx = 0f
    var vy = 0f
    var currentScale = 0.7f

    val rect = RectF()
    var isInvincible = false
    var rotation = 0f
    var isDead = false
    var isFacingRight = true

    private val friction   = type.friction
    private val maxSpeed   = type.speed
    private val hassasiyet = 1.3f

    private var dokunulmazlikZamanlayici = 0L

    private val baloncuklar = mutableListOf<Baloncuk>()
    private val baloncukBoyasi = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
        color = Color.argb(150, 255, 255, 255)
    }

    // Kuyruk animasyonu
    private var kuyruKAcisi = 0f

    // ════════════════════════════════════════════════════════════════════
    // FİZİK
    // ════════════════════════════════════════════════════════════════════

    fun guncelle(dw: Float, dh: Float, maxHiz: Float) {
        val hiz = hypot(vx.toDouble(), vy.toDouble()).toFloat()

        if (hiz > maxHiz) {
            vx = (vx / hiz) * maxHiz
            vy = (vy / hiz) * maxHiz
        }

        worldX += vx
        worldY += vy

        if (worldX <= 0f)              { worldX = 0f;              vx = 0f }
        if (worldX >= dw - bmp.width)  { worldX = dw - bmp.width;  vx = 0f }
        if (worldY <= 0f)              { worldY = 0f;              vy = 0f }
        if (worldY >= dh - bmp.height) { worldY = dh - bmp.height; vy = 0f }

        val hitboxGenislik  = bmp.width  * currentScale * 0.7f
        val hitboxYukseklik = bmp.height * currentScale * 0.7f
        val ofsetX = (bmp.width  - hitboxGenislik)  / 2f
        val ofsetY = (bmp.height - hitboxYukseklik) / 2f
        rect.set(worldX + ofsetX, worldY + ofsetY,
            worldX + ofsetX + hitboxGenislik,
            worldY + ofsetY + hitboxYukseklik)

        if (vx > 0.5f)       isFacingRight = true
        else if (vx < -0.5f) isFacingRight = false

        // Kuyruk sallanma hızı: hızlı hareket → daha hızlı sallanma
        val aktifHiz = hypot(vx.toDouble(), vy.toDouble()).toFloat()
        kuyruKAcisi += 0.10f + aktifHiz * 0.05f

        // Baloncuk
        val baloncukSansi = if (aktifHiz > maxHiz * 0.7f) 0.85 else 0.96
        if (Math.random() > baloncukSansi) {
            baloncuklar.add(Baloncuk(worldX + bmp.width / 2f, worldY + bmp.height / 2f))
        }
        val iter = baloncuklar.iterator()
        while (iter.hasNext()) {
            val b = iter.next()
            b.guncelle()
            if (b.alpha <= 0) iter.remove()
        }
    }

    fun kuvvetUygula(dx: Float, dy: Float) {
        vx += dx * hassasiyet
        vy += dy * hassasiyet
    }

    fun geriIt(nesneX: Float, nesneY: Float) {
        val kutle = (1.5f - currentScale).coerceAtLeast(0.6f)
        val sertlikCarpani = 6.0f   // 2.5 → 6.0 daha sert geri itme

        vx = if (worldX > nesneX) maxSpeed * sertlikCarpani * kutle else -maxSpeed * sertlikCarpani * kutle
        vy = if (worldY > nesneY) maxSpeed * sertlikCarpani * kutle else -maxSpeed * sertlikCarpani * kutle

        isInvincible = true
        dokunulmazlikZamanlayici = System.currentTimeMillis() + 2500  // 1500 → 2500ms
        savruluyor = true
        savrulmaZamanlayici = System.currentTimeMillis() + 1200L      // 600 → 1200ms
    }

    fun dokunulmazligiGuncelle() {
        if (System.currentTimeMillis() > dokunulmazlikZamanlayici) {
            isInvincible = false
        }
        savrulmayiGuncelle()
    }
    fun savrulmayiGuncelle() {
        if (savruluyor && System.currentTimeMillis() > savrulmaZamanlayici) {
            savruluyor = false
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ÇİZİM — orijinal rotation mantığı + kuyruk animasyonu
    // ════════════════════════════════════════════════════════════════════

    fun ciz(canvas: Canvas, paint: Paint, camX: Float, camY: Float) {
        baloncuklar.forEach { it.ciz(canvas, camX, camY, baloncukBoyasi) }

        val ekranX = worldX - camX
        val ekranY = worldY - camY

        canvas.save()

        // Rotation: atan2 ile hareket yönü açısı (orijinal mantık)
        if (isDead) {
            rotation = 180f
        } else {
            val hiz = hypot(vx.toDouble(), vy.toDouble()).toFloat()
            if (hiz > 0.5f) {
                val hedefAci = Math.toDegrees(
                    kotlin.math.atan2(vy.toDouble(), vx.toDouble())
                ).toFloat()
                var fark = hedefAci - rotation
                while (fark > 180f)  fark -= 360f
                while (fark < -180f) fark += 360f
                rotation += fark * 0.20f
            }
        }

        canvas.translate(ekranX + bmp.width / 2f, ekranY + bmp.height / 2f)

        if (vx > 0.3f)       isFacingRight = true
        else if (vx < -0.3f) isFacingRight = false

        // Orijinal aynalama mantığı
        val aynalanmali = isFacingRight == type.orijinalSolaBakiyor
        if (aynalanmali) {
            canvas.scale(-currentScale, currentScale)
            canvas.rotate(-rotation)
        } else {
            val normSol = rotation - (if (rotation > 0) 180f else -180f)
            canvas.scale(currentScale, currentScale)
            canvas.rotate(normSol)
        }

        // Kuyruk sallanma — orijinal mantığın üstüne eklendi
        val hiz = hypot(vx.toDouble(), vy.toDouble()).toFloat()
        val kuyruKGenislik = (1.5f + hiz * 0.6f).coerceAtMost(6f)
        canvas.rotate(sin(kuyruKAcisi.toDouble()).toFloat() * kuyruKGenislik)

        // Dokunulmazlık yanıp sönme
        paint.alpha = if (isInvincible) {
            val t = (System.currentTimeMillis() % 300L).toFloat() / 300f
            (160 + 95 * sin(t * 2f * PI.toFloat())).toInt().coerceIn(60, 255)
        } else 255

        canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, paint)
        paint.alpha = 255
        canvas.restore()
    }

    // ════════════════════════════════════════════════════════════════════
    // BALONCUK
    // ════════════════════════════════════════════════════════════════════

    inner class Baloncuk(var bx: Float, var by: Float) {
        var alpha         = 200
        private val boyut = (4..12).random().toFloat()
        private val hiz   = (2..5).random().toFloat()

        fun guncelle() { by -= hiz; alpha -= 5 }

        fun ciz(canvas: Canvas, camX: Float, camY: Float, paint: Paint) {
            paint.alpha = this.alpha
            canvas.drawCircle(bx - camX, by - camY, boyut, paint)
        }
    }
}