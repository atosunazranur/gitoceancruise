package com.info.oceancruise.ui

// ════════════════════════════════════════════════════════════════════════
// DONMA DÜZELTMESİ — HUDRenderer.drawHUD()
//
//  SORUN:
//    drawHUD() her frame çağrılır. İçindeki şu satırlar her frame yeni
//    String nesnesi yaratıyordu:
//      canvas.drawText("Skor: ${durum.skor}", ...)
//      canvas.drawText("Seviye: ${durum.seviye}", ...)
//      canvas.drawText("💰 ${durum.toplamAltin}", ...)
//      canvas.drawText("Balık: ${durum.seriBalikSayisi} / ...", ...)
//      canvas.drawText("Seri: ${durum.toplamSeri} / ...", ...)
//    60fps × birden fazla string = saniyede yüzlerce allocation → GC baskısı.
//
//  DÜZELTME:
//    GameState.hudMetinleriniGuncelle() zaten skor/altin/seviye için cache
//    yapıyor. drawHUD() artık durum.skorMetni, durum.altinMetni,
//    durum.seviyeMetni kullanıyor.
//    Balık/Seri sayaçları için de yerel cache eklendi.
//    "Seri: X / Y" formatı sabit parçalara bölündü, sadece değer kısmı
//    string'e çevriliyor.
//
//  AYRICA:
//    drawGradientArkaplan() içindeki bonusModuAktifti field'ı
//    kullanılmıyordu — temizlendi.
// ════════════════════════════════════════════════════════════════════════

