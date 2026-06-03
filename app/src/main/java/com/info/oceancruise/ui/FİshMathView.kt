package com.info.oceancruise.ui
// Arayüz katmanı: 0-6 yaş için görsel balık matematik sorusu ekranı

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.animation.OvershootInterpolator
import android.widget.*

/**
 * 0-6 yaş grubu için görsel matematik soru ekranı.
 *
 * Kullanım:
 *   val gorunum = BalikMatematikGorunumu(context)
 *   gorunum.soruGoster(n1 = 3, n2 = 5, secenekler = listOf(6, 8, 9)) { dogru ->
 *       // dogru == true → doğru cevap seçildi
 *   }
 *   anaLayout.addView(gorunum)
 *
 * Davranış:
 *   • n1 adet balık sol grupta, n2 adet balık sağ grupta sıralanır.
 *   • Şıklara o sayı kadar küçük balık ikonu eşlik eder.
 *   • Çocuk şıktan birine dokunduğunda:
 *       - Doğruysa: sağ "?" kutusuna tüm balıklar animation ile birleşir,
 *         yeşil geri bildirim gösterilir, onSonuc(true) çağrılır.
 *       - Yanlışsa: kırmızı geri bildirim gösterilir, onSonuc(false) çağrılır.
 *   • Her çağrıda önceki soru temizlenip yeni soru çizilir.
 */
class FishMathView(context: Context) : FrameLayout(context) {

    // ── Emoji sabitler ────────────────────────────────────────────────────
    companion object {
        private val BALIK_TIPLERI = listOf("🐟", "🐠", "🐡")
        private const val ANIMASYON_ARASI_MS = 80L      // balıklar arası gecikme
        private const val GERI_BILDIRIM_SURE = 1800L    // geri bildirim gösterim süresi
        private const val SONUC_GECIKME_MS = 2200L      // sonuç callback gecikmesi
    }

    // ── Geri çağırma ─────────────────────────────────────────────────────
    private var onSonuc: ((dogru: Boolean) -> Unit)? = null

    // ── İç durum ─────────────────────────────────────────────────────────
    private var cevapVerildi = false
    private var dogruCevap = 0
    private var balikEmoji = "🐟"
    private val handler = Handler(Looper.getMainLooper())

    // ── View referansları ─────────────────────────────────────────────────
    private val anaKonteyner: LinearLayout
    private val soruMetinYazisi: TextView
    private val sol_grup_layout: LinearLayout
    private val sag_grup_layout: LinearLayout
    private val sonuc_grup_layout: LinearLayout
    private val sonucEtiket: TextView
    private val seceneklerLayout: LinearLayout
    private val geriBildirimYazisi: TextView

    init {
        anaKonteyner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(32, 32, 32, 32)
        }
        addView(anaKonteyner, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)

        // ── Başlık ───────────────────────────────────────────────────────
        anaKonteyner.addView(TextView(context).apply {
            text = "Balıkları Sayalım! 🌊"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setShadowLayer(8f, 0f, 3f, Color.BLACK)
        })

        // ── Soru metni: "3 + 5 = ?" ──────────────────────────────────────
        soruMetinYazisi = TextView(context).apply {
            textSize = 38f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setShadowLayer(10f, 0f, 4f, Color.BLACK)
            setPadding(0, 20, 0, 8)
        }
        anaKonteyner.addView(soruMetinYazisi)

