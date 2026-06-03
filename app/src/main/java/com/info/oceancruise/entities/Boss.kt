package com.info.oceancruise.entities

// ════════════════════════════════════════════════════════════════════════
// DONMA DÜZELTMESİ — Boss.Mermi.ciz()
//
//  SORUN:
//    Her çizim karesinde (60fps = saniyede 60 kez) yeni BlurMaskFilter
//    nesneleri oluşturuluyordu:
//      paint.maskFilter = BlurMaskFilter(boyut * 2.2f, ...)
//    Bu hem GC baskısı hem de ciddi donma (Davey! 1015ms) nedenidir.
//    Logcat'teki "Suspending all threads took: 12.863ms" bu yüzden.
//
//  DÜZELTME:
//    BlurMaskFilter'lar Mermi'nin init{} bloğunda bir kez oluşturulur,
//    field olarak saklanır, ciz() sadece mevcut referansı kullanır.
//    Aynı düzeltme BlurMaskFilter kullanan diğer Paint'ler için de uygulandı.
//
//  DEĞİŞMEYEN KISIMLAR:
//    Tüm oyun mantığı, hareket, çarpışma, saldırı sistemi aynıdır.
// ════════════════════════════════════════════════════════════════════════

import android.graphics.*
import com.info.oceancruise.entities.PetFish
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.atan2
import kotlin.math.cos

class Boss {

    var x = -2000f
    var y = -2000f
    var vx = 0f
    var vy = 0f

    private var rotation = 0f

    var hp = 100f
    val maxHp = 100f
    var aktif = false

    var saldiriSuresi = 1500L
    var sonSaldiriZamani = 0L

    private var bmpSol: Bitmap? = null
    private var bmpSag: Bitmap? = null

    val hitbox = RectF()

    private val paint = Paint().apply { isAntiAlias = true }

    val mermiler = mutableListOf<Mermi>()
    private var sonMermiZamani = 0L
    private var sonSalyoZamani = 0L

    var mermiAtmaAraligi = 2200L
    var mermiHizi = 8f
    var rol = "takipci"
    var uzaktanSaldiriAktif = false
    private val uzaktanSaldiriMesafesi = 700f

    var separationVx = 0f
    var separationVy = 0f

    var ofkeliMod = false

    private val ofkeHizCarpani     = 1.40f
    private val salyoAraligi       = 700L
    private val salyoMermiSayisi   = 5
    private val salyoYelpazeDerece = 60f

    private var mermiOlcek: Float = 1f

    fun baslaKonumlu(
        baslangicX: Float,
        baslangicY: Float,
        bossResId: Int,
        resources: android.content.res.Resources,
        ekranYukseklik: Int = 1080
    ) {
        aktif = true
        hp = maxHp
        sonSaldiriZamani = 0L
        sonMermiZamani   = 0L
        sonSalyoZamani   = 0L
        ofkeliMod        = false
        mermiler.clear()
        separationVx = 0f
        separationVy = 0f

        mermiOlcek = ekranYukseklik / 1080f

        val orijinal = android.graphics.BitmapFactory.decodeResource(resources, bossResId)
        val hedefH   = 300
        val oran     = orijinal.width.toFloat() / orijinal.height.toFloat()
        bmpSol = Bitmap.createScaledBitmap(orijinal, (hedefH * oran).toInt(), hedefH, true)
        val matris = Matrix().apply { postScale(-1f, 1f) }
        bmpSag = Bitmap.createBitmap(bmpSol!!, 0, 0, bmpSol!!.width, bmpSol!!.height, matris, true)

        x  = baslangicX
        y  = baslangicY
        vx = 0f
        vy = 0f
    }

