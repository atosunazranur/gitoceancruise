package com.info.oceancruise.ui

// ════════════════════════════════════════════════════════════════════════
// DÜZELTMELER:
//  FIX-2 : turuncussBalikBmp artık drawOyun() içinde her kare
//           yüklenmiyor. init {} bloğunda bir kez yükleniyor ve
//           raw bitmap recycle() ile serbest bırakılıyor.
//  FIX-5 : HUD çiziminde skorMetni/altinMetni cache'i kullanılıyor
//           (string allocation hot path'ten kaldırıldı)
// ════════════════════════════════════════════════════════════════════════

import android.graphics.*
import com.info.oceancruise.R
import com.info.oceancruise.managers.SkillManager
import kotlin.random.Random

class GameScreenRenderer(
    private val ekranGenislik: Int,
    private val ekranYukseklik: Int,
    private val dunyaGenislik: Float,
    private val dunyaYukseklik: Float,
    private val resources: android.content.res.Resources
) {
    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val olcek = minOf(ekranGenislik, ekranYukseklik) / 1080f
    private val hud = HUDRenderer(ekranGenislik, ekranYukseklik, dunyaGenislik, dunyaYukseklik)

    // FIX-2: Bitmap bir kez yükle, raw'ı recycle et
    private val turuncussBalikBmp: Bitmap = run {
        val raw = BitmapFactory.decodeResource(resources, R.drawable.turuncuss)
        val scaled = Bitmap.createScaledBitmap(raw, 90, 90, true)
        raw.recycle()   // raw artık kullanılmıyor — GC baskısını azalt
        scaled
    }

    private lateinit var skillBarRenderer: SkillBarRenderer

    val paint = Paint().apply { isAntiAlias = true }

    // ════════════════════════════════════════════════════════════════════
    // ANA ÇİZİM
    // ════════════════════════════════════════════════════════════════════

    fun drawOyun(canvas: Canvas, durum: GameState, skillManager: SkillManager? = null) {
        // FIX-2: turuncussBalikBmp null kontrolüne gerek yok, init'te hazır

        // FIX-5: HUD cache güncelle (değer değişmediyse string alloc yok)
        durum.hudMetinleriniGuncelle()

        durum.gecisleriGuncelle()
        durum.derinlikZamanOfseti += 0.016f
        hud.drawGradientArkaplan(canvas, durum)

        // Sarsıntı + kamera
        canvas.save()
        if (durum.sarsintiSiddeti > 0f) {
            canvas.translate(
                (Random.nextFloat() - 0.5f) * 2f * durum.sarsintiSiddeti,
                (Random.nextFloat() - 0.5f) * 2f * durum.sarsintiSiddeti
            )
        }
        if (durum.bossTitresimSiddeti > 0f) {
            canvas.translate(
                (Random.nextFloat() - 0.5f) * durum.bossTitresimSiddeti,
                (Random.nextFloat() - 0.5f) * durum.bossTitresimSiddeti
            )
        }
        canvas.translate(-durum.camX, -durum.camY)

        // Dünya koordinatı çizimleri
        hud.drawDerinlikKatmanArka(canvas, durum)
        hud.drawIsikHuzmeleri(canvas, durum)
        durum.arkaplanBaliklari.forEach { it.ciz(canvas, 0f, 0f) }
        durum.engeller.forEach { it.ciz(canvas, paint, 0f, 0f) }
        durum.denizAnalari.forEach { it.ciz(canvas, 0f, 0f, paint) }
        durum.baliklar.forEach {
            it.ciz(canvas, paint, 0f, 0f, durum.karakter?.currentScale ?: 0.7f)
        }
        // FIX-1: bosslar CopyOnWriteArrayList — snapshot almaya gerek yok,
        // ama filter + forEach hâlâ güvenli
        durum.bosslar.forEach { boss -> if (boss.aktif) boss.ciz(canvas, durum.camX, durum.camY, paint) }
        durum.oyuncuMermileri.forEach { it.ciz(canvas, durum.camX, durum.camY) }
        durum.karakter?.ciz(canvas, paint, 0f, 0f)
        durum.petBalik?.ciz(canvas, 0f, 0f, paint)
        hud.drawDerinlikKatmanOn(canvas, durum)
        durum.balikPartikuller.forEach { it.ciz(canvas) }
        hud.drawKayanHasarYazilari(canvas, durum.kayanHasarlar)

        canvas.restore()

        // Ekran koordinatı çizimleri
        durum.carpismaParlama.forEach { it.ciz(canvas) }
        hud.drawDerinlikPartikuller(canvas, durum)

        if (!durum.duraklatildi && !durum.oyunBitti) hud.drawJoystick(canvas, durum)
        hud.drawDuraklatmaButonu(canvas, durum)
        if (durum.bonusModu) drawBonusYazisi(canvas)
        durum.konfetiler.forEach { it.ciz(canvas, paint) }
        hud.drawCanBari(canvas, durum)
        hud.drawHUD(canvas, durum)          // FIX-5: cache'li metinler kullanılıyor

        if (skillManager != null && !durum.duraklatildi && !durum.oyunBitti && !durum.soruGosteriliyor) {
            if (!::skillBarRenderer.isInitialized) skillBarRenderer = SkillBarRenderer(ekranGenislik, ekranYukseklik)
            skillBarRenderer.drawSkillBarlari(canvas, skillManager, durum)
        }

        drawBossZaferYazisi(canvas, durum)
        drawSeviyeAtlamaYazisi(canvas, durum)
        hud.drawBiyomGecisOverlay(canvas, durum)

        drawDuraklatmaMenusuYumusak(canvas, durum)
        drawSoruYumusak(canvas, durum)
        if (durum.odulGosteriliyor) drawOdul(canvas, durum)
        drawOyunBittiYumusak(canvas, durum)
    }

    // ── Bitmap temizleme ─────────────────────────────────────────────────
    // FIX-2: Renderer silindiğinde bitmap'i serbest bırak
    fun temizle() {
        if (!turuncussBalikBmp.isRecycled) turuncussBalikBmp.recycle()
    }

    // ════════════════════════════════════════════════════════════════════
    // GEÇİŞ YARDIMCISI
    // ════════════════════════════════════════════════════════════════════

    private fun icerikAlfa(tm: ScreenTransitionManager): Float =
        if (tm.hedefAlfa == 0) 0f
        else (tm.cizimAlfasi.toFloat() / tm.hedefAlfa.toFloat()).coerceIn(0f, 1f)

    // ════════════════════════════════════════════════════════════════════
    // DURAKLATMA
    // ════════════════════════════════════════════════════════════════════

    private fun drawDuraklatmaMenusuYumusak(canvas: Canvas, durum: GameState) {
        val tm = durum.duraklatGecisi
        if (tm.tamamenBitti && !durum.duraklatildi) return

        tm.cizArka(canvas, ekranGenislik, ekranYukseklik)

        val alfa = icerikAlfa(tm)
        if (alfa <= 0.02f) return

        canvas.save()
        tm.icerikAlphaUygula(canvas, ekranYukseklik)
        val layerPaint = Paint().apply { alpha = (alfa * 255).toInt() }
        canvas.saveLayer(0f, 0f, ekranGenislik.toFloat(), ekranYukseklik.toFloat(), layerPaint)
        drawDuraklatmaMenusuIcerik(canvas, durum)
        canvas.restore()
        canvas.restore()
    }

    fun drawDuraklatmaMenusu(canvas: Canvas, durum: GameState) =
        drawDuraklatmaMenusuYumusak(canvas, durum)

    private fun drawDuraklatmaMenusuIcerik(canvas: Canvas, durum: GameState) {
        val cx = ekranGenislik / 2f
        val cy = ekranYukseklik / 2f

        paint.textAlign = Paint.Align.CENTER
        paint.typeface  = Typeface.DEFAULT_BOLD

        paint.style       = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color       = Color.argb(160, 255, 215, 0)
        canvas.drawLine(cx - 370f, cy - 240f, cx + 370f, cy - 240f, paint)
        paint.style = Paint.Style.FILL

        paint.textSize = 88f*olcek
        paint.setShadowLayer(18f, 0f, 6f, Color.parseColor("#003366"))
        paint.color = Color.WHITE
        canvas.drawText("⏸  DURAKLAT", cx, cy - 145f, paint)
        paint.clearShadowLayer()

        val kartelaY = cy - 100f
        val kartelaH = 118f
        val kartelaW = ekranGenislik * 0.65f


        paint.color = Color.argb(130, 0, 35, 75)
        canvas.drawRoundRect(
            RectF(cx - kartelaW / 2, kartelaY, cx + kartelaW / 2, kartelaY + kartelaH),
            22f, 22f, paint
        )
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(90, 255, 215, 0)
        canvas.drawRoundRect(
            RectF(cx - kartelaW / 2, kartelaY, cx + kartelaW / 2, kartelaY + kartelaH),
            22f, 22f, paint
        )
        paint.style = Paint.Style.FILL

        data class PauseStat(val etiket: String, val deger: String, val renk: Int)
        val statlar = listOf(
            PauseStat("SKOR",   "${durum.skor}",          Color.WHITE),
            PauseStat("SEVİYE", "${durum.seviye}",         Color.parseColor("#00FF88")),
            PauseStat("ALTIN",  "💰 ${durum.toplamAltin}", Color.parseColor("#FFD700"))
        )
        val sutunAraligi = kartelaW / 3f
        statlar.forEachIndexed { i, stat ->
            val sx = cx - kartelaW / 2 + sutunAraligi * i + sutunAraligi / 2
            if (i > 0) {
                paint.style       = Paint.Style.STROKE
                paint.strokeWidth = 1.5f
                paint.color       = Color.argb(60, 255, 255, 255)
                canvas.drawLine(sx - sutunAraligi / 2, kartelaY + 15f, sx - sutunAraligi / 2, kartelaY + kartelaH - 15f, paint)
                paint.style = Paint.Style.FILL
            }
            paint.textSize = 26f
            paint.color    = Color.argb(170, 180, 180, 180)
            canvas.drawText(stat.etiket, sx, kartelaY + 42f, paint)
            paint.textSize = 46f
            paint.color    = stat.renk
            canvas.drawText(stat.deger, sx, kartelaY + 100f, paint)
        }

        val btnW = ekranGenislik * 0.35f
        val btnH = ekranYukseklik * 0.12f
        val devamY = cy + 45f
        durum.devamButonRect.set(cx - btnW / 2, devamY, cx + btnW / 2, devamY + btnH)

        paint.color = Color.argb(110, 0, 0, 0)
        canvas.drawRoundRect(RectF(cx - btnW / 2 + 5f, devamY + 6f, cx + btnW / 2 + 5f, devamY + btnH + 6f), 28f, 28f, paint)
        paint.color = Color.parseColor("#219a52")
        canvas.drawRoundRect(durum.devamButonRect, 28f, 28f, paint)
        paint.color    = Color.WHITE
        paint.textSize = 48f
        canvas.drawText("▶   DEVAM ET", cx, devamY + btnH / 2 + 18f, paint)

        val menuY = devamY + btnH + 32f
        durum.menuButonRect.set(cx - btnW / 2, menuY, cx + btnW / 2, menuY + btnH)

        paint.color = Color.argb(110, 0, 0, 0)
        canvas.drawRoundRect(RectF(cx - btnW / 2 + 5f, menuY + 6f, cx + btnW / 2 + 5f, menuY + btnH + 6f), 28f, 28f, paint)
        paint.color = Color.parseColor("#a93226")
        canvas.drawRoundRect(durum.menuButonRect, 28f, 28f, paint)
        paint.color    = Color.WHITE
        paint.textSize = 48f
        canvas.drawText("🏠   ANA MENÜ", cx, menuY + btnH / 2 + 18f, paint)

        paint.textAlign = Paint.Align.LEFT
        paint.typeface  = Typeface.DEFAULT
    }

    // ════════════════════════════════════════════════════════════════════
    // SORU
    // ════════════════════════════════════════════════════════════════════

    private fun drawSoruYumusak(canvas: Canvas, durum: GameState) {
        val tm       = durum.soruGecisi
        val saldiriTm = durum.saldiriGecisi

        val soruAktif    = !tm.tamamenBitti || durum.soruGosteriliyor
        val saldiriAktif = !saldiriTm.tamamenBitti || durum.saldiriSoruGosteriliyor

        if (!soruAktif && !saldiriAktif) return

        val cx = ekranGenislik / 2f
        val cy = ekranYukseklik / 2f

        when {
            saldiriAktif && (durum.saldiriSoruGosteriliyor || !saldiriTm.tamamenBitti) -> {
                saldiriTm.cizArka(canvas, ekranGenislik, ekranYukseklik, cx, cy)
                val alfa = icerikAlfa(saldiriTm)
                if (alfa > 0.02f) {
                    canvas.save()
                    val lp = Paint().apply { alpha = (alfa * 255).toInt() }
                    canvas.saveLayer(0f, 0f, ekranGenislik.toFloat(), ekranYukseklik.toFloat(), lp)
                    drawSaldiriSorusu(canvas, durum)
                    canvas.restore()
                    canvas.restore()
                }
            }
            soruAktif -> {
                tm.cizArka(canvas, ekranGenislik, ekranYukseklik, cx, cy)
                val alfa = icerikAlfa(tm)
                if (alfa > 0.02f) {
                    canvas.save()
                    val lp = Paint().apply { alpha = (alfa * 255).toInt() }
                    canvas.saveLayer(0f, 0f, ekranGenislik.toFloat(), ekranYukseklik.toFloat(), lp)
                    if (durum.kucukYasGrubu) drawSoruKucukYas(canvas, durum)
                    else drawSoruBuyukYas(canvas, durum)
                    canvas.restore()
                    canvas.restore()
                }
            }
        }
    }

    fun drawSoru(canvas: Canvas, durum: GameState) = drawSoruYumusak(canvas, durum)

    private fun drawSaldiriSorusu(canvas: Canvas, durum: GameState) {
        if (durum.saldiriGecisi.tamamenBitti && !durum.saldiriSoruGosteriliyor) return
        durum.mevcutSoru ?: return

        val soru = durum.mevcutSoru!!
        val cx   = ekranGenislik / 2f
        val cy   = ekranYukseklik / 2f
        paint.textAlign = Paint.Align.CENTER

        paint.color    = Color.parseColor("#FF4444")
        paint.textSize = 58f
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("⚔️ SALDIRI SORUSU ⚔️", cx, cy - 360f, paint)

        paint.textSize = 36f
        paint.color    = Color.parseColor("#FF8888")
        canvas.drawText("Doğru cevap → 15 sn boyunca mermi at!", cx, cy - 300f, paint)

        paint.textSize = 100f
        paint.color    = Color.WHITE
        canvas.drawText(soru.text, cx, cy - 180f, paint)

        paint.textSize = 70f
        canvas.drawText(if (durum.ipucuGorunur) "🌟" else "💡", cx + 340f, cy - 220f, paint)

        if (durum.ipucuGorunur) {
            paint.textSize = 34f
            paint.color    = Color.parseColor("#FFD700")
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            canvas.drawText(soru.hint, cx, cy - 120f, paint)
            paint.typeface = Typeface.DEFAULT
        }

        soru.options.forEachIndexed { i, secenek ->
            val rect = durum.secenekRectleri[i]
            val btnW = ekranGenislik * 0.52f
            val btnH = ekranYukseklik * 0.10f
            val aralik = ekranYukseklik * 0.13f
            rect.set(cx - btnW/2, cy + i * aralik - btnH/2,
                cx + btnW/2, cy + i * aralik + btnH/2)
            paint.color = when {
                durum.geribildirimlndeksi == i && durum.dogruGeribildirmi  -> Color.parseColor("#00AA44")
                durum.geribildirimlndeksi == i && !durum.dogruGeribildirmi -> Color.parseColor("#CC0000")
                else -> Color.argb(180, 100, 20, 20)
            }
            canvas.drawRoundRect(rect, 25f, 25f, paint)
            paint.style       = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color       = Color.argb(120, 255, 80, 80)
            canvas.drawRoundRect(rect, 25f, 25f, paint)
            paint.style    = Paint.Style.FILL
            paint.color    = Color.WHITE
            paint.textSize = 55f
            canvas.drawText(secenek.toString(), rect.centerX(), rect.centerY() + 20f, paint)
        }

        paint.textAlign = Paint.Align.LEFT
        paint.typeface  = Typeface.DEFAULT
    }

    private fun drawSoruKucukYas(canvas: Canvas, durum: GameState) {
        if (durum.soruGecisi.tamamenBitti && !durum.soruGosteriliyor) return

        val cx = ekranGenislik / 2f
        val cy = ekranYukseklik / 2f

        val baslikRengi = when (durum.soruModu) {
            "boss" -> Color.parseColor("#FF4444")
            "can"  -> Color.parseColor("#44FF88")
            else   -> Color.YELLOW
        }
        val baslik = when (durum.soruModu) {
            "boss" -> "⚔️ BOSS'U YENMEK İÇİN! Balıkları say!"
            "can"  -> "❤️ CAN YENİLEMEK İÇİN! Balıkları say!"
            else   -> "🌟 Hadi Balıkları Sayalım!"
        }
        paint.color     = baslikRengi
        paint.textSize  = 52f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(baslik, cx, cy - 310f, paint)

        val n1      = durum.balikSoruN1
        val n2      = durum.balikSoruN2
        val toplam  = n1 + n2
        // FIX-2: turuncussBalikBmp artık null değil
        val balikBmp: Bitmap = turuncussBalikBmp

        val maxBalik = maxOf(n1, n2).coerceAtLeast(1)
        val boyut    = when { maxBalik <= 2 -> 95f; maxBalik <= 3 -> 85f; maxBalik <= 4 -> 76f; else -> 66f }
        val bosluk   = 4f
        val satirY   = cy - 145f

        val solW    = n1 * boyut + (n1 - 1) * bosluk
        val solBasX = cx / 2f - solW / 2f
        for (i in 0 until n1) {
            val bx = solBasX + i * (boyut + bosluk)
            canvas.drawBitmap(balikBmp, null, RectF(bx, satirY - boyut / 2f, bx + boyut, satirY + boyut / 2f), paint)
        }

        paint.color    = Color.WHITE
        paint.textSize = 100f
        canvas.drawText("+", cx, satirY + 35f, paint)

        val sagW    = n2 * boyut + (n2 - 1) * bosluk
        val sagBasX = cx + cx / 2f - sagW / 2f
        for (i in 0 until n2) {
            val bx = sagBasX + i * (boyut + bosluk)
            canvas.drawBitmap(balikBmp, null, RectF(bx, satirY - boyut / 2f, bx + boyut, satirY + boyut / 2f), paint)
        }

        paint.color    = Color.WHITE
        paint.textSize = 90f
        canvas.drawText("=", cx, cy - 20f, paint)

        val toplamY = cy + 30f
        val topBoy  = when { toplam <= 4 -> 78f; toplam <= 6 -> 66f; toplam <= 8 -> 56f; else -> 48f }
        val topW    = toplam * topBoy + (toplam - 1) * bosluk
        val topBasX = cx - topW / 2f

        if (durum.balikSoruCevapGosteriliyor) {
            paint.color = if (durum.dogruGeribildirmi)
                Color.argb(80, 76, 175, 80) else Color.argb(80, 244, 67, 54)
            canvas.drawRoundRect(
                RectF(topBasX - 12f, toplamY - 12f, topBasX + topW + 12f, toplamY + topBoy + 12f),
                20f, 20f, paint
            )
        }
        paint.alpha = if (durum.balikSoruCevapGosteriliyor) 255 else 110
        for (i in 0 until toplam) {
            val bx = topBasX + i * (topBoy + bosluk)
            canvas.drawBitmap(balikBmp, null, RectF(bx, toplamY, bx + topBoy, toplamY + topBoy), paint)
        }
        paint.alpha = 255

        durum.mevcutSoru?.let { soru ->
            val btnW       = 230f
            val btnH       = 110f
            val aralik     = 50f
            val toplamBtnW = 3 * btnW + 2 * aralik
            val baslangicX = cx - toplamBtnW / 2f
            val btnY       = ekranYukseklik - 190f

            soru.options.forEachIndexed { i, secenek ->
                val rect = durum.secenekRectleri[i]
                val bx   = baslangicX + i * (btnW + aralik)
                rect.set(bx, btnY, bx + btnW, btnY + btnH)
                paint.color = when {
                    durum.geribildirimlndeksi == i && durum.dogruGeribildirmi  -> Color.GREEN
                    durum.geribildirimlndeksi == i && !durum.dogruGeribildirmi -> Color.RED
                    durum.geribildirimlndeksi != -1 && !durum.dogruGeribildirmi &&
                            i == soru.correctIndex -> Color.GREEN
                    else -> Color.argb(180, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, 28f, 28f, paint)
                paint.color    = Color.BLACK
                paint.textSize = 54f
                paint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText(secenek.toString(), rect.centerX(), rect.centerY() + 20f, paint)
                paint.typeface = Typeface.DEFAULT
            }
        }
        paint.textAlign = Paint.Align.LEFT

        if (durum.geribildirimlndeksi != -1 &&
            System.currentTimeMillis() > durum.geribildirimZamanlayici &&
            durum.geribildirimZamanlayici > 0L
        ) {
            durum.geribildirimiSonlandirCallback?.invoke()
        }
    }

    private fun drawSoruBuyukYas(canvas: Canvas, durum: GameState) {
        if (durum.soruGecisi.tamamenBitti && !durum.soruGosteriliyor) return
        durum.mevcutSoru ?: return

        val soru = durum.mevcutSoru!!
        val cx   = ekranGenislik / 2f
        val cy   = ekranYukseklik / 2f

        val baslik = when {
            durum.bonusSoruAktif     -> "🌟 SEVİYE ÖDÜLÜ SORUSU 🌟"
            durum.soruModu == "boss" -> "⚔️ BOSS'U YENMEK İÇİN! ${durum.soruSayaci + 1} / ${durum.toplamSoruSayisi}"
            durum.soruModu == "can"  -> "❤️ CAN YENİLEMEK İÇİN! ${durum.soruSayaci + 1} / ${durum.toplamSoruSayisi}"
            else                     -> "Soru: ${durum.soruSayaci + 1} / ${durum.toplamSoruSayisi}"
        }
        val baslikRengi = when (durum.soruModu) {
            "boss" -> Color.parseColor("#FF4444")
            "can"  -> Color.parseColor("#44FF88")
            else   -> Color.YELLOW
        }

        paint.color     = baslikRengi
        paint.textSize  = 55f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(baslik, cx, cy - 380f, paint)

        paint.color    = Color.WHITE
        paint.textSize = 90f
        canvas.drawText(soru.text, cx, cy - 250f, paint)

        val ikonX = cx + 320f
        val ikonY = cy - 300f
        durum.ipucuIkonRect.set(ikonX - 60, ikonY - 80, ikonX + 60, ikonY + 40)
        paint.textSize = 70f
        canvas.drawText(if (durum.ipucuGorunur) "🌟" else "💡", ikonX, ikonY, paint)

        if (durum.ipucuGorunur) {
            paint.textSize = 34f
            paint.color    = Color.parseColor("#FFD700")
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            canvas.drawText(soru.hint, cx, cy - 180f, paint)
            paint.typeface = Typeface.DEFAULT
        }

        soru.options.forEachIndexed { i, secenek ->
            val rect = durum.secenekRectleri[i]
            rect.set(cx - 350f, cy + i * 140f - 50f, cx + 350f, cy + i * 140f + 50f)
            paint.color = when {
                durum.geribildirimlndeksi == i && durum.dogruGeribildirmi  -> Color.GREEN
                durum.geribildirimlndeksi == i && !durum.dogruGeribildirmi -> Color.RED
                else -> Color.argb(180, 255, 255, 255)
            }
            canvas.drawRoundRect(rect, 25f, 25f, paint)
            paint.color    = Color.BLACK
            paint.textSize = 50f
            canvas.drawText(secenek.toString(), rect.centerX(), rect.centerY() + 18f, paint)
        }

        if (durum.dahiEfektiGoster && System.currentTimeMillis() < durum.dahiZamanlayici) {
            paint.color    = Color.CYAN
            paint.textSize = 60f
            canvas.drawText("HIZLI CEVAP: +30 SKOR!", cx, cy - 450f, paint)
        }

        if (durum.geribildirimlndeksi != -1 &&
            System.currentTimeMillis() > durum.geribildirimZamanlayici &&
            durum.geribildirimZamanlayici > 0L
        ) {
            durum.geribildirimiSonlandirCallback?.invoke()
        }

        paint.textAlign = Paint.Align.LEFT
    }

    // ════════════════════════════════════════════════════════════════════
    // ÖDÜL
    // ════════════════════════════════════════════════════════════════════

    fun drawOdul(canvas: Canvas, durum: GameState) {
        paint.color = Color.argb(210, 0, 0, 0)
        canvas.drawRoundRect(
            RectF(ekranGenislik / 2f - 400f, ekranYukseklik / 2f - 160f,
                ekranGenislik / 2f + 400f, ekranYukseklik / 2f + 160f),
            40f, 40f, paint
        )
        paint.textAlign = Paint.Align.CENTER

        if (durum.bonusModu && durum.bonusZamanlayici > System.currentTimeMillis()) {
            paint.color    = Color.YELLOW
            paint.textSize = 65f
            canvas.drawText("TEBRİKLER!", ekranGenislik / 2f, ekranYukseklik / 2f - 20f, paint)
            paint.color    = Color.WHITE
            paint.textSize = 45f
            canvas.drawText("10 Saniye Ölümsüzlük!", ekranGenislik / 2f, ekranYukseklik / 2f + 65f, paint)
        } else {
            paint.color    = Color.GREEN
            paint.textSize = 65f
            canvas.drawText("${durum.sonOdulMiktari} Soru Bildiniz!", ekranGenislik / 2f, ekranYukseklik / 2f - 20f, paint)
            paint.color    = Color.WHITE
            paint.textSize = 45f
            canvas.drawText("Can Yenilendi!", ekranGenislik / 2f, ekranYukseklik / 2f + 65f, paint)
        }
        paint.textAlign = Paint.Align.LEFT
        if (System.currentTimeMillis() > durum.odulZamanlayici) durum.odulGosteriliyor = false
    }

    // ════════════════════════════════════════════════════════════════════
    // OYUN BİTTİ
    // ════════════════════════════════════════════════════════════════════

    private fun drawOyunBittiYumusak(canvas: Canvas, durum: GameState) {
        val tm = durum.oyunBittiGecisi
        if (tm.tamamenBitti && !durum.oyunBitti) return

        tm.cizArka(canvas, ekranGenislik, ekranYukseklik)

        val alfa = icerikAlfa(tm)
        if (alfa <= 0.02f) return

        canvas.save()
        val lp = Paint().apply { alpha = (alfa * 255).toInt() }
        canvas.saveLayer(0f, 0f, ekranGenislik.toFloat(), ekranYukseklik.toFloat(), lp)
        drawOyunBittiIcerik(canvas, durum)
        canvas.restore()
        canvas.restore()
    }

    fun drawOyunBitti(canvas: Canvas, durum: GameState) = drawOyunBittiYumusak(canvas, durum)

    private fun drawOyunBittiIcerik(canvas: Canvas, durum: GameState) {
        val cx = ekranGenislik / 2f
        val cy = ekranYukseklik / 2f

        paint.textAlign = Paint.Align.CENTER
        paint.typeface  = Typeface.DEFAULT_BOLD

        paint.textSize = 90f
        paint.color    = Color.parseColor("#FF4444")
        canvas.drawText("OYUN BİTTİ", cx, cy - 160f, paint)

        paint.style       = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color       = Color.argb(100, 255, 80, 80)
        canvas.drawLine(cx - 320f, cy - 135f, cx + 320f, cy - 135f, paint)
        paint.style = Paint.Style.FILL

        paint.textSize = 38f
        paint.color    = Color.argb(160, 180, 180, 180)
        canvas.drawText("SKOR", cx, cy - 90f, paint)

        paint.textSize = 82f
        paint.color    = Color.WHITE
        canvas.drawText("${durum.skor}", cx, cy - 15f, paint)

        if (durum.skor > 0 && durum.skor >= durum.enYuksekSkor) {
            val puls = (0.5f + 0.5f * kotlin.math.sin(System.currentTimeMillis() / 300.0)).toFloat()
            paint.textSize = 42f
            paint.color    = Color.argb((255 * puls).toInt(), 255, 215, 0)
            canvas.drawText("🏆 YENİ REKOR!", cx, cy + 40f, paint)
        } else {
            paint.textSize = 36f
            paint.color    = Color.parseColor("#FFD700")
            canvas.drawText("En yüksek: ${durum.enYuksekSkor}", cx, cy + 40f, paint)
        }

        val statY          = cy + 80f
        val kazanilanAltin = durum.toplamAltin - durum.oturumBaslangicAltini

        data class Stat(val ikon: String, val deger: String, val renk: Int)
        val statlar = listOf(
            Stat("🐟", "${durum.oturumToplamBalik}", Color.parseColor("#00CFFF")),
            Stat("💰", "+$kazanilanAltin",           Color.parseColor("#FFD700")),
            Stat("⭐", "Sev.${durum.seviye}",        Color.parseColor("#FF88FF"))
        )
        statlar.forEachIndexed { i, stat ->
            val sx = cx - 200f + i * 200f
            paint.textSize = 30f
            paint.color    = Color.argb(160, 180, 180, 180)
            canvas.drawText(stat.ikon, sx, statY, paint)
            paint.textSize = 34f
            paint.color    = stat.renk
            canvas.drawText(stat.deger, sx, statY + 42f, paint)
        }

        paint.style       = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color       = Color.argb(70, 255, 255, 255)
        canvas.drawLine(cx - 320f, statY + 60f, cx + 320f, statY + 60f, paint)
        paint.style = Paint.Style.FILL

        val btnW  = 280f
        val btnH  = 90f
        val btnAra = 30f
        val btnY  = statY + 80f

        val yenidenRect = RectF(cx - btnW - btnAra / 2, btnY, cx - btnAra / 2, btnY + btnH)
        val menuRect    = RectF(cx + btnAra / 2, btnY, cx + btnW + btnAra / 2, btnY + btnH)

        paint.color = Color.parseColor("#219a52")
        canvas.drawRoundRect(yenidenRect, 22f, 22f, paint)
        paint.color    = Color.WHITE
        paint.textSize = 34f
        canvas.drawText("🔄 Tekrar", yenidenRect.centerX(), yenidenRect.centerY() + 12f, paint)

        paint.color = Color.parseColor("#2471a3")
        canvas.drawRoundRect(menuRect, 22f, 22f, paint)
        paint.color = Color.WHITE
        canvas.drawText("🏠 Menü", menuRect.centerX(), menuRect.centerY() + 12f, paint)

        durum.yenidenOynaRect.set(yenidenRect)
        durum.oyunBittiMenuRect.set(menuRect)

        paint.textAlign = Paint.Align.LEFT
        paint.typeface  = Typeface.DEFAULT
    }

    // ── Yazı efektleri ────────────────────────────────────────────────────

    private fun drawBonusYazisi(canvas: Canvas) {
        paint.textAlign = Paint.Align.CENTER
        paint.textSize  = 80f
        val alfa = (155 + 100 * Math.sin(System.currentTimeMillis() / 200.0)).toInt()
        paint.color = Color.argb(alfa, 255, 165, 0)
        canvas.drawText("🔥 BONUS MODU AKTİF! 🔥", ekranGenislik / 2f, 150f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawBossZaferYazisi(canvas: Canvas, durum: GameState) {
        if (System.currentTimeMillis() >= durum.zaferYaziZamani) return
        val alfa = (155 + 100 * Math.sin(System.currentTimeMillis() / 150.0)).toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize  = 90f
        paint.typeface  = Typeface.DEFAULT_BOLD
        paint.color     = Color.argb(alfa, 255, 215, 0)
        canvas.drawText("👑 BOSS MAĞLUP EDİLDİ! 👑", ekranGenislik / 2f, ekranYukseklik / 2f - 100f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.typeface  = Typeface.DEFAULT
    }

    private fun drawSeviyeAtlamaYazisi(canvas: Canvas, durum: GameState) {
        if (System.currentTimeMillis() >= durum.seviyeAtlamaYaziZamani) return
        paint.textAlign = Paint.Align.CENTER
        paint.textSize  = 70f
        paint.typeface  = Typeface.DEFAULT_BOLD
        paint.color     = Color.CYAN
        canvas.drawText("✨ SEVİYE ${durum.seviye} ✨", ekranGenislik / 2f, ekranYukseklik / 2f + 20f, paint)
        paint.textSize = 40f
        paint.color    = Color.WHITE
        canvas.drawText("Yeni Biyom Keşfedildi!", ekranGenislik / 2f, ekranYukseklik / 2f + 80f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.typeface  = Typeface.DEFAULT
    }
}