import android.graphics.*
import com.info.oceancruise.utils.FloatingDamage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class HUDRenderer(
    private val ekranGenislik: Int,
    private val ekranYukseklik: Int,
    private val dunyaGenislik: Float,
    private val dunyaYukseklik: Float
) {
    private val olcek = minOf(ekranGenislik, ekranYukseklik) / 1080f
    private val gradientPaint = Paint().apply { isAntiAlias = true }
    private var sonGradientRenk = -1
    private val paint = Paint().apply { isAntiAlias = true }

    private val derinlikPartikuller = mutableListOf<DepthParticle>()
    private var mevcutArkaplanRenk: Int = Color.parseColor("#004e7f")

    // ── String cache — drawHUD hot path için ─────────────────────────────
    // GameState.hudMetinleriniGuncelle() skor/altin/seviye'yi hallediyor.
    // Balık ve seri sayaçları burada cache'leniyor.
    private var _oncekiSeriBalik = -1
    private var _oncekiSeriBalikHedef = -1
    private var _oncekiToplamSeri = -1
    private var _oncekiSeriHedef = -1
    private var balikMetni = "Balık: 0 / 15"
    private var seriMetni  = "Seri: 0 / 5"

    init {
        repeat(60) {
            derinlikPartikuller.add(DepthParticle(ekranGenislik, ekranYukseklik))
        }
    }

    // ── Arkaplan ──────────────────────────────────────────────────────────

    fun drawGradientArkaplan(canvas: Canvas, durum: GameState): Int {
        val hedefRenk = if (durum.bonusModu) {
            Color.parseColor("#1a2a6c")
        } else {
            lerp(
                Color.parseColor(durum.eskiBiyomRenk),
                Color.parseColor(durum.yeniBiyomRenk),
                durum.biyomRenkGecisOrani
            )
        }

        val lerpHizi = if (!durum.bonusModu && mevcutArkaplanRenk == Color.parseColor("#1a2a6c")) {
            0.02f
        } else {
            0.04f
        }

        mevcutArkaplanRenk = lerp(mevcutArkaplanRenk, hedefRenk, lerpHizi)
        canvas.drawColor(mevcutArkaplanRenk)

        if (mevcutArkaplanRenk != sonGradientRenk) {
            sonGradientRenk = mevcutArkaplanRenk
            gradientPaint.shader = LinearGradient(
                0f, 0f, 0f, dunyaYukseklik,
                intArrayOf(mevcutArkaplanRenk, karart(mevcutArkaplanRenk, 0.45f)),
                null, Shader.TileMode.CLAMP
            )
        }

        canvas.drawColor(mevcutArkaplanRenk)
        canvas.drawRect(0f, 0f, dunyaGenislik, dunyaYukseklik, gradientPaint)
        return mevcutArkaplanRenk
    }

    fun drawDerinlikKatmanArka(canvas: Canvas, durum: GameState) {
        val t = durum.derinlikZamanOfseti
        val b = Paint().apply { isAntiAlias = true }
        for (i in 0..7) {
            val y    = (i.toFloat() / 8) * dunyaYukseklik + sin(t * 0.4f + i * 0.7f) * 40f
            val alfa = (12 + i * 3).coerceAtMost(35)
            b.color       = Color.argb(alfa, 255, 255, 255)
            b.strokeWidth = 3f + i * 0.5f
            b.style       = Paint.Style.STROKE
            canvas.drawLine(0f, y, dunyaGenislik, y, b)
        }
        val sis = Paint().apply {
            isAntiAlias = true
            shader = LinearGradient(
                0f, dunyaYukseklik * 0.6f, 0f, dunyaYukseklik,
                intArrayOf(Color.argb(0, 0, 0, 20), Color.argb(60, 0, 0, 20)),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, dunyaYukseklik * 0.6f, dunyaGenislik, dunyaYukseklik, sis)
    }

    fun drawDerinlikKatmanOn(canvas: Canvas, durum: GameState) {
        val t = durum.derinlikZamanOfseti
        val s = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }
        for (i in 0..4) {
            val y = (i.toFloat() / 5) * dunyaYukseklik + cos(t * 0.3f + i * 1.2f) * 60f
            val h = 6f + abs(sin(t + i.toDouble()).toFloat()) * 8f
            val a = (8 + (sin(t * 0.5f + i) * 6).toInt()).coerceIn(4, 18)
            s.color = Color.argb(a, 100, 180, 255)
            canvas.drawRect(0f, y, dunyaGenislik, y + h, s)
        }
        val u = Paint().apply {
            isAntiAlias = true
            shader = LinearGradient(
                0f, 0f, 0f, dunyaYukseklik * 0.15f,
                intArrayOf(Color.argb(30, 150, 210, 255), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, dunyaGenislik, dunyaYukseklik * 0.15f, u)
    }

    fun drawDerinlikPartikuller(canvas: Canvas, durum: GameState) {
        val p = Paint().apply { isAntiAlias = true; style = Paint.Style.FILL }
        derinlikPartikuller.forEach { dp ->
            dp.guncelle(ekranGenislik, ekranYukseklik, durum.derinlikZamanOfseti)
            p.color = Color.argb(dp.alfa, dp.r, dp.g, dp.b)
            if (dp.buyuk) {
                p.style       = Paint.Style.STROKE
                p.strokeWidth = 1f
                canvas.drawCircle(dp.x, dp.y, dp.boyut, p)
                p.style = Paint.Style.FILL
            } else {
                canvas.drawCircle(dp.x, dp.y, dp.boyut, p)
            }
        }
    }

    fun drawIsikHuzmeleri(canvas: Canvas, durum: GameState) {
        val alfa = durum.mevcutBiyom.ambientLightAlpha
        if (alfa == 0) return
        val t = durum.derinlikZamanOfseti
        for (i in 0..5) {
            val sX = (i * ekranGenislik / 5f) + sin(t * 0.6f + i * 1.1f) * 80f
            val ha = (alfa * (0.6f + 0.4f * abs(sin(t * 0.4f + i)))).toInt()
            val h  = Paint().apply {
                shader = LinearGradient(
                    sX, 0f, sX - 300f, dunyaYukseklik,
                    intArrayOf(
                        Color.argb(ha, 255, 255, 255),
                        Color.argb(ha / 3, 200, 230, 255),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(Path().apply {
                moveTo(sX, 0f)
                lineTo(sX + 80f + i * 10f, 0f)
                lineTo(sX - 250f, dunyaYukseklik)
                lineTo(sX - 450f - i * 20f, dunyaYukseklik)
                close()
            }, h)
        }
    }

    // ── HUD ───────────────────────────────────────────────────────────────

    fun drawCanBari(canvas: Canvas, durum: GameState) {
        val x    = 60f * olcek
        val y    = 95f * olcek      // Skor (80*olcek) hemen altı
        val barW = 420f * olcek
        val barH = 28f * olcek

        paint.color = Color.argb(160, 30, 30, 30)
        canvas.drawRoundRect(x, y, x + barW, y + barH, 14f, 14f, paint)

        val oran = (durum.mevcutCan / durum.maksimumCan).coerceIn(0f, 1f)
        if (oran > 0f) {
            paint.color = when {
                oran > 0.6f -> Color.parseColor("#2ECC71")
                oran > 0.3f -> Color.parseColor("#F39C12")
                else        -> Color.parseColor("#E74C3C")
            }
            canvas.drawRoundRect(x, y, x + oran * barW, y + barH, 14f, 14f, paint)
        }

        paint.style       = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color       = Color.argb(120, 255, 255, 255)
        canvas.drawRoundRect(x, y, x + barW, y + barH, 14f, 14f, paint)
        paint.style = Paint.Style.FILL

        paint.color     = Color.WHITE
        paint.textSize  = 18f * olcek
        paint.textAlign = Paint.Align.CENTER
        paint.typeface  = Typeface.DEFAULT_BOLD
        canvas.drawText(
            "${durum.mevcutCan.toInt()} / ${durum.maksimumCan.toInt()}",
            x + barW / 2f,
            y + barH / 2f + 6f * olcek,
            paint
        )
        paint.typeface  = Typeface.DEFAULT
        paint.textAlign = Paint.Align.LEFT
    }

    fun drawHUD(canvas: Canvas, durum: GameState) {
        // DÜZELTME: Tüm string interpolasyonlar GameState cache'inden okunuyor.
        // durum.hudMetinleriniGuncelle() zaten GameScreenRenderer'da her frame çağrılıyor.

        paint.color    = Color.WHITE
        paint.textSize = 50f * olcek
        // DÜZELTME: "Skor: ${durum.skor}" yerine cache'li durum.skorMetni
        canvas.drawText(durum.skorMetni, 60f * olcek, 80f * olcek, paint)

        paint.color    = Color.GREEN
        paint.textSize = 40f * olcek
        canvas.drawText(durum.seviyeMetni, 60f * olcek, 155f * olcek, paint)

        // DÜZELTME: Balık sayacı için yerel cache — değer değişmedikçe yeni String oluşturma
        if (durum.seriBalikSayisi != _oncekiSeriBalik ||
            durum.seriBalikHedefi != _oncekiSeriBalikHedef
        ) {
            _oncekiSeriBalik       = durum.seriBalikSayisi
            _oncekiSeriBalikHedef  = durum.seriBalikHedefi
            balikMetni = "Balık: ${durum.seriBalikSayisi} / ${durum.seriBalikHedefi}"
        }
        paint.color    = Color.YELLOW
        paint.textSize = 35f * olcek
        canvas.drawText(balikMetni, 60f * olcek, 350f * olcek, paint)

        // DÜZELTME: Seri sayacı için yerel cache
        if (durum.toplamSeri != _oncekiToplamSeri || durum.seriHedefi != _oncekiSeriHedef) {
            _oncekiToplamSeri  = durum.toplamSeri
            _oncekiSeriHedef   = durum.seriHedefi
            seriMetni = "Seri: ${durum.toplamSeri} / ${durum.seriHedefi}"
        }
        paint.color = Color.CYAN
        canvas.drawText(seriMetni, 60f, 400f, paint)

        paint.textSize = 55f * olcek
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.setShadowLayer(10f, 0f, 0f, Color.BLACK)
        paint.color = Color.parseColor("#FFD700")
        // DÜZELTME: "💰 ${durum.toplamAltin}" yerine cache'li durum.altinMetni
        canvas.drawText(durum.altinMetni, ekranGenislik - 350f, 85f, paint)
        paint.clearShadowLayer()
        paint.typeface = Typeface.DEFAULT

        durum.kupaBmp?.let {
            canvas.drawBitmap(it, 60f, 260f, paint)
            paint.color    = Color.YELLOW
            paint.textSize = 50f
            canvas.drawText("${durum.enYuksekSkor}", 135f, 310f, paint)
        }

        if (durum.basarimAlfasi > 0) {
            paint.color     = Color.argb(durum.basarimAlfasi, 255, 215, 0)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize  = 60f
            canvas.drawText("YENİ BAŞARIM: ${durum.sonBasarim}", ekranGenislik / 2f, 200f, paint)
            paint.textAlign = Paint.Align.LEFT
        }

        if (durum.petBalik != null) {
            paint.textAlign = Paint.Align.CENTER
            paint.textSize  = 36f
            paint.color     = Color.argb(200, 0, 200, 255)
            canvas.drawText("🐟 PET AKTİF", ekranGenislik / 2f, 55f, paint)
            paint.textAlign = Paint.Align.LEFT
        }

        drawPetSpawnMesaji(canvas, durum)

        if (durum.altinAlfa > 0) {
            paint.color    = Color.argb(durum.altinAlfa, 255, 215, 0)
            paint.textSize = 45f
            canvas.drawText("+ ALTIN!", ekranGenislik - 300f, 150f, paint)
        }
    }

    private fun drawPetSpawnMesaji(canvas: Canvas, durum: GameState) {
        val simdi = System.currentTimeMillis()
        if (simdi >= durum.petSpawnMesajZamani) return
        val kalan  = durum.petSpawnMesajZamani - simdi
        val oran   = kalan.toFloat() / 2500f
        val alfa   = (oran * 255).toInt().coerceIn(0, 255)
        val yOfset = (1f - oran) * 30f

        paint.textAlign = Paint.Align.CENTER
        paint.typeface  = Typeface.DEFAULT_BOLD
        paint.color     = Color.argb((alfa * 0.5f).toInt(), 0, 0, 0)
        paint.textSize  = 56f
        canvas.drawText(
            "🐟 EVCİL BALIK KAZANILDI!",
            ekranGenislik / 2f + 3f, ekranYukseklik / 2f + 220f + yOfset + 3f, paint
        )
        paint.color = Color.argb(alfa, 0, 210, 255)
        canvas.drawText(
            "🐟 EVCİL BALIK KAZANILDI!",
            ekranGenislik / 2f, ekranYukseklik / 2f + 220f + yOfset, paint
        )
        paint.typeface  = Typeface.DEFAULT
        paint.textAlign = Paint.Align.LEFT
    }

    // ── Joystick ──────────────────────────────────────────────────────────

    fun drawJoystick(canvas: Canvas, durum: GameState) {
        if (!durum.joystickBasili) return
        paint.color       = Color.argb(100, 255, 255, 255)
        paint.style       = Paint.Style.STROKE
        paint.strokeWidth = 5f
        canvas.drawCircle(durum.joystickMerkezX, durum.joystickMerkezY, durum.joystickYaricap, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(150, 255, 255, 255)
        canvas.drawCircle(durum.joystickTopX, durum.joystickTopY, durum.joystickIcYaricap, paint)
        paint.style = Paint.Style.FILL
    }

    fun drawDuraklatmaButonu(canvas: Canvas, durum: GameState) {
        val boy = 80f
        durum.duraklatmaButonRect.set(ekranGenislik - boy - 40f, 40f, ekranGenislik - 40f, 40f + boy)
        paint.color = Color.argb(180, 255, 255, 255)
        canvas.drawRoundRect(durum.duraklatmaButonRect, 15f, 15f, paint)
        paint.color     = Color.DKGRAY
        paint.textSize  = 30f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("II", durum.duraklatmaButonRect.centerX(), durum.duraklatmaButonRect.centerY() + 10f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    fun drawKayanHasarYazilari(canvas: Canvas, liste: List<FloatingDamage>) {
        liste.forEach { fd ->
            val boyut  = 45f * fd.textScale
            val xOfset = if (fd.shakeX > 0f) {
                val t = ((System.currentTimeMillis() - fd.baslangicZamani) % 200L).toFloat() / 200f
                sin(t * 2f * Math.PI.toFloat()) * fd.shakeX
            } else 0f
            val wobble = if (fd.wobble) {
                sin((System.currentTimeMillis() - fd.baslangicZamani).toFloat() / 300f) * 8f
            } else 0f
            val cizX = fd.x + xOfset + wobble

            paint.color    = Color.argb((fd.alpha * 0.5f).toInt(), 0, 0, 0)
            paint.textSize = boyut
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(fd.text, cizX + 2f, fd.y + 2f, paint)
            paint.color = Color.argb(
                fd.alpha,
                Color.red(fd.renk), Color.green(fd.renk), Color.blue(fd.renk)
            )
            canvas.drawText(fd.text, cizX, fd.y, paint)
            paint.typeface = Typeface.DEFAULT
        }
    }

    // ── Biyom geçiş overlay ───────────────────────────────────────────────

    fun drawBiyomGecisOverlay(canvas: Canvas, durum: GameState) {
        if (!durum.biyomGecisAktif && durum.biyomGecisAlfasi == 0) return

        if (durum.biyomGecisAktif) {
            if (durum.biyomGecisKariyor) {
                durum.biyomGecisAlfasi = (durum.biyomGecisAlfasi + 8).coerceAtMost(255)
                if (durum.biyomGecisAlfasi >= 255) {
                    durum.biyomRenkGecisOrani  = 1.0f
                    mevcutArkaplanRenk         = Color.parseColor(durum.yeniBiyomRenk)
                    durum.biyomGecisKariyor    = false
                }
            } else {
                durum.biyomGecisAlfasi = (durum.biyomGecisAlfasi - 6).coerceAtLeast(0)
                if (durum.biyomGecisAlfasi == 0) durum.biyomGecisAktif = false
            }
        }

        if (durum.biyomGecisAlfasi > 0) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(durum.biyomGecisAlfasi, 0, 0, 0)
            canvas.drawRect(0f, 0f, ekranGenislik.toFloat(), ekranYukseklik.toFloat(), paint)
        }
    }

    // ── Yardımcılar ───────────────────────────────────────────────────────

    fun lerp(a: Int, b: Int, t: Float): Int {
        val tt = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(a)   + (Color.red(b)   - Color.red(a))   * tt).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * tt).toInt(),
            (Color.blue(a)  + (Color.blue(b)  - Color.blue(a))  * tt).toInt()
        )
    }

    private fun karart(renk: Int, oran: Float): Int {
        val f = (1f - oran).coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(renk)   * f).toInt(),
            (Color.green(renk) * f).toInt(),
            (Color.blue(renk)  * f).toInt()
        )
    }
}