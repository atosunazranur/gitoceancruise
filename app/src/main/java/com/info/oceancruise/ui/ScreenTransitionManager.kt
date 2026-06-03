package com.info.oceancruise.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader

/**
 * Ekranlar arası yumuşak geçiş animasyonlarını yönetir.
 *
 * DEĞİŞİKLİKLER:
 *   - kapat() artık CIKIS fazını doğru çalıştırıyor
 *   - tamamenBitti yalnızca BITTI fazında true
 *   - girisAktif: içeriğin çizilebileceği faz kontrolü
 */
class ScreenTransitionManager {

    enum class Tip {
        FADE,
        SLIDE_UP,
        RIPPLE,
        VIGNETTE
    }

    enum class Faz { GIRIS, AKTIF, CIKIS, BITTI }

    var mevcut: Tip      = Tip.FADE
    var faz: Faz         = Faz.BITTI
    var ilerleme: Float  = 0f

    var hedefAlfa: Int   = 220
    var girisSure: Long  = 280L
    var cikisSure: Long  = 220L

    private var baslamaZamani: Long = 0L

    var cizimAlfasi: Int = 0
        private set

    var slideYOran: Float = 1f
        private set

    var rippleYaricap: Float = 0f
        private set

    private val boyama = Paint().apply { isAntiAlias = true }

    // ── İçeriğin çizilip çizilmeyeceği ───────────────────────────────────
    /** Giriş tamamlandıysa veya aktifse true — içerik çizilebilir */
    val girisAktif: Boolean
        get() = faz == Faz.AKTIF || faz == Faz.GIRIS

    /** Geçiş tamamen bitti (ekran kaldırıldı) */
    val tamamenBitti: Boolean
        get() = faz == Faz.BITTI

    // Geriye uyumluluk
    val girisTamamlandi: Boolean get() = girisAktif

    // ════════════════════════════════════════════════════════════════════
    // KONTROL
    // ════════════════════════════════════════════════════════════════════

    fun baslat(
        tip: Tip,
        hedefAlfa: Int = 220,
        girisMs: Long = 280L,
        cikisMs: Long = 220L
    ) {
        mevcut         = tip
        faz            = Faz.GIRIS
        this.hedefAlfa = hedefAlfa
        girisSure      = girisMs
        cikisSure      = cikisMs
        baslamaZamani  = System.currentTimeMillis()
        ilerleme       = 0f
        cizimAlfasi    = 0
        slideYOran     = 1f
        rippleYaricap  = 0f
    }

    /**
     * Geçişi tersine çevir — ekran kapanıyor.
     * Herhangi bir aktif fazdan çağrılabilir.
     */
    fun kapat() {
        if (faz == Faz.BITTI) return
        faz           = Faz.CIKIS
        baslamaZamani = System.currentTimeMillis()
        ilerleme      = 1f
    }

    // ════════════════════════════════════════════════════════════════════
    // GÜNCELLEME
    // ════════════════════════════════════════════════════════════════════

