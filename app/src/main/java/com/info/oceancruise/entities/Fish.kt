package com.info.oceancruise.entities
// Varlıklar katmanı: Yemlik balık

import android.graphics.*
import java.util.ArrayDeque
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Oyuncunun yiyebileceği balık.
 *
 * Animasyon eklentileri:
 *   - kuyruKAcisi   → sinüs dalgasıyla her karede artar → kuyruk sallanma efekti
 *   - eğimAcisi     → hareket yönüne göre balık hafifçe eğilir (yukarı/aşağı)
 *   - kuyruKSiddeti → hıza orantılı kuyruk sallanma genişliği
 */
class Fish(
    var bmp: Bitmap,
    var isSpecial: Boolean,
    var orijinalSolaBakiyor: Boolean = false
) {

    // ── Konum ve hız ────────────────────────────────────────────────────
    var worldX = 0f
    var worldY = 0f
    var vx = (Random.nextFloat() - 0.5f) * 0.8f
    var vy = (Random.nextFloat() - 0.5f) * 0.8f

    // ── Nadirlik ────────────────────────────────────────────────────────
    var isRare = false
    private var parlaklikAlpha = 100
    private var parlaklikAdim  = 4

    private val parlakBoya = Paint().apply {
        color = Color.YELLOW
        style = Paint.Style.FILL
    }

    // ── Hareket ─────────────────────────────────────────────────────────
    private val sabitHiz    = 0.6f + Random.nextFloat() * 0.6f
    private var gezinmeAcisi = Random.nextFloat() * 360f

    var sagaBakiyor = true
    val rect = RectF()

    // ── ANİMASYON ────────────────────────────────────────────────────────
    // Kuyruk sallanma açısı — her karede artar, sinüse sokulur
    private var kuyruKAcisi = Random.nextFloat() * (Math.PI * 2).toFloat()
    // Her balık farklı fazdan başlasın → hepsi aynı anda sallanmasın

    // Hareket yönüne göre eğim açısı (derece) — yumuşak geçişle güncellenir
    private var eğimAcisi = 0f

    init {
        isRare = Random.nextInt(100) < 10
    }

    // ════════════════════════════════════════════════════════════════════
    // GÜNCELLEME
    // ════════════════════════════════════════════════════════════════════

    fun kameraDisindaCanlandir(
        camX: Float, camY: Float,
        goruntuGenislik: Float, goruntuYukseklik: Float,
        dunyaGenislik: Float, dunyaYukseklik: Float
    ) {
        when (Random.nextInt(4)) {
            0 -> { worldX = camX - 150f;                   worldY = Random.nextFloat() * dunyaYukseklik }
            1 -> { worldX = camX + goruntuGenislik + 150f; worldY = Random.nextFloat() * dunyaYukseklik }
            2 -> { worldY = camY - 150f;                   worldX = Random.nextFloat() * dunyaGenislik  }
            3 -> { worldY = camY + goruntuYukseklik + 150f;worldX = Random.nextFloat() * dunyaGenislik  }
        }
    }

    fun guncelle(
        oyuncuX: Float, oyuncuY: Float,
        dw: Float, dh: Float,
        zorluk: Float, oyuncuOlcek: Float,
        miknatisAktif: Boolean = false
    ) {
        val dx      = worldX - oyuncuX
        val dy      = worldY - oyuncuY
        val mesafe  = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val algilama = 500f * oyuncuOlcek

        if (!miknatisAktif && mesafe < algilama && mesafe > 0) {
            val kacisGucu = 1f * zorluk
            vx += (dx / mesafe) * kacisGucu
            vy += (dy / mesafe) * kacisGucu
            val maxS = 3.7f + zorluk
            vx = vx.coerceIn(-maxS, maxS)
            vy = vy.coerceIn(-maxS, maxS)
        } else if (!miknatisAktif) {
            gezinmeAcisi += (Math.random().toFloat() * 0.2f - 0.1f)
            vx = vx * 0.98f + cos(gezinmeAcisi.toDouble()).toFloat() * sabitHiz * 0.02f
            vy = vy * 0.98f + sin(gezinmeAcisi.toDouble()).toFloat() * sabitHiz * 0.02f
        }

        worldX += vx
        worldY += vy

        if (Math.abs(vx) > 0.1f) sagaBakiyor = vx > 0

        if (worldX < -200f) worldX = dw  else if (worldX > dw + 200f) worldX = -150f
        if (worldY < -200f) worldY = dh  else if (worldY > dh + 200f) worldY = -150f

        val olcek  = oyuncuOlcek * 0.8f
        val hitW   = bmp.width  * olcek
        val hitH   = bmp.height * olcek
        rect.set(worldX - hitW / 2, worldY - hitH / 2, worldX + hitW / 2, worldY + hitH / 2)

        // ── Animasyon güncelle ────────────────────────────────────────────
        val hiz = hypot(vx.toDouble(), vy.toDouble()).toFloat()

        // Kuyruk sallanma hızı: hızlı hareket → daha hızlı sallanma
        val kuyruKHizi = 0.15f + hiz * 0.06f
        kuyruKAcisi   += kuyruKHizi

        // Eğim: vy'ye göre hedef açı, yumuşak geçişle yaklaş
        // Sınır ±20° — çok fazla eğilmesin
        val hedefEgim = (vy * 6f).coerceIn(-20f, 20f)
        eğimAcisi    += (hedefEgim - eğimAcisi) * 0.15f
        // 0.15 lerp faktörü → ani değil, yavaş yavaş eğilir/düzelir

        if (isRare) {
            parlaklikAlpha += parlaklikAdim
            if (parlaklikAlpha > 200 || parlaklikAlpha < 60) parlaklikAdim = -parlaklikAdim
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ÇİZİM
    // ════════════════════════════════════════════════════════════════════

    fun ciz(canvas: Canvas, paint: Paint, camX: Float, camY: Float, oyuncuOlcek: Float) {
        val ekranX = worldX - camX
        val ekranY = worldY - camY
        val olcek  = oyuncuOlcek * 0.8f

        canvas.save()
        canvas.translate(ekranX, ekranY)

        // Nadir balık hale efekti
        if (isRare) {
            parlakBoya.alpha       = parlaklikAlpha
            parlakBoya.maskFilter  = BlurMaskFilter(20f * olcek, BlurMaskFilter.Blur.NORMAL)
            canvas.drawCircle(0f, 0f, (bmp.width / 1.7f) * olcek, parlakBoya)
        }

        // ── Eğim uygula (hareket yönüne göre) ────────────────────────────
        // Sola bakıyorsa eğimi ters çevir — ayna durumunda doğal görünsün
        val gercekEgim = if (sagaBakiyor) eğimAcisi else -eğimAcisi
        canvas.rotate(gercekEgim)

        canvas.scale(olcek, olcek)

        // ── Yön aynalaması ────────────────────────────────────────────────
        val aynalanmali = sagaBakiyor == orijinalSolaBakiyor
        if (aynalanmali) canvas.scale(-1f, 1f)

        // ── Kuyruk sallanma: canvas'ı sinüs ile hafifçe eğ ───────────────
        // Arka yarıyı (kuyruk) sallamak yerine tüm görseli sallarız —
        // bu basit ve gerçekçi görünür.
        val hiz = hypot(vx.toDouble(), vy.toDouble()).toFloat()
        val kuyruKGenislik = (2f + hiz * 0.8f).coerceAtMost(8f)
        // Hız arttıkça kuyruk daha geniş sallanır, maks 8°

        val kuyruKEgim = sin(kuyruKAcisi.toDouble()).toFloat() * kuyruKGenislik
        canvas.rotate(kuyruKEgim)

        canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, paint)
        canvas.restore()
    }
}

