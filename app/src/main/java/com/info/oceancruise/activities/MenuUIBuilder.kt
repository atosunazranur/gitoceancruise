package com.info.oceancruise.activities

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * MenuActivity içindeki tekrarlayan View oluşturma mantığını merkezileştirir.
 *
 * DÜZELTME (scale hesaplama):
 *   Eski kod:
 *     private val widthScale  get() = screenWidth  / 1280f
 *     private val heightScale get() = screenHeight / 720f
 *     private val scale       get() = minOf(widthScale, heightScale)
 *
 *   Sorun: landscape modda (örn. 1920×1080) widthScale=1.5, heightScale=1.5
 *   → scale=1.5 → dp() değerleri çok büyük çıkıyor VE
 *   portrait/küçük emülatörde (örn. 800×480) widthScale=0.625, heightScale=0.667
 *   → scale=0.625 → butonlar küçücük kalıyor.
 *
 *   Düzeltme: scale kaldırıldı. dp() sadece gerçek ekran yoğunluğunu (density)
 *   kullanıyor; Android'in kendi dp→px dönüşümü bu iş için yeterli ve doğrudur.
 *   sp() de aynı şekilde sadece scaledDensity kullanıyor.
 *
 *   Böylece butonlar, yazılar ve tüm layout elemanları her ekran boyutunda
 *   Android standartlarına uygun görünür.
 */
class MenuUIBuilder(private val context: Context) {

    private val metrics = context.resources.displayMetrics

    private val density       get() = metrics.density
    private val scaledDensity get() = metrics.scaledDensity

    // ── Renkler ──────────────────────────────────────────────────────────
    val C_BG_TOP   = Color.parseColor("#005C97")
    val C_BG_MID   = Color.parseColor("#002F4B")
    val C_BG_BOT   = Color.parseColor("#000D1A")
    val C_CYAN     = Color.parseColor("#00d4ff")
    val C_CYAN_DIM = Color.parseColor("#003a44")
    val C_GOLD     = Color.parseColor("#FFD700")
    val C_GREEN    = Color.parseColor("#2ECC71")
    val C_RED      = Color.parseColor("#FF4444")
    val C_TEXT     = Color.parseColor("#FFFFFF")
    val C_TEXT_DIM = Color.parseColor("#AABBCC")
    val C_BORDER   = Color.parseColor("#1a3048")
    val C_PURPLE   = Color.parseColor("#a855f7")
    val C_ORANGE   = Color.parseColor("#ff6b35")
    val C_CARD     = Color.parseColor("#0a1628")

    // ── Temel fabrika metotları ───────────────────────────────────────────

    /**
     * dp → px dönüşümü.
     * Sadece ekran yoğunluğu kullanılır; ek ölçek çarpanı YOK.
     * Android'in standart dönüşümüyle birebir aynı sonuç verir.
     */
    fun dp(v: Int): Int = (v * density).toInt()

    /**
     * sp → px dönüşümü (metin boyutu için).
     * Kullanıcının erişilebilirlik font ölçeği dikkate alınır.
     */
    fun sp(v: Float): Float = v * scaledDensity

    fun makeTextView(
        text: String = "",
        size: Float = 14f,
        color: Int = C_TEXT,
        bold: Boolean = false,
        grav: Int = Gravity.START,
        lp: LinearLayout.LayoutParams? = null
    ) = TextView(context).apply {
        this.text = text
        textSize = size          // TextView.textSize zaten sp cinsinden — ayrıca sp() çağırmaya gerek yok
        setTextColor(color)
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        gravity = grav
        lp?.let { layoutParams = it }
    }

    fun roundedBg(color: Int, radius: Int = 16, strokeColor: Int? = null, strokeW: Int = 1) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            strokeColor?.let { setStroke(dp(strokeW), it) }
        }

    fun ovalBg(fillColor: Int, strokeColor: Int? = null) =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            strokeColor?.let { setStroke(1, it) }
        }

    fun spacer(h: Int) = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(h))
    }

    fun yildizBarOlustur(sayi: Int, renk: Int) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        for (i in 1..5) addView(makeTextView(
            if (i <= sayi) "★" else "☆", 10f,
            if (i <= sayi) renk else C_BORDER
        ))
    }

    fun solMenuButonuOlustur(emoji: String, metin: String, renk: Int, tikla: () -> Unit): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(88))
            val ekranH = context.resources.displayMetrics.heightPixels
            val butonH = when {
                ekranH < 600 -> dp(64)
                ekranH < 800 -> dp(76)
                else         -> dp(88)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#060f1e"))
                setStroke(dp(1), Color.argb(130, Color.red(renk), Color.green(renk), Color.blue(renk)))
            }
            setPadding(dp(6), dp(6), dp(6), dp(10))
            isClickable = true; isFocusable = true
            setOnClickListener { tikla() }
            // Üst renkli şerit
            addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(28), dp(2)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    setMargins(0, 0, 0, dp(4))
                }
                background = GradientDrawable().apply {
                    cornerRadius = dp(2).toFloat()
                    setColor(renk)
                }
            })
            addView(makeTextView(emoji, 24f, grav = Gravity.CENTER))
            addView(makeTextView(metin, 8f, renk, bold = true, grav = Gravity.CENTER).apply {
                letterSpacing = 0.06f
                setPadding(0, dp(2), 0, 0)
            })
        }
    }

    fun dialogBasligiOlustur(baslik: String, renk: Int) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(20), 0, dp(12))
        gravity = Gravity.CENTER
        addView(makeTextView(baslik, 17f, renk, bold = true, grav = Gravity.CENTER).apply {
            letterSpacing = 0.08f
        })
        addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(50), dp(2)).apply {
                setMargins(0, dp(8), 0, 0)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            setBackgroundColor(renk)
        })
    }

    fun karanlikKartBg(secili: Boolean = false) = GradientDrawable().apply {
        setColor(if (secili) Color.parseColor("#0d2040") else C_CARD)
        cornerRadius = dp(16).toFloat()
        setStroke(if (secili) dp(2) else 1, if (secili) C_CYAN else C_BORDER)
    }

    fun kirmiziBg() = GradientDrawable().apply {
        setColor(Color.parseColor("#1a0505"))
        cornerRadius = dp(24).toFloat()
        setStroke(dp(1), Color.parseColor("#ff4444"))
    }

    fun maviCerceveBg() = GradientDrawable().apply {
        setColor(Color.parseColor("#0a1628"))
        cornerRadius = dp(20).toFloat()
        setStroke(dp(2), Color.parseColor("#00d4ff"))
    }

    fun kapatButonuOlustur() = makeTextView("✕  KAPAT", 13f, C_TEXT_DIM, grav = Gravity.CENTER).apply {
        tag = "kapatBtn"
        setPadding(0, dp(14), 0, dp(18))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
    }

    fun kucukBaslikOlustur(baslik: String) = makeTextView(
        baslik, 10f, Color.parseColor("#556677"), bold = true
    ).apply {
        letterSpacing = 0.08f
        setPadding(dp(5), dp(16), dp(5), dp(6))
    }
}
