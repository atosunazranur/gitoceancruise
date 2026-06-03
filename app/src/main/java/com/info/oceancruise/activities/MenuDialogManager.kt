package com.info.oceancruise.activities

// ════════════════════════════════════════════════════════════════════════
// DONMA DÜZELTMESİ — MenuDialogManager.dialogOlustur()
//
//  SORUN ("Skipped 36/42 frames" + "Choreographer Davey 1015ms"):
//    dialogOlustur() dokunma callback'inden (main thread) senkron olarak
//    çağrılıyordu. AlertDialog.Builder.create() + show() + setLayout()
//    zinciri layout inflation, View ölçümü ve çizim başlatma işlerini
//    aynı anda yapıyor → mevcut dokunma frame'inin içinde tüm bu ağır iş
//    gerçekleşiyor → frame atlandı.
//
//  DÜZELTME:
//    dialogOlustur() içindeki dialog.show() + setLayout() çağrısı
//    Handler(mainLooper).post{} ile bir sonraki frame'e öteleniyor.
//    Böylece:
//    1. Mevcut dokunma frame'i hızla tamamlanır.
//    2. Sonraki frame'de dialog inflate edilip gösterilir.
//    Kullanıcı fark etmez (<16ms gecikme), frame skip ortadan kalkar.
//
//  AYARLAR DİALOGU:
//    ayarlarDialogGoster() da aynı şekilde Handler.post{} ile ötelendi.
//
//  DEĞİŞMEYEN:
//    Tüm dialog içerik, buton mantığı, görev/quest ekranı aynıdır.
// ════════════════════════════════════════════════════════════════════════

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.managers.QuestManager
import com.info.oceancruise.managers.UpgradeManager