    fun guncelle(
        oyuncuX: Float,
        oyuncuY: Float,
        oyuncuVx: Float,
        oyuncuVy: Float,
        zorluKCarpan: Float,
        oyuncuLevel: Int,
        oyuncuRect: RectF,
        petBalikRect: RectF? = null
    ): BossGuncellemeSonucu {
        if (!aktif) return BossGuncellemeSonucu()

        val hedefX: Float
        val hedefY: Float
        when (rol) {
            "onleyici" -> {
                hedefX = oyuncuX + oyuncuVx * 55f
                hedefY = oyuncuY + oyuncuVy * 55f
            }
            else -> {
                hedefX = oyuncuX
                hedefY = oyuncuY
            }
        }

        val dx     = hedefX - x
        val dy     = hedefY - y
        val mesafe = hypot(dx.toDouble(), dy.toDouble()).toFloat()

        if (mesafe > 0) {
            val temelHiz = when (rol) {
                "onleyici" -> 7.1f * zorluKCarpan
                else       -> 6.4f * zorluKCarpan
            } * (if (ofkeliMod) ofkeHizCarpani else 1f)

            vx = (dx / mesafe) * temelHiz + separationVx
            vy = (dy / mesafe) * temelHiz + separationVy
            x += vx
            y += vy

            val simdi        = System.currentTimeMillis()
            val oyuncuMesafe = hypot((oyuncuX - x).toDouble(), (oyuncuY - y).toDouble()).toFloat()

            if (ofkeliMod) {
                if (simdi - sonSalyoZamani > salyoAraligi) {
                    sonSalyoZamani = simdi
                    mermiSalyosuAt(oyuncuX, oyuncuY, oyuncuVx, oyuncuVy, zorluKCarpan)
                }
            } else if (uzaktanSaldiriAktif && oyuncuMesafe < uzaktanSaldiriMesafesi) {
                if (simdi - sonMermiZamani > mermiAtmaAraligi) {
                    sonMermiZamani = simdi
                    mermiAt(oyuncuX, oyuncuY, oyuncuVx, oyuncuVy, zorluKCarpan)
                }
            }

            val hedefAci = Math.toDegrees(
                atan2((oyuncuY - y).toDouble(), (oyuncuX - x).toDouble())
            ).toFloat()
            var fark = hedefAci - rotation
            while (fark > 180f)  fark -= 360f
            while (fark < -180f) fark += 360f
            rotation += fark * 0.12f
        }

        var mermiCarpti        = false
        var petBlokGerceklesti = false

        val iter = mermiler.iterator()
        while (iter.hasNext()) {
            val m = iter.next()
            m.guncelle()
            when {
                m.ekranDisi -> iter.remove()

                petBalikRect != null &&
                        m.hitbox.intersects(
                            petBalikRect.left, petBalikRect.top,
                            petBalikRect.right, petBalikRect.bottom
                        ) && Math.random() < PetFish.BLOK_IHTIMALI -> {
                    iter.remove()
                    petBlokGerceklesti = true
                }

                RectF.intersects(m.hitbox, oyuncuRect) -> {
                    iter.remove()
                    mermiCarpti = true
                }
            }
        }

        val pad = 80f
        val bW  = (bmpSol?.width  ?: 100).toFloat()
        val bH  = (bmpSol?.height ?: 100).toFloat()
        hitbox.set(x + pad, y + pad, x + bW - pad, y + bH - pad)

        return BossGuncellemeSonucu(
            mermiCarpti        = mermiCarpti,
            petBlokGerceklesti = petBlokGerceklesti
        )
    }

    private fun mermiAt(
        oyuncuX: Float, oyuncuY: Float,
        oyuncuVx: Float, oyuncuVy: Float,
        zorluKCarpan: Float
    ) {
        val cx  = x + (bmpSol?.width  ?: 0) / 2f
        val cy  = y + (bmpSol?.height ?: 0) / 2f
        val hiz = mermiHizi * zorluKCarpan.coerceAtMost(1.4f)

        val ilkM = hypot((oyuncuX - cx).toDouble(), (oyuncuY - cy).toDouble()).toFloat()
        if (ilkM <= 0f) return

        val sure = ilkM / hiz
        val k    = if (rol == "onleyici") 0.85f else 0.5f
        val tx   = oyuncuX + oyuncuVx * sure * k
        val ty   = oyuncuY + oyuncuVy * sure * k

        val dx = tx - cx; val dy = ty - cy
        val m  = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (m <= 0f) return

        mermiler.add(Mermi(cx, cy, (dx / m) * hiz, (dy / m) * hiz, ozkeli = false, olcek = mermiOlcek))
    }

