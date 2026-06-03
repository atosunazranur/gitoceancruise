package com.info.oceancruise.entities
// Varlıklar katmanı: Denizanası düşmanı

import android.graphics.*
import kotlin.random.Random

/**
 * Sağdan sola doğru hareket eden ve temas ettiğinde hasar veren denizanasını temsil eder.
 * Yukarı-aşağı sinüs dalgasıyla yüzme hareketi yapar.
 *
 * @param bmp    Denizanasının çizileceği bitmap
 * @param dunyaW Oyun dünyasının genişliği
 * @param dunyaH Oyun dünyasının yüksekliği
 */
class Jellyfish(val bmp: Bitmap, val dunyaW: Float, val dunyaH: Float) {

    var worldX = dunyaW + 200f
    // Ekranın sağ kenarının ötesinde doğar; soldan giriyormuş hissi verir

    var worldY = Random.nextFloat() * (dunyaH - 400f) + 200f
    // Üst ve alt kenarlara çok yaklaşmasın diye pay bırakılarak rastgele yerleştirilir

    private var aci = Random.nextFloat() * 6.28f
    // Sinüs hareketi için rastgele başlangıç açısı (0 – 2π)

    private val hiz = 1.5f + Random.nextFloat() * 2f
    // Sola doğru hareket hızı (rastgele aralıkta)

    val rect = RectF()
    // Çarpışma alanı; her karede güncellenir

    /**
     * Her oyun karesinde konum ve çarpışma alanı güncellenir.
     */
    fun guncelle() {
        worldX -= hiz   // Sola doğru ilerleme
        aci += 0.05f    // Dalgalanma açısı artırılır

        worldY += kotlin.math.sin(aci.toDouble()).toFloat() * 3f
        // Sinüs ile yukarı-aşağı yüzme efekti verilir

        rect.set(worldX, worldY, worldX + bmp.width, worldY + bmp.height)
        // Güncel konuma göre çarpışma alanı yeniden hesaplanır
    }

    /**
     * Denizanasını canvas üzerine çizer.
     *
     * @param canvas Çizim yüzeyi
     * @param camX   Kameranın x ofseti
     * @param camY   Kameranın y ofseti
     * @param paint  Çizim kalemi
     */
    fun ciz(canvas: Canvas, camX: Float, camY: Float, paint: Paint) {
        canvas.drawBitmap(bmp, worldX - camX, worldY - camY, paint)
        // Dünya koordinatı → ekran koordinatına çevrilerek çizilir
    }
}