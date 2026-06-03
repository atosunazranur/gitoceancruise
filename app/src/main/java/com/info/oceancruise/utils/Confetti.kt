package com.info.oceancruise.utils
// Yardımcılar katmanı: Kutlama konfeti parçası

import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.sin
import kotlin.random.Random

/**
 * Seviye atlama, boss yenme veya kombo tamamlama gibi
 * kutlama anlarında ekranda uçuşan konfeti parçasını temsil eder.
 *
 * x     → Konfetinin başlangıç yatay konumu
 * y     → Konfetinin başlangıç dikey konumu (genellikle ekranın üstü)
 * color → Konfetinin rengi (android.graphics.Color değeri)
 */
class Confetti(var x: Float, var y: Float, val color: Int) {

    // Dikey hız: negatif değerlerle yukarı fırlatma efekti verilir (yerçekimi ile dengelenir)
    private var hizY = Random.nextFloat() * -15f - 5f

    // Yatay hız: sağa ya da sola rastgele savrulmasını sağlar
    private var hizX = (Random.nextFloat() - 0.5f) * 12f

    // Yerçekimi: her karede dikey hızı artırarak konfetinin aşağı düşmesini sağlar
    private val yerekimi = 0.5f

    // Saydamlık: 255 (tam opak) → 0 (kayboldu); her karede azalır
    var alpha = 255

    // Rastgele boyut: konfetiler farklı büyüklüklerde görünür
    private val boyut = Random.nextFloat() * 15f + 10f

    // Dönme açısı: sin() ile sağa-sola yalpalama efekti verir
    private var aci = 0f

    // Dönme hızı: her karede açının ne kadar artacağını belirler
    private val donmeHizi = Random.nextFloat() * 0.2f

    /**
     * Her oyun karesinde fizik güncellemesi yapar:
     * yerçekimi ekler, konumu ilerletir, yalpalama açısını günceller ve saydamlığı azaltır.
     */
    fun guncelle() {
        hizY += yerekimi         // Yerçekimi dikey hıza eklenir → aşağı çekim artar
        y += hizY                // Y konumu güncellenir
        x += hizX + sin(aci) * 2f // Yatay hareket + sinüs ile yalpalama
        aci += donmeHizi         // Dönme açısı artırılır
        if (alpha > 3) alpha -= 3 // Konfeti yavaş yavaş kaybolur
    }

    /**
     * Konfeti parçasını canvas üzerine çizer.
     * Sin fonksiyonuyla genişlik değişir → dönen dikdörtgen hissi verir.
     *
     * @param canvas Çizimin yapılacağı yüzey
     * @param paint  Çizim kalemi (renk ve alpha bu fonksiyon içinde ayarlanır)
     */
    fun ciz(canvas: Canvas, paint: Paint) {
        paint.color = color   // Konfetinin rengi uygulanır
        paint.alpha = alpha   // Anlık saydamlık uygulanır

        val genislikEtkisi = boyut * sin(aci)
        // Sinüs ile genişlik dalgalandırılır → konfeti dönermiş hissi

        canvas.drawRect(
            x - genislikEtkisi / 2f,  // Sol kenar
            y,                         // Üst kenar
            x + genislikEtkisi / 2f,  // Sağ kenar
            y + boyut,                 // Alt kenar
            paint
        )

        paint.alpha = 255
        // Paint'in alpha değeri sıfırlanır; başka çizimleri etkilemez
    }
}
