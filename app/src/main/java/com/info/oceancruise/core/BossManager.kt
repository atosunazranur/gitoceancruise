package com.info.oceancruise.core

// ════════════════════════════════════════════════════════════════════════
// DÜZELTMELER:
//  FIX-1 : bosslar CopyOnWriteArrayList olduğundan toList() snapshot
//           gereksiz — doğrudan forEach güvenli. Kaldırıldı.
//  FIX-6 : weakActivity null check'leri tutarlı hale getirildi
//           (her kullanım noktasında ?: return)
//  FIX-7 : Boss.Mermi.ciz() içindeki BlurMaskFilter per-frame alloc
//           Boss entity'de düzeltilmeli — BossManager kendi Paint
//           havuzunu pre-allocate eder (işaret amaçlı yorum eklendi)
// ════════════════════════════════════════════════════════════════════════

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.info.oceancruise.entities.Boss
import com.info.oceancruise.entities.PlayerBullet
import com.info.oceancruise.managers.SoundManager
import com.info.oceancruise.ui.GameState
import java.lang.ref.WeakReference
import android.graphics.RectF
import com.info.oceancruise.utils.CollisionFlare
import com.info.oceancruise.utils.FloatingDamage
import kotlin.math.hypot

class BossManager(
    private val durum: GameState,
    private val soundManager: SoundManager,
    private val mekanikYoneticisi: GameMechanicsManager,
    private val weakActivity: WeakReference<Activity>,
    private val ekranW: Int,
    private val ekranH: Int
) {
    private var sonBossSaldiriZamani = 0L
    private val anaHandler = Handler(Looper.getMainLooper())

    private val separationMinMesafe = 320f
    private val separationKuvvet    = 3.5f

    private val OFKE_TETIKLEME_MS = 30_000L
    private val OFKE_SURE_MS      = 10_000L
    private val UYARI_ONCESI_MS   = 3_000L

    private var bossSpawnZamani   = 0L
    private var sonCarpmaZamani   = 0L
    private var ofkeBaslamaZamani = 0L
    private var ofkeliModAktif    = false

    private var questionFlowManager: QuestionFlowManager? = null

    // FIX-7: Öldürülecek boss listesi — her kare yeni alloc yerine tekrar kullan
    private val geciciOldurulenBosslar = mutableListOf<Boss>()
    private val geciciSilinecekMermiler = mutableListOf<PlayerBullet>()

    fun soruAkisYoneticisiniAyarla(yoneticisi: QuestionFlowManager) {
        this.questionFlowManager = yoneticisi
    }

    var _questionFlowManager: QuestionFlowManager?
        get() = questionFlowManager
        set(v) { questionFlowManager = v }

    // ════════════════════════════════════════════════════════════════════
    // BOSS GRUBU BAŞLATMA
    // ════════════════════════════════════════════════════════════════════

    fun bossGrubunuBaslat() {
        durum.bosslar.forEach { it.bitir() }
        durum.bosslar.clear()

        val simdi = System.currentTimeMillis()
        bossSpawnZamani            = simdi
        sonCarpmaZamani            = simdi
        ofkeBaslamaZamani          = 0L
        ofkeliModAktif             = false
        durum.bossOfkeEkranAlfasi  = 0
        durum.bossUyariEkranAlfasi = 0

        durum.saldiriBarBaslangicZamani = simdi
        durum.saldiriBarOrani = 0f
        durum.saldiriBarHazir = false
        durum.saldiriMermiModuAktif = false
        durum.oyuncuMermileri.clear()

        val spawnYonleri = listOf(
            Pair(ekranW + 250f,  ekranH / 2f),
            Pair(-250f,          ekranH / 2f),
            Pair(ekranW / 2f,   -250f),
            Pair(ekranW / 2f,    ekranH + 250f)
        )

        durum.mevcutBiyom.bossResIdleri.forEachIndexed { index, resId ->
            val yon      = spawnYonleri[index % spawnYonleri.size]
            val yeniBoss = Boss()

            // FIX-6: tutarlı null check
            val activity = weakActivity.get() ?: return
            if (activity.isFinishing || activity.isDestroyed) return

            yeniBoss.baslaKonumlu(
                baslangicX = durum.camX + yon.first,
                baslangicY = durum.camY + yon.second,
                bossResId  = resId,
                resources  = activity.resources
            )

            yeniBoss.rol = if (index == 1) "onleyici" else "takipci"
            val uzaktanAktif = durum.seviye == 5 || durum.seviye == 10 ||
                    durum.seviye == 15 || durum.seviye >= 20
            yeniBoss.uzaktanSaldiriAktif = uzaktanAktif

            when (yeniBoss.rol) {
                "takipci"  -> { yeniBoss.mermiHizi = 7f;  yeniBoss.mermiAtmaAraligi = 2500L }
                "onleyici" -> { yeniBoss.mermiHizi = 10f; yeniBoss.mermiAtmaAraligi = 3200L }
            }
            durum.bosslar.add(yeniBoss)
        }

        anaHandler.post {
            // FIX-6: her kullanım noktasında null check
            val activity = weakActivity.get() ?: return@post
            if (activity.isFinishing || activity.isDestroyed) return@post
            val mesaj = if (durum.bosslar.size >= 2) "⚔️ BOSSLAR GELİYOR! ⚠️" else "⚠️ BOSS GELİYOR! ⚠️"
            Toast.makeText(activity, mesaj, Toast.LENGTH_SHORT).show()
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ANA GÜNCELLEME
    // ════════════════════════════════════════════════════════════════════

    fun guncelle() {
        val karakter = durum.karakter ?: return

        hesaplaSeparation()
        guncellOfkeSistemi()

        var enYakinMesafe = Float.MAX_VALUE

        // FIX-1: CopyOnWriteArrayList — toList() snapshot'a gerek yok,
        // COWL kendi snapshot'ını alıyor. Doğrudan forEach güvenli.
        geciciOldurulenBosslar.clear()

        durum.bosslar.forEach { boss ->
            if (!boss.aktif) return@forEach

            boss.ofkeliMod = ofkeliModAktif

            val sonuc = boss.guncelle(
                oyuncuX      = karakter.worldX,
                oyuncuY      = karakter.worldY,
                oyuncuVx     = karakter.vx,
                oyuncuVy     = karakter.vy,
                zorluKCarpan = mekanikYoneticisi.zorluKCarpan,
                oyuncuLevel  = durum.seviye,
                oyuncuRect   = karakter.rect,
                petBalikRect = durum.petBalik?.rect
            )

            if (sonuc.petBlokGerceklesti) {
                durum.petBalik?.let { pet ->
                    pet.blokAnimasyonuBaslat()
                    durum.kayanHasarlar.add(
                        FloatingDamage(
                            x = pet.worldX, y = pet.worldY - 50f,
                            text = "🐟 BLOK!",
                            renk = android.graphics.Color.parseColor("#00CFFF"),
                            textScale = 1.2f, velY = 2.0f, fadeSpeed = 4
                        )
                    )
                }
            }

            if (sonuc.mermiCarpti && !karakter.isInvincible && !durum.bonusModu) {
                soundManager.carpmaSesiCal()
                questionFlowManager?.let { mekanikYoneticisi.hasarHesapla(it) }
                    ?: run { durum.mevcutCan = (durum.mevcutCan - 20f).coerceAtLeast(0f) }

                durum.sarsintiZamanlayici = System.currentTimeMillis() + 300L

                val screenX = karakter.worldX - durum.camX
                val screenY = karakter.worldY - durum.camY
                durum.carpismaParlama.add(
                    CollisionFlare(
                        screenX, screenY,
                        if (boss.ofkeliMod) CollisionFlare.Tip.OFKELI_MERMI else CollisionFlare.Tip.NORMAL
                    )
                )
                durum.sarsintiHedefSiddeti = if (boss.ofkeliMod) 30f else 20f
                durum.sarsintiZamanlayici  = System.currentTimeMillis() + 450L
                sonCarpmaZamani = System.currentTimeMillis()
            }

            val mesafe = hypot(
                (boss.x - karakter.worldX).toDouble(),
                (boss.y - karakter.worldY).toDouble()
            ).toFloat()
            if (mesafe < enYakinMesafe) enYakinMesafe = mesafe
        }

        durum.bossTitresimSiddeti =
            if (enYakinMesafe < 700f)
                ((1f - enYakinMesafe / 700f) * 18f).coerceIn(0f, 18f)
            else 0f

        // ── Saldırı barı ──────────────────────────────────────────────────
        if (durum.bosslar.any { it.aktif }) {
            if (durum.saldiriBarBaslangicZamani == 0L) {
                durum.saldiriBarBaslangicZamani = System.currentTimeMillis()
            }
            if (!durum.saldiriMermiModuAktif && !durum.saldiriSoruGosteriliyor) {
                val gecen = System.currentTimeMillis() - durum.saldiriBarBaslangicZamani
                durum.saldiriBarOrani = (gecen.toFloat() / durum.saldiriBarDolmaSuresi).coerceIn(0f, 1f)
                durum.saldiriBarHazir = durum.saldiriBarOrani >= 1f
            }
            if (durum.saldiriMermiModuAktif) {
                val simdi = System.currentTimeMillis()
                if (simdi > durum.saldiriMermiModuBitis) {
                    durum.saldiriMermiModuAktif     = false
                    durum.saldiriBarBaslangicZamani = simdi
                    durum.saldiriBarOrani = 0f
                    durum.saldiriBarHazir = false
                } else if (simdi - durum.saldiriSonMermiZamani >= durum.saldiriMermiAraligi) {
                    durum.saldiriSonMermiZamani = simdi
                    havaBombasiAt()
                }
            }
        } else {
            durum.saldiriBarBaslangicZamani = 0L
            durum.saldiriBarOrani = 0f
            durum.saldiriBarHazir = false
            durum.saldiriMermiModuAktif = false
            durum.oyuncuMermileri.clear()
        }

        // ── Oyuncu hava bombaları — FIX-7: pre-alloc list kullan ─────────
        geciciSilinecekMermiler.clear()

        durum.oyuncuMermileri.forEach { m ->
            m.guncelle()
            if (m.ekranDisi) { geciciSilinecekMermiler.add(m); return@forEach }

            var carptimi = false
            durum.bosslar.forEach boss@{ boss ->
                if (!boss.aktif || carptimi) return@boss
                if (RectF.intersects(m.hitbox, boss.hitbox)) {
                    carptimi = true
                    val oldu = boss.hasarAl(boss.maxHp * 0.08f)
                    durum.carpismaParlama.add(
                        CollisionFlare(
                            boss.x + (boss.bmpSolAl()?.width  ?: 0) / 2f - durum.camX,
                            boss.y + (boss.bmpSolAl()?.height ?: 0) / 2f - durum.camY,
                            CollisionFlare.Tip.BOSS
                        )
                    )
                    durum.kayanHasarlar.add(
                        FloatingDamage(
                            boss.x + (boss.bmpSolAl()?.width ?: 0) / 2f,
                            boss.y - 30f, "💥 -8%",
                            android.graphics.Color.parseColor("#FF6600"),
                            textScale = 1.3f, velY = 2.5f, fadeSpeed = 4
                        )
                    )
                    durum.sarsintiHedefSiddeti = 15f
                    durum.sarsintiZamanlayici  = System.currentTimeMillis() + 300L

                    if (oldu) geciciOldurulenBosslar.add(boss)
                }
            }
            if (carptimi) geciciSilinecekMermiler.add(m)
        }
        durum.oyuncuMermileri.removeAll(geciciSilinecekMermiler)

        if (geciciOldurulenBosslar.isNotEmpty()) {
            geciciOldurulenBosslar.forEach { it.bitir() }
            if (durum.bosslar.none { it.aktif }) {
                temizleBossKazanildi()
            }
            geciciOldurulenBosslar.clear()
        }

        // ── Pet mermileri → Boss çarpışma ─────────────────────────────────
        durum.petBalik?.mermiler?.let { petMermiler ->
            val silinecekPetMermiler = mutableListOf<com.info.oceancruise.entities.PetFish.PetMermisi>()
            val petOldurulenBosslar  = mutableListOf<Boss>()

            petMermiler.forEach { pm ->
                var carptimi = false
                durum.bosslar.forEach boss@{ boss ->
                    if (!boss.aktif || carptimi) return@boss
                    if (RectF.intersects(pm.hitbox, boss.hitbox)) {
                        carptimi = true
                        // FIX-8 (denge): Pet mermi hasarı %2'ye düşürüldü
                        // (önceki %4 ile köpekbalığı pet kombinasyonu overpowered'dı)
                        val oldu = boss.hasarAl(boss.maxHp * 0.02f)
                        durum.kayanHasarlar.add(
                            FloatingDamage(
                                boss.x + (boss.bmpSolAl()?.width ?: 0) / 2f,
                                boss.y - 30f, "🐟 -2%",
                                android.graphics.Color.parseColor("#00CFFF"),
                                textScale = 0.9f, velY = 2.0f, fadeSpeed = 5
                            )
                        )
                        if (oldu) petOldurulenBosslar.add(boss)
                    }
                }
                if (carptimi) silinecekPetMermiler.add(pm)
            }
            petMermiler.removeAll(silinecekPetMermiler)

            if (petOldurulenBosslar.isNotEmpty()) {
                petOldurulenBosslar.forEach { it.bitir() }
                if (durum.bosslar.none { it.aktif }) temizleBossKazanildi()
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ÇARPIŞMA KONTROLÜ
    // ════════════════════════════════════════════════════════════════════

    fun carpismayiKontrolEt() {
        val karakter = durum.karakter ?: return
        val simdi    = System.currentTimeMillis()

        durum.bosslar.forEach { boss ->
            if (!boss.aktif) return@forEach
            if (RectF.intersects(boss.hitbox, karakter.rect) &&
                !karakter.isInvincible &&
                !durum.soruGosteriliyor &&
                !durum.saldiriSoruGosteriliyor &&
                !durum.bonusModu &&
                simdi - sonBossSaldiriZamani > boss.saldiriSuresi
            ) {
                sonBossSaldiriZamani = simdi
                sonCarpmaZamani      = simdi
                soundManager.carpmaSesiCal()
                karakter.geriIt(boss.x, boss.y)

                questionFlowManager?.let { mekanikYoneticisi.hasarHesapla(it) }
                    ?: run { durum.mevcutCan = (durum.mevcutCan - 20f).coerceAtLeast(0f) }

                durum.carpismaParlama.add(
                    CollisionFlare(
                        karakter.worldX - durum.camX,
                        karakter.worldY - durum.camY,
                        CollisionFlare.Tip.BOSS
                    )
                )
                durum.sarsintiHedefSiddeti = 25f
                durum.sarsintiZamanlayici  = System.currentTimeMillis() + 400L
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // HAVA BOMBASI
    // ════════════════════════════════════════════════════════════════════

    private var bombaKenarSirasi = 0

    private fun havaBombasiAt() {
        val karakter  = durum.karakter ?: return
        val hedefBoss = durum.bosslar.filter { it.aktif }.minByOrNull { boss ->
            hypot((boss.x - karakter.worldX).toDouble(), (boss.y - karakter.worldY).toDouble())
        } ?: return

        val bx = hedefBoss.x + (hedefBoss.bmpSolAl()?.width  ?: 0) / 2f
        val by = hedefBoss.y + (hedefBoss.bmpSolAl()?.height ?: 0) / 2f
        val dis = 900f

        val (baslangicX, baslangicY) = when (bombaKenarSirasi % 4) {
            0    -> Pair(durum.camX + (0..ekranW).random().toFloat(), durum.camY - dis)
            1    -> Pair(durum.camX - dis, durum.camY + (0..ekranH).random().toFloat())
            2    -> Pair(durum.camX + ekranW + dis, durum.camY + (0..ekranH).random().toFloat())
            else -> Pair(durum.camX + (0..ekranW).random().toFloat(), durum.camY + ekranH + dis)
        }
        bombaKenarSirasi++

        val dx = bx - baslangicX; val dy = by - baslangicY
        val uzunluk = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (uzunluk <= 0f) return

        val hiz = 16f
        durum.oyuncuMermileri.add(
            PlayerBullet(baslangicX, baslangicY, (dx / uzunluk) * hiz, (dy / uzunluk) * hiz)
        )
        soundManager.mermiCikisSesiCal()
    }

    // ════════════════════════════════════════════════════════════════════
    // BOSS ÖLDÜ
    // ════════════════════════════════════════════════════════════════════

    private fun temizleBossKazanildi() {
        durum.bosslar.forEach { it.bitir() }
        durum.bosslar.clear()
        durum.bossTitresimSiddeti = 0f
        durum.toplamAltin += 50
        mekanikYoneticisi.konfetileriTetikle()
        durum.zaferYaziZamani = System.currentTimeMillis() + 3000L
        durum.seviye++
        mekanikYoneticisi.sonSeviyeAtlamaSkor  = durum.skor
        mekanikYoneticisi.sonBossTetiklemeSkor = durum.skor
        durum.saldiriMermiModuAktif  = false
        durum.oyuncuMermileri.clear()
        durum.saldiriBarOrani = 0f
        durum.saldiriBarHazir = false
        durum.saldiriBarBaslangicZamani = 0L
        durum.saldiriSoruGosteriliyor   = false
        durum.bossOfkeEkranAlfasi  = 0
        durum.bossUyariEkranAlfasi = 0

        mekanikYoneticisi.bossYenildiCallback()
    }

    // ════════════════════════════════════════════════════════════════════
    // ÖFKE SİSTEMİ
    // ════════════════════════════════════════════════════════════════════

    private fun guncellOfkeSistemi() {
        val simdi = System.currentTimeMillis()

        if (durum.bosslar.none { it.aktif }) {
            ofkeliModAktif             = false
            durum.bossOfkeEkranAlfasi  = 0
            durum.bossUyariEkranAlfasi = 0
            return
        }

        if (ofkeliModAktif) {
            if (simdi - ofkeBaslamaZamani >= OFKE_SURE_MS) {
                ofkeliModAktif             = false
                sonCarpmaZamani            = simdi
                durum.bossOfkeEkranAlfasi  = 0
                durum.bossUyariEkranAlfasi = 0
                durum.bosslar.forEach { it.ofkeliMod = false }
            } else {
                val gecen       = (simdi - ofkeBaslamaZamani).toFloat() / OFKE_SURE_MS
                val sinusDegeri = Math.sin(simdi / 120.0)
                val taban       = 100 + (gecen * 30).toInt()
                durum.bossOfkeEkranAlfasi =
                    (taban * (0.5 + 0.5 * sinusDegeri)).toInt().coerceIn(60, 180)
                durum.bossUyariEkranAlfasi = 0
            }
        } else {
            val bekleme = simdi - sonCarpmaZamani
            when {
                bekleme >= OFKE_TETIKLEME_MS -> {
                    ofkeliModAktif    = true
                    ofkeBaslamaZamani = simdi
                    durum.bosslar.forEach { if (it.aktif) it.ofkeliMod = true }
                    durum.bossUyariEkranAlfasi = 0
                    anaHandler.post {
                        // FIX-6: tutarlı null check
                        val activity = weakActivity.get() ?: return@post
                        if (activity.isFinishing || activity.isDestroyed) return@post
                        Toast.makeText(activity, "🔥 BOSS ÖFKELENDİ! 🔥", Toast.LENGTH_SHORT).show()
                    }
                }
                bekleme >= OFKE_TETIKLEME_MS - UYARI_ONCESI_MS -> {
                    val uyariIlerleme = (bekleme - (OFKE_TETIKLEME_MS - UYARI_ONCESI_MS)).toFloat() / UYARI_ONCESI_MS
                    val sinusDegeri   = Math.sin(simdi / 250.0)
                    val taban         = (50 + uyariIlerleme * 80).toInt()
                    durum.bossUyariEkranAlfasi =
                        (taban * (0.4 + 0.6 * sinusDegeri)).toInt().coerceIn(0, 140)
                    durum.bossOfkeEkranAlfasi  = 0
                }
                else -> {
                    durum.bossOfkeEkranAlfasi  = 0
                    durum.bossUyariEkranAlfasi = 0
                }
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // SEPARATION
    // ════════════════════════════════════════════════════════════════════

    private fun hesaplaSeparation() {
        // FIX-1: CopyOnWriteArrayList — filter/toList snapshot
        // COWL.filter() zaten thread-safe snapshot üretiyor
        val aktifler = durum.bosslar.filter { it.aktif }
        aktifler.forEach { it.separationVx = 0f; it.separationVy = 0f }

        for (i in aktifler.indices) {
            for (j in i + 1 until aktifler.size) {
                val a = aktifler[i]; val b = aktifler[j]
                val dx = a.x - b.x;  val dy = a.y - b.y
                val m  = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (m < separationMinMesafe && m > 0f) {
                    val k  = (1f - m / separationMinMesafe) * separationKuvvet
                    val ix = (dx / m) * k; val iy = (dy / m) * k
                    a.separationVx += ix; a.separationVy += iy
                    b.separationVx -= ix; b.separationVy -= iy
                }
            }
        }
    }
}