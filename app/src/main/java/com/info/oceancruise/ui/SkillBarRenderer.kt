package com.info.oceancruise.ui

import android.graphics.*
import com.info.oceancruise.data.PowerUpType
import com.info.oceancruise.managers.SkillManager
import kotlin.math.cos
import kotlin.math.sin

class SkillBarRenderer(
    private val ekranGenislik: Int,
    private val ekranYukseklik: Int
) {

    private val olcek = minOf(ekranGenislik, ekranYukseklik) / 1080f
    val dashMerkezX:   Float
    val dashMerkezY:   Float
    val shieldMerkezX: Float
    val shieldMerkezY: Float
    val butonYaricapi  = 68f * olcek

    // DÜZELTME: saldiriBarRect init{} içinde doğru koordinata set ediliyor.
    // Artık -9999f ile başlamıyor, ilk dokunuştan itibaren çalışıyor.
    val saldiriBarRect = RectF()

    private val halkaDiYaricapi = 86f * olcek
    private val halkaKalinligi = 14f * olcek
    private val puDaireCap = 88f * olcek
    private val puDaireAralik = 16f * olcek
    private val puSagMargin = 20f * olcek
    private val puAltMargin = 20f * olcek

    private var saldiriCx = 0f
    private var saldiriCy = 0f

    init {
        val sagKenar = ekranGenislik - 95f * olcek
        val ortaY    = ekranYukseklik / 3f
        dashMerkezX   = sagKenar
        dashMerkezY   = ortaY - 120f * olcek
        shieldMerkezX = sagKenar
        shieldMerkezY = ortaY + 120f * olcek

        saldiriCx = sagKenar
        saldiriCy = shieldMerkezY + 240f * olcek

        // DÜZELTME: rect baştan doğru konuma set ediliyor.
        // drawSaldiriBar() her frame güncelliyor zaten,
        // ama ilk dokunuşta rect hazır olsun diye burada da set ediyoruz.
        saldiriBarRect.set(
            saldiriCx - halkaDiYaricapi - 10f,
            saldiriCy - halkaDiYaricapi - 10f,
            saldiriCx + halkaDiYaricapi + 10f,
            saldiriCy + halkaDiYaricapi + 10f
        )
    }

    private val boyama = Paint().apply { isAntiAlias = true }

    fun drawSkillBarlari(
        canvas: Canvas,
        sm: SkillManager,
        durum: GameState? = null
    ) {
        drawTekBar(
            canvas, sm.dash,
            dashMerkezX, dashMerkezY,
            Color.parseColor("#00CFFF"),
            Color.parseColor("#00EEFF"),
            if (sm.dashAktif) "💨" else "⚡",
            "DASH"
        )
        drawTekBar(
            canvas, sm.shield,
            shieldMerkezX, shieldMerkezY,
            Color.parseColor("#A259FF"),
            Color.parseColor("#CC88FF"),
            if (sm.shieldAktif) "🛡️" else "🔮",
            "KALKAN"
        )

        if (durum != null) {
            if (durum.bosslar.any { it.aktif }) {
                drawSaldiriBar(canvas, durum)
            } else {
                // Boss yokken rect ekran dışına taşı
                saldiriBarRect.set(0f, -9999f, 0f, -9998f)
            }
            drawPowerUpDaireleri(canvas, durum)
        }
    }

    private fun drawPowerUpDaireleri(canvas: Canvas, durum: GameState) {
        val simdi = System.currentTimeMillis()

        data class PUTanim(
            val key: String,
            val tip: PowerUpType,
            val ikon: String,
            val doluRenk: Int,
            val surems: Long
        )

        val puTanimlar = listOf(
            PUTanim("MIKNATIZ",  PowerUpType.MIKNATIZ,
                "🧲", Color.parseColor("#FFD700"), PowerUpType.MIKNATIZ.surems),
            PUTanim("BUZ",       PowerUpType.BUZ,
                "❄️", Color.parseColor("#00CFFF"), PowerUpType.BUZ.surems),
            PUTanim("HAYALET",   PowerUpType.HAYALET,
                "👻", Color.parseColor("#CC88FF"), PowerUpType.HAYALET.surems),
            PUTanim("CIFT_SKOR", PowerUpType.CIFT_SKOR,
                "⚡", Color.parseColor("#FF8800"), PowerUpType.CIFT_SKOR.surems)
        )

        val yaricap = puDaireCap / 2f
        val toplamGenislik = puTanimlar.size * puDaireCap +
                (puTanimlar.size - 1) * puDaireAralik
        val baslangicX = ekranGenislik - toplamGenislik - puSagMargin
        val merkezY = ekranYukseklik - puAltMargin - yaricap

        puTanimlar.forEachIndexed { index, pu ->
            val merkezX = baslangicX + index * (puDaireCap + puDaireAralik) + yaricap

            val aktif = durum.gucUpAktifMi(pu.tip)

            val doluluk = if (aktif) {
                val bitis = durum.gucUpBitisZamanlari[pu.key] ?: 0L
                val kalan = (bitis - simdi).coerceAtLeast(0L)
                kalan.toFloat() / pu.surems.toFloat()
            } else {
                durum.powerUpDoluluklari[pu.key] ?: 0f
            }

            val hazir = (durum.powerUpDoluluklari[pu.key] ?: 0f) >= 1f && !aktif

            durum.powerUpDokunmaRectleri[pu.key]?.set(
                merkezX - yaricap,
                merkezY - yaricap,
                merkezX + yaricap,
                merkezY + yaricap
            )

            drawTekPowerUpDaire(
                canvas   = canvas,
                cx       = merkezX,
                cy       = merkezY,
                yaricap  = yaricap,
                ikon     = pu.ikon,
                doluluk  = doluluk,
                aktif    = aktif,
                hazir    = hazir,
                doluRenk = pu.doluRenk,
                surems   = pu.surems
            )
        }
    }

    private fun drawTekPowerUpDaire(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        yaricap: Float,
        ikon: String,
        doluluk: Float,
        aktif: Boolean,
        hazir: Boolean,
        doluRenk: Int,
        surems: Long
    ) {
        val simdi = System.currentTimeMillis()
        val halka = 9f
        val ovalRect = RectF(
            cx - yaricap, cy - yaricap,
            cx + yaricap, cy + yaricap
        )

        boyama.style = Paint.Style.STROKE
        boyama.strokeWidth = halka + 6f
        boyama.color = Color.argb(110, 0, 0, 0)
        canvas.drawCircle(cx + 3f, cy + 3f, yaricap, boyama)

        boyama.strokeWidth = halka
        boyama.color = Color.argb(70, 255, 255, 255)
        canvas.drawCircle(cx, cy, yaricap, boyama)

        if (doluluk > 0f) {
            boyama.strokeWidth = halka
            boyama.strokeCap   = Paint.Cap.ROUND
            boyama.color       = doluRenk
            canvas.drawArc(ovalRect, -90f, doluluk * 360f, false, boyama)
            boyama.strokeCap   = Paint.Cap.BUTT
        }

        if (hazir) {
            val puls = (0.5f + 0.5f * sin(simdi / 350.0)).toFloat()
            boyama.strokeWidth = 4f
            boyama.color = Color.argb(
                (220 * puls).toInt(),
                Color.red(doluRenk), Color.green(doluRenk), Color.blue(doluRenk)
            )
            canvas.drawCircle(cx, cy, yaricap + 8f, boyama)
            boyama.color = Color.argb(
                (100 * puls).toInt(),
                Color.red(doluRenk), Color.green(doluRenk), Color.blue(doluRenk)
            )
            canvas.drawCircle(cx, cy, yaricap + 16f, boyama)
        }

        if (aktif) {
            val puls = (0.5f + 0.5f * sin(simdi / 180.0)).toFloat()
            boyama.strokeWidth = 4f
            boyama.color = Color.argb(
                (220 * puls).toInt(),
                Color.red(doluRenk), Color.green(doluRenk), Color.blue(doluRenk)
            )
            canvas.drawCircle(cx, cy, yaricap + 9f, boyama)
        }

        boyama.style = Paint.Style.FILL
        boyama.color = when {
            aktif -> Color.argb(230, 10, 30, 60)
            hazir -> Color.argb(230, 10, 40, 10)
            else  -> Color.argb(200, 10, 10, 25)
        }
        canvas.drawCircle(cx, cy, yaricap - halka / 2f - 2f, boyama)

        boyama.textAlign = Paint.Align.CENTER
        boyama.textSize  = 26f
        boyama.color     = Color.WHITE
        canvas.drawText(ikon, cx, cy + 9f, boyama)

        boyama.textSize = 15f
        boyama.typeface = Typeface.DEFAULT_BOLD
        when {
            aktif -> {
                val kalanSn = doluluk * surems / 1000f
                boyama.color = Color.argb(
                    220,
                    Color.red(doluRenk), Color.green(doluRenk), Color.blue(doluRenk)
                )
                canvas.drawText("%.1fs".format(kalanSn), cx, cy + 27f, boyama)
            }
            hazir -> {
                val puls = (0.5f + 0.5f * sin(simdi / 300.0)).toFloat()
                boyama.color = Color.argb((255 * puls).toInt(), 80, 255, 120)
                canvas.drawText("TAP!", cx, cy + 27f, boyama)
            }
            doluluk > 0f -> {
                boyama.color = Color.argb(180, 200, 200, 200)
                canvas.drawText("%${(doluluk * 100).toInt()}", cx, cy + 27f, boyama)
            }
        }
        boyama.typeface  = Typeface.DEFAULT
        boyama.textAlign = Paint.Align.LEFT
        boyama.style     = Paint.Style.FILL
    }

    private fun drawSaldiriBar(canvas: Canvas, durum: GameState) {
        val cx = saldiriCx
        val cy = saldiriCy

        val ovalRect = RectF(
            cx - halkaDiYaricapi, cy - halkaDiYaricapi,
            cx + halkaDiYaricapi, cy + halkaDiYaricapi
        )

        // Her frame rect'i güncelle — touch event her zaman güncel konumu okur
        saldiriBarRect.set(
            cx - halkaDiYaricapi - 10f,
            cy - halkaDiYaricapi - 10f,
            cx + halkaDiYaricapi + 10f,
            cy + halkaDiYaricapi + 10f
        )

        boyama.style = Paint.Style.STROKE
        boyama.strokeWidth = halkaKalinligi
        boyama.color = Color.argb(55, 255, 255, 255)
        canvas.drawCircle(cx, cy, halkaDiYaricapi, boyama)

        val oran = durum.saldiriBarOrani

        when {
            durum.saldiriMermiModuAktif -> {
                val kalan = (durum.saldiriMermiModuBitis -
                        System.currentTimeMillis()).coerceAtLeast(0L)
                val kalanOran = kalan.toFloat() / 15_000f
                val puls = (0.5f + 0.5f * sin(System.currentTimeMillis() / 180.0)).toFloat()

                boyama.color = Color.argb(255, 255, 50, 50)
                boyama.strokeWidth = halkaKalinligi
                canvas.drawArc(ovalRect, -90f, kalanOran * 360f, false, boyama)

                boyama.strokeWidth = 4f
                boyama.color = Color.argb((200 * puls).toInt(), 255, 80, 0)
                canvas.drawCircle(cx, cy, halkaDiYaricapi + 11f, boyama)

                boyama.style = Paint.Style.FILL
                boyama.color = Color.argb(235, 50, 8, 8)
                canvas.drawCircle(cx, cy, butonYaricapi - 3f, boyama)

                boyama.textSize = 36f
                boyama.textAlign = Paint.Align.CENTER
                boyama.color = Color.WHITE
                canvas.drawText("🎯", cx, cy + 13f, boyama)

                boyama.typeface = Typeface.DEFAULT_BOLD
                boyama.textSize = 22f
                boyama.color = Color.parseColor("#FF5050")
                canvas.drawText("${kalan / 1000L}s", cx, cy + 43f, boyama)
                boyama.typeface = Typeface.DEFAULT
            }

            durum.saldiriBarHazir && !durum.saldiriSoruGosteriliyor -> {
                val puls = (0.5f + 0.5f * sin(System.currentTimeMillis() / 350.0)).toFloat()

                boyama.style = Paint.Style.STROKE
                boyama.color = Color.parseColor("#FF4444")
                boyama.strokeWidth = halkaKalinligi
                canvas.drawArc(ovalRect, -90f, 360f, false, boyama)

                boyama.strokeWidth = 4f
                boyama.color = Color.argb((200 * puls).toInt(), 255, 60, 60)
                canvas.drawCircle(cx, cy, halkaDiYaricapi + 11f, boyama)
                boyama.color = Color.argb((90 * puls).toInt(), 255, 60, 60)
                canvas.drawCircle(cx, cy, halkaDiYaricapi + 22f, boyama)

                boyama.style = Paint.Style.FILL
                boyama.color = Color.argb(235, 40, 8, 8)
                canvas.drawCircle(cx, cy, butonYaricapi - 3f, boyama)

                boyama.textSize = 36f
                boyama.textAlign = Paint.Align.CENTER
                boyama.color = Color.WHITE
                canvas.drawText("⚔️", cx, cy + 13f, boyama)

                boyama.typeface = Typeface.DEFAULT_BOLD
                boyama.textSize = 20f
                boyama.color = Color.parseColor("#FF6666")
                canvas.drawText("HAZIR!", cx, cy + 43f, boyama)
                boyama.typeface = Typeface.DEFAULT
            }

            else -> {
                boyama.style = Paint.Style.STROKE
                if (oran > 0f) {
                    boyama.color = Color.parseColor("#FF8800")
                    boyama.strokeWidth = halkaKalinligi
                    boyama.strokeCap = Paint.Cap.ROUND
                    canvas.drawArc(ovalRect, -90f, oran * 360f, false, boyama)
                    boyama.strokeCap = Paint.Cap.BUTT
                }

                boyama.style = Paint.Style.FILL
                boyama.color = Color.argb(200, 20, 8, 8)
                canvas.drawCircle(cx, cy, butonYaricapi - 3f, boyama)

                boyama.textSize = 32f
                boyama.textAlign = Paint.Align.CENTER
                boyama.color = Color.argb(160, 255, 255, 255)
                canvas.drawText("⚔️", cx, cy + 11f, boyama)

                boyama.textSize = 20f
                boyama.color = Color.argb(180, 200, 200, 200)
                canvas.drawText("${(oran * 100).toInt()}%", cx, cy + 42f, boyama)
            }
        }

        boyama.style = Paint.Style.FILL
        boyama.textSize = 18f
        boyama.textAlign = Paint.Align.CENTER
        boyama.typeface = Typeface.DEFAULT_BOLD
        boyama.color = Color.argb(170, 210, 100, 100)
        canvas.drawText("SALDIR", cx, cy - halkaDiYaricapi - 16f, boyama)
        boyama.typeface = Typeface.DEFAULT
        boyama.textAlign = Paint.Align.LEFT
    }

    private fun drawTekBar(
        canvas: Canvas,
        skill: com.info.oceancruise.data.Skill,
        cx: Float, cy: Float,
        dolulukRenk: Int,
        aktifRenk: Int,
        ikon: String,
        etiket: String
    ) {
        val simdi = System.currentTimeMillis()
        val ovalRect = RectF(
            cx - halkaDiYaricapi, cy - halkaDiYaricapi,
            cx + halkaDiYaricapi, cy + halkaDiYaricapi
        )

        boyama.style       = Paint.Style.STROKE
        boyama.strokeWidth = halkaKalinligi + 8f
        boyama.color       = Color.argb(130, 0, 0, 0)
        canvas.drawCircle(cx + 3f, cy + 3f, halkaDiYaricapi, boyama)

        boyama.strokeWidth = halkaKalinligi
        boyama.color       = Color.argb(55, 255, 255, 255)
        canvas.drawCircle(cx, cy, halkaDiYaricapi, boyama)

        if (skill.isOnCooldown && !skill.isActive) {
            val kalanOran      = skill.cooldownRatio
            val tamamlananOran = 1f - kalanOran

            if (tamamlananOran > 0f) {
                boyama.color = Color.argb(
                    130,
                    Color.red(dolulukRenk),
                    Color.green(dolulukRenk),
                    Color.blue(dolulukRenk)
                )
                boyama.strokeWidth = halkaKalinligi
                boyama.strokeCap   = Paint.Cap.ROUND
                canvas.drawArc(ovalRect, -90f, tamamlananOran * 360f, false, boyama)
            }

            boyama.color       = Color.argb(200, 70, 70, 70)
            boyama.strokeWidth = halkaKalinligi
            boyama.strokeCap   = Paint.Cap.BUTT
            canvas.drawArc(
                ovalRect, -90f + tamamlananOran * 360f,
                kalanOran * 360f, false, boyama
            )
        }

        if (!skill.isOnCooldown && !skill.isActive && !skill.isReady) {
            val dolulukAci = skill.chargeRatio * 360f
            if (dolulukAci > 0f) {
                boyama.color       = dolulukRenk
                boyama.strokeWidth = halkaKalinligi
                boyama.strokeCap   = Paint.Cap.ROUND
                canvas.drawArc(ovalRect, -90f, dolulukAci, false, boyama)
                boyama.strokeCap   = Paint.Cap.BUTT
            }
        }

        if (skill.isReady && !skill.isActive) {
            boyama.color       = dolulukRenk
            boyama.strokeWidth = halkaKalinligi
            canvas.drawArc(ovalRect, -90f, 360f, false, boyama)

            val puls = (0.5f + 0.5f * sin(simdi / 380.0)).toFloat()
            boyama.strokeWidth = 4f
            boyama.color = Color.argb(
                (200 * puls).toInt(),
                Color.red(dolulukRenk), Color.green(dolulukRenk), Color.blue(dolulukRenk)
            )
            canvas.drawCircle(cx, cy, halkaDiYaricapi + 11f, boyama)
            boyama.color = Color.argb(
                (90 * puls).toInt(),
                Color.red(dolulukRenk), Color.green(dolulukRenk), Color.blue(dolulukRenk)
            )
            canvas.drawCircle(cx, cy, halkaDiYaricapi + 22f, boyama)
        }

        if (skill.isActive) {
            boyama.color       = aktifRenk
            boyama.strokeWidth = halkaKalinligi
            canvas.drawArc(ovalRect, -90f, 360f, false, boyama)

            val puls = (0.5f + 0.5f * sin(simdi / 180.0)).toFloat()
            boyama.strokeWidth = 4f
            boyama.color = Color.argb(
                (200 * puls).toInt(),
                Color.red(aktifRenk), Color.green(aktifRenk), Color.blue(aktifRenk)
            )
            canvas.drawCircle(cx, cy, halkaDiYaricapi + 12f, boyama)
            boyama.color = Color.argb(
                (90 * puls).toInt(),
                Color.red(aktifRenk), Color.green(aktifRenk), Color.blue(aktifRenk)
            )
            canvas.drawCircle(cx, cy, halkaDiYaricapi + 24f, boyama)
        }

        boyama.style = Paint.Style.FILL
        boyama.color = when {
            skill.isActive     -> Color.argb(235, 15, 45, 75)
            skill.isReady      -> Color.argb(235, 8,  38, 15)
            skill.isOnCooldown -> Color.argb(210, 22, 22, 22)
            else               -> Color.argb(200, 8,  18, 38)
        }
        canvas.drawCircle(cx, cy, butonYaricapi - 3f, boyama)

        boyama.textSize   = 19f
        boyama.textAlign  = Paint.Align.CENTER
        boyama.typeface   = Typeface.DEFAULT_BOLD
        boyama.color      = Color.argb(170, 210, 210, 210)
        canvas.drawText(etiket, cx, cy - halkaDiYaricapi - 16f, boyama)
        boyama.typeface   = Typeface.DEFAULT

        boyama.style    = Paint.Style.FILL
        boyama.textSize = 36f
        boyama.color    = Color.WHITE
        canvas.drawText(ikon, cx, cy + 13f, boyama)

        when {
            skill.isOnCooldown && !skill.isActive -> {
                val gercekCooldown =
                    (skill.cooldownMs * skill.cooldownCarpani).toLong()
                val kalanMs = gercekCooldown - (simdi - skill.lastUsedTime)
                val kalanSn = (kalanMs / 1000f).coerceAtLeast(0f)

                boyama.typeface = Typeface.DEFAULT_BOLD
                boyama.textSize = 28f
                boyama.color = when {
                    kalanSn > 10f -> Color.parseColor("#FF6B6B")
                    kalanSn > 5f  -> Color.parseColor("#FFD700")
                    else          -> Color.parseColor("#90FF90")
                }
                canvas.drawText("%.1fs".format(kalanSn), cx, cy + 44f, boyama)
                boyama.typeface = Typeface.DEFAULT
            }

            skill.isActive -> {
                val kalanAktifMs = skill.activeUntil - simdi
                if (kalanAktifMs > 0) {
                    boyama.typeface = Typeface.DEFAULT_BOLD
                    boyama.textSize = 24f
                    boyama.color    = aktifRenk
                    canvas.drawText(
                        "%.1fs".format(kalanAktifMs / 1000f),
                        cx, cy + 43f, boyama
                    )
                    boyama.typeface = Typeface.DEFAULT
                }
            }

            !skill.isReady && !skill.isOnCooldown && !skill.isActive -> {
                boyama.textSize = 22f
                boyama.color    = Color.argb(210, 210, 210, 210)
                canvas.drawText(
                    "%${(skill.chargeRatio * 100).toInt()}",
                    cx, cy + 42f, boyama
                )
            }

            skill.isReady && !skill.isActive -> {
                val puls = (0.5f + 0.5f * sin(simdi / 350.0)).toFloat()
                boyama.typeface = Typeface.DEFAULT_BOLD
                boyama.textSize = 21f
                boyama.color = Color.argb((255 * puls).toInt(), 80, 255, 120)
                canvas.drawText("HAZIR!", cx, cy + 42f, boyama)
                boyama.typeface = Typeface.DEFAULT

                boyama.style = Paint.Style.FILL
                boyama.color = Color.argb(
                    (190 * puls).toInt(),
                    Color.red(dolulukRenk), Color.green(dolulukRenk), Color.blue(dolulukRenk)
                )
                for (angle in 0 until 360 step 45) {
                    val rad = Math.toRadians(angle.toDouble())
                    canvas.drawCircle(
                        cx + (halkaDiYaricapi + 13f) * cos(rad).toFloat(),
                        cy + (halkaDiYaricapi + 13f) * sin(rad).toFloat(),
                        5f, boyama
                    )
                }
            }
        }

        boyama.textAlign = Paint.Align.LEFT
        boyama.style     = Paint.Style.FILL
    }
}