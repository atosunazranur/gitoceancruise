package com.info.oceancruise.core
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import com.info.oceancruise.data.PowerUpType
import com.info.oceancruise.entities.Fish
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.utils.FishParticle
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Balık spawn, güncelleme ve yeme mantığını yönetir.
 * OyunMekanigiYoneticisi'nden ayrıştırılmıştır.
 */
class FishManager(
    private val context: Context,
    private val durum: GameState,
    private val ekranW: Int,
    private val ekranH: Int,
    private val dunyaW: Float,
    private val dunyaH: Float
) {
    // Dışarıdan set edilir (OyunMekanigiYoneticisi tarafından)
    lateinit var normalBalikBmp: Bitmap
    lateinit var ozelBalikBmp: Bitmap
    lateinit var balikBmpListesi: List<Bitmap>
    val bmpResIdHaritasi = mutableMapOf<Bitmap, Int>()

    val solaBakanDrawableIdleri = setOf(
        com.info.oceancruise.R.drawable.smallbalik,
        com.info.oceancruise.R.drawable.dikebaligi,
        com.info.oceancruise.R.drawable.pembebalik
    )

    // ── Balık spawn ───────────────────────────────────────────────────────
    fun spawnGerekiyorsa() {
        if (durum.baliklar.size >= 100) return
        val ozelMi = Random.nextInt(100) < 40
        val secBmp = if (ozelMi) ozelBalikBmp else balikBmpListesi.random()
        val yeniBalik = Fish(
            bmp                 = secBmp,
            isSpecial           = ozelMi,
            orijinalSolaBakiyor = solaBakanDrawableIdleri.contains(bmpResIdHaritasi[secBmp])
        ).also {
            if (Random.nextInt(100) < 40) it.isRare = true
            it.kameraDisindaCanlandir(
                durum.camX, durum.camY,
                ekranW.toFloat(), ekranH.toFloat(),
                dunyaW, dunyaH
            )
        }
        durum.baliklar.add(yeniBalik)
    }

    // ── Balık güncelleme ──────────────────────────────────────────────────
    fun guncelle(
        buzAktif: Boolean,
        karakterOlcek: Float,
        zorluKCarpan: Float,
        onBalikYendi: (Fish) -> Unit
    ) {
        val karakter = durum.karakter ?: return
        val iter = durum.baliklar.iterator()

        while (iter.hasNext()) {
            val balik = iter.next()

            if (!buzAktif) {
                balik.guncelle(
                    karakter.worldX, karakter.worldY,
                    dunyaW, dunyaH, 0.6f,
                    karakterOlcek,
                    miknatisAktif = durum.gucUpAktifMi(PowerUpType.MIKNATIZ)
                )
            }

            if (RectF.intersects(karakter.rect, balik.rect)) {
                efektOlustur(balik)
                onBalikYendi(balik)
                yenidenKonumlandir(balik)
            }
        }
    }

    private fun efektOlustur(balik: Fish) {
        val renk = when {
            balik.isRare    -> Color.parseColor("#FFD700")
            balik.isSpecial -> Color.parseColor("#00EEFF")
            else            -> Color.parseColor("#AADDFF")
        }
        repeat(if (balik.isRare) 12 else 7) {
            durum.balikPartikuller.add(FishParticle(balik.worldX, balik.worldY, renk))
        }
    }

    fun yenidenKonumlandir(balik: Fish) {
        val sOzel   = Random.nextInt(100) < 40
        val yeniBmp = if (sOzel) ozelBalikBmp else balikBmpListesi.random()
        balik.bmp                 = yeniBmp
        balik.isSpecial           = sOzel
        balik.isRare              = Random.nextInt(100) < 5
        balik.orijinalSolaBakiyor = solaBakanDrawableIdleri.contains(bmpResIdHaritasi[yeniBmp])

        // DÜZELTME: önce balığı karakterden uzağa fırlat,
        // sonra kamera dışına konumlandir
        balik.worldX = -9999f  // ← karakterin rect'inden kesinlikle uzak
        balik.worldY = -9999f

        balik.kameraDisindaCanlandir(
            durum.camX, durum.camY,
            ekranW.toFloat(), ekranH.toFloat(),
            dunyaW, dunyaH
        )
        val sol = balik.worldX - (balik.bmp.width / 2)
        val ust = balik.worldY - (balik.bmp.height / 2)
        balik.rect.set(
            sol,
            ust,
            sol + balik.bmp.width,
            ust + balik.bmp.height
        )
    }

    // ── Mıknatız etkisi ───────────────────────────────────────────────────
    fun miknatizUygula() {
        val karakter = durum.karakter ?: return
        val cekimMesafesi = 900f
        durum.baliklar.forEach { balik ->
            val dx = karakter.worldX - balik.worldX
            val dy = karakter.worldY - balik.worldY
            val mesafe = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (mesafe < cekimMesafesi && mesafe > 1f) {
                val kuvvet = (1f - mesafe / cekimMesafesi) * 12f
                balik.worldX += (dx / mesafe) * kuvvet
                balik.worldY += (dy / mesafe) * kuvvet
            }
        }
    }

    // ── Başlangıç grubu ───────────────────────────────────────────────────
    fun baslangicGrubunuOlustur() {
        repeat(5) {
            val grupX = Random.nextFloat() * (dunyaW - 600) + 300
            val grupY = Random.nextFloat() * (dunyaH - 600) + 300
            repeat(10) {
                val idx    = Random.nextInt(balikBmpListesi.size)
                val secBmp = balikBmpListesi[idx]
                val balik  = Fish(
                    bmp                 = secBmp,
                    isSpecial           = idx == 1,
                    orijinalSolaBakiyor = solaBakanDrawableIdleri.contains(bmpResIdHaritasi[secBmp])
                )
                balik.worldX = grupX + Random.nextInt(-200, 200)
                balik.worldY = grupY + Random.nextInt(-200, 200)
                durum.baliklar.add(balik)
            }
        }
    }
}