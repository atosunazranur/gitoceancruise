package com.info.oceancruise.entities
// Varlıklar katmanı: Arka planda paralaks efektli süs balıkları

import android.graphics.*
import kotlin.math.sin
import kotlin.random.Random

/**
 * Oyun arayüzünün arka planında yavaşça hareket eden,
 * dekoratif (paralaks efektli) balık/varlığı temsil eder.
 * Oyunla etkileşime girmez; yalnızca görsel derinlik sağlar.
 *
 * @param bmp    Balığın çizileceği bitmap
 * @param tip    Hareket türü: "jellyfish" = yukarı doğru yüzer, diğerleri = yatay
 * @param dunyaW Oyun dünyasının genişliği
 * @param dunyaH Oyun dünyasının yüksekliği
 */
class BackgroundFish(
    private val bmp: Bitmap,
    val tip: String,
    private val dunyaW: Float,
    private val dunyaH: Float
) {
    var x = Random.nextFloat() * dunyaW   // Rastgele başlangıç x konumu
    var y = Random.nextFloat() * dunyaH   // Rastgele başlangıç y konumu

    private val hiz = 0.5f + Random.nextFloat() * 1.5f  // Hareket hızı
    private val boyut = 120f + Random.nextFloat() * 100f  // Ekrandaki görsel boyutu
    private var aciOfseti = Random.nextFloat() * 10f      // Dalgalı hareket başlangıç açısı

    // Hareket yönü: 1 = sağa, -1 = sola
    private val yon = if (Random.nextBoolean()) 1 else -1

    // Arka plan rengi tonu için saydamlıklı boya
    private val boya = Paint().apply {
        alpha = 60
        // Arka planda silik görünsün diye düşük saydamlık
        colorFilter = PorterDuffColorFilter(
            Color.parseColor("#000814"),   // Koyu lacivert ton filtresi
            PorterDuff.Mode.SRC_IN
        )
    }

    /**
     * Her oyun karesinde balığın konumunu günceller.
     * Denizanası tipi yukarı yüzer; diğerleri yatayda ilerler.
     */
    fun guncelle() {
        aciOfseti += 0.05f  // Dalgalı hareket için açı artırılır

        when (tip) {
            "jellyfish" -> {
                // Denizanası: yukarı doğru yavaş hareket + hafif yatay salınım
                y -= hiz * 0.4f
                x += sin(aciOfseti.toDouble()).toFloat() * 0.5f

                if (y < -boyut) y = dunyaH + boyut
                // Ekranın üstünden çıkınca alttan tekrar girer
            }
            else -> {
                // Normal balık: belirlenen yönde sabit hareket
                x += hiz * yon

                if (yon == 1 && x > dunyaW) x = -boyut
                // Sağdan çıkınca soldan girer
                else if (yon == -1 && x < -boyut) x = dunyaW
                // Soldan çıkınca sağdan girer
            }
        }
    }

    /**
     * Balığı paralaks efektiyle canvas üzerine çizer.
     * Kameranın yarı hızında hareket eder → derinlik hissi verir.
     *
     * @param canvas Çizim yüzeyi
     * @param camX   Kameranın x konumu (paralaks için yarıya düşürülür)
     * @param camY   Kameranın y konumu
     */
    fun ciz(canvas: Canvas, camX: Float, camY: Float) {
        val px = x - camX / 2f  // Paralaks: kamerayla yarım hızda kayar
        val py = y - camY / 2f

        canvas.save()

        if (tip != "jellyfish") {
            // Normal balıklarda yöne göre aynalama yapılır
            val yatayOlcek = if (yon == 1) 1f else -1f
            canvas.scale(yatayOlcek, 1f, px + boyut / 2f, py + boyut / 2f)
        }

        canvas.drawBitmap(
            bmp,
            null,
            RectF(px, py, px + boyut, py + boyut * 0.8f),
            // Biraz basık (yatay oval) görünüm için yükseklik kısaltıldı
            boya
        )

        canvas.restore()
    }
}