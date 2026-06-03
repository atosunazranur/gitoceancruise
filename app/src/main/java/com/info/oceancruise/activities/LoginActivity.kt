package com.info.oceancruise.activities

import android.animation.*
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.info.oceancruise.R
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.managers.FirebaseManager
import kotlin.math.*
import kotlin.random.Random

class LoginActivity : AppCompatActivity() {

    private lateinit var dataManager: DataManager
    private lateinit var googleClient: GoogleSignInClient
    private val RC_GOOGLE = 9001

    private val handler = Handler(Looper.getMainLooper())

    private val density get() = resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private val scaledDensity get() = resources.displayMetrics.scaledDensity
    private fun sp(v: Float) = v * scaledDensity

    private lateinit var rootLayout: FrameLayout
    private lateinit var scrollView: ScrollView
    private lateinit var contentLayout: LinearLayout
    private lateinit var yukleniyor: ProgressBar
    private lateinit var googleBtn: FrameLayout
    private lateinit var anonimBtn: LinearLayout
    private lateinit var animSurface: LoginAnimationSurfaceView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dataManager = DataManager(this)

        var sonBasmaZamani = 0L
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val simdi = System.currentTimeMillis()
                if (simdi - sonBasmaZamani < 2000) finishAffinity()
                else {
                    sonBasmaZamani = simdi
                    Toast.makeText(this@LoginActivity, "Çıkmak için tekrar basın", Toast.LENGTH_SHORT).show()
                }
            }
        })

        val kullanici = FirebaseManager.mevcutKullanici
        if (kullanici != null) { menuye(); return }

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleClient = GoogleSignIn.getClient(this, gso)

        rootLayout = buildScreen()
        setContentView(rootLayout)
        setupListeners()

        handler.postDelayed({ startEntrance() }, 300)
    }

    // ════════════════════════════════════════════════════════════════════
    // EKRAN YAPISI
    // ════════════════════════════════════════════════════════════════════

    private fun buildScreen(): FrameLayout {
        val root = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#00091f"))
        }

        animSurface = LoginAnimationSurfaceView(this, resources.displayMetrics.density)
        root.addView(animSurface, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        scrollView = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        contentLayout = buildContent()
        contentLayout.alpha = 0f
        scrollView.addView(contentLayout)

        root.addView(scrollView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

        return root
    }

    // ════════════════════════════════════════════════════════════════════
    // İÇERİK
    // ════════════════════════════════════════════════════════════════════

    private fun buildContent(): LinearLayout {
        val ekranH = resources.displayMetrics.heightPixels
        val ekranW = resources.displayMetrics.widthPixels

        val dikyPad = when {
            ekranH < 1280 -> dp(12)
            ekranH < 1600 -> dp(20)
            else          -> dp(32)
        }
        val yanPad = when {
            ekranW < 720  -> dp(20)
            ekranW < 1080 -> dp(36)
            else          -> dp(48)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(yanPad, dikyPad, yanPad, dikyPad)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }

        content.addView(buildLogo())
        content.addView(buildTitle())
        content.addView(buildSubtitle())
        content.addView(buildDivider())
        content.addView(buildLoadingBar())
        content.addView(buildGoogleButton())
        content.addView(spacer(dp(12)))
        content.addView(buildGuestButton())
        content.addView(buildFooter())
        content.addView(buildFishRow())

        return content
    }

    // ════════════════════════════════════════════════════════════════════
    // LOGO
    // ════════════════════════════════════════════════════════════════════

    private fun buildLogo(): FrameLayout {
        val ekranH = resources.displayMetrics.heightPixels
        val logoSizeDp = when {
            ekranH < 1280 -> 80
            ekranH < 1600 -> 95
            else          -> 110
        }
        val logoMarginDp = when {
            ekranH < 1280 -> 4
            else          -> 8
        }

        val container = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(logoSizeDp), dp(logoSizeDp)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setMargins(0, dp(logoMarginDp), 0, dp(logoMarginDp))
            }
        }

        container.addView(object : View(this) {
            private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f * density
                color = Color.parseColor("#00d4ff")
            }
            private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f * density
                color = Color.parseColor("#336688")
            }
            init {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            override fun onDraw(canvas: Canvas) {
                val cx = width / 2f; val cy = height / 2f
                val r = minOf(cx, cy) - 3f * density
                canvas.drawCircle(cx, cy, r, ringPaint)
                canvas.drawCircle(cx, cy, r - 9f * density, innerPaint)
            }
        })

        val innerSize = (logoSizeDp * 0.84f).toInt()
        container.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#040e1e"))
                setStroke(dp(2), Color.parseColor("#00d4ff"))
            }
            layoutParams = FrameLayout.LayoutParams(dp(innerSize), dp(innerSize)).apply {
                gravity = Gravity.CENTER
            }
        })

        val emojiSizeSp = when {
            ekranH < 1280 -> 36f
            else          -> 44f
        }
        container.addView(TextView(this).apply {
            text = "🌊"
            textSize = emojiSizeSp
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { gravity = Gravity.CENTER }
        })

        ObjectAnimator.ofPropertyValuesHolder(
            container,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.07f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 1.07f, 1f)
        ).apply {
            duration = 3200
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            startDelay = 600
            start()
        }
        return container
    }

    // ════════════════════════════════════════════════════════════════════
    // BAŞLIK
    // ════════════════════════════════════════════════════════════════════

    private fun buildTitle(): TextView {
        val ekranH = resources.displayMetrics.heightPixels
        val titleSizeSp = when {
            ekranH < 1280 -> 24f
            ekranH < 1600 -> 28f
            else          -> 32f
        }
        return TextView(this).apply {
            text = "OCEAN CRUISE"
            textSize = titleSizeSp
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            letterSpacing = 0.14f
            setShadowLayer(18f, 0f, 0f, Color.parseColor("#00d4ff"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(2), 0, dp(4)) }
        }
    }

    private fun buildSubtitle(): TextView {
        val ekranH = resources.displayMetrics.heightPixels
        val subSizeSp = when {
            ekranH < 1280 -> 11f
            else          -> 13f
        }
        return TextView(this).apply {
            text = "🐟  Denizlerin Derinliklerine Dal  🐟"
            textSize = subSizeSp
            setTextColor(Color.parseColor("#5da8c8"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                val bot = if (ekranH < 1280) dp(12) else dp(20)
                setMargins(0, 0, 0, bot)
            }
        }
    }

    private fun buildDivider(): View = View(this).apply {
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.TRANSPARENT, Color.parseColor("#00d4ff"), Color.TRANSPARENT)
        )
        layoutParams = LinearLayout.LayoutParams(dp(160), dp(1)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            val bot = if (resources.displayMetrics.heightPixels < 1280) dp(12) else dp(20)
            setMargins(0, 0, 0, bot)
        }
    }

    private fun buildLoadingBar(): ProgressBar {
        yukleniyor = ProgressBar(this).apply {
            visibility = View.GONE
            indeterminateTintList = android.content.res.ColorStateList.valueOf(
                Color.parseColor("#00d4ff")
            )
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setMargins(0, 0, 0, dp(12))
            }
        }
        return yukleniyor
    }

    // ════════════════════════════════════════════════════════════════════
    // GOOGLE BUTONU
    // ════════════════════════════════════════════════════════════════════

    private fun buildGoogleButton(): FrameLayout {
        val ekranH = resources.displayMetrics.heightPixels
        val btnH = when {
            ekranH < 1280 -> dp(52)
            else          -> dp(62)
        }
        val radiusDp = btnH / 2

        googleBtn = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, btnH
            )
            isClickable = true; isFocusable = true
            background = GradientDrawable().apply {
                cornerRadius = radiusDp.toFloat()
                setColor(Color.parseColor("#0a2540"))
                setStroke(dp(2), Color.parseColor("#00d4ff"))
            }
            elevation = 6f * density
        }

        val shimmer = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.TRANSPARENT, Color.argb(20, 0, 212, 255), Color.TRANSPARENT)
            ).apply { cornerRadius = radiusDp.toFloat() }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        googleBtn.addView(shimmer)

        val iconSize = if (ekranH < 1280) 18f else 21f
        val textSize = if (ekranH < 1280) 15f else 17f

        googleBtn.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
            addView(TextView(this@LoginActivity).apply {
                text = "🔑"; this.textSize = iconSize; setPadding(0, 0, dp(10), 0)
            })
            addView(TextView(this@LoginActivity).apply {
                text = "Google ile Giriş Yap"; this.textSize = textSize
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.03f
            })
        })

        ObjectAnimator.ofFloat(shimmer, "translationX", -900f, 900f).apply {
            duration = 2600
            repeatCount = ValueAnimator.INFINITE
            startDelay = 1000
            start()
        }
        googleBtn.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(70).start()
            }
            false
        }
        return googleBtn
    }

    // ════════════════════════════════════════════════════════════════════
    // MİSAFİR BUTONU
    // ════════════════════════════════════════════════════════════════════

    private fun buildGuestButton(): LinearLayout {
        val ekranH = resources.displayMetrics.heightPixels
        val btnH = when {
            ekranH < 1280 -> dp(46)
            else          -> dp(54)
        }
        val radiusDp = btnH / 2
        val iconSize = if (ekranH < 1280) 15f else 18f
        val textSize = if (ekranH < 1280) 13f else 15f

        anonimBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, btnH
            )
            isClickable = true; isFocusable = true
            background = GradientDrawable().apply {
                cornerRadius = radiusDp.toFloat()
                setColor(Color.parseColor("#06121e"))
                setStroke(dp(1), Color.parseColor("#1a3a52"))
            }
            addView(TextView(this@LoginActivity).apply {
                text = "👤"; this.textSize = iconSize; setPadding(0, 0, dp(8), 0)
            })
            addView(TextView(this@LoginActivity).apply {
                text = "Misafir Olarak Devam"; this.textSize = textSize
                setTextColor(Color.parseColor("#5a9ab8")); letterSpacing = 0.02f; tag = "guestText"
            })
        }
        anonimBtn.setOnTouchListener { v, ev ->
            val textView = (v as LinearLayout).findViewWithTag<TextView>("guestText")
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(60).start()
                    textView?.setTextColor(Color.parseColor("#00d4ff"))
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(60).start()
                    textView?.setTextColor(Color.parseColor("#5a9ab8"))
                }
            }
            false
        }
        return anonimBtn
    }

    private fun buildFooter(): TextView {
        val ekranH = resources.displayMetrics.heightPixels
        val topMar = if (ekranH < 1280) dp(10) else dp(14)
        return TextView(this).apply {
            text = "Giriş yaparak oyun verilerini bulutta sakla"
            textSize = 11f; setTextColor(Color.parseColor("#2a4a60")); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, topMar, 0, 0) }
        }
    }

    private fun buildFishRow(): LinearLayout {
        val ekranH = resources.displayMetrics.heightPixels
        val rowH = if (ekranH < 1280) dp(28) else dp(38)
        val topMar = if (ekranH < 1280) dp(10) else dp(18)
        val emojiSize = if (ekranH < 1280) 16f else 21f

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, topMar, 0, 0) }
        }
        listOf("🐠", "🐡", "🦈", "🐙", "🐬").forEachIndexed { i, emoji ->
            val fish = TextView(this).apply {
                text = emoji; textSize = emojiSize; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, rowH, 1f); alpha = 0.5f
            }
            row.addView(fish)
            ObjectAnimator.ofFloat(fish, "translationY", 0f, -9f, 0f).apply {
                duration = (2000L + i * 220L); repeatCount = ValueAnimator.INFINITE
                startDelay = 800L + (i * 180L)
                interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                start()
            }
        }
        return row
    }

    private fun spacer(h: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, h)
    }

    // ════════════════════════════════════════════════════════════════════
    // BUTON OLAYLARI
    // ════════════════════════════════════════════════════════════════════

    private fun setupListeners() {
        googleBtn.setOnClickListener {
            setLoading(true)
            googleClient.signOut().addOnCompleteListener {
                startActivityForResult(googleClient.signInIntent, RC_GOOGLE)
            }
        }
        anonimBtn.setOnClickListener {
            setLoading(true)
            FirebaseManager.anonimGirisYap(this@LoginActivity, dataManager) { basarili ->
                runOnUiThread {
                    setLoading(false)
                    if (basarili) menuye()
                    else Toast.makeText(
                        this@LoginActivity,
                        "Misafir girişi başarısız, tekrar deneyin",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun setLoading(show: Boolean) {
        yukleniyor.visibility = if (show) View.VISIBLE else View.GONE
        googleBtn.isEnabled = !show; anonimBtn.isEnabled = !show
        googleBtn.alpha = if (show) 0.45f else 1f; anonimBtn.alpha = if (show) 0.45f else 1f
    }

    // ════════════════════════════════════════════════════════════════════
    // GİRİŞ ANİMASYONU
    // ════════════════════════════════════════════════════════════════════

    private fun startEntrance() {
        if (isFinishing || isDestroyed) return
        contentLayout.translationY = 50f
        contentLayout.animate()
            .alpha(1f).translationY(0f).setDuration(650).setStartDelay(0)
            .setInterpolator(android.view.animation.DecelerateInterpolator(2f)).start()

        for (i in 0 until contentLayout.childCount) {
            val child = contentLayout.getChildAt(i)
            child.alpha = 0f; child.translationY = 24f
            child.animate().alpha(1f).translationY(0f).setDuration(420)
                .setStartDelay(80L + i * 60L)
                .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // GOOGLE SONUCU
    // ════════════════════════════════════════════════════════════════════

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != RC_GOOGLE) return
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                .getResult(ApiException::class.java)
            val idToken = account.idToken ?: run { setLoading(false); return }
            FirebaseManager.googleIleGirisYap(idToken, dataManager) { basarili, _ ->
                if (basarili) runOnUiThread { menuye() }
                else runOnUiThread {
                    setLoading(false)
                    Toast.makeText(this, "Giriş başarısız", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: ApiException) {
            setLoading(false)
            Toast.makeText(this, "Google hatası: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // YARDIMCI
    // ════════════════════════════════════════════════════════════════════

    private fun menuye() {
        startActivity(Intent(this, MenuActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}

// ════════════════════════════════════════════════════════════════════════
// ANİMASYON SURFACEVİEW — OPTİMİZE EDİLDİ
// ════════════════════════════════════════════════════════════════════════

class LoginAnimationSurfaceView(
    context: android.content.Context,
    private val density: Float
) : SurfaceView(context), SurfaceHolder.Callback {

    private data class Bubble(
        var x: Float, var y: Float,
        val size: Float,
        val speed: Float,
        val drift: Float,
        val r: Int, val g: Int, val b: Int,
        var alpha: Float = 0f,
        var alphaDir: Int = 1
    )

    private val bubbles = mutableListOf<Bubble>()
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wavePaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#060f24")
        style = Paint.Style.FILL
    }
    private val wavePaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#030a18")
        style = Paint.Style.FILL
    }
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // FIX-1: LinearGradient cache — her frame'de new oluşturmak yerine bir kere yap
    private var cachedGradient: LinearGradient? = null
    private var cachedW = 0f
    private var cachedH = 0f

    // FIX-2: Path'leri sınıf üyesi yap — her frame'de new Path() yerine reset() kullan
    private val wavePath1 = Path()
    private val wavePath2 = Path()

    // FIX-3: toRemove listesini sınıf üyesi yap — her frame'de new mutableListOf() yerine clear() kullan
    private val toRemove = mutableListOf<Bubble>()

    private var phase = 0f
    @Volatile private var running = false
    private var animThread: Thread? = null

    init {
        holder.addCallback(this)
        setZOrderOnTop(false)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true

        repeat(5) { spawnBubble() }

        animThread = Thread {
            val frameTime = 16L // ~60 FPS

            while (running && holder.surface.isValid) {

                val start = System.currentTimeMillis()

                try {
                    val canvas = holder.lockCanvas(null)
                    drawFrame(canvas)

                    holder.unlockCanvasAndPost(canvas)

                } catch (_: Exception) {
                }

                val elapsed = System.currentTimeMillis() - start
                val sleep = frameTime - elapsed

                if (sleep > 0) {
                    try {
                        Thread.sleep(sleep)
                    } catch (_: Exception) {
                    }
                }
            }
        }.apply {
            priority = Thread.MIN_PRIORITY
            start()
        }
    }
    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, h2: Int) {
        // Boyut değişince gradient cache'i sıfırla
        cachedGradient = null
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        animThread?.interrupt()
        animThread = null
    }

    private fun spawnBubble() {
        val w = width.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels
        val h = height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels
        val size = (6 + Random.nextInt(20)) * density
        bubbles.add(Bubble(
            x = Random.nextFloat() * (w - size),
            y = h + size,
            size = size,
            speed = 1.5f + Random.nextFloat() * 2f,
            drift = (Random.nextFloat() - 0.5f) * 0.8f,
            r = 80 + Random.nextInt(80),
            g = 170 + Random.nextInt(60),
            b = 220 + Random.nextInt(35),
            alpha = 0f
        ))
    }

    private fun drawFrame(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        // FIX-1: Gradient'i yalnızca boyut değişince yeniden oluştur
        if (cachedGradient == null || cachedW != w || cachedH != h) {
            cachedGradient = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    Color.parseColor("#00091f"),
                    Color.parseColor("#001540"),
                    Color.parseColor("#002060"),
                    Color.parseColor("#000d28")
                ),
                null, Shader.TileMode.CLAMP
            )
            cachedW = w
            cachedH = h
            gradPaint.shader = cachedGradient
        }
        canvas.drawRect(0f, 0f, w, h, gradPaint)

        phase += 0.004f

        // FIX-2: Ayrı path nesneleri — reset() ile temizle, new Path() yok
        drawWave(canvas, wavePaint2, wavePath2, w, h, 0.52f, phase, 0.045f)
        drawWave(canvas, wavePaint1, wavePath1, w, h, 0.58f, phase * 1.25f + 1f, 0.038f)

        // FIX-3: toRemove'u clear() ile temizle, her frame'de new list yok
        toRemove.clear()
        val needSpawn = bubbles.size < 7 && Random.nextFloat() < 0.02f

        bubbles.forEach { b ->
            b.y -= b.speed
            b.x += b.drift

            if (b.alphaDir == 1) {
                b.alpha = (b.alpha + 3f).coerceAtMost(85f)
                if (b.alpha >= 85f) b.alphaDir = -1
            } else {
                b.alpha -= 1.5f
            }

            if (b.y < -b.size * 2 || b.alpha <= 0f) toRemove.add(b)
            else drawBubble(canvas, b)
        }
        bubbles.removeAll(toRemove)
        if (needSpawn) spawnBubble()
    }

    private fun drawBubble(canvas: Canvas, b: Bubble) {
        val a = b.alpha.toInt().coerceIn(0, 255)
        bubblePaint.style = Paint.Style.FILL
        bubblePaint.color = Color.argb(12, 140, 210, 255)
        canvas.drawCircle(b.x, b.y, b.size / 2f, bubblePaint)

        bubblePaint.style = Paint.Style.STROKE
        bubblePaint.strokeWidth = 1.4f * density
        bubblePaint.color = Color.argb(a, b.r, b.g, b.b)
        canvas.drawCircle(b.x, b.y, b.size / 2f - density, bubblePaint)

        bubblePaint.style = Paint.Style.FILL
        bubblePaint.color = Color.argb(55, 255, 255, 255)
        val r = b.size / 2f
        canvas.drawCircle(b.x - r * 0.28f, b.y - r * 0.28f, r * 0.18f, bubblePaint)
    }

    // FIX-2: path parametresi dışarıdan alınıyor — içeride new Path() yok
    private fun drawWave(
        canvas: Canvas, p: Paint, path: Path,
        w: Float, h: Float,
        baseY: Float, ph: Float, amp: Float
    ) {
        path.reset()
        path.moveTo(0f, h * baseY)
        var x = 0f
        while (x <= w + 20f) {
            val y = h * baseY + sin(
                (x / w * 2.0 * Math.PI + ph).toFloat()
            ) * (h * amp)
            path.lineTo(x, y)
            x += 24f
        }
        path.lineTo(w, h)
        path.lineTo(0f, h)
        path.close()
        canvas.drawPath(path, p)
    }
}