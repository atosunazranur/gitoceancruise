package com.info.oceancruise.activities

// ════════════════════════════════════════════════════════════════════════
// DÜZELTMELER (MenuActivity):
//
//  FIX-W (WindowLeaked):
//    Sorun: hesapDialogGoster() içindeki dialog, Activity finish() sonrası
//    ekranda asılı kalıyordu → WindowManager$BadTokenException / WindowLeaked.
//    Düzeltme 1: onDestroy() içinde aktifDialog?.dismiss() eklendi.
//    Düzeltme 2: hesapDialogGoster() içinde AlertDialog.Builder'a
//      setOnDismissListener { aktifDialog = null } eklendi (zaten vardı),
//      ve onDestroy() sırası yoneticiler temizlenmeden ÖNCE dialog dismiss
//      edilecek şekilde düzenlendi.
//    Düzeltme 3: cikisYap butonunun onClick'i activity.isFinishing kontrolü
//      eklenmiş — iki kez tetiklenmeyi önler.
//
//  FIX-L (Lifecycle — onResume NPE):
//    altinYazisi ve karakterGorselView isInitialized kontrolü vardı, korundu.
//    Ek olarak ekraniKur() root.post{} içinde isFinishing kontrolü eklendi.
// ════════════════════════════════════════════════════════════════════════

