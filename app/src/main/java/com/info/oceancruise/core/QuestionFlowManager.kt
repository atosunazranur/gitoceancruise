package com.info.oceancruise.core

// ════════════════════════════════════════════════════════════════════════
// SoruAkisYoneticisi — Yunus pet bonusu eklendi
// YENİ:
//   • constructor'a petYoneticisi eklendi
//   • cevapKontrolEt() → doğru cevapta yunusDogruCevapBonusu() çağrılır
// Diğer tüm kod 08.04.26 ile aynıdır.
// ════════════════════════════════════════════════════════════════════════
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.info.oceancruise.data.FishQuestionManager
import com.info.oceancruise.data.Question
import com.info.oceancruise.managers.QuestManager
import com.info.oceancruise.managers.PetManager
import com.info.oceancruise.managers.SkillManager
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.utils.FloatingDamage
import java.lang.ref.WeakReference
import android.graphics.Color
import kotlin.random.Random

class QuestionFlowManager(
    private val durum: GameState,
    private val skillManager: SkillManager,
    private val questManager: QuestManager,
    private val dataManager: DataManager,
    private val mekanikYoneticisi: GameMechanicsManager,
    private val weakActivity: WeakReference<Activity>,
    private val kullaniciyasi: Int,
    // ── YENİ ──────────────────────────────────────────────────────────────
    private val petManager: PetManager
) {
    private val anaHandler = Handler(Looper.getMainLooper())
    private val fishQuestionManager = FishQuestionManager()

    private val toplamSeriSoru = 5
    private var soruTipleriSirasi = mutableListOf<String>()
    private var yanlisCevapSayisi = 0
    private var dogruCevapSayisi  = 0
    var soruBaslamZamani = 0L
    private var sonTiklamaZamani = 0L
    private val tiklamaGecikmesi = 300L
    private var aciliBasarimSayisi = -1

    fun canKaybiIsle() {
        if (durum.mevcutCan > 0) return
        val karakter = durum.karakter ?: return
        karakter.isDead = false; karakter.vx = 0f; karakter.vy = 0f
        durum.bonusSoruAktif = false

        anaHandler.postDelayed({
            val activity = weakActivity.get()
            if (activity == null || activity.isFinishing || activity.isDestroyed) return@postDelayed
            if (durum.mevcutCan > 0f || durum.oyunBitti) return@postDelayed

            durum.soruSayaci  = 0; dogruCevapSayisi = 0; yanlisCevapSayisi = 0
            durum.soruModu    = if (durum.bosslar.any { it.aktif }) "boss" else "can"
            soruHazirla()

            if (durum.kucukYasGrubu) {
                balikSorusunuHazirla()
            } else {
                durum.mevcutSoru = Question.generateRandomQuestion(kullaniciyasi, soruTipleriSirasi.getOrElse(durum.soruSayaci) { rastgeleTip() })
                durum.soruGosteriliyor = true; soruBaslamZamani = System.currentTimeMillis()
            }
        }, 300)

        dataManager.enYuksekSkoruKaydet(durum.skor)
        durum.enYuksekSkor = dataManager.enYuksekSkoruGetir()
    }

    fun cevapKontrolEt(tx: Float, ty: Float) {
        val simdi = System.currentTimeMillis()
        if (simdi - sonTiklamaZamani < tiklamaGecikmesi) return
        sonTiklamaZamani = simdi
        if (durum.geribildirimlndeksi != -1) return

        durum.mevcutSoru?.let { soru ->
            durum.secenekRectleri.forEachIndexed { i, rect ->
                if (!rect.contains(tx, ty)) return@forEachIndexed
                val cevapSuresi = System.currentTimeMillis() - soruBaslamZamani
                durum.geribildirimlndeksi = i

                if (durum.kucukYasGrubu) {
                    durum.geribildirimZamanlayici = System.currentTimeMillis() + 1200L
                    if (i == soru.correctIndex) {
                        durum.dogruGeribildirmi = true; durum.balikSoruCevapGosteriliyor = true
                        questManager.dogruCevapEklendi(); durum.oturumDogruCevap++
                        yunusDogruCevapBonusu()   // ── YENİ ──
                        basarimlariKontrolEt()
                    } else {
                        durum.dogruGeribildirmi = false; durum.balikSoruCevapGosteriliyor = true; yanlisCevapSayisi++
                    }
                } else {
                    durum.geribildirimZamanlayici = System.currentTimeMillis() + 600L
                    if (i == soru.correctIndex) {
                        durum.dogruGeribildirmi = true
                        if (!durum.bonusSoruAktif) {
                            dogruCevapSayisi++; questManager.dogruCevapEklendi(); durum.oturumDogruCevap++
                            val su = System.currentTimeMillis()
                            mekanikYoneticisi.komboSayisi = if (su - mekanikYoneticisi.sonDogruZamani < mekanikYoneticisi.komboPenceresi) mekanikYoneticisi.komboSayisi + 1 else 1
                            mekanikYoneticisi.sonDogruZamani = su
                            mekanikYoneticisi.komboCarpani   = (1 + mekanikYoneticisi.komboSayisi / 2).coerceAtMost(5)
                            yunusDogruCevapBonusu()   // ── YENİ ──
                            basarimlariKontrolEt()
                        }
                        if (!durum.ipucuGorunur && cevapSuresi < (3000 * mekanikYoneticisi.zekaCarpani)) {
                            durum.dahiEfektiGoster = true
                            durum.dahiZamanlayici   = System.currentTimeMillis() + 1500
                            durum.skor += 30
                        }
                    } else {
                        yanlisCevapSayisi++; durum.dogruGeribildirmi = false
                        mekanikYoneticisi.komboSayisi = 0; mekanikYoneticisi.komboCarpani = 1
                    }
                    if (!durum.bonusSoruAktif) durum.soruSayaci++
                }
            }
        }
    }

    // ── YENİ: Yunus pet bonusu ─────────────────────────────────────────────
    private fun yunusDogruCevapBonusu() {
        val bonusSkor = petManager.dogruCevapBonusu()
        val yunusSarj = petManager.yunusSkillSarji
        if (bonusSkor > 0) {
            durum.skor += bonusSkor
            durum.karakter?.let { k ->
                durum.kayanHasarlar.add(
                    FloatingDamage(
                        k.worldX, k.worldY - 100f,
                        "🐬 +$bonusSkor",
                        Color.parseColor("#00d4ff"),
                        textScale = 1.2f, velY = 2.0f, fadeSpeed = 4
                    )
                )
            }
        }
        if (yunusSarj > 0f) {
            skillManager.dogruCevap()   // mevcut +10/+15 şarj
            // Yunus ek şarjı
            skillManager.dash.addCharge(yunusSarj)
            skillManager.shield.addCharge(yunusSarj)
        }
    }

    fun saldiriSorusunuBaslat() {
        if (durum.saldiriSoruGosteriliyor) return
        if (durum.bosslar.none { it.aktif }) return
        durum.mevcutSoru = bossSaldiriSorusuUret()
        soruBaslamZamani = System.currentTimeMillis()
        durum.geribildirimlndeksi = -1; durum.dogruGeribildirmi = true
        durum.geribildirimZamanlayici = 0L; durum.ipucuGorunur = false
        durum.saldiriSoruGosteriliyor = true; durum.soruGosteriliyor = true; durum.saldiriBarHazir = false
    }

    fun saldiriCevabiniKontrolEt(tx: Float, ty: Float) {
        val simdi = System.currentTimeMillis()
        if (simdi - sonTiklamaZamani < tiklamaGecikmesi) return
        sonTiklamaZamani = simdi
        if (durum.geribildirimlndeksi != -1) return
        durum.mevcutSoru?.let { soru ->
            durum.secenekRectleri.forEachIndexed { i, rect ->
                if (!rect.contains(tx, ty)) return@forEachIndexed
                durum.geribildirimlndeksi = i; durum.geribildirimZamanlayici = simdi + 700L
                if (i == soru.correctIndex) {
                    durum.dogruGeribildirmi = true; questManager.dogruCevapEklendi(); durum.oturumDogruCevap++
                    yunusDogruCevapBonusu()   // ── YENİ ──
                    anaHandler.postDelayed({
                        durum.saldiriSoruGosteriliyor = false; durum.soruGosteriliyor = false
                        durum.geribildirimlndeksi = -1; durum.ipucuGorunur = false
                        durum.saldiriMermiModuAktif = true
                        durum.saldiriMermiModuBitis = System.currentTimeMillis() + 10_000L
                        durum.saldiriSonMermiZamani = 0L
                    }, 700L)
                } else {
                    durum.dogruGeribildirmi = false
                    anaHandler.postDelayed({
                        durum.saldiriSoruGosteriliyor = false; durum.soruGosteriliyor = false
                        durum.geribildirimlndeksi = -1
                        durum.saldiriBarBaslangicZamani = System.currentTimeMillis()
                        durum.saldiriBarOrani = 0f; durum.saldiriBarHazir = false
                    }, 700L)
                }
            }
        }
    }

    fun geribildirimiSonlandir(biyomuGuncelleCallback: () -> Unit, oyunuBitirCallback: () -> Unit) {
        if (durum.saldiriSoruGosteriliyor) return
        if (durum.kucukYasGrubu) { _kucukYasGeriBildirimSonlandir(oyunuBitirCallback); return }

        durum.geribildirimlndeksi = -1; durum.ipucuGorunur = false; durum.dahiEfektiGoster = false

        if (yanlisCevapSayisi >= toplamSeriSoru && !durum.bonusSoruAktif) {
            durum.soruGosteriliyor = false; sifirlaKarsilaYonetim(); oyunuBitirCallback(); return
        }

        if (durum.bonusSoruAktif) {
            durum.soruGosteriliyor = false
            if (durum.dogruGeribildirmi && dogruCevapSayisi == toplamSeriSoru) {
                mekanikYoneticisi.konfetileriTetikle(); durum.seviye++; biyomuGuncelleCallback()
                dataManager.oyunDurumuKaydet(durum.seviye, durum.skor)
                durum.bonusModu = true; durum.bonusZamanlayici = System.currentTimeMillis() + 10000L
                durum.karakter?.isInvincible = true; durum.sonOdulMiktari = 1
                durum.odulGosteriliyor = true; durum.odulZamanlayici = System.currentTimeMillis() + 1000L
            } else {
                durum.toplamAltin += 10
                anaHandler.post {
                    val activity = weakActivity.get()
                    if (activity != null && !activity.isFinishing && !activity.isDestroyed)
                        Toast.makeText(activity, "5'te 5 yapmalısın!", Toast.LENGTH_SHORT).show()
                }
            }
            durum.bonusSoruAktif = false; sifirlaKarsilaYonetim(); return
        }

        val aktifBoss = durum.bosslar.firstOrNull { it.aktif }
        if (aktifBoss != null) { bossSorusuSonlandir(aktifBoss, biyomuGuncelleCallback, oyunuBitirCallback); return }
        canModuSorusuSonlandir(oyunuBitirCallback)
    }

    private fun bossSorusuSonlandir(aktifBoss: com.info.oceancruise.entities.Boss, biyomuGuncelleCallback: () -> Unit, oyunuBitirCallback: () -> Unit) {
        if (durum.dogruGeribildirmi) {
            durum.mevcutCan = (durum.mevcutCan + durum.maksimumCan * 0.20f).coerceAtMost(durum.maksimumCan)
            durum.karakter?.isDead = false
            val bossOldu = aktifBoss.hasarAl(aktifBoss.maxHp * 0.20f)
            durum.kayanHasarlar.add(FloatingDamage(aktifBoss.x + (aktifBoss.bmpSolAl()?.width ?: 0) / 2f, aktifBoss.y, "-20%", Color.GREEN))
            if (bossOldu) {
                aktifBoss.bitir()
                if (durum.bosslar.none { it.aktif }) {
                    durum.bosslar.clear(); durum.bossTitresimSiddeti = 0f; durum.toplamAltin += 50
                    mekanikYoneticisi.konfetileriTetikle(); durum.soruGosteriliyor = false
                    durum.zaferYaziZamani = System.currentTimeMillis() + 3000L; durum.seviye++
                    mekanikYoneticisi.sonSeviyeAtlamaSkor = durum.skor; mekanikYoneticisi.sonBossTetiklemeSkor = durum.skor
                    dataManager.karakterSeviyesiKaydet(durum.karakter!!.type.name, durum.seviye)
                    dataManager.oyunDurumuKaydet(durum.seviye, durum.skor); biyomuGuncelleCallback()
                    mekanikYoneticisi.engelCakismaSizEkle()
                    durum.seviyeAtlamaYaziZamani = System.currentTimeMillis() + 3000L
                    durum.saldiriMermiModuAktif = false; durum.oyuncuMermileri.clear()
                    durum.saldiriBarOrani = 0f; durum.saldiriBarHazir = false
                    durum.saldiriBarBaslangicZamani = 0L; durum.saldiriSoruGosteriliyor = false
                    sifirlaKarsilaYonetim(); return
                }
                sifirlaKarsilaYonetim()
            }
        } else {
            aktifBoss.canKazan(aktifBoss.maxHp * 0.20f)
            durum.kayanHasarlar.add(FloatingDamage(aktifBoss.x + (aktifBoss.bmpSolAl()?.width ?: 0) / 2f, aktifBoss.y, "+20%", Color.RED))
            if (yanlisCevapSayisi >= toplamSeriSoru) {
                durum.soruGosteriliyor = false; sifirlaKarsilaYonetim(); oyunuBitirCallback(); return
            }
        }
        if (durum.soruSayaci < toplamSeriSoru) {
            if (soruTipleriSirasi.size <= durum.soruSayaci) soruTipleriSirasi.add(rastgeleTip())
            durum.mevcutSoru = Question.generateRandomQuestion(kullaniciyasi, soruTipleriSirasi[durum.soruSayaci])
            soruBaslamZamani = System.currentTimeMillis()
        } else { durum.soruGosteriliyor = false; durum.karakter?.isDead = false; sifirlaKarsilaYonetim() }
    }

    private fun canModuSorusuSonlandir(oyunuBitirCallback: () -> Unit) {
        if (durum.soruSayaci < toplamSeriSoru) {
            durum.mevcutSoru = Question.generateRandomQuestion(kullaniciyasi, soruTipleriSirasi.getOrElse(durum.soruSayaci) { rastgeleTip() })
            soruBaslamZamani = System.currentTimeMillis(); return
        }
        durum.soruGosteriliyor = false
        if (yanlisCevapSayisi >= toplamSeriSoru) { sifirlaKarsilaYonetim(); oyunuBitirCallback(); return }
        if (dogruCevapSayisi == toplamSeriSoru) {
            durum.skor += 100; durum.toplamAltin += 30
            durum.bonusModu = true; durum.bonusZamanlayici = System.currentTimeMillis() + 10000L
            mekanikYoneticisi.konfetileriTetikle(); durum.mevcutCan = durum.maksimumCan
            durum.karakter?.isDead = false; dataManager.oyunDurumuKaydet(durum.seviye, durum.skor)
        } else {
            durum.mevcutCan = (dogruCevapSayisi * 20f).coerceAtMost(durum.maksimumCan)
            if (durum.mevcutCan > 0) durum.karakter?.isDead = false
        }
        durum.sonOdulMiktari = dogruCevapSayisi
        if (durum.sonOdulMiktari > 0) { durum.odulGosteriliyor = true; durum.odulZamanlayici = System.currentTimeMillis() + 3000L; durum.karakter?.isDead = false }
        else if (durum.mevcutCan <= 0) oyunuBitirCallback()
        sifirlaKarsilaYonetim()
    }

    private fun _kucukYasGeriBildirimSonlandir(oyunuBitirCallback: () -> Unit) {
        if (durum.dogruGeribildirmi) {
            dogruCevapSayisi++; skillManager.dogruCevap(); questManager.dogruCevapEklendi()
            yunusDogruCevapBonusu()   // ── YENİ ──
            basarimlariKontrolEt()
        }
        durum.balikSoruCevapGosteriliyor = false; durum.geribildirimlndeksi = -1; durum.soruSayaci++
        if (durum.soruSayaci < toplamSeriSoru) { balikSorusunuHazirla(); return }
        durum.soruGosteriliyor = false; durum.soruSayaci = 0
        if (yanlisCevapSayisi >= toplamSeriSoru) { sifirlaKarsilaYonetim(); oyunuBitirCallback(); return }
        if (dogruCevapSayisi == toplamSeriSoru) {
            durum.skor += 100; durum.toplamAltin += 30; durum.bonusModu = true
            durum.bonusZamanlayici = System.currentTimeMillis() + 10000L; mekanikYoneticisi.konfetileriTetikle()
            durum.mevcutCan = durum.maksimumCan; durum.karakter?.isDead = false
            dataManager.oyunDurumuKaydet(durum.seviye, durum.skor)
        } else {
            durum.mevcutCan = (dogruCevapSayisi * 20f).coerceAtMost(durum.maksimumCan)
            if (durum.mevcutCan > 0) durum.karakter?.isDead = false
        }
        durum.sonOdulMiktari = dogruCevapSayisi
        if (durum.sonOdulMiktari > 0) { durum.odulGosteriliyor = true; durum.odulZamanlayici = System.currentTimeMillis() + 3000L; durum.karakter?.isDead = false }
        else if (durum.mevcutCan <= 0) oyunuBitirCallback()
        sifirlaKarsilaYonetim()
    }

    private fun sifirlaKarsilaYonetim() { durum.soruSayaci = 0; dogruCevapSayisi = 0; yanlisCevapSayisi = 0 }

    private fun soruHazirla() {
        soruTipleriSirasi.clear(); repeat(toplamSeriSoru) { soruTipleriSirasi.add(rastgeleTip()) }
    }

    private fun rastgeleTip(): String =
        if (kullaniciyasi < 7) "plus" else if (Random.nextBoolean()) "plus" else "times"

    private fun balikSorusunuHazirla() {
        val soru = fishQuestionManager.yeniSoruUret()
        val bmp1 = mekanikYoneticisi.balikBmpListesi.randomOrNull() ?: return
        val bmp2 = mekanikYoneticisi.balikBmpListesi.filter { it !== bmp1 }.randomOrNull() ?: bmp1
        durum.balikSoruN1 = soru.n1; durum.balikSoruN2 = soru.n2
        durum.balikSoruBmp1 = bmp1; durum.balikSoruBmp2 = bmp2; durum.balikSoruCevapGosteriliyor = false
        durum.mevcutSoru = Question("${soru.n1} + ${soru.n2} = ?", soru.secenekler, soru.secenekler.indexOf(soru.dogruCevap), "", "")
        durum.geribildirimlndeksi = -1; durum.dogruGeribildirmi = true; durum.geribildirimZamanlayici = 0L
        durum.soruGosteriliyor = true; soruBaslamZamani = System.currentTimeMillis()
    }

    private fun bossSaldiriSorusuUret(): Question {
        if (kullaniciyasi < 7) {
            val n1 = Random.nextInt(4, 9); val n2 = Random.nextInt(4, 9); val dogru = n1 + n2
            val secenekler = zorYanlisUret(dogru, 3)
            return Question("$n1 + $n2 = ?", secenekler, secenekler.indexOf(dogru), "💡 Sayarak bul!", "$n1 + $n2 = $dogru")
        }
        val strateji = Random.nextInt(6); var soruMetni = ""; var dogru = 0; var ipucu = ""
        when (strateji) {
            0 -> { val a = Random.nextInt(3, 12); val b = Random.nextInt(3, 12); val c = Random.nextInt(2, 8); dogru = (a + b) * c; soruMetni = "($a + $b) × $c = ?"; ipucu = "💡 Önce parantezi çöz: ${a+b} × $c" }
            1 -> { val a = Random.nextInt(10, 25); val b = Random.nextInt(2, a); val c = Random.nextInt(3, 9); dogru = (a - b) * c; soruMetni = "($a - $b) × $c = ?"; ipucu = "💡 Önce parantezi çöz: ${a-b} × $c" }
            2 -> { val kareler = listOf(4, 9, 16, 25, 36, 49, 64, 81, 100, 121, 144, 169, 196, 225); val secilen = kareler.random(); dogru = Math.sqrt(secilen.toDouble()).toInt(); soruMetni = "√$secilen = ?"; ipucu = "💡 Hangi sayı × kendisi = $secilen?" }
            3 -> { val kareler = listOf(4, 9, 16, 25, 36, 49, 64, 81, 100); val a = kareler.random(); val b = Random.nextInt(2, 8); val kok = Math.sqrt(a.toDouble()).toInt(); dogru = kok * b; soruMetni = "√$a × $b = ?"; ipucu = "💡 Önce kökü al: $kok × $b" }
            4 -> { val a = Random.nextInt(2, 9); val b = Random.nextInt(2, 9); val c = Random.nextInt(2, 9); val d = Random.nextInt(2, 9); dogru = (a * b) + (c * d); soruMetni = "($a×$b) + ($c×$d) = ?"; ipucu = "💡 Her parantezi ayrı çöz: ${a*b} + ${c*d}" }
            else -> { val a = Random.nextInt(3, 12); val b = Random.nextInt(1, 15); val arti = Random.nextBoolean(); dogru = if (arti) (a * a) + b else (a * a) - b; soruMetni = if (arti) "$a² + $b = ?" else "$a² - $b = ?"; ipucu = "💡 $a² = ${a*a}, sonra ${if (arti) "+ $b" else "- $b"}" }
        }
        val secenekler = zorYanlisUret(dogru, 3)
        return Question(soruMetni, secenekler, secenekler.indexOf(dogru), ipucu, "$soruMetni = $dogru")
    }

    private fun zorYanlisUret(dogru: Int, adet: Int): List<Int> {
        val secenekler = mutableSetOf(dogru); val sapmalar = listOf(1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 15, 20)
        var deneme = 0
        while (secenekler.size < adet && deneme < 50) {
            deneme++
            val sapma = sapmalar.random(); val carpan = if (Random.nextBoolean()) 1 else -1
            val yanlis = dogru + sapma * carpan
            if (yanlis > 0 && yanlis != dogru) secenekler.add(yanlis)
        }
        var ekstra = 1
        while (secenekler.size < adet) { if (dogru + ekstra > 0) secenekler.add(dogru + ekstra); ekstra++ }
        return secenekler.toList().shuffled()
    }

    private fun basarimlariKontrolEt() {
        val mevcutBasarimlar = questManager.basarimlariGetir()
        if (aciliBasarimSayisi == -1) { aciliBasarimSayisi = mevcutBasarimlar.size; return }
        if (mevcutBasarimlar.size > aciliBasarimSayisi) {
            durum.sonBasarim = mevcutBasarimlar.last(); durum.basarimAlfasi = 255
            aciliBasarimSayisi = mevcutBasarimlar.size
        }
    }
}