class MenuDialogManager(
    private val context: Context,
    private val activity: Activity,
    private val ui: MenuUIBuilder,
    private val dataManager: DataManager,
    private val upgradeManager: UpgradeManager,
    private val questManager: QuestManager,
    private val onAltinGuncelle: () -> Unit,
    private val onJoystickModDegisti: ((mod: String) -> Unit)? = null
) {
    private var aktifDialog: AlertDialog? = null

    // DÜZELTME: Handler ana thread'e post için kullanılıyor
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun AlertDialog.setWidthRatio(ratio: Float) {
        window?.setLayout(
            (context.resources.displayMetrics.widthPixels * ratio).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    fun dialogOlustur(
        baslik: String,
        baslikRenk: Int,
        widthRatio: Float = 0.92f,
        ekstra: (LinearLayout, AlertDialog) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        val konteyner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background  = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0a1628"), Color.parseColor("#050d1a"))
            )
        }
        konteyner.addView(ui.dialogBasligiOlustur(baslik, baslikRenk))

        // Dialog nesnesini önceden oluştur
        val dialog = AlertDialog.Builder(
            context, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar
        ).setView(konteyner).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        ekstra(konteyner, dialog)
        aktifDialog?.dismiss()
        aktifDialog = dialog
        dialog.setOnDismissListener { aktifDialog = null }

        konteyner.addView(ui.kapatButonuOlustur())

        // DÜZELTME: dialog.show() + setLayout() bir sonraki frame'e öteleniyor
        // Böylece mevcut dokunma frame'i frame-skip olmadan tamamlanıyor
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            dialog.show()
            dialog.setWidthRatio(widthRatio)
            konteyner.findViewWithTag<TextView>("kapatBtn")?.setOnClickListener { dialog.dismiss() }
        }
    }

    fun ayarlarDialogGoster() {
        if (activity.isFinishing || activity.isDestroyed) return
        val dp = ui::dp

        val konteyner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(28), dp(32), dp(28))
            background  = ui.roundedBg(Color.parseColor("#0a1628"), 24, Color.parseColor("#1a3048"))
        }

        konteyner.addView(
            ui.makeTextView("⚙️ AYARLAR", 18f, ui.C_CYAN, bold = true, grav = Gravity.CENTER)
                .apply { letterSpacing = 0.08f; setPadding(0, 0, 0, dp(20)) }
        )

        fun toggleSatiri(etiket: String, acik: Boolean, degisti: (Boolean) -> Unit) {
            var durum = acik
            val satir = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity     = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            satir.addView(ui.makeTextView(etiket, 15f).apply {
                layoutParams = LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
            })
            val toggle = ui.makeTextView(grav = Gravity.CENTER, size = 11f).apply {
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(20), dp(8), dp(20), dp(8))
                fun guncelle() {
                    text = if (durum) "AÇIK" else "KAPALI"
                    setTextColor(if (durum) Color.BLACK else ui.C_TEXT_DIM)
                    background = ui.roundedBg(
                        if (durum) ui.C_CYAN else ui.C_CARD, 16,
                        if (!durum) ui.C_BORDER else null
                    )
                }
                guncelle()
                setOnClickListener {
                    durum = !durum
                    degisti(durum)
                    (this as TextView).apply { guncelle() }
                }
            }
            satir.addView(toggle)
            konteyner.addView(satir)
        }

        toggleSatiri("🎵 Müzik",         dataManager.muzikAcikMi()) { dataManager.ayariKaydet("music", it) }
        toggleSatiri("🔊 Ses Efektleri", dataManager.sfxAcikMi())   { dataManager.ayariKaydet("sfx", it) }

        konteyner.addView(android.view.View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
            ).apply { setMargins(0, dp(14), 0, dp(14)) }
            setBackgroundColor(Color.argb(60, 255, 255, 255))
        })

        konteyner.addView(
            ui.makeTextView("🕹️ JOYSTİCK MODU", 13f, ui.C_TEXT_DIM, bold = true, grav = Gravity.CENTER)
                .apply { letterSpacing = 0.06f; setPadding(0, 0, 0, dp(12)) }
        )

        var mevcutMod = dataManager.joystickModuGetir()

        val btnStandart = ui.makeTextView(
            "🎮  STANDART",
            13f,
            if (mevcutMod == DataManager.JOYSTICK_STANDART) Color.BLACK else ui.C_TEXT,
            bold = true,
            grav = Gravity.CENTER
        ).apply {
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = ui.roundedBg(
                if (mevcutMod == DataManager.JOYSTICK_STANDART) ui.C_CYAN else ui.C_CARD,
                14,
                if (mevcutMod == DataManager.JOYSTICK_STANDART) null else ui.C_BORDER
            )
        }

        val btnYon = ui.makeTextView(
            "🧭  YÖN",
            13f,
            if (mevcutMod == DataManager.JOYSTICK_YON) Color.BLACK else ui.C_TEXT,
            bold = true,
            grav = Gravity.CENTER
        ).apply {
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = ui.roundedBg(
                if (mevcutMod == DataManager.JOYSTICK_YON) ui.C_CYAN else ui.C_CARD,
                14,
                if (mevcutMod == DataManager.JOYSTICK_YON) null else ui.C_BORDER
            )
        }

        val aciklamaYazisi = ui.makeTextView(
            modAciklamasi(mevcutMod),
            10f,
            ui.C_TEXT_DIM,
            grav = Gravity.CENTER
        ).apply { setPadding(0, dp(8), 0, 0) }

        fun secMod(mod: String) {
            mevcutMod = mod
            dataManager.joystickModunuKaydet(mod)
            onJoystickModDegisti?.invoke(mod)

            btnStandart.text = "🎮  STANDART"
            btnStandart.setTextColor(if (mod == DataManager.JOYSTICK_STANDART) Color.BLACK else ui.C_TEXT)
            btnStandart.background = ui.roundedBg(
                if (mod == DataManager.JOYSTICK_STANDART) ui.C_CYAN else ui.C_CARD,
                14,
                if (mod == DataManager.JOYSTICK_STANDART) null else ui.C_BORDER
            )

            btnYon.text = "🧭  YÖN"
            btnYon.setTextColor(if (mod == DataManager.JOYSTICK_YON) Color.BLACK else ui.C_TEXT)
            btnYon.background = ui.roundedBg(
                if (mod == DataManager.JOYSTICK_YON) ui.C_CYAN else ui.C_CARD,
                14,
                if (mod == DataManager.JOYSTICK_YON) null else ui.C_BORDER
            )

            aciklamaYazisi.text = modAciklamasi(mod)
        }

        btnStandart.setOnClickListener { secMod(DataManager.JOYSTICK_STANDART) }
        btnYon.setOnClickListener      { secMod(DataManager.JOYSTICK_YON)      }

        val butonSatiri = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER
        }
        butonSatiri.addView(btnStandart, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, dp(10), 0)
        })
        butonSatiri.addView(btnYon, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        konteyner.addView(butonSatiri)
        konteyner.addView(aciklamaYazisi)

        val dialog = AlertDialog.Builder(
            context, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar
        ).setView(konteyner).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        konteyner.addView(
            ui.makeTextView("KAPAT", 13f, ui.C_TEXT_DIM, grav = Gravity.CENTER).apply {
                setPadding(0, dp(16), 0, 0)
                setOnClickListener { dialog.dismiss() }
            }
        )

        // DÜZELTME: show() + setWidthRatio() sonraki frame'e ötelendi
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) return@post
            dialog.show()
            dialog.setWidthRatio(0.58f)
        }
    }

    private fun modAciklamasi(mod: String): String = when (mod) {
        DataManager.JOYSTICK_YON ->
            "Joystick sadece yönü belirler.\nKarakter her zaman tam hızda gider."
        DataManager.JOYSTICK_STANDART ->
            "Joystick hem yönü hem hızı belirler.\nParmak uzaklığı hızı etkiler."
        else -> ""
    }

    fun gorevlerDialogGoster() {
        dialogOlustur("🏆 GÖREVLER & BAŞARIMLAR", ui.C_GOLD, 0.95f) { konteyner, _ ->
            val gorevler       = questManager.tumGorevleriGetir()
            val zincirOzetleri = questManager.zincirOzetleriniGetir()

            val icerik = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ui.dp(16), 0, ui.dp(16), 0)
            }

            fun gorevGrubuEkle(
                baslik: String,
                filteredGorevler: List<com.info.oceancruise.managers.GorevBilgisi>
            ) {
                icerik.addView(ui.kucukBaslikOlustur(baslik))
                val grid = gridKonteynerOlustur()
                filteredGorevler.forEach { gorev ->
                    grid.addKartView(gorevMiniKartiOlustur(gorev) {
                        val kazanilan = questManager.odulAl(gorev.id)
                        if (kazanilan > 0) {
                            onAltinGuncelle()
                            Toast.makeText(context, "🎉 +$kazanilan 💰", Toast.LENGTH_SHORT).show()
                        }
                    })
                }
                icerik.addView(grid)
            }

            gorevGrubuEkle("GÜNLÜK GÖREVLER", gorevler.filter { it.zincirAdi == null })
            zincirOzetleri.forEach { ozet ->
                gorevGrubuEkle(
                    ozet.zincirBasligi.uppercase(),
                    gorevler.filter { it.zincirAdi == ozet.zincirAdi }.sortedBy { it.zincirSirasi ?: 0 }
                )
            }

            konteyner.addView(ScrollView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    context.resources.displayMetrics.heightPixels / 2
                )
                addView(icerik)
            })
        }
    }

    private fun gridKonteynerOlustur() = LinearLayout(context).apply {
        orientation  = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun LinearLayout.addKartView(kart: android.widget.FrameLayout) {
        var sonSatir = if (childCount > 0) getChildAt(childCount - 1) as? LinearLayout else null
        if (sonSatir == null || sonSatir.childCount >= 2) {
            sonSatir = LinearLayout(context).apply {
                orientation  = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            addView(sonSatir)
        }
        sonSatir.addView(kart)
    }

    private fun gorevMiniKartiOlustur(
        gorev: com.info.oceancruise.managers.GorevBilgisi,
        tikla: () -> Unit
    ): android.widget.FrameLayout {
        val kartGenislik = (context.resources.displayMetrics.widthPixels * 0.95f * 0.46f).toInt()
        val kenarlıkRenk = when {
            gorev.odulAlinabilir -> ui.C_GREEN
            gorev.odulAlindi     -> Color.parseColor("#2a3a2a")
            gorev.zincirKilitli  -> Color.parseColor("#222244")
            else                 -> ui.C_BORDER
        }

        val kart = android.widget.FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                kartGenislik, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(ui.dp(5), 0, ui.dp(5), ui.dp(12)) }
            background = GradientDrawable().apply {
                setColor(ui.C_CARD)
                cornerRadius = ui.dp(16).toFloat()
                setStroke(if (gorev.odulAlinabilir) 2 else 1, kenarlıkRenk)
            }
            alpha = if (gorev.zincirKilitli) 0.45f else 1f
            setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
            if (!gorev.zincirKilitli && !gorev.odulAlindi) setOnClickListener { tikla() }
        }

        val ic = LinearLayout(context).apply {
            orientation  = LinearLayout.VERTICAL
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        ic.addView(ui.makeTextView(
            gorev.baslik, 12f,
            if (gorev.odulAlindi) Color.parseColor("#556655") else ui.C_TEXT,
            bold = true
        ).apply { setPadding(0, 0, 0, ui.dp(3)) })

        ic.addView(ui.makeTextView(gorev.aciklama, 9f, ui.C_TEXT_DIM).apply {
            setPadding(0, 0, 0, ui.dp(8))
        })

        val barDis = android.widget.FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(14)
            ).apply { setMargins(0, 0, 0, ui.dp(6)) }
            background = ui.roundedBg(Color.parseColor("#0d1a2a"), 7)
        }
        val barRenk = when {
            gorev.odulAlindi     -> Color.parseColor("#2a4a2a")
            gorev.odulAlinabilir -> ui.C_GREEN
            else                 -> ui.C_CYAN
        }
        val barIc = android.view.View(context).apply {
            background = ui.roundedBg(barRenk, 7)
        }
        barDis.addView(barIc)
        barDis.post {
            barIc.layoutParams = android.widget.FrameLayout.LayoutParams(
                (barDis.width * gorev.ilerlemeYuzdesi).toInt().coerceAtLeast(14),
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        ic.addView(barDis)

        val altSatir = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
        }
        altSatir.addView(ui.makeTextView(
            "${gorev.mevcutDeger}/${gorev.hedefDeger}",
            9f, Color.parseColor("#556677")
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        altSatir.addView(ui.makeTextView(
            when { gorev.odulAlindi -> "✓ Alındı"; gorev.tamamlandi -> "🎁 Al"; else -> "+${gorev.odulAltin} 💰" },
            10f,
            when { gorev.odulAlindi -> Color.parseColor("#445544"); gorev.tamamlandi -> ui.C_GREEN; else -> Color.parseColor("#BA7517") },
            bold = true
        ))
        ic.addView(altSatir)
        kart.addView(ic)
        return kart
    }

    fun temizle() {
        mainHandler.removeCallbacksAndMessages(null)
        aktifDialog?.dismiss()
        aktifDialog = null
    }
}