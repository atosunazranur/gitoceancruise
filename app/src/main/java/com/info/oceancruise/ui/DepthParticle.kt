package com.info.oceancruise.ui

import kotlin.math.sin
import kotlin.random.Random

/**
 * Derinlik efekti için arka planda yükselen küçük parçacık.
 *
 * AYRI DOSYADA TANIMLANMA NEDENİ:
 *   HudCizici ve EventCizici'nin her ikisi de bu sınıfı kullanabilir.
 *   Tek bir dosyada tanımlanarak "duplicate class" hatası önlenir.
 *   Sadece bu dosyayı import eden sınıflar kullanabilir.
 */
class DepthParticle(ekranW: Int, ekranH: Int) {
    var x: Float = Random.nextFloat() * ekranW
    var y: Float = Random.nextFloat() * ekranH

    private val vy: Float  = -(0.2f + Random.nextFloat() * 0.5f)
    private val vx: Float  = (Random.nextFloat() - 0.5f) * 0.3f

    val boyut: Float   = 1.5f + Random.nextFloat() * 3.5f
    val buyuk: Boolean = Random.nextFloat() < 0.15f

    val r: Int = (80  + Random.nextInt(60))
    val g: Int = (150 + Random.nextInt(80))
    val b: Int = (200 + Random.nextInt(55))

    private val temelAlfa: Int = 20 + Random.nextInt(40)
    var alfa: Int = temelAlfa

    private var sinOfseti: Float = Random.nextFloat() * (Math.PI * 2).toFloat()

    fun guncelle(ekranW: Int, ekranH: Int, zamanOfseti: Float) {
        sinOfseti += 0.02f
        x    += vx + sin(sinOfseti.toDouble()).toFloat() * 0.4f
        y    += vy
        alfa  = (temelAlfa + (sin(zamanOfseti.toDouble() + sinOfseti) * 10).toInt())
            .coerceIn(8, 70)

        if (y < -20f)          { y = ekranH + 10f; x = Random.nextFloat() * ekranW }
        if (x < -10f)            x = ekranW.toFloat()
        if (x > ekranW + 10f)    x = 0f
    }
}
