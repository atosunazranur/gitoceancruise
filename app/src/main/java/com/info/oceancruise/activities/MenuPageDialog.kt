package com.info.oceancruise.activities
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import com.info.oceancruise.data.CharacterType
import com.info.oceancruise.data.CharacterInfo
import com.info.oceancruise.data.PetType
import com.info.oceancruise.managers.UpgradeTipi
import com.info.oceancruise.managers.UpgradeDurumu
import com.info.oceancruise.managers.UpgradeManager
import com.info.oceancruise.managers.DataManager

/**
 * Pet ve Upgrade dialog sayfalarının UI mantığını barındırır.
 * MenuActivity'den ayrıştırılmıştır.
 */
class MenuPageManager(
    private val context: Context,
    private val activity: Activity,
    private val ui: MenuUIBuilder,
    private val dialogYoneticisi: MenuDialogManager,
    private val upgradeManager: UpgradeManager,
    private val dataManager: DataManager,
    private val karakterListesi: List<CharacterInfo>,
    private val mevcutKarakterIndeksGetter: () -> Int,
    private val onAltinGuncelle: () -> Unit
) {
    // ── Pet sayfası ───────────────────────────────────────────────────────

    fun petlerSayfasiAc() {
        dialogYoneticisi.dialogOlustur("🐾 PETLER", ui.C_PURPLE) { konteyner, _ ->
            val icerik = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(16))
            }
            fun yenile() {
                icerik.removeAllViews()
                val aktifPet = upgradeManager.aktifPetGetir()
                PetType.values().forEach { pet ->
                    icerik.addView(petKartiOlustur(pet, aktifPet) {
                        yenile()
                        onAltinGuncelle()
                    })
                    icerik.addView(ui.spacer(8))
                }
            }
            yenile()
            konteyner.addView(ScrollView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.resources.displayMetrics.heightPixels * 7 / 10
                )
                addView(icerik)
            })
        }
    }

    private fun petKartiOlustur(pet: PetType, aktifPet: PetType?, guncelle: () -> Unit): LinearLayout {
        val sahipMi = upgradeManager.petSatinAldiMi(pet)
        val secili  = aktifPet == pet
        val kart = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
            background = GradientDrawable().apply {
                setColor(when { secili -> Color.parseColor("#0a2030"); sahipMi -> Color.parseColor("#0a1628"); else -> ui.C_CARD })
                cornerRadius = ui.dp(16).toFloat()
                setStroke(if (secili) ui.dp(2) else 1, when { secili -> ui.C_CYAN; sahipMi -> Color.parseColor("#1a3a4a"); else -> ui.C_BORDER })
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            if (!sahipMi) alpha = 0.75f
        }
        val emojiKutu = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(ui.dp(52), ui.dp(52))
            background = ui.ovalBg(if (sahipMi) ui.C_CYAN_DIM else Color.parseColor("#101820"), if (sahipMi) ui.C_CYAN else ui.C_BORDER)
        }
        emojiKutu.addView(ui.makeTextView(pet.emoji, 22f, grav = Gravity.CENTER).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
        kart.addView(emojiKutu)
        val bilgi = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(ui.dp(12), 0, ui.dp(8), 0)
        }
        bilgi.addView(ui.makeTextView(pet.petAdi, 13f, if (sahipMi) ui.C_TEXT else ui.C_TEXT_DIM, bold = true))
        bilgi.addView(ui.makeTextView(pet.aciklama, 9.5f, ui.C_CYAN).apply { setPadding(0, ui.dp(1), 0, ui.dp(2)) })
        bilgi.addView(ui.makeTextView(pet.ozellikAciklamasi, 9f, ui.C_TEXT_DIM))
        kart.addView(bilgi)
        val sagButon = ui.makeTextView(grav = Gravity.CENTER, size = 10f).apply {
            typeface = Typeface.DEFAULT_BOLD
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
            minWidth = ui.dp(80)
        }
        when {
            secili -> {
                sagButon.text = "✦ AKTİF"
                sagButon.setTextColor(Color.BLACK)
                sagButon.background = ui.roundedBg(ui.C_CYAN, 20)
                sagButon.setOnClickListener { upgradeManager.aktifPetAyarla(null); guncelle() }
            }
            sahipMi -> {
                sagButon.text = "SEÇ"
                sagButon.setTextColor(ui.C_CYAN)
                sagButon.background = ui.roundedBg(ui.C_CYAN_DIM, 20, ui.C_CYAN)
                sagButon.setOnClickListener { upgradeManager.aktifPetAyarla(pet); guncelle() }
            }
            else -> {
                sagButon.text = "${pet.fiyat}\n💰"
                sagButon.setTextColor(ui.C_GOLD)
                sagButon.background = ui.roundedBg(Color.parseColor("#1a1200"), 20, ui.C_GOLD)
                sagButon.setOnClickListener {
                    when (upgradeManager.petSatinAl(pet)) {
                        -1   -> Toast.makeText(context, "Yetersiz altın! Gerek: ${pet.fiyat} 💰", Toast.LENGTH_SHORT).show()
                        -2   -> Toast.makeText(context, "Bu pet zaten sahipsin!", Toast.LENGTH_SHORT).show()
                        else -> {
                            upgradeManager.aktifPetAyarla(pet); guncelle(); onAltinGuncelle()
                            Toast.makeText(context, "${pet.emoji} ${pet.petAdi} aktifleştirildi!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        kart.addView(sagButon)
        return kart
    }

    // ── Upgrade sayfası ───────────────────────────────────────────────────

    fun yukseltmelerSayfasiAc(onKarakterSec: (Int) -> Unit) {
        dialogYoneticisi.dialogOlustur("⬆️ YÜKSELTMELER", ui.C_ORANGE) { konteyner, _ ->
            val miniSecici = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(ui.dp(16), ui.dp(8), ui.dp(16), 0)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val icerik = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ui.dp(16), ui.dp(4), ui.dp(16), ui.dp(16))
            }
            fun yenile() {
                icerik.removeAllViews()
                val karakter    = karakterListesi[mevcutKarakterIndeksGetter()]
                val karakterAdi = karakter.type.name
                icerik.addView(ui.makeTextView("${karakter.name} için yükseltmeler", 11f, ui.C_TEXT_DIM, grav = Gravity.CENTER).apply {
                    setPadding(0, 0, 0, ui.dp(12))
                })
                UpgradeTipi.values().forEach { tip ->
                    val durum = upgradeManager.tumDurumlar(karakterAdi).first { it.tip == tip }
                    icerik.addView(upgradeKartiOlustur(karakterAdi, tip, durum) {
                        yenile(); onAltinGuncelle()
                    })
                    icerik.addView(ui.spacer(8))
                }
                miniSecici.removeAllViews()
                karakterListesi.forEachIndexed { i, k ->
                    val kilitAcik = k.type == CharacterType.TERS || dataManager.karakterKiliAcik(k.type.name)
                    val secili    = i == mevcutKarakterIndeksGetter()
                    val kutu = FrameLayout(context).apply {
                        layoutParams = LinearLayout.LayoutParams(ui.dp(38), ui.dp(38)).apply { setMargins(ui.dp(3), 0, ui.dp(3), 0) }
                        background = ui.roundedBg(if (secili) ui.C_CYAN_DIM else ui.C_CARD, 10, if (secili) ui.C_CYAN else ui.C_BORDER, if (secili) 2 else 1)
                        isClickable = kilitAcik; alpha = if (kilitAcik) 1f else 0.4f
                        setOnClickListener {
                            if (kilitAcik) { onKarakterSec(i); yenile() }
                        }
                    }
                    kutu.addView(ImageView(context).apply {
                        setImageResource(k.resId)
                        layoutParams = FrameLayout.LayoutParams(ui.dp(28), ui.dp(22)).apply { gravity = Gravity.CENTER }
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    })
                    miniSecici.addView(kutu)
                }
            }
            yenile()
            konteyner.addView(miniSecici)
            konteyner.addView(ScrollView(context).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.resources.displayMetrics.heightPixels * 7 / 10)
                addView(icerik)
            })
        }
    }

    private fun upgradeKartiOlustur(karakterAdi: String, tip: UpgradeTipi, durum: UpgradeDurumu, guncelle: () -> Unit): LinearLayout {
        val tamMax    = durum.tamMax
        val tipRengi  = upgradeRengiGetir(tip)
        val kart = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
            background = GradientDrawable().apply {
                setColor(ui.C_CARD)
                cornerRadius = ui.dp(14).toFloat()
                setStroke(1, if (tamMax) Color.parseColor("#1a3a20") else ui.C_BORDER)
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val ustSatir = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val emojiKutu = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(ui.dp(42), ui.dp(42))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(40, Color.red(tipRengi), Color.green(tipRengi), Color.blue(tipRengi)))
                setStroke(1, Color.argb(100, Color.red(tipRengi), Color.green(tipRengi), Color.blue(tipRengi)))
            }
        }
        emojiKutu.addView(ui.makeTextView(tip.emoji, 18f, grav = Gravity.CENTER).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
        ustSatir.addView(emojiKutu)
        val bilgiK = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setPadding(ui.dp(10), 0, 0, 0)
        }
        bilgiK.addView(ui.makeTextView(tip.baslik, 12f, if (tamMax) ui.C_GREEN else ui.C_TEXT, bold = true))
        bilgiK.addView(ui.makeTextView(tip.aciklama, 9f, ui.C_TEXT_DIM).apply { setPadding(0, ui.dp(2), 0, 0) })
        ustSatir.addView(bilgiK)
        val rozetSatir = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        for (i in 1..3) {
            rozetSatir.addView(android.view.View(context).apply {
                layoutParams = LinearLayout.LayoutParams(ui.dp(14), ui.dp(14)).apply { setMargins(ui.dp(3), 0, 0, 0) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (i <= durum.seviye) setColor(tipRengi) else { setColor(ui.C_CARD); setStroke(1, ui.C_BORDER) }
                }
            })
        }
        ustSatir.addView(rozetSatir)
        kart.addView(ustSatir)
        kart.addView(android.view.View(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(1)).apply { setMargins(0, ui.dp(8), 0, ui.dp(8)) }
            setBackgroundColor(ui.C_BORDER)
        })
        val seviyeSatir = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        tip.seviyeEtiketleri.forEachIndexed { i, etiket ->
            seviyeSatir.addView(ui.makeTextView(etiket, 9f, if (i < durum.seviye) tipRengi else ui.C_TEXT_DIM, bold = i < durum.seviye, grav = Gravity.CENTER).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                background = GradientDrawable().apply {
                    cornerRadius = ui.dp(6).toFloat()
                    setColor(if (i < durum.seviye) Color.argb(30, Color.red(tipRengi), Color.green(tipRengi), Color.blue(tipRengi)) else Color.TRANSPARENT)
                }
                setPadding(0, ui.dp(3), 0, ui.dp(3))
            })
        }
        kart.addView(seviyeSatir)
        if (!tamMax) {
            val maliyet = durum.sonrakiMaliyet ?: 0
            val yeterli = dataManager.menuAltiniGetir() >= maliyet
            val altSatir = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, ui.dp(8), 0, 0) }
            altSatir.addView(ui.makeTextView("Sonraki: ${durum.sonrakiEtiket}", 10f, ui.C_TEXT_DIM).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            altSatir.addView(ui.makeTextView(
                if (yeterli) "$maliyet 💰  YÜKSELT ▲" else "$maliyet 💰  YETERSİZ",
                10f, if (yeterli) Color.BLACK else ui.C_TEXT_DIM, bold = true, grav = Gravity.CENTER
            ).apply {
                setPadding(ui.dp(12), ui.dp(7), ui.dp(12), ui.dp(7))
                background = GradientDrawable().apply {
                    cornerRadius = ui.dp(16).toFloat()
                    setColor(if (yeterli) tipRengi else ui.C_CARD)
                    if (!yeterli) setStroke(1, ui.C_BORDER)
                }
                isEnabled = yeterli
                setOnClickListener {
                    if (upgradeManager.satinAl(karakterAdi, tip) > 0) {
                        Toast.makeText(context, "✅ ${tip.baslik} yükseltildi!", Toast.LENGTH_SHORT).show()
                        guncelle()
                    }
                }
            })
            kart.addView(altSatir)
        } else {
            kart.addView(ui.makeTextView("✅ MAX SEVİYE", 10f, ui.C_GREEN, bold = true).apply { setPadding(0, ui.dp(8), 0, 0) })
        }
        return kart
    }

    private fun upgradeRengiGetir(tip: UpgradeTipi) = when (tip) {
        UpgradeTipi.HIZ        -> ui.C_CYAN
        UpgradeTipi.ZIRH       -> Color.parseColor("#60a5fa")
        UpgradeTipi.SKILL_CD   -> ui.C_PURPLE
        UpgradeTipi.MAX_CAN    -> ui.C_RED
        UpgradeTipi.SKILL_SURE -> ui.C_ORANGE
    }
}