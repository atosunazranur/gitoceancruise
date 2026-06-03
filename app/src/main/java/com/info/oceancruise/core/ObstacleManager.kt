


package com.info.oceancruise.core
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import com.info.oceancruise.data.PowerUpType
import com.info.oceancruise.entities.Obstacle
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.utils.BitmapScaler
import com.info.oceancruise.utils.CollisionFlare
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Engel yerleştirme, güncelleme ve çarpışma mantığını yönetir.
 */
class ObstacleManager(
    private val context: Context,
    private val durum: GameState,
    private val dunyaW: Float,
    private val dunyaH: Float
) {
    var engelBmp: Bitmap? = null
    var engelBmpListesi: List<Bitmap> = emptyList()

    fun bmpleriniYukle(resIdleri: List<Int>) {
        engelBmpListesi = resIdleri.map { resId ->
            BitmapScaler.dpIleOlcekle(
                context, BitmapFactory.decodeResource(context.resources, resId), 70
            )
        }
        engelBmp = engelBmpListesi.firstOrNull()
    }

    fun biyomGuncelle(resIdleri: List<Int>) {
        bmpleriniYukle(resIdleri)
        durum.engeller.forEach { it.gorseliGuncelle(engelBmpListesi.random()) }
    }

    fun carpismayiKontrolEt(
        karakterOlcek: Float,
        upgradeHasarAzaltma: Float,
        onHasar: () -> Unit
    ) {
        val karakter = durum.karakter ?: return
        durum.engeller.forEach { engel ->
            if (RectF.intersects(karakter.rect, engel.rect) &&
                !karakter.isInvincible &&
                !durum.bonusModu &&
                !durum.gucUpAktifMi(PowerUpType.HAYALET) &&
                !durum.gucUpAktifMi(PowerUpType.BUZ) &&
                !karakter.savruluyor
            ) {
                karakter.geriIt(engel.x, engel.y)
                onHasar()
                durum.carpismaParlama.add(
                    CollisionFlare(
                        karakter.worldX - durum.camX,
                        karakter.worldY - durum.camY,
                        CollisionFlare.Tip.NORMAL
                    )
                )
                durum.sarsintiHedefSiddeti = 18f
                durum.sarsintiZamanlayici  = System.currentTimeMillis() + 350L
                durum.seriBalikSayisi = 0
            }
        }
    }

    fun cakismaSizEkle() {
        val bmp = engelBmp ?: return
        val minMesafe = (bmp.width.coerceAtLeast(bmp.height)) * 1.5f
        val karakterMesafeGuvenlik = 500f

        var sonX = Random.nextFloat() * (dunyaW - 200)
        var sonY = Random.nextFloat() * (dunyaH - 200)

        repeat(30) {
            val adayX = Random.nextFloat() * (dunyaW - 200f)
            val adayY = Random.nextFloat() * (dunyaH - 200f)

            val merkezeMesafe = hypot(
                (adayX - dunyaW / 2f).toDouble(),
                (adayY - dunyaH / 2f).toDouble()
            ).toFloat()
            if (merkezeMesafe < karakterMesafeGuvenlik) return@repeat

            val cakismaVar = durum.engeller.any {
                hypot((adayX - it.x).toDouble(), (adayY - it.y).toDouble()).toFloat() < minMesafe
            }

            if (!cakismaVar) {
                durum.engeller.add(Obstacle(engelBmpListesi.random(), adayX, adayY))
                return
            }
            sonX = adayX; sonY = adayY
        }
        durum.engeller.add(Obstacle(engelBmpListesi.random(), sonX, sonY))
    }
}
