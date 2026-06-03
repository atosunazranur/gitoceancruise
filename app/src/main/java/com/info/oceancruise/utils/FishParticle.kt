package com.info.oceancruise.utils

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Balık yendiğinde ortaya çıkan küçük parlak parçacık.
 *
 * Her parçacık:
 *   • Balığın dünya konumundan rastgele yönde fırlatılır
 *   • Yerçekimiyle yavaşça aşağı çekilir
 *   • Alpha giderek azalır → kaybolur
 *   • Boyut küçülür (scale-down animasyonu)
 *
 * Kullanım (OyunMekanigiYoneticisi içinde, balık yenince):
 *   repeat(7) {
 *       durum.balikPartikuller.add(FishParticle(balik.worldX, balik.worldY, renk))
 *   }
 */
class FishParticle(
    private var x: Float,
    private var y: Float,
    private val renk: Int
) {
    private val aci: Float = Random.nextFloat() * (Math.PI * 2).toFloat()
    private val hiz: Float = Random.nextFloat() * 6f + 3f

    private var vx: Float = cos(aci.toDouble()).toFloat() * hiz
    private var vy: Float = sin(aci.toDouble()).toFloat() * hiz

    private val yerCekimi = 0.25f
    private var boyut = Random.nextFloat() * 12f + 6f

    var alpha = 255
    var bitti = false

    private val paint = Paint().apply { isAntiAlias = true }

    fun guncelle() {
        vx *= 0.92f
        vy += yerCekimi
        x += vx
        y += vy
        boyut *= 0.94f
        alpha -= 12
        if (alpha <= 0 || boyut < 1f) bitti = true
    }

    fun ciz(canvas: Canvas) {
        if (bitti) return

        paint.shader = RadialGradient(
            x, y, boyut,
            intArrayOf(
                Color.argb(alpha, 255, 255, 255),
                Color.argb((alpha * 0.7f).toInt(),
                    Color.red(renk), Color.green(renk), Color.blue(renk)),
                Color.argb(0,
                    Color.red(renk), Color.green(renk), Color.blue(renk))
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, boyut, paint)
        paint.shader = null
    }
}