    private fun mermiSalyosuAt(
        oyuncuX: Float, oyuncuY: Float,
        oyuncuVx: Float, oyuncuVy: Float,
        zorluKCarpan: Float
    ) {
        val cx = x + (bmpSol?.width  ?: 0) / 2f
        val cy = y + (bmpSol?.height ?: 0) / 2f

        val merkezAci = atan2(
            (oyuncuY - cy).toDouble(), (oyuncuX - cx).toDouble()
        ).toFloat()

        val hiz      = mermiHizi * zorluKCarpan.coerceAtMost(1.4f) * 1.20f
        val adim     = if (salyoMermiSayisi > 1) salyoYelpazeDerece / (salyoMermiSayisi - 1) else 0f
        val baslangic = -salyoYelpazeDerece / 2f

        for (i in 0 until salyoMermiSayisi) {
            val sapmaDerece = baslangic + i * adim
            val sapmaRad    = Math.toRadians(sapmaDerece.toDouble()).toFloat()
            val mermiAci    = merkezAci + sapmaRad

            mermiler.add(
                Mermi(
                    cx, cy,
                    cos(mermiAci.toDouble()).toFloat() * hiz,
                    sin(mermiAci.toDouble()).toFloat() * hiz,
                    ozkeli = true,
                    olcek  = mermiOlcek
                )
            )
        }
    }

    fun hasarAl(miktar: Float): Boolean {
        hp = (hp - miktar).coerceAtLeast(0f); return hp <= 0f
    }
    fun canKazan(miktar: Float) { hp = (hp + miktar).coerceAtMost(maxHp) }

    fun bitir() {
        aktif = false; ofkeliMod = false
        x = -2000f; y = -2000f; hp = 0f
        mermiler.clear()
    }

