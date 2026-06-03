package com.info.oceancruise.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import com.info.oceancruise.data.CharacterType
import com.info.oceancruise.data.OceanBiome
import com.info.oceancruise.data.PowerUpType
import com.info.oceancruise.entities.*
import com.info.oceancruise.managers.QuestManager
import com.info.oceancruise.managers.PetManager
import com.info.oceancruise.managers.SoundManager
import com.info.oceancruise.managers.SkillManager
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.utils.BitmapScaler
import com.info.oceancruise.utils.CollisionFlare
import com.info.oceancruise.utils.Confetti
import com.info.oceancruise.utils.FloatingDamage
import kotlin.collections.set
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameMechanicsManager(
    private val context: Context,
    private val durum: GameState,
    private val soundManager: SoundManager,
    private val skillManager: SkillManager,
    private val questManager: QuestManager,
    private val dataManager: DataManager,
    private val dunyaW: Float,
    private val dunyaH: Float,
    private val ekranW: Int,
    private val ekranH: Int,
    private val seciliTip: CharacterType,
    private val petManager: PetManager
) {
    var onBiyomDegisti: ((OceanBiome) -> Unit)? = null
    var upgradeHizCarpani: Float = 1.0f
    private val anaHandler = Handler(Looper.getMainLooper())
    private var saniyeTikBirikimi = 0f
    val fishManager = FishManager(context, durum, ekranW, ekranH, dunyaW, dunyaH)
    val obstacleManager = ObstacleManager(context, durum, dunyaW, dunyaH)

    var firtinaSarstirmaFazi = 0f

    // ── Bitmap delegeleri ─────────────────────────────────────────────────
    var engelBmp: Bitmap
        get() = obstacleManager.engelBmp ?: throw IllegalStateException("engelBmp yüklenmedi")
        set(v) { obstacleManager.engelBmp = v }
    var engelBmpListesi: List<Bitmap>
        get() = obstacleManager.engelBmpListesi; set(v) { obstacleManager.engelBmpListesi = v }
    var normalBalikBmp: Bitmap
        get() = fishManager.normalBalikBmp; set(v) { fishManager.normalBalikBmp = v }
    var ozelBalikBmp: Bitmap
        get() = fishManager.ozelBalikBmp; set(v) { fishManager.ozelBalikBmp = v }

    // FIX: "balıkBmpListesi" (Türkçe ı harfi) → "balikBmpListesi" (ASCII-safe)
    // JVM ve Kotlin derleyicisi Türkçe karakterli alan adlarında erişim sorunları yaratıyordu
    var balikBmpListesi: List<Bitmap>
        get() = fishManager.balikBmpListesi; set(v) { fishManager.balikBmpListesi = v }
    val bmpResIdHaritasi get() = fishManager.bmpResIdHaritasi

    // ── Upgrade değerleri ─────────────────────────────────────────────────
    var upgradeHasarAzaltma:  Float = 0.0f
    var upgradeSkillCooldown: Float = 1.0f
    var upgradeEkstraCan:     Float = 0.0f
    var upgradeSkillSure:     Float = 1.0f

    // ── Oyun parametreleri ────────────────────────────────────────────────
    var hizCarpani   = 1.0f
    var zekaCarpani  = 1.0f
    var zorluKCarpan = 1f

    var sonSeviyeAtlamaSkor  = 0
    var sonrakiSeviyeEsigi   = 300
    var sonBossTetiklemeSkor = 0
    val bossTetiklemeAraligi = 300

    var komboSayisi    = 0
    var komboCarpani   = 1
    var sonDogruZamani = 0L
    val komboPenceresi = 4000L

    var karakterOlcek    = 0.7f
    val maxKarakterOlcek = 1.1f
    val temelEngelHasari = 25f

    fun carpanlariniAta() {
        hizCarpani = upgradeHizCarpani

        zekaCarpani = when (seciliTip) {
            CharacterType.TERS       -> 1.0f
            CharacterType.YILANBAL   -> 1.1f
            CharacterType.BALINA     -> 1.3f
            CharacterType.YUUNUS     -> 1.5f
            CharacterType.YUNUSBALIK -> 1.3f
            CharacterType.BALIK      -> 1.9f
        }
    }

    fun guncelle(
        bossYoneticisi: BossManager,
        questionFlowManager: QuestionFlowManager,
        oyunuBitirCallback: () -> Unit,
        bossGrubunuBaslatCallback: () -> Unit
    ) {
        val petSonuc = petManager.guncelle(bossAktif = durum.bosslar.any { it.aktif })

        if (petSonuc.kopekBossHasarYuzde > 0f) {
            durum.bosslar.filter { it.aktif }.forEach { boss ->
                val oldu = boss.hasarAl(boss.maxHp * (petSonuc.kopekBossHasarYuzde / 100f))
                durum.kayanHasarlar.add(
                    FloatingDamage(
                        boss.x + (boss.bmpSolAl()?.width ?: 0) / 2f,
                        boss.y - 30f,
                        "🦈 -${petSonuc.kopekBossHasarYuzde.toInt()}%",
                        Color.parseColor("#ff6b35"),
                        textScale = 1.0f, velY = 2.0f, fadeSpeed = 5
                    )
                )
                if (oldu) {
                    boss.bitir()
                    if (durum.bosslar.none { it.aktif }) bossYenildiCallback()
                }
            }
        }

        if (durum.duraklatildi || durum.oyunBitti) return
        val karakter = durum.karakter ?: return
        val buzAktif       = durum.gucUpAktifMi(PowerUpType.BUZ)
        val ahtapotDonuyor = petSonuc.ahtapotDonduruyor

        if (karakter.isDead) {
            karakter.vx = 0f; karakter.vy = 0f
            if (durum.mevcutCan <= 0f && !durum.soruGosteriliyor && !durum.oyunBitti)
                questionFlowManager.canKaybiIsle()
            if (!durum.soruGosteriliyor) return
        }

        if (durum.bosslar.any { it.aktif }) {
            if (!buzAktif) bossYoneticisi.guncelle()
            bossYoneticisi.carpismayiKontrolEt()
        } else { durum.bossTitresimSiddeti = 0f }

        if (durum.mevcutCan <= 0f) {
            durum.mevcutCan = 0f
            if (!karakter.isDead) questionFlowManager.canKaybiIsle()
        }

        firtinaSarstirmaFazi += 0.05f

        if (durum.bosslar.none { it.aktif } && durum.skor - sonSeviyeAtlamaSkor >= sonrakiSeviyeEsigi) {
            durum.seviye++
            dataManager.karakterSeviyesiKaydet(karakter.type.name, durum.seviye)
            sonSeviyeAtlamaSkor = durum.skor
            sonrakiSeviyeEsigi = (sonrakiSeviyeEsigi * 1.5f).toInt()
            biyomuGuncelle()
            val maxEkstra = durum.mevcutBiyom.maxEngelEkstra
            if (maxEkstra > 0) repeat((2 + durum.seviye / 2).coerceAtMost(maxEkstra)) {
                obstacleManager.cakismaSizEkle()
            }
        }

        if (durum.bosslar.none { it.aktif } &&
            durum.skor - sonBossTetiklemeSkor >= bossTetiklemeAraligi &&
            durum.skor > 0
        ) {
            sonBossTetiklemeSkor = durum.skor
            bossGrubunuBaslatCallback()
        }

        val temelMaxHiz = durum.karakter?.type?.speed ?: 18f
        val anlikMaxHiz = when {
            durum.bonusModu -> temelMaxHiz * 2f
            skillManager.dashAktif -> temelMaxHiz * upgradeHizCarpani * skillManager.dashHizCarpani
            else -> temelMaxHiz * upgradeHizCarpani
        }
        val sorBonusZorluk = questManager.toplamDogruCevap / 100f
        zorluKCarpan = (1f + durum.skor / 15000f + sorBonusZorluk).coerceAtMost(1.4f)

        karakter.currentScale = karakterOlcek
        karakter.guncelle(dunyaW, dunyaH, anlikMaxHiz)
        karakter.dokunulmazligiGuncelle()
        durum.petBalik?.guncelle(karakter.worldX, karakter.worldY, durum.bosslar)
        if (!buzAktif) durum.arkaplanBaliklari.forEach { it.guncelle() }
        if (durum.gucUpBannerAlfasi > 0) durum.gucUpBannerAlfasi -= 2

        val nadiMiknatizMesafesi = petManager.nadiBalikMiknatizMesafesi
        if (nadiMiknatizMesafesi > 0f) {
            durum.baliklar.filter { it.isRare }.forEach { balik ->
                val dx = karakter.worldX - balik.worldX
                val dy = karakter.worldY - balik.worldY
                val mesafe = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (mesafe < nadiMiknatizMesafesi && mesafe > 1f) {
                    val kuvvet = (1f - mesafe / nadiMiknatizMesafesi) * 10f
                    balik.worldX += (dx / mesafe) * kuvvet
                    balik.worldY += (dy / mesafe) * kuvvet
                }
            }
        }

        if (durum.gucUpAktifMi(PowerUpType.MIKNATIZ)) fishManager.miknatizUygula()

        val kameraLerp = 1f - Math.pow((1f - 0.09f).toDouble(), durum.delta.toDouble()).toFloat()
        durum.camX += ((karakter.worldX - ekranW / 2f).coerceIn(0f, dunyaW - ekranW) - durum.camX) * kameraLerp
        durum.camY += ((karakter.worldY - ekranH / 2f).coerceIn(0f, dunyaH - ekranH) - durum.camY) * kameraLerp

        if (Math.random() < 0.005 && durum.denizAnalari.size < (4 + durum.seviye / 2)) {
            durum.denizAnalari.add(
                Jellyfish(
                    BitmapScaler.dpIleOlcekle(
                        context,
                        BitmapFactory.decodeResource(context.resources, com.info.oceancruise.R.drawable.smallahtapot),
                        65
                    ),
                    dunyaW, dunyaH
                )
            )
        }

        val dondurmaAktif = buzAktif || ahtapotDonuyor
        val jIter = durum.denizAnalari.iterator()
        while (jIter.hasNext()) {
            val j = jIter.next()
            if (!dondurmaAktif) j.guncelle()
            if (j.worldX < -200) { jIter.remove(); continue }
            if (RectF.intersects(karakter.rect, j.rect) &&
                !karakter.isInvincible &&
                !durum.bonusModu &&
                !durum.gucUpAktifMi(PowerUpType.HAYALET) &&
                !dondurmaAktif &&
                !karakter.savruluyor
            ) {
                soundManager.carpmaSesiCal()
                karakter.geriIt(j.worldX, j.worldY)
                hasarHesapla(questionFlowManager)
                durum.carpismaParlama.add(
                    CollisionFlare(
                        karakter.worldX - durum.camX,
                        karakter.worldY - durum.camY,
                        CollisionFlare.Tip.NORMAL
                    )
                )
                durum.sarsintiHedefSiddeti = 14f
                durum.sarsintiZamanlayici = System.currentTimeMillis() + 280L
                durum.seriBalikSayisi = 0
            }
        }

        if (!dondurmaAktif) fishManager.spawnGerekiyorsa()
        fishManager.guncelle(
            buzAktif = dondurmaAktif,
            karakterOlcek = karakterOlcek,
            zorluKCarpan = zorluKCarpan
        ) { balik -> balikYendi(balik, questionFlowManager) }

        val toplamHasarAzaltma = upgradeHasarAzaltma + petManager.engelHasarAzaltmaEkstrasi()
        obstacleManager.carpismayiKontrolEt(
            karakterOlcek = karakterOlcek,
            upgradeHasarAzaltma = toplamHasarAzaltma
        ) {
            soundManager.carpmaSesiCal()
            hasarHesapla(questionFlowManager)
        }

        durum.isikOfseti += 0.02f

        val pIter = durum.balikPartikuller.iterator()
        while (pIter.hasNext()) { val p = pIter.next(); p.guncelle(); if (p.bitti) pIter.remove() }
        val fIter = durum.carpismaParlama.iterator()
        while (fIter.hasNext()) { val f = fIter.next(); f.guncelle(); if (f.bitti) fIter.remove() }

        if (System.currentTimeMillis() < durum.sarsintiZamanlayici)
            durum.sarsintiSiddeti += (durum.sarsintiHedefSiddeti - durum.sarsintiSiddeti) * 0.35f
        else {
            durum.sarsintiSiddeti *= 0.80f
            if (durum.sarsintiSiddeti < 0.5f) durum.sarsintiSiddeti = 0f
        }

        val yazıIter = durum.kayanHasarlar.iterator()
        while (yazıIter.hasNext()) {
            val fd = yazıIter.next()
            fd.y -= fd.velY
            fd.alpha -= fd.fadeSpeed
            if (fd.alpha <= 0) yazıIter.remove()
        }

        if (durum.bonusModu && System.currentTimeMillis() > durum.bonusZamanlayici) {
            durum.bonusModu = false
            karakter.isInvincible = false
        }
        durum.altinAlfa = if (System.currentTimeMillis() < durum.altinGeribildirimiZamani) 200 else 0
        if (durum.basarimAlfasi > 0) durum.basarimAlfasi -= 3
    }

    private fun balikYendi(balik: com.info.oceancruise.entities.Fish, questionFlowManager: QuestionFlowManager) {
        val karakter = durum.karakter ?: return
        val puDolumCarpani = petManager.powerupDolumCarpani

        if (balik.isRare) {
            val ak = 10
            durum.toplamAltin += ak
            questManager.altinKazanildi(ak)
            durum.kayanHasarlar.add(
                FloatingDamage(
                    balik.worldX, balik.worldY,
                    "+10 ALTIN",
                    Color.parseColor("#FFD700"),
                    textScale = 1.4f, velY = 2.0f, fadeSpeed = 3, shakeX = 4f
                )
            )
            durum.altinGeribildirimiZamani = System.currentTimeMillis() + 1000L
            durum.powerUpDoluluklari.keys.toList().forEach { key ->
                durum.powerUpDoluluklari[key] =
                    ((durum.powerUpDoluluklari[key] ?: 0f) + durum.nadiBalikDolumMiktari * puDolumCarpani)
                        .coerceAtMost(1f)
            }
            durum.kayanHasarlar.add(
                FloatingDamage(
                    balik.worldX, balik.worldY - 50f,
                    "⚡ +%${(20 * puDolumCarpani).toInt()} GÜÇLENME!",
                    Color.parseColor("#FF88FF"),
                    textScale = 1.1f, velY = 2.0f, fadeSpeed = 4
                )
            )
        } else {
            val ciftSkor = if (durum.gucUpAktifMi(PowerUpType.CIFT_SKOR)) 2f else 1f
            val sk = (10 * zekaCarpani * ciftSkor * komboCarpani).toInt()
            durum.skor += sk
            durum.kayanHasarlar.add(
                FloatingDamage(
                    balik.worldX, balik.worldY,
                    "+$sk",
                    android.graphics.Color.WHITE,
                    textScale = 0.9f, velY = 2.5f, fadeSpeed = 5, wobble = true
                )
            )

            if (balik.isSpecial || durum.bonusModu) {
                val ak = if (durum.bonusModu) 5 else 1
                durum.toplamAltin += ak
                questManager.altinKazanildi(ak)
                durum.kayanHasarlar.add(
                    FloatingDamage(
                        balik.worldX, balik.worldY - 50f,
                        "+$ak 💰",
                        Color.parseColor("#FFD700"),
                        textScale = 0.9f, velY = 1.8f, fadeSpeed = 5
                    )
                )
            }
        }

        val eskiCan = durum.mevcutCan
        durum.mevcutCan = (durum.mevcutCan + 1f).coerceAtMost(durum.maksimumCan)
        if (durum.mevcutCan > eskiCan) {
            durum.kayanHasarlar.add(
                FloatingDamage(
                    balik.worldX, balik.worldY - 30f,
                    "+1 ❤️",
                    Color.parseColor("#FF6B6B"),
                    textScale = 1.0f, velY = 1.8f, fadeSpeed = 4
                )
            )
        }

        durum.seriBalikSayisi++
        if (karakterOlcek < maxKarakterOlcek) karakterOlcek += 0.005f
        if (durum.seriBalikSayisi >= durum.seriBalikHedefi) {
            durum.toplamSeri++
            durum.seriBalikSayisi = 0
            konfetileriTetikle()
            questManager.seriTamamlandi()
            if (durum.toplamSeri >= durum.seriHedefi) {
                val seriOdulu = 50
                durum.toplamAltin += seriOdulu
                questManager.altinKazanildi(seriOdulu)
                durum.toplamSeri = 0
            }
        }

        durum.oturumToplamBalik++
        soundManager.balikYemeSesiCal()
        skillManager.balikYendi()
    }

    fun bossYenildiCallback() {
        questManager.bossYenildi()
        questManager.altinKazanildi(50)
    }

    fun hasarHesapla(questionFlowManager: QuestionFlowManager) {
        if (durum.gucUpAktifMi(PowerUpType.HAYALET)) return
        val toplamAzaltma = upgradeHasarAzaltma + petManager.engelHasarAzaltmaEkstrasi()
        val azalma = (karakterOlcek - 0.7f) * 15f
        val hasar  = ((temelEngelHasari - azalma) * (1f - toplamAzaltma)).coerceAtLeast(2f)
        val pot    = durum.mevcutCan - hasar
        durum.mevcutCan = when {
            pot <= 0 -> { questionFlowManager.canKaybiIsle(); 0f }
            pot < 1f -> 1f
            else     -> pot
        }
        durum.sarsintiHedefSiddeti = 22f
        durum.sarsintiZamanlayici  = System.currentTimeMillis() + 400L
    }

    fun biyomuGuncelle() {
        val yeniBiyom = OceanBiome.seviyedenBul(durum.seviye)
        if (yeniBiyom == durum.mevcutBiyom) return

        durum.eskiBiyomRenk = durum.mevcutBiyom.bgColor
        durum.mevcutBiyom = yeniBiyom

        obstacleManager.biyomGuncelle(durum.mevcutBiyom.obstacleResIdleri)
        // FIX: balikBmpListesi (ASCII-safe) kullan
        fishManager.balikBmpListesi = durum.mevcutBiyom.balikResIdleri.map { resId ->
            BitmapScaler.dpIleOlcekle(
                context,
                BitmapFactory.decodeResource(context.resources, resId),
                50
            ).also { bmp -> bmpResIdHaritasi[bmp] = resId }
        }
        durum.seviyeAtlamaYaziZamani = System.currentTimeMillis() + 3000L
        durum.yeniBiyomRenk = yeniBiyom.bgColor
        durum.biyomRenkGecisOrani = 0f
        durum.biyomGecisAktif = true
        durum.biyomGecisKariyor = true
        durum.biyomGecisAlfasi = 0

        onBiyomDegisti?.invoke(yeniBiyom)
    }

    fun engelCakismaSizEkle() = obstacleManager.cakismaSizEkle()

    fun konfetileriTetikle() {
        val renkler = intArrayOf(
            Color.RED, Color.YELLOW, Color.GREEN,
            Color.MAGENTA, Color.CYAN, Color.WHITE
        )
        repeat(70) {
            durum.konfetiler.add(Confetti(Random.nextFloat() * ekranW, -50f, renkler.random()))
        }
    }

    fun oyunuSifirla(karakterBmp: Bitmap, kaplumbagaBmp: Bitmap?, denizAnasiBmp: Bitmap) {
        durum.skor = 0
        sonSeviyeAtlamaSkor = 0
        sonBossTetiklemeSkor = 0
        sonrakiSeviyeEsigi = 300
        komboSayisi = 0
        komboCarpani = 1
        val karakter = durum.karakter ?: return
        karakter.isDead = false
        durum.mevcutCan = durum.maksimumCan
        karakterOlcek = 0.7f
        karakter.vx = 0f; karakter.vy = 0f
        karakter.worldX = dunyaW / 2f
        karakter.worldY = dunyaH / 2f
        durum.camX = karakter.worldX - ekranW / 2f
        durum.camY = karakter.worldY - ekranH / 2f
        durum.oturumBaslangicAltini = durum.toplamAltin
        skillManager.sifirla()
        durum.tumunuSifirla()
        zorluKCarpan = 1f
        obstacleManager.bmpleriniYukle(durum.mevcutBiyom.obstacleResIdleri)
        fishManager.baslangicGrubunuOlustur()
        repeat(16) { obstacleManager.cakismaSizEkle() }
    }

    fun petYoneticisiniGetir(): PetManager = petManager
}