    fun guncelle() {
        if (faz == Faz.BITTI) return

        val simdi = System.currentTimeMillis()

        when (faz) {
            Faz.GIRIS -> {
                val gecen = (simdi - baslamaZamani).toFloat()
                ilerleme  = (gecen / girisSure).coerceIn(0f, 1f)

                val t = easeOutCubic(ilerleme)
                cizimAlfasi   = (hedefAlfa * t).toInt()
                slideYOran    = 1f - t
                rippleYaricap = t

                if (ilerleme >= 1f) {
                    faz           = Faz.AKTIF
                    baslamaZamani = simdi
                    ilerleme      = 1f
                    cizimAlfasi   = hedefAlfa
                    slideYOran    = 0f
                    rippleYaricap = 1f
                }
            }

            Faz.AKTIF -> {
                cizimAlfasi   = hedefAlfa
                slideYOran    = 0f
                rippleYaricap = 1f
            }

            Faz.CIKIS -> {
                val gecen = (simdi - baslamaZamani).toFloat()
                ilerleme  = 1f - (gecen / cikisSure).coerceIn(0f, 1f)

                val t = easeOutCubic(ilerleme)
                cizimAlfasi   = (hedefAlfa * t).toInt()
                slideYOran    = 1f - t
                rippleYaricap = t

                if (ilerleme <= 0f) {
                    faz           = Faz.BITTI
                    cizimAlfasi   = 0
                    slideYOran    = 1f
                    rippleYaricap = 0f
                }
            }

            Faz.BITTI -> { /* hiçbir şey yapma */ }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ÇİZİM
    // ════════════════════════════════════════════════════════════════════

    fun cizArka(
        canvas: Canvas,
        ekranW: Int, ekranH: Int,
        cx: Float = ekranW / 2f,
        cy: Float = ekranH / 2f
    ) {
        if (faz == Faz.BITTI || cizimAlfasi <= 0) return

        when (mevcut) {

            Tip.FADE -> {
                boyama.style = Paint.Style.FILL
                boyama.color = Color.argb(cizimAlfasi, 0, 5, 22)
                canvas.drawRect(0f, 0f, ekranW.toFloat(), ekranH.toFloat(), boyama)
            }

            Tip.SLIDE_UP -> {
                val panelY = ekranH * slideYOran
                boyama.style = Paint.Style.FILL
                boyama.color = Color.argb(cizimAlfasi, 0, 5, 22)
                canvas.drawRect(0f, panelY, ekranW.toFloat(), ekranH.toFloat(), boyama)

                boyama.color      = Color.argb((cizimAlfasi * 0.6f).toInt(), 0, 180, 255)
                boyama.strokeWidth = 3f
                boyama.style      = Paint.Style.STROKE
                canvas.drawLine(0f, panelY, ekranW.toFloat(), panelY, boyama)
                boyama.style = Paint.Style.FILL
            }

            Tip.RIPPLE -> {
                val maxR = hypotF(ekranW.toFloat(), ekranH.toFloat())
                val r    = rippleYaricap * maxR

                boyama.style  = Paint.Style.FILL
                boyama.shader = android.graphics.RadialGradient(
                    cx, cy, r.coerceAtLeast(1f),
                    intArrayOf(
                        Color.argb(cizimAlfasi, 30, 0, 0),
                        Color.argb((cizimAlfasi * 0.85f).toInt(), 0, 5, 22),
                        Color.argb(0, 0, 0, 0)
                    ),
                    floatArrayOf(0f, 0.7f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, ekranW.toFloat(), ekranH.toFloat(), boyama)
                boyama.shader = null

                boyama.style       = Paint.Style.STROKE
                boyama.strokeWidth = 6f * rippleYaricap
                boyama.color       = Color.argb((cizimAlfasi * 0.5f).toInt(), 255, 40, 0)
                canvas.drawRect(0f, 0f, ekranW.toFloat(), ekranH.toFloat(), boyama)
                boyama.style = Paint.Style.FILL
            }

            Tip.VIGNETTE -> {
                boyama.shader = android.graphics.RadialGradient(
                    cx, cy,
                    (ekranW * 0.75f),
                    intArrayOf(
                        Color.argb(0, 0, 5, 22),
                        Color.argb(cizimAlfasi, 0, 5, 22)
                    ),
                    floatArrayOf(0.3f, 1f),
                    Shader.TileMode.CLAMP
                )
                boyama.style = Paint.Style.FILL
                canvas.drawRect(0f, 0f, ekranW.toFloat(), ekranH.toFloat(), boyama)
                boyama.shader = null
            }
        }
    }

    fun icerikAlphaUygula(canvas: Canvas, ekranH: Int) {
        when (mevcut) {
            Tip.SLIDE_UP -> {
                val panelY = ekranH * slideYOran * 0.15f
                canvas.translate(0f, panelY)
            }
            else -> {}
        }
    }

    // ── Yardımcılar ───────────────────────────────────────────────────────

    private fun easeOutCubic(t: Float): Float {
        val t2 = 1f - t
        return 1f - (t2 * t2 * t2)
    }

    private fun hypotF(a: Float, b: Float): Float =
        kotlin.math.sqrt(a * a + b * b)
}