    fun ciz(canvas: Canvas, camX: Float, camY: Float, disPaint: Paint) {
        if (!aktif) return

        mermiler.forEach { it.ciz(canvas) }

        bmpSol?.let { bmp ->
            canvas.save()
            canvas.translate(x + bmp.width / 2f, y + bmp.height / 2f)

            val normAci    = (rotation + 360f) % 360f
            val sagaBakiyor = normAci < 90f || normAci > 270f
            if (sagaBakiyor) {
                canvas.scale(-1f, 1f); canvas.rotate(-rotation)
            } else {
                canvas.rotate(rotation - (if (rotation > 0) 180f else -180f))
            }

            if (ofkeliMod) {
                val ofkePaint = Paint(disPaint).apply {
                    colorFilter = PorterDuffColorFilter(
                        Color.argb(150, 255, 20, 0), PorterDuff.Mode.SRC_ATOP
                    )
                }
                canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, ofkePaint)
            } else {
                canvas.drawBitmap(bmp, -bmp.width / 2f, -bmp.height / 2f, disPaint)
            }
            canvas.restore()

            val barW = bmp.width.toFloat()
            val barX = x
            val barY = y - 55f

            paint.textAlign = Paint.Align.CENTER
            paint.typeface  = Typeface.DEFAULT_BOLD

            if (ofkeliMod) {
                val puls = (0.5f + 0.5f * sin(System.currentTimeMillis() / 140.0)).toFloat()
                paint.color    = Color.argb((255 * puls).toInt(), 255, 30, 0)
                paint.textSize = 28f * mermiOlcek
                canvas.drawText("🔥 ÖFKELİ! 🔥", barX + barW / 2f, barY - 18f, paint)
            } else {
                paint.color = when (rol) {
                    "onleyici" -> Color.parseColor("#FF6600")
                    else       -> Color.parseColor("#FF2222")
                }
                paint.textSize = 24f * mermiOlcek
                canvas.drawText(
                    if (rol == "onleyici") "" else "🎯 BOSS",
                    barX + barW / 2f, barY - 18f, paint
                )
            }

            paint.color    = Color.WHITE
            paint.textSize = 28f * mermiOlcek
            canvas.drawText("", barX + barW / 2f, barY - 48f, paint)
            paint.textAlign = Paint.Align.LEFT
            paint.typeface  = Typeface.DEFAULT

            paint.color = Color.DKGRAY
            canvas.drawRect(barX, barY, barX + barW, barY + 18f, paint)
            paint.color = when {
                hp / maxHp > 0.6f -> Color.parseColor("#2ECC71")
                hp / maxHp > 0.3f -> Color.YELLOW
                else              -> Color.RED
            }
            canvas.drawRect(barX, barY, barX + (hp / maxHp) * barW, barY + 18f, paint)
            paint.style       = Paint.Style.STROKE
            paint.color       = Color.WHITE
            paint.strokeWidth = 2f
            canvas.drawRect(barX, barY, barX + barW, barY + 18f, paint)
            paint.style = Paint.Style.FILL
        }
    }

    fun bmpSolAl() = bmpSol
    fun bmpSagAl() = bmpSag

    // ════════════════════════════════════════════════════════════════════
    // MERMİ — BlurMaskFilter PRE-ALLOCATED (DONMA DÜZELTMESİ)
    // ════════════════════════════════════════════════════════════════════

    inner class Mermi(
        var x: Float,
        var y: Float,
        val vx: Float,
        val vy: Float,
        val ozkeli: Boolean = false,
        private val olcek: Float = 1f
    ) {
        val hitbox    = RectF()
        var ekranDisi = false

        private val boyut = if (ozkeli) 22f * olcek else 18f * olcek

        private val t0 = System.currentTimeMillis()

        // ── DÜZELTME: Paint ve BlurMaskFilter her Mermi için bir kez init'te oluşturulur ──
        // Önceki kodda ciz() içinde her frame yeni BlurMaskFilter yaratılıyordu.
        // Bu hem GC baskısı hem de 1 saniyelik "Davey!" donmalarının kaynağıydı.
        private val mp = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }

        // Dış blur — boyut belli olduğunda init'te hesaplanır
        private val disBlurFilter  = BlurMaskFilter(boyut * 2.2f, BlurMaskFilter.Blur.NORMAL)
        private val ortaBlurFilter = BlurMaskFilter(boyut * 1.5f, BlurMaskFilter.Blur.NORMAL)

        fun guncelle() {
            x += vx; y += vy
            hitbox.set(x - boyut, y - boyut, x + boyut, y + boyut)
            if (x < -500f || x > 7000f || y < -500f || y > 5000f) ekranDisi = true
        }

        fun ciz(canvas: Canvas) {
            val t = ((System.currentTimeMillis() - t0) % 400L).toFloat() / 400f
            val p = (0.7f + 0.3f * sin(t * 2f * Math.PI.toFloat()))

            if (ozkeli) {
                mp.color      = Color.argb((150 * p).toInt(), 255, 0, 0)
                // DÜZELTME: yeni BlurMaskFilter() yerine önceden oluşturulan referans kullanılıyor
                mp.maskFilter = disBlurFilter
                canvas.drawCircle(x, y, boyut * 2f, mp)
                mp.maskFilter = null
                mp.color      = Color.argb(255, 255, (20 + 90 * p).toInt().coerceIn(0, 255), 0)
                canvas.drawCircle(x, y, boyut, mp)
                mp.color      = Color.argb(230, 255, 230, 0)
                canvas.drawCircle(x, y, boyut * 0.4f, mp)
            } else {
                mp.color      = Color.argb((120 * p).toInt(), 255, 100, 0)
                // DÜZELTME: aynı şekilde pre-alloc filter kullanılıyor
                mp.maskFilter = ortaBlurFilter
                canvas.drawCircle(x, y, boyut * 1.5f, mp)
                mp.maskFilter = null
                mp.color      = Color.argb(255, 255, (50 + 150 * p).toInt().coerceIn(0, 255), 0)
                canvas.drawCircle(x, y, boyut, mp)
                mp.color      = Color.argb(200, 255, 255, 200)
                canvas.drawCircle(x, y, boyut * 0.4f, mp)
            }
        }
    }
}

data class BossGuncellemeSonucu(
    val mermiCarpti: Boolean = false,
    val petBlokGerceklesti: Boolean = false
)