import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.info.oceancruise.R
import com.info.oceancruise.data.CharacterInfo
import com.info.oceancruise.data.CharacterType
import com.info.oceancruise.managers.QuestManager
import com.info.oceancruise.managers.UpgradeManager
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.managers.FirebaseManager
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class MenuActivity : AppCompatActivity() {

    // FIX-W: aktifDialog Activity lifecycle ile senkronize edildi
    private var aktifDialog: AlertDialog? = null

    private lateinit var ui: MenuUIBuilder
    private lateinit var dialogYoneticisi: MenuDialogManager
    private lateinit var sayfaYoneticisi: MenuPageManager

    private lateinit var dataManager: DataManager
    private lateinit var upgradeManager: UpgradeManager
    private lateinit var questManager: QuestManager

    private var mevcutKarakterIndeks = 0

    private val karakterListesi: List<CharacterInfo> = listOf(
        CharacterInfo(CharacterType.TERS,       R.drawable.tersbalik,    0,    "İnatçı Tersyüz",    2, 1),
        CharacterInfo(CharacterType.YILANBAL,   R.drawable.yilanbaligi,  500,  "Elektrikli Kıvrak", 4, 2),
        CharacterInfo(CharacterType.BALINA,     R.drawable.balina,       1000, "Mavi Dev",          1, 3),
        CharacterInfo(CharacterType.YUUNUS,     R.drawable.yuunusbaligi, 1500, "Zeki Gezgin",       3, 4),
        CharacterInfo(CharacterType.YUNUSBALIK, R.drawable.yunusbaligim, 2000, "Altın Yunus",       5, 3),
        CharacterInfo(CharacterType.BALIK,      R.drawable.balik,        5000, "Kral Balık",        5, 5)
    )

    private lateinit var altinYazisi:         TextView
    private lateinit var karakterGorselView:  ImageView
    private lateinit var karakterIsimYazisi:  TextView
    private lateinit var karakterDurumYazisi: TextView
    private lateinit var baslatButon:         TextView
    private lateinit var kilitButon:          TextView
    private lateinit var noktaContainer:      LinearLayout
    private lateinit var yasYazisi:           TextView
    private lateinit var yasBar:              SeekBar

    private var yAnimator: ValueAnimator? = null
    private val bgHandler = Handler(Looper.getMainLooper())

    // ════════════════════════════════════════════════════════════════════
    // LIFECYCLE
    // ════════════════════════════════════════════════════════════════════

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dataManager    = DataManager(this)
        upgradeManager = UpgradeManager(this)
        questManager   = QuestManager(this)
        upgradeManager.aktifPetiDogrula()

        ui = MenuUIBuilder(this)

        dialogYoneticisi = MenuDialogManager(
            context         = this,
            activity        = this,
            ui              = ui,
            dataManager     = dataManager,
            upgradeManager  = upgradeManager,
            questManager    = questManager,
            onAltinGuncelle = { altinYazisi.text = "💰 ${dataManager.menuAltiniGetir()}" }
        )

        sayfaYoneticisi = MenuPageManager(
            context                    = this,
            activity                   = this,
            ui                         = ui,
            dialogYoneticisi           = dialogYoneticisi,
            upgradeManager             = upgradeManager,
            dataManager                = dataManager,
            karakterListesi            = karakterListesi,
            mevcutKarakterIndeksGetter = { mevcutKarakterIndeks },
            onAltinGuncelle            = { altinYazisi.text = "💰 ${dataManager.menuAltiniGetir()}" }
        )

        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        requestedOrientation      = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.statusBarColor     = ui.C_BG_BOT
        window.navigationBarColor = ui.C_BG_BOT

        val root = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(ui.C_BG_TOP, ui.C_BG_MID, ui.C_BG_BOT)
            )
        }
        setContentView(root)

        root.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                root.viewTreeObserver.removeOnGlobalLayoutListener(this)
                root.post {
                    // FIX-L: isFinishing + isDestroyed guard
                    if (!isFinishing && !isDestroyed) ekraniKur(root)
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (::altinYazisi.isInitialized) altinYazisi.text = "💰 ${dataManager.menuAltiniGetir()}"
        if (::karakterGorselView.isInitialized) karakterGunelle()
    }

    override fun onDestroy() {
        // FIX-W: Activity yok edilmeden önce açık dialog varsa kapat.
        // Bu satır WindowLeaked'in birincil nedenidir — YONETİCİLERDEN ÖNCE gelmeli.
        aktifDialog?.dismiss()
        aktifDialog = null

        super.onDestroy()

        yAnimator?.cancel()
        dialogYoneticisi.temizle()
        bgHandler.removeCallbacksAndMessages(null)
    }

    // ════════════════════════════════════════════════════════════════════
    // EKRAN KURULUMU
    // ════════════════════════════════════════════════════════════════════

    private fun ekraniKur(root: FrameLayout) {
        val solSutunGenislik = ui.dp(136)
        val ustBar = ustBarOlustur()
        root.addView(ustBar)

        val ustBarH = ustBar.height.takeIf { it > 0 } ?: ui.dp(64)

        root.addView(View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, ui.dp(1)
            ).apply { topMargin = ustBarH }
            setBackgroundColor(Color.argb(80, 0, 212, 255))
        })

        root.addView(View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ui.dp(1), FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { gravity = Gravity.START; leftMargin = solSutunGenislik - ui.dp(1); topMargin = ustBarH }
            setBackgroundColor(Color.argb(60, 0, 212, 255))
        })

        root.addView(solMenuOlustur(solSutunGenislik, ustBarH))
        root.addView(ortaAlanOlustur(solSutunGenislik, ustBarH))

        yAnimator = ValueAnimator.ofFloat(-12f, 12f).apply {
            duration = 2200; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { karakterGorselView.translationY = it.animatedValue as Float }
            start()
        }

        karakterGunelle()
    }

    // ── Üst bar ───────────────────────────────────────────────────────

    private fun ustBarOlustur(): LinearLayout {
        val ustBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
            setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(
                    Color.parseColor("#005C97"),
                    Color.parseColor("#002F4B"),
                    Color.parseColor("#005C97")
                )
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        ustBar.addView(ustBarIkonButonuOlustur("👤", Color.parseColor("#051224"), Color.parseColor("#00d4ff")) {
            hesapDialogGoster()
        })
        ustBar.addView(ustBarIkonButonuOlustur("⚙️", Color.parseColor("#051224"), Color.parseColor("#1a3048")) {
            dialogYoneticisi.ayarlarDialogGoster()
        })
        ustBar.addView(ustBarIkonButonuOlustur("🏆", Color.parseColor("#1a1200"), Color.parseColor("#3a2800")) {
            dialogYoneticisi.gorevlerDialogGoster()
        })

        ustBar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        ustBar.addView(TextView(this).apply {
            text = "🌊 OCEAN CRUISE"; textSize = 15f; setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); gravity = Gravity.CENTER
            letterSpacing = 0.10f; setShadowLayer(14f, 0f, 0f, Color.parseColor("#00d4ff"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        })

        ustBar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        ustBar.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, ui.dp(10), 0) }
            addView(TextView(this@MenuActivity).apply {
                text = "EN YÜKSEK"; textSize = 8f; setTextColor(Color.parseColor("#3a6a88"))
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER; letterSpacing = 0.06f
            })
            addView(TextView(this@MenuActivity).apply {
                text = "🏅 ${dataManager.enYuksekSkoruGetir()}"; textSize = 13f
                setTextColor(Color.parseColor("#aabbcc"))
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); gravity = Gravity.CENTER
            })
        })

        altinYazisi = ui.makeTextView(
            "💰 ${dataManager.menuAltiniGetir()}", 14f, ui.C_GOLD, bold = true
        ).apply {
            background = ui.roundedBg(Color.parseColor("#1a1200"), 20, Color.parseColor("#3a2800"))
            setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6))
        }
        ustBar.addView(altinYazisi)

        return ustBar
    }

    private fun ustBarIkonButonuOlustur(
        ikon: String,
        bgRenk: Int,
        strokeRenk: Int,
        onClick: () -> Unit
    ) = FrameLayout(this).apply {
        layoutParams = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)).apply {
            setMargins(0, 0, ui.dp(6), 0)
        }
        background = ui.ovalBg(bgRenk, strokeRenk)
        isClickable = true; isFocusable = true
        addView(TextView(this@MenuActivity).apply {
            text = ikon; textSize = 18f; gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
        })
        setOnClickListener { onClick() }
    }

    // ── Sol menü ──────────────────────────────────────────────────────

    private fun solMenuOlustur(solSutunGenislik: Int, ustBarH: Int): LinearLayout {
        val solSutun = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.TOP
            setPadding(ui.dp(6), ui.dp(8), ui.dp(6), ui.dp(8))
            layoutParams = FrameLayout.LayoutParams(
                solSutunGenislik, FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { gravity = Gravity.START or Gravity.TOP; topMargin = ustBarH + ui.dp(4) }
        }

        listOf(
            Triple("⚔️", "KARAKTERLER", ui.C_CYAN)     to { karakterlerSayfasiAc() },
            Triple("🐾", "PETLER",      ui.C_PURPLE)   to { sayfaYoneticisi.petlerSayfasiAc() },
            Triple("⬆️", "YÜKSELTMELER", ui.C_ORANGE)  to {
                sayfaYoneticisi.yukseltmelerSayfasiAc { idx ->
                    mevcutKarakterIndeks = idx
                    karakterGunelle()
                }
            }
        ).forEachIndexed { i, (meta, aksiyon) ->
            if (i > 0) solSutun.addView(ui.spacer(8))
            solSutun.addView(ui.solMenuButonuOlustur(meta.first, meta.second, meta.third, aksiyon))
        }

        return solSutun
    }

    // ── Orta alan ─────────────────────────────────────────────────────

    private fun ortaAlanOlustur(solSutunGenislik: Int, ustBarH: Int): LinearLayout {
        val merkez = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { leftMargin = solSutunGenislik; topMargin = ustBarH }
        }

        merkez.addView(karakterSecimKonteynerOlustur())

        karakterIsimYazisi = ui.makeTextView("", 24f, ui.C_TEXT, bold = true, grav = Gravity.CENTER).apply {
            setShadowLayer(12f, 0f, 4f, Color.parseColor("#00d4ff")); setPadding(0, ui.dp(2), 0, 0)
        }
        merkez.addView(karakterIsimYazisi)

        karakterDurumYazisi = ui.makeTextView("", 12f, ui.C_TEXT_DIM, grav = Gravity.CENTER).apply {
            setPadding(0, 0, 0, ui.dp(4))
        }
        merkez.addView(karakterDurumYazisi)

        noktaContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setPadding(0, 0, 0, ui.dp(6)) }
        }
        merkez.addView(noktaContainer)
        merkez.addView(yasSeciciOlustur())

        baslatButon = TextView(this).apply {
            text = "⚓  DALIŞA BAŞLA"; textSize = 16f
            setTextColor(Color.parseColor("#001824"))
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER; letterSpacing = 0.08f
            background = GradientDrawable().apply {
                setColor(ui.C_CYAN); cornerRadius = ui.dp(28).toFloat()
                setStroke(ui.dp(1), Color.parseColor("#00a0cc"))
            }
            setPadding(ui.dp(40), ui.dp(14), ui.dp(40), ui.dp(14))
            setOnClickListener {
                val karakter  = karakterListesi[mevcutKarakterIndeks]
                val kilitAcik = karakter.type == CharacterType.TERS ||
                        dataManager.karakterKiliAcik(karakter.type.name)
                if (kilitAcik) {
                    startActivity(Intent(this@MenuActivity, MainActivity::class.java).apply {
                        putExtra("USER_AGE",  yasBar.progress)
                        putExtra("CHAR_TYPE", karakter.type.name)
                    })
                }
            }
        }
        merkez.addView(baslatButon, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, ui.dp(8), 0, ui.dp(4)) })

        kilitButon = ui.makeTextView("", 13f, ui.C_GOLD, bold = true, grav = Gravity.CENTER).apply {
            visibility = View.GONE
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0f0a00")); cornerRadius = ui.dp(28).toFloat()
                setStroke(ui.dp(1), ui.C_GOLD)
            }
            setPadding(ui.dp(32), ui.dp(12), ui.dp(32), ui.dp(12))
            setOnClickListener {
                val karakter    = karakterListesi[mevcutKarakterIndeks]
                val mevcutAltin = dataManager.menuAltiniGetir()
                if (mevcutAltin >= karakter.price) {
                    dataManager.karakterKiliAc(karakter.type.name, mevcutAltin - karakter.price)
                    Toast.makeText(this@MenuActivity, "🎉 ${karakter.name} açıldı!", Toast.LENGTH_SHORT).show()
                    karakterGunelle(); altinYazisi.text = "💰 ${dataManager.menuAltiniGetir()}"
                } else {
                    Toast.makeText(this@MenuActivity, "Yetersiz altın! Gerek: ${karakter.price} 💰", Toast.LENGTH_SHORT).show()
                }
            }
        }
        merkez.addView(kilitButon, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, 0, 0, ui.dp(16)) })

        return merkez
    }

    private fun karakterSecimKonteynerOlustur(): FrameLayout {
        val secimContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(120))
        }

        secimContainer.addView(View(this).apply {
            layoutParams = FrameLayout.LayoutParams(ui.dp(180), ui.dp(180)).apply { gravity = Gravity.CENTER }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.argb(18, 0, 212, 255))
            }
        })

        karakterGorselView = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ui.dp(240), ui.dp(140)).apply { gravity = Gravity.CENTER }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        secimContainer.addView(karakterGorselView)

        secimContainer.addView(okButonuOlustur("‹", Gravity.START, -1))
        secimContainer.addView(okButonuOlustur("›", Gravity.END, 1))

        return secimContainer
    }

    private fun okButonuOlustur(label: String, gravSide: Int, yon: Int) = TextView(this).apply {
        text = label; textSize = 44f; setTextColor(Color.parseColor("#00d4ff"))
        typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        setShadowLayer(10f, 0f, 0f, Color.parseColor("#00d4ff"))
        layoutParams = FrameLayout.LayoutParams(ui.dp(64), ui.dp(150)).apply {
            gravity = gravSide or Gravity.CENTER_VERTICAL
        }
        setOnClickListener { karakterDegistir(yon) }
    }

    private fun yasSeciciOlustur(): LinearLayout {
        val yasKonteyner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(ui.dp(40), 0, ui.dp(40), ui.dp(4))
            background = GradientDrawable().apply {
                setColor(Color.argb(30, 0, 20, 50)); cornerRadius = ui.dp(16).toFloat()
                setStroke(1, Color.argb(40, 0, 212, 255))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(ui.dp(16), 0, ui.dp(16), ui.dp(8)) }
        }

        val yasEtiketSatiri = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, ui.dp(8), 0, ui.dp(2)) }
        }
        yasEtiketSatiri.addView(TextView(this).apply {
            text = "🎂"; textSize = 14f; setPadding(0, 0, ui.dp(6), 0)
        })
        yasYazisi = ui.makeTextView("Yaşınızı Seçiniz: 15", 12f, ui.C_TEXT_DIM, grav = Gravity.START).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        yasEtiketSatiri.addView(yasYazisi)
        yasKonteyner.addView(yasEtiketSatiri)

        yasBar = SeekBar(this).apply {
            max = 30; progress = 15
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(32)
            ).apply { setMargins(0, 0, 0, ui.dp(6)) }
            progressDrawable.setColorFilter(ui.C_CYAN, android.graphics.PorterDuff.Mode.SRC_IN)
            thumb.setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    yasYazisi.text = "Yaşınızı Seçiniz: $p"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        yasKonteyner.addView(yasBar)

        return yasKonteyner
    }

    // ════════════════════════════════════════════════════════════════════
    // HESAP DİALOGU
    // ════════════════════════════════════════════════════════════════════

    private fun hesapDialogGoster() {
        // FIX-W: Activity kapanıyorsa dialog açma
        if (isFinishing || isDestroyed) return

        // FIX-W: Daha önce açık dialog varsa önce kapat
        aktifDialog?.dismiss()
        aktifDialog = null

        val kullanici = FirebaseManager.mevcutKullanici
        val isim      = kullanici?.displayName ?: "Misafir Kaptan"
        val email     = kullanici?.email ?: "Misafir hesabı"
        val fotograf  = kullanici?.photoUrl
        val misafirMi = kullanici?.isAnonymous ?: true

        val kapsayici = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        val karti     = hesapKartiOlustur()

        val scrollIcerik = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(8))
        }

        val fotoView = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ui.dp(82), ui.dp(82)).apply { gravity = Gravity.CENTER }
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#051224"))
            }
            setImageResource(android.R.drawable.ic_menu_myplaces)
        }

        scrollIcerik.addView(hesapBaslikOlustur())
        scrollIcerik.addView(hesapYatayBlokOlustur(isim, email, misafirMi, fotoView))
        scrollIcerik.addView(hesapAyiriciOlustur())

        if (fotograf != null) {
            Thread {
                var connection: HttpURLConnection? = null
                var stream: InputStream? = null
                try {
                    connection = (URL(fotograf.toString()).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 5000; readTimeout = 5000; connect()
                    }
                    if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                        stream = connection.inputStream
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) {
                            bgHandler.post {
                                // FIX-W: Callback'e dönerken dialog hâlâ açık mı ve activity sağlıklı mı?
                                if (!isFinishing && !isDestroyed && aktifDialog?.isShowing == true)
                                    fotoView.setImageBitmap(bmp)
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    stream?.close()
                    connection?.disconnect()
                }
            }.apply { name = "AvatarFetch"; isDaemon = true; start() }
        }

        val scrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { bottomMargin = ui.dp(70) }
            addView(scrollIcerik)
        }
        karti.addView(scrollView)
        karti.addView(hesapCikisButonuOlustur())
        kapsayici.addView(karti)

        // FIX-W: setOnDismissListener ile aktifDialog referansını temizle
        aktifDialog = AlertDialog.Builder(this)
            .setView(kapsayici)
            .setOnDismissListener { aktifDialog = null }
            .create()
        aktifDialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        aktifDialog?.show()
        aktifDialog?.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.62).toInt(),
            (resources.displayMetrics.heightPixels * 0.65).toInt()
        )
    }

    // ── Hesap dialog yardımcı metodları ──────────────────────────────

    private fun hesapKartiOlustur() = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#0a1628"))
            cornerRadius = ui.dp(20).toFloat()
            setStroke(ui.dp(2), Color.parseColor("#00d4ff"))
        }
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ).apply { gravity = Gravity.CENTER }
    }

    private fun hesapBaslikOlustur() = TextView(this).apply {
        text = "⚓  KAPTAN PROFİLİ"
        textSize = 13f
        setTextColor(Color.parseColor("#00d4ff"))
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        gravity = Gravity.CENTER
        letterSpacing = 0.12f
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, ui.dp(14)) }
    }

    private fun hesapAyiriciOlustur() = View(this).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#00d4ff"), Color.TRANSPARENT)
        )
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(1)
        ).apply { setMargins(ui.dp(8), 0, ui.dp(8), 0) }
    }

    private fun hesapCikisButonuOlustur() = TextView(this).apply {
        text = "🚪  Hesaptan Çık"
        textSize = 14f
        setTextColor(Color.parseColor("#ff4444"))
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#1a0505"))
            cornerRadius = ui.dp(24).toFloat()
            setStroke(ui.dp(1), Color.parseColor("#ff4444"))
        }
        setPadding(ui.dp(20), ui.dp(13), ui.dp(20), ui.dp(13))
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
            setMargins(ui.dp(16), 0, ui.dp(16), ui.dp(14))
        }
        setOnClickListener {
            // FIX-W: çift tıklama ve finishing guard
            if (isFinishing || isDestroyed) return@setOnClickListener
            aktifDialog?.dismiss(); aktifDialog = null
            FirebaseManager.cikisYap(this@MenuActivity, dataManager)
            startActivity(Intent(this@MenuActivity, LoginActivity::class.java))
            finishAffinity()
        }
    }

    private fun hesapYatayBlokOlustur(
        isim: String,
        email: String,
        misafirMi: Boolean,
        fotoView: ImageView
    ): LinearLayout {
        val yatayBlok = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, ui.dp(14)) }
        }
        yatayBlok.addView(hesapSolBlokOlustur(isim, misafirMi, fotoView))
        yatayBlok.addView(hesapSagBlokOlustur(isim, email, misafirMi))
        return yatayBlok
    }

    private fun hesapSolBlokOlustur(
        isim: String,
        misafirMi: Boolean,
        fotoView: ImageView
    ): LinearLayout {
        val solBlok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, ui.dp(14), 0) }
        }

        val avatarKapsayici = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ui.dp(90), ui.dp(90))
        }
        avatarKapsayici.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#051224"))
                setStroke(ui.dp(2), Color.parseColor("#00d4ff"))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        })
        avatarKapsayici.addView(fotoView)
        solBlok.addView(avatarKapsayici)

        solBlok.addView(TextView(this).apply {
            text = if (misafirMi) "Misafir" else isim.take(10)
            textSize = 10f
            setTextColor(Color.parseColor("#4a8aaa"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, ui.dp(6), 0, 0) }
        })

        return solBlok
    }

    private fun hesapSagBlokOlustur(
        isim: String,
        email: String,
        misafirMi: Boolean
    ): LinearLayout {
        val sagBlok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        sagBlok.addView(TextView(this).apply {
            text = isim
            textSize = 16f
            setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(10f, 0f, 0f, Color.parseColor("#00d4ff"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, ui.dp(3)) }
        })

        sagBlok.addView(TextView(this).apply {
            text = if (misafirMi) "🌊 Misafir hesabı" else email
            textSize = 11f
            setTextColor(Color.parseColor("#4a8aaa"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, ui.dp(10)) }
        })

        sagBlok.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#0d2d45"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, ui.dp(1)
            ).apply { setMargins(0, 0, 0, ui.dp(10)) }
        })

        sagBlok.addView(hesapIstatSatiriOlustur())

        return sagBlok
    }

    private fun hesapIstatSatiriOlustur(): LinearLayout {
        val istatSatiri = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        istatSatiri.addView(istatKutuOlustur("🏅", "${dataManager.enYuksekSkoruGetir()}", "EN YÜKSEK"))
        istatSatiri.addView(istatKutuOlustur("💰", "${dataManager.menuAltiniGetir()}", "ALTIN"))
        return istatSatiri
    }

    private fun istatKutuOlustur(emoji: String, deger: String, etiket: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#051224"))
            cornerRadius = ui.dp(12).toFloat()
            setStroke(1, Color.parseColor("#0d2d45"))
        }
        setPadding(ui.dp(8), ui.dp(10), ui.dp(8), ui.dp(10))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, ui.dp(6), 0)
        }
        addView(TextView(this@MenuActivity).apply {
            text = emoji; textSize = 18f; gravity = Gravity.CENTER
        })
        addView(TextView(this@MenuActivity).apply {
            text = deger; textSize = 14f; setTextColor(Color.WHITE)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); gravity = Gravity.CENTER
        })
        addView(TextView(this@MenuActivity).apply {
            text = etiket; textSize = 9f; setTextColor(Color.parseColor("#3a6a88"))
            gravity = Gravity.CENTER; letterSpacing = 0.08f
        })
    }

    // ════════════════════════════════════════════════════════════════════
    // KARAKTER YÖNETİMİ
    // ════════════════════════════════════════════════════════════════════

    private fun karakterGunelle() {
        val karakter  = karakterListesi[mevcutKarakterIndeks]
        val kilitAcik = karakter.type == CharacterType.TERS ||
                dataManager.karakterKiliAcik(karakter.type.name)

        karakterGorselView.setImageResource(karakter.resId)
        karakterGorselView.alpha = if (kilitAcik) 1f else 0.5f
        if (!kilitAcik) karakterGorselView.setColorFilter(Color.GRAY, android.graphics.PorterDuff.Mode.MULTIPLY)
        else karakterGorselView.clearColorFilter()

        karakterIsimYazisi.text = karakter.name

        if (kilitAcik) {
            karakterDurumYazisi.text = "✦ Hazır"; karakterDurumYazisi.setTextColor(ui.C_GREEN)
            baslatButon.visibility = View.VISIBLE; kilitButon.visibility = View.GONE
        } else {
            karakterDurumYazisi.text = "🔒 Kilitli"; karakterDurumYazisi.setTextColor(ui.C_TEXT_DIM)
            baslatButon.visibility = View.GONE; kilitButon.visibility = View.VISIBLE
            kilitButon.text = "🔓 ${karakter.price} 💰  Kilidi Aç"
        }

        noktaContainer.removeAllViews()
        karakterListesi.forEachIndexed { i, _ ->
            val secili = i == mevcutKarakterIndeks
            val boyut  = if (secili) ui.dp(10) else ui.dp(6)
            noktaContainer.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(boyut, boyut).apply {
                    setMargins(ui.dp(4), ui.dp(2), ui.dp(4), ui.dp(2))
                }
                background = ui.ovalBg(if (secili) ui.C_CYAN else ui.C_BORDER)
            })
        }
    }

    private fun karakterDegistir(yon: Int) {
        mevcutKarakterIndeks = (mevcutKarakterIndeks + yon + karakterListesi.size) % karakterListesi.size
        karakterGunelle()
    }

    // ════════════════════════════════════════════════════════════════════
    // KARAKTERLER SAYFASI
    // ════════════════════════════════════════════════════════════════════

    private fun karakterlerSayfasiAc() {
        dialogYoneticisi.dialogOlustur("⚔️ KARAKTERLER", ui.C_CYAN) { konteyner, dialog ->
            val icerik = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(16))
            }
            karakterListesi.chunked(2).forEach { satirKarakterler ->
                val satir = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 0, 0, ui.dp(10)) }
                }
                satirKarakterler.forEach { satir.addView(karakterKartiOlustur(it, dialog)) }
                if (satirKarakterler.size == 1) satir.addView(
                    View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
                )
                icerik.addView(satir)
            }
            konteyner.addView(ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    resources.displayMetrics.heightPixels * 7 / 10
                )
                addView(icerik)
            })
        }
    }

    private fun karakterKartiOlustur(karakter: CharacterInfo, dialog: AlertDialog? = null): FrameLayout {
        val kilitAcik = karakter.type == CharacterType.TERS ||
                dataManager.karakterKiliAcik(karakter.type.name)
        val secili = mevcutKarakterIndeks == karakterListesi.indexOf(karakter)

        val kart = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ui.dp(150), 1f).apply {
                setMargins(ui.dp(5), 0, ui.dp(5), 0)
            }
            background = GradientDrawable().apply {
                setColor(if (secili) Color.parseColor("#0d2040") else ui.C_CARD)
                cornerRadius = ui.dp(16).toFloat()
                setStroke(if (secili) ui.dp(2) else 1, if (secili) ui.C_CYAN else ui.C_BORDER)
            }
            isClickable = true; isFocusable = true
            setOnClickListener {
                mevcutKarakterIndeks = karakterListesi.indexOf(karakter)
                karakterGunelle(); dialog?.dismiss()
            }
        }

        val ic = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(ui.dp(8), ui.dp(12), ui.dp(8), ui.dp(10))
        }
        ic.addView(ImageView(this).apply {
            setImageResource(karakter.resId)
            layoutParams = LinearLayout.LayoutParams(ui.dp(70), ui.dp(50))
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = if (kilitAcik) 1f else 0.4f
            if (!kilitAcik) setColorFilter(Color.GRAY, android.graphics.PorterDuff.Mode.MULTIPLY)
        })
        ic.addView(ui.makeTextView(
            karakter.name, 11f,
            if (secili) ui.C_CYAN else ui.C_TEXT, bold = true, grav = Gravity.CENTER
        ).apply { setPadding(0, ui.dp(6), 0, ui.dp(3)) })
        ic.addView(ui.yildizBarOlustur(karakter.speedStars, ui.C_CYAN))
        ic.addView(ui.makeTextView(
            text  = if (kilitAcik) if (secili) "✦ Seçili" else "✓ Hazır" else "🔒 ${karakter.price} 💰",
            size  = 9f,
            color = when { secili -> ui.C_CYAN; kilitAcik -> ui.C_GREEN; else -> ui.C_GOLD },
            grav  = Gravity.CENTER
        ).apply { setPadding(0, ui.dp(3), 0, 0) })
        kart.addView(ic)
        return kart
    }
}