        // ── Balık grupları satırı ─────────────────────────────────────────
        val gruplarSatiri = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 8, 0, 8)
        }

        sol_grup_layout = olusturGrupKutusu()
        sag_grup_layout = olusturGrupKutusu()

        val artiYazisi = TextView(context).apply {
            text = "+"
            textSize = 36f
            setTextColor(Color.WHITE)
            setPadding(16, 0, 16, 0)
            typeface = Typeface.DEFAULT_BOLD
        }
        val esitYazisi = TextView(context).apply {
            text = "="
            textSize = 36f
            setTextColor(Color.WHITE)
            setPadding(16, 0, 16, 0)
            typeface = Typeface.DEFAULT_BOLD
        }

        // Sonuç kutusu (başta "?" gösterir)
        sonuc_grup_layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(16, 16, 16, 16)
            background = GradientDrawable().apply {
                cornerRadius = 24f
                setColor(Color.parseColor("#22FFFFFF"))
                setStroke(2, Color.parseColor("#88FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(4, 4, 4, 4) }
            minimumWidth = 120
            minimumHeight = 100
        }
        sonucEtiket = TextView(context).apply {
            text = "?"
            textSize = 40f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        sonuc_grup_layout.addView(sonucEtiket)

        gruplarSatiri.addView(sol_grup_layout)
        gruplarSatiri.addView(artiYazisi)
        gruplarSatiri.addView(sag_grup_layout)
        gruplarSatiri.addView(esitYazisi)
        gruplarSatiri.addView(sonuc_grup_layout)
        anaKonteyner.addView(gruplarSatiri)

        // ── Şıklar ───────────────────────────────────────────────────────
        seceneklerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 8)
        }
        anaKonteyner.addView(seceneklerLayout)

        // ── Geri bildirim yazısı ──────────────────────────────────────────
        geriBildirimYazisi = TextView(context).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(8f, 0f, 3f, Color.BLACK)
            setPadding(0, 8, 0, 0)
        }
        anaKonteyner.addView(geriBildirimYazisi)
    }

    // ════════════════════════════════════════════════════════════════════
    // GENEL API
    // ════════════════════════════════════════════════════════════════════

    /**
     * Yeni bir soru gösterir. Önceki soru otomatik temizlenir.
     *
     * @param n1         Sol gruptaki balık sayısı (1–5 arası önerilir)
     * @param n2         Sağ gruptaki balık sayısı (1–5 arası önerilir)
     * @param secenekler Üç şık (doğru cevap dahil, karışık sırada)
     * @param onSonuc    Çocuk cevap verdiğinde çağrılır (true = doğru)
     */
    fun soruGoster(
        n1: Int,
        n2: Int,
        secenekler: List<Int>,
        onSonuc: (dogru: Boolean) -> Unit
    ) {
        handler.removeCallbacksAndMessages(null)
        this.onSonuc = onSonuc
        this.dogruCevap = n1 + n2
        this.cevapVerildi = false
        this.balikEmoji = BALIK_TIPLERI.random()

        soruMetinYazisi.text = "$n1 + $n2 = ?"
        geriBildirimYazisi.text = ""

        // Grupları sıfırla
        sol_grup_layout.removeAllViews()
        sag_grup_layout.removeAllViews()
        sonuc_grup_layout.removeAllViews()
        sonuc_grup_layout.addView(sonucEtiket.apply { text = "?" })

        // Balıkları sırayla animasyonla ekle
        for (i in 0 until n1) {
            handler.postDelayed({
                sol_grup_layout.addView(olusturBalikView(balikEmoji))
            }, i * ANIMASYON_ARASI_MS)
        }
        for (i in 0 until n2) {
            handler.postDelayed({
                sag_grup_layout.addView(olusturBalikView(balikEmoji))
            }, (n1 + i) * ANIMASYON_ARASI_MS + 120L)
        }

        // Şıkları güncelle
        seceneklerLayout.removeAllViews()
        secenekler.forEach { deger ->
            seceneklerLayout.addView(olusturSecenekButonu(deger, n1, n2))
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // YARDIMCI VIEW OLUŞTURUCULAR
    // ════════════════════════════════════════════════════════════════════

    private fun olusturGrupKutusu(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(12, 12, 12, 12)
        background = GradientDrawable().apply {
            cornerRadius = 20f
            setColor(Color.parseColor("#22FFFFFF"))
            setStroke(2, Color.parseColor("#88FFFFFF"))
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(4, 4, 4, 4) }
        minimumWidth = 90
        minimumHeight = 80
        // Satır taşmalarına izin vermek için FlowLayout yerine wrap kullanmak
        // gerekirse buraya ekleme yapılabilir; 1-5 balık için yeterli.
    }

    private fun olusturBalikView(emoji: String): TextView = TextView(context).apply {
        text = emoji
        textSize = 26f
        gravity = Gravity.CENTER
        setPadding(4, 2, 4, 2)
        scaleX = 0f; scaleY = 0f; alpha = 0f
        post {
            animate()
                .scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(280)
                .setInterpolator(OvershootInterpolator(1.5f))
                .start()
        }
    }

    private fun olusturSecenekButonu(deger: Int, n1: Int, n2: Int): LinearLayout {
        val kapsayici = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(20, 16, 20, 16)
            setPadding(8,4,8,4)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(10, 0, 10, 0) }
            minimumWidth = 100
            isClickable = true; isFocusable = true
        }

        // Büyük sayı
        kapsayici.addView(TextView(context).apply {
            text = deger.toString()
            textSize = 34f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })

        // Küçük balık ikonları (sayı kadar, max 8 göster)
        val gosterilecek = minOf(deger, 8)
        val baliklar = "🐟".repeat(gosterilecek) + if (deger > 8) "…" else ""
        kapsayici.addView(TextView(context).apply {
            text = baliklar
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#DDFFFFFF"))
            maxWidth = 120
        })

        kapsayici.setOnClickListener {
            if (cevapVerildi) return@setOnClickListener
            cevapKontrolEt(deger, kapsayici, n1, n2)
        }

        return kapsayici
    }

    // ════════════════════════════════════════════════════════════════════
    // CEVAP KONTROLÜ ve ANİMASYON
    // ════════════════════════════════════════════════════════════════════

    private fun cevapKontrolEt(secilen: Int, buton: LinearLayout, n1: Int, n2: Int) {
        cevapVerildi = true
        val dogru = secilen == dogruCevap

        // Tüm şıkları devre dışı bırak
        for (i in 0 until seceneklerLayout.childCount) {
            seceneklerLayout.getChildAt(i).isClickable = false
        }

        // Seçilen butonu renklendir
        (buton.background as? GradientDrawable)?.setColor(
            if (dogru) Color.parseColor("#4CAF50") else Color.parseColor("#F44336")
        )

        if (dogru) {
            geriBildirimYazisi.text = "🎉 Harika! Doğru buldun!"
            geriBildirimYazisi.setTextColor(Color.parseColor("#A5D6A7"))
            sonucAnimasyonuGoster(n1, n2)
        } else {
            geriBildirimYazisi.text = "Tekrar say! Doğru cevap: $dogruCevap 🐟"
            geriBildirimYazisi.setTextColor(Color.parseColor("#EF9A9A"))
            // Doğru butonu da yeşil yap
            for (i in 0 until seceneklerLayout.childCount) {
                val child = seceneklerLayout.getChildAt(i) as? LinearLayout ?: continue
                val sayi = (child.getChildAt(0) as? TextView)?.text?.toString()?.toIntOrNull()
                if (sayi == dogruCevap) {
                    (child.background as? GradientDrawable)?.setColor(Color.parseColor("#4CAF50"))
                }
            }
        }

        handler.postDelayed({
            onSonuc?.invoke(dogru)
        }, SONUC_GECIKME_MS)
    }

    /**
     * Doğru cevapta: sonuç kutusuna tüm balıkları birleştirerek gösterir.
     * n1 balık sol renkle, n2 balık farklı tonla eklenir.
     */
    private fun sonucAnimasyonuGoster(n1: Int, n2: Int) {
        sonuc_grup_layout.removeAllViews()

        val toplam = n1 + n2
        for (i in 0 until toplam) {
            // İlk n1 balık orijinal emoji, sonrakiler hafif farklı ton (hue rotate CSS benzeri
            // Android'de doğrudan yok; emoji değişkeni yeterli görsel ayrım sağlar)
            val emoji = if (i < n1) balikEmoji else when (balikEmoji) {
                "🐟" -> "🐠"
                "🐠" -> "🐡"
                else -> "🐟"
            }
            handler.postDelayed({
                sonuc_grup_layout.addView(olusturBalikView(emoji))
            }, i * 90L)
        }

        // Toplam sayıyı animasyonla göster
        handler.postDelayed({
            sonuc_grup_layout.addView(TextView(context).apply {
                text = "$toplam balık ✨"
                textSize = 14f
                setTextColor(Color.parseColor("#FFFDE7"))
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setShadowLayer(4f, 0f, 2f, Color.BLACK)
            })

            // Sonuç kutusunu yeşil yap
            (sonuc_grup_layout.background as? GradientDrawable)?.setColor(
                Color.parseColor("#334CAF50")
            )
            // Kutucuğu büyüt → küçült animasyonu
            val scaleX = ObjectAnimator.ofFloat(sonuc_grup_layout, "scaleX", 1f, 1.15f, 1f)
            val scaleY = ObjectAnimator.ofFloat(sonuc_grup_layout, "scaleY", 1f, 1.15f, 1f)
            AnimatorSet().apply {
                playTogether(scaleX, scaleY)
                duration = 350
                interpolator = OvershootInterpolator()
                start()
            }
        }, toplam * 90L + 150L)
    }
}