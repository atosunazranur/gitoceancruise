package com.info.oceancruise.core
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.info.oceancruise.data.CharacterType
import com.info.oceancruise.data.OceanBiome
import com.info.oceancruise.data.Question
import com.info.oceancruise.entities.BackgroundFish
import com.info.oceancruise.entities.Character
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.managers.PetManager
import com.info.oceancruise.managers.QuestManager
import com.info.oceancruise.managers.SkillManager
import com.info.oceancruise.managers.SoundManager
import com.info.oceancruise.managers.UpgradeManager
import com.info.oceancruise.ui.GameScreenRenderer
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.ui.SkillBarRenderer
import com.info.oceancruise.utils.BitmapScaler
import java.lang.ref.WeakReference
import android.app.Activity
import com.info.oceancruise.managers.BiomeMusicManager
import com.info.oceancruise.managers.FirebaseManager
import kotlin.collections.set

class GameView(
    context: Context,
    val seciliTip: CharacterType
) : SurfaceView(context), SurfaceHolder.Callback {

    private val dataManager     = DataManager(context)
    private val soundManager    = SoundManager(context)
    private val muzikYoneticisi = BiomeMusicManager(context, dataManager)
    private val weakActivity    = WeakReference(context as Activity)
    private val skillManager    = SkillManager()
    private val questManager    = QuestManager(context)
    private val upgradeManager  = UpgradeManager(context)
    private val petManager      = PetManager(context, upgradeManager)

    private val dunyaW = 6000f
    private val dunyaH = 4000f
    private val durum  = GameState()

    private lateinit var cizici:           GameScreenRenderer
    private lateinit var skillBarRenderer: SkillBarRenderer

    private val kullaniciyasi: Int =
        weakActivity.get()?.intent?.getIntExtra("USER_AGE", 15) ?: 15

    private lateinit var mekanikYoneticisi:   GameMechanicsManager
    private lateinit var bossYoneticisi:      BossManager
    private lateinit var questionFlowManager: QuestionFlowManager
    private lateinit var inputManager:        InputManager
    private lateinit var gameLoop:            GameLoop

    init {
        holder.addCallback(this)
        durum.enYuksekSkor  = dataManager.enYuksekSkoruGetir()
        durum.toplamAltin   = dataManager.altiniGetir()
        durum.seviye        = dataManager.karakterSeviyesiniGetir(seciliTip.name)
        durum.skor          = 0
        durum.mevcutBiyom   = OceanBiome.seviyedenBul(durum.seviye)
        durum.kucukYasGrubu =
            (weakActivity.get()?.intent?.getIntExtra("USER_AGE", 15) ?: 15) < 7
    }

    override fun surfaceCreated(h: SurfaceHolder) {
        cizici           = GameScreenRenderer(width, height, dunyaW, dunyaH, resources)
        // DÜZELTME: skillBarRenderer burada bir kez oluşturuluyor,
        // bir daha oluşturulmayacak. inputManager aynı instance'ı alacak.
        skillBarRenderer = SkillBarRenderer(width, height)

        mekanikYoneticisi = GameMechanicsManager(
            context, durum, soundManager, skillManager,
            questManager, dataManager,
            dunyaW, dunyaH, width, height, seciliTip,
            petManager
        )

        val karakterAdi = seciliTip.name
        mekanikYoneticisi.upgradeHizCarpani    = upgradeManager.hizCarpani(karakterAdi)
        mekanikYoneticisi.upgradeHasarAzaltma  = upgradeManager.hasarAzaltma(karakterAdi)
        mekanikYoneticisi.upgradeSkillCooldown = upgradeManager.skillCooldownCarpani(karakterAdi)
        mekanikYoneticisi.upgradeEkstraCan     = upgradeManager.ekstraCan(karakterAdi)
        mekanikYoneticisi.upgradeSkillSure     = upgradeManager.skillSureCarpani(karakterAdi)

        mekanikYoneticisi.carpanlariniAta()
        mekanikYoneticisi.onBiyomDegisti = { yeniBiyom ->
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                if (weakActivity.get()?.isFinishing == false) {
                    muzikYoneticisi.biyomMuziginiOyna(yeniBiyom)
                }
            }
        }
        skillManager.cooldownCarpaniniUygula(mekanikYoneticisi.upgradeSkillCooldown)
        skillManager.sureCarpaniniUygula(mekanikYoneticisi.upgradeSkillSure)

        durum.maksimumCan = 50f + mekanikYoneticisi.upgradeEkstraCan
        durum.mevcutCan   = 50f

        durum.komboSifirlaCallback = {
            mekanikYoneticisi.komboSayisi  = 0
            mekanikYoneticisi.komboCarpani = 1
        }

        questionFlowManager = QuestionFlowManager(
            durum, skillManager, questManager, dataManager,
            mekanikYoneticisi, weakActivity, kullaniciyasi,
            petManager
        )

        bossYoneticisi = BossManager(
            durum, soundManager, mekanikYoneticisi, weakActivity, width, height
        )
        bossYoneticisi.soruAkisYoneticisiniAyarla(questionFlowManager)

        // skillBarRenderer burada inject ediliyor — yukarıda oluşturulan instance
        inputManager = InputManager(
            durum                = durum,
            skillManager         = skillManager,
            skillBarRenderer     = skillBarRenderer,
            questionFlowManager  = questionFlowManager,
            weakActivity         = weakActivity,
            dataManager          = dataManager,
            oyunuSifirlaCallback = { oyunuSifirla() },
            getUpgradeHizCarpani = { mekanikYoneticisi.upgradeHizCarpani }
        )

        durum.geribildirimiSonlandirCallback = {
            questionFlowManager.geribildirimiSonlandir(
                biyomuGuncelleCallback = { mekanikYoneticisi.biyomuGuncelle() },
                oyunuBitirCallback     = { oyunuBitir() }
            )
        }

        gameLoop = GameLoop(
            holder     = h,
            onGuncelle = { delta ->
                if (!durum.oyunBitti && !durum.soruGosteriliyor && !durum.odulGosteriliyor) {
                    if (durum.karakter == null) return@GameLoop
                    durum.delta = delta
                    mekanikYoneticisi.guncelle(
                        bossYoneticisi            = bossYoneticisi,
                        questionFlowManager        = questionFlowManager,
                        oyunuBitirCallback        = { oyunuBitir() },
                        bossGrubunuBaslatCallback = { bossYoneticisi.bossGrubunuBaslat() }
                    )
                }
            },
            onCiz = { canvas ->
                if (durum.karakter == null) {
                    canvas.drawColor(android.graphics.Color.parseColor("#001020"))
                    return@GameLoop
                }
                cizici.drawOyun(canvas, durum, skillManager)
            }
        )

        // DÜZELTME: Buradaki ikinci "skillBarRenderer = SkillBarRenderer(width, height)"
        // KALDIRILDI. O satır inputManager'ın tuttuğu referansı geçersiz kılıyordu.

        Thread {
            gorsellerYukle()

            android.os.Handler(android.os.Looper.getMainLooper()).post {
                val activity = weakActivity.get()
                if (activity == null || activity.isFinishing || activity.isDestroyed) {
                    Log.w("GameView", "surfaceCreated post: Activity geçersiz, gameLoop başlatılmıyor.")
                    return@post
                }

                if (!holder.surface.isValid) {
                    Log.w("GameView", "surfaceCreated post: Surface geçersiz, gameLoop başlatılmıyor.")
                    return@post
                }

                if (durum.karakter == null) {
                    Log.e("GameView", "surfaceCreated post: karakter null, gorsellerYukle() başarısız olmuş olabilir.")
                    return@post
                }

                Question.gecmisiTemizle()
                oyunuSifirla()
                muzikYoneticisi.biyomMuziginiOyna(durum.mevcutBiyom)

                if (::gameLoop.isInitialized) {
                    gameLoop.baslat()
                } else {
                    Log.e("GameView", "surfaceCreated post: gameLoop henüz initialize edilmedi.")
                }
            }
        }.also { it.name = "BitmapYukleyici" }.start()
    }

    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, h1: Int) {}

    override fun surfaceDestroyed(h: SurfaceHolder) {
        if (::gameLoop.isInitialized) gameLoop.durdur()
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean =
        if (::inputManager.isInitialized) inputManager.isle(event) else true

    fun joystickModunuGuncelle(mod: String) {
        if (::inputManager.isInitialized) inputManager.joystickModu = mod
    }

    private fun oyunuSifirla() {
        Question.gecmisiTemizle()
        petManager.sifirla()

        dataManager.enYuksekSkoruKaydet(durum.skor)

        val karakterBmp = durum.karakter?.bmp
            ?: mekanikYoneticisi.bmpResIdHaritasi.keys.firstOrNull()

        if (karakterBmp == null) {
            Log.e("GameView", "oyunuSifirla: karakterBmp null — sıfırlama iptal edildi.")
            return
        }

        mekanikYoneticisi.oyunuSifirla(
            karakterBmp   = karakterBmp,
            kaplumbagaBmp = null,
            denizAnasiBmp = karakterBmp
        )

        durum.enYuksekSkor  = dataManager.enYuksekSkoruGetir()
        durum.maksimumCan   = 50f + mekanikYoneticisi.upgradeEkstraCan
        durum.mevcutCan     = 50f

        petManager.petBalikOlustur(
            durum      = durum,
            bmpListesi = mekanikYoneticisi.balikBmpListesi
        )
    }

    private fun oyunuBitir() {
        durum.oyunBitti = true
        durum.bosslar.forEach { it.bitir() }
        durum.bosslar.clear()
        dataManager.enYuksekSkoruKaydet(durum.skor)
        durum.enYuksekSkor = dataManager.enYuksekSkoruGetir()
    }

    private fun gorsellerYukle() {
        try {
            val res           = context.resources
            val karakterResId = when (seciliTip) {
                CharacterType.YILANBAL   -> com.info.oceancruise.R.drawable.yilanbaligi
                CharacterType.YUNUSBALIK -> com.info.oceancruise.R.drawable.yunusbaligim
                CharacterType.BALINA     -> com.info.oceancruise.R.drawable.balina
                CharacterType.YUUNUS     -> com.info.oceancruise.R.drawable.yuunusbaligi
                CharacterType.BALIK      -> com.info.oceancruise.R.drawable.balik
                else                     -> com.info.oceancruise.R.drawable.tersbalik
            }

            val karakterBmp = BitmapScaler.dpIleOlcekle(
                context, BitmapFactory.decodeResource(res, karakterResId), 100
            )
            val engelBmpListesi = durum.mevcutBiyom.obstacleResIdleri.map { resId ->
                BitmapScaler.dpIleOlcekle(context, BitmapFactory.decodeResource(res, resId), 70)
            }
            mekanikYoneticisi.engelBmpListesi = engelBmpListesi
            mekanikYoneticisi.engelBmp        = engelBmpListesi.first()

            val normalBalikBmp = BitmapScaler.dpIleOlcekle(
                context, BitmapFactory.decodeResource(res, com.info.oceancruise.R.drawable.sarimbalik), 50
            )
            val ozelBalikBmp = BitmapScaler.dpIleOlcekle(
                context, BitmapFactory.decodeResource(res, com.info.oceancruise.R.drawable.kucucukbalik), 45
            )
            mekanikYoneticisi.normalBalikBmp = normalBalikBmp
            mekanikYoneticisi.ozelBalikBmp   = ozelBalikBmp
            mekanikYoneticisi.bmpResIdHaritasi[normalBalikBmp] = com.info.oceancruise.R.drawable.sarimbalik
            mekanikYoneticisi.bmpResIdHaritasi[ozelBalikBmp]   = com.info.oceancruise.R.drawable.kucucukbalik

            mekanikYoneticisi.balikBmpListesi = durum.mevcutBiyom.balikResIdleri.map { resId ->
                BitmapScaler.dpIleOlcekle(context, BitmapFactory.decodeResource(res, resId), 50)
                    .also { bmp -> mekanikYoneticisi.bmpResIdHaritasi[bmp] = resId }
            }

            durum.kupaBmp = Bitmap.createScaledBitmap(
                BitmapFactory.decodeResource(res, com.info.oceancruise.R.drawable.yuksekscore),
                60, 60, true
            )

            durum.karakter = Character(karakterBmp, dunyaW / 2f, dunyaH / 2f, seciliTip)

            repeat(40) {
                durum.arkaplanBaliklari.add(
                    BackgroundFish(mekanikYoneticisi.balikBmpListesi.random(), "fish", dunyaW, dunyaH)
                )
            }

        } catch (e: Exception) {
            Log.e("GameView", "gorsellerYukle hatası: ${e.message}", e)
        }
    }

    fun pause() {
        dataManager.altiniKaydet(durum.toplamAltin)
        muzikYoneticisi.duraklat()

        if (FirebaseManager.girisYapildi) {
            val seviyeler = listOf("TERS","YILANBAL","BALINA","YUUNUS","YUNUSBALIK","BALIK")
                .associateWith { dataManager.karakterSeviyesiniGetir(it) }

            FirebaseManager.profilKaydet(
                altın              = durum.toplamAltin,
                enYuksekSkor       = dataManager.enYuksekSkoruGetir(),
                seviyeler          = seviyeler,
                karakterKilitleri  = seviyeler.keys.associateWith {
                    dataManager.karakterKiliAcik(it)
                },
                upgradeler         = dataManager.tumUpgradeleriGetir()
            )

            if (durum.oyunBitti) {
                FirebaseManager.skoruGonder(
                    skor          = durum.skor,
                    kullaniciAdi  = FirebaseManager.mevcutKullanici?.displayName ?: "Misafir",
                    karakterTipi  = seciliTip.name
                )
            }
        }

        if (::gameLoop.isInitialized) gameLoop.durdur()
    }

    fun resume() {
        if (::inputManager.isInitialized) {
            inputManager.joystickModu = dataManager.joystickModuGetir()
        }
        muzikYoneticisi.devamEt()

        if (::gameLoop.isInitialized) gameLoop.baslat()
    }

    fun temizle() {
        soundManager.temizle()
        if (::gameLoop.isInitialized) gameLoop.durdur()
        try { if (holder.surface.isValid) holder.surface.release() } catch (_: Exception) {}
    }

    val toplamAltin get() = durum.toplamAltin
}