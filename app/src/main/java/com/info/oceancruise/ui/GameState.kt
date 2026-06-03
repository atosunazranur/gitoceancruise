package com.info.oceancruise.ui

// ════════════════════════════════════════════════════════════════════════
// DÜZELTMELER:
//  FIX-1 : bosslar → CopyOnWriteArrayList (thread safety)
//  FIX-2 : oyuncuMermileri → CopyOnWriteArrayList (thread safety)
//  FIX-3 : Question.soruGecmisi companion object'ten instance'a taşındı
//           (farklı session'lar arasında sızmıyor)
//  FIX-4 : komboSifirlaCallback null safety iyileştirildi
// ════════════════════════════════════════════════════════════════════════

import android.graphics.Bitmap
import android.graphics.RectF
import com.info.oceancruise.data.OceanBiome
import com.info.oceancruise.data.PowerUpType
import com.info.oceancruise.data.Question
import com.info.oceancruise.entities.*
import com.info.oceancruise.utils.CollisionFlare
import com.info.oceancruise.utils.Confetti
import com.info.oceancruise.utils.FishParticle
import com.info.oceancruise.utils.FloatingDamage
import java.util.concurrent.CopyOnWriteArrayList  // FIX-1

// ── Alt veri sınıfları (değişmedi, kısalık için bırakıldı) ──────────────

class SaldiriDurumu {
    var barBaslangicZamani: Long  = 0L
    val barDolmaSuresi: Long      = 15_000L
    var barOrani: Float           = 0f
    var barHazir: Boolean         = false
    var soruGosteriliyor: Boolean = false
    var mermiModuAktif: Boolean   = false
    var mermiModuBitis: Long      = 0L
    var sonMermiZamani: Long      = 0L
    val mermiAraligi: Long        = 1_000L

    // FIX-1: CopyOnWriteArrayList — GameLoop thread ve ana thread eş zamanlı erişiyor
    val mermiler: MutableList<PlayerBullet> = CopyOnWriteArrayList()

    fun sifirla() {
        barBaslangicZamani = 0L
        barOrani           = 0f
        barHazir           = false
        soruGosteriliyor   = false
        mermiModuAktif     = false
        mermiModuBitis     = 0L
        sonMermiZamani     = 0L
        mermiler.clear()
    }
}

class GucUpDurumu {
    val bitisZamanlari = mutableMapOf(
        "MIKNATIZ"  to 0L,
        "BUZ"       to 0L,
        "HAYALET"   to 0L,
        "CIFT_SKOR" to 0L
    )
    val doluluklari = mutableMapOf(
        "MIKNATIZ"  to 0f,
        "BUZ"       to 0f,
        "HAYALET"   to 0f,
        "CIFT_SKOR" to 0f
    )
    val dokunmaRectleri = mutableMapOf(
        "MIKNATIZ"  to android.graphics.RectF(),
        "BUZ"       to android.graphics.RectF(),
        "HAYALET"   to android.graphics.RectF(),
        "CIFT_SKOR" to android.graphics.RectF()
    )
    val nadiBalikDolumMiktari = 0.20f
    var bannerAlfasi: Int = 0

    fun aktifMi(tip: PowerUpType): Boolean {
        val bitis = bitisZamanlari[tip.name] ?: 0L
        return System.currentTimeMillis() < bitis
    }

    fun sifirla() {
        bitisZamanlari.keys.forEach { bitisZamanlari[it] = 0L }
        doluluklari.keys.forEach { doluluklari[it] = 0f }
        bannerAlfasi = 0
    }
}

class PetDurumu {
    var petBalik: PetFish?       = null
    var yenilenBalikSayisi: Int  = 0
    var spawnEsigi: Int          = PetFish.SPAWN_ESIGI
    var spawnMesajZamani: Long   = 0L

    fun sifirla() {
        petBalik           = null
        yenilenBalikSayisi = 0
        spawnEsigi         = PetFish.SPAWN_ESIGI
        spawnMesajZamani   = 0L
    }
}

class SoruDurumu {
    var gosteriliyor: Boolean         = false
    var mod: String                   = "can"
    var mevcutSoru: Question?         = null
    var sayac: Int                    = 0
    val toplamSoru: Int               = 5
    var bonusSoruAktif: Boolean       = false
    var ipucuGorunur: Boolean         = false
    var geribildirimlndeksi: Int      = -1
    var dogruGeribildirmi: Boolean    = true
    var geribildirimZamanlayici: Long = 0L
    var dahiEfektiGoster: Boolean     = false
    var dahiZamanlayici: Long         = 0L
    var geribildirimiSonlandirCallback: (() -> Unit)? = null

    var kucukYasGrubu: Boolean          = false
    var balikN1: Int                    = 0
    var balikN2: Int                    = 0
    var balikBmp1: Bitmap?              = null
    var balikBmp2: Bitmap?              = null
    var balikCevapGosteriliyor: Boolean = false

    fun sifirla() {
        gosteriliyor            = false
        sayac                   = 0
        bonusSoruAktif          = false
        ipucuGorunur            = false
        geribildirimlndeksi     = -1
        dogruGeribildirmi       = true
        geribildirimZamanlayici = 0L
        dahiEfektiGoster        = false
        balikCevapGosteriliyor  = false
        mevcutSoru              = null
        balikBmp1               = null
        balikBmp2               = null
    }
}

class BossEfektDurumu {
    var titresimSiddeti: Float  = 0f
    var ofkeEkranAlfasi: Int    = 0
    var uyariEkranAlfasi: Int   = 0

    fun sifirla() {
        titresimSiddeti  = 0f
        ofkeEkranAlfasi  = 0
        uyariEkranAlfasi = 0
    }
}

class SarsintiDurumu {
    var zamanlayici: Long    = 0L
    var siddeti: Float       = 0f
    var hedefSiddeti: Float  = 0f

    fun sifirla() {
        zamanlayici  = 0L
        siddeti      = 0f
        hedefSiddeti = 0f
    }
}

// ════════════════════════════════════════════════════════════════════════
// ANA GameState
// ════════════════════════════════════════════════════════════════════════

class GameState {

    // ── Kamera ───────────────────────────────────────────────────────────
    var camX: Float  = 0f
    var camY: Float  = 0f
    var delta: Float = 1f

    // FIX-4: komboSifirlaCallback null-safe
    var komboSifirlaCallback: (() -> Unit)? = null

    // ── Alt durum nesneleri ───────────────────────────────────────────────
    val saldiri   = SaldiriDurumu()
    val gucUp     = GucUpDurumu()
    val pet       = PetDurumu()
    val soru      = SoruDurumu()
    val bossEfekt = BossEfektDurumu()
    val sarsinti  = SarsintiDurumu()

    // ── Geçiş animasyonları ───────────────────────────────────────────────
    val soruGecisi      = ScreenTransitionManager()
    val duraklatGecisi  = ScreenTransitionManager()
    val oyunBittiGecisi = ScreenTransitionManager()
    val saldiriGecisi   = ScreenTransitionManager()

    // ════════════════════════════════════════════════════════════════════
    // DELEGATE'LER
    // ════════════════════════════════════════════════════════════════════

    var saldiriBarBaslangicZamani: Long
        get() = saldiri.barBaslangicZamani
        set(v) { saldiri.barBaslangicZamani = v }
    val saldiriBarDolmaSuresi: Long get() = saldiri.barDolmaSuresi
    var saldiriBarOrani: Float
        get() = saldiri.barOrani
        set(v) { saldiri.barOrani = v }
    var saldiriBarHazir: Boolean
        get() = saldiri.barHazir
        set(v) { saldiri.barHazir = v }
    var saldiriSoruGosteriliyor: Boolean
        get() = saldiri.soruGosteriliyor
        set(v) {
            if (v && !saldiri.soruGosteriliyor) {
                saldiriGecisi.baslat(
                    ScreenTransitionManager.Tip.RIPPLE,
                    hedefAlfa = 200, girisMs = 260L, cikisMs = 180L
                )
            } else if (!v && saldiri.soruGosteriliyor) {
                saldiriGecisi.kapat()
            }
            saldiri.soruGosteriliyor = v
        }
    var saldiriMermiModuAktif: Boolean
        get() = saldiri.mermiModuAktif
        set(v) { saldiri.mermiModuAktif = v }
    var saldiriMermiModuBitis: Long
        get() = saldiri.mermiModuBitis
        set(v) { saldiri.mermiModuBitis = v }
    var saldiriSonMermiZamani: Long
        get() = saldiri.sonMermiZamani
        set(v) { saldiri.sonMermiZamani = v }
    val saldiriMermiAraligi: Long get() = saldiri.mermiAraligi

    // FIX-1: CopyOnWriteArrayList delegate
    val oyuncuMermileri: MutableList<PlayerBullet> get() = saldiri.mermiler

    val gucUpBitisZamanlari    get() = gucUp.bitisZamanlari
    val powerUpDoluluklari     get() = gucUp.doluluklari
    val powerUpDokunmaRectleri get() = gucUp.dokunmaRectleri
    val nadiBalikDolumMiktari: Float get() = gucUp.nadiBalikDolumMiktari
    var gucUpBannerAlfasi: Int
        get() = gucUp.bannerAlfasi
        set(v) { gucUp.bannerAlfasi = v }
    fun gucUpAktifMi(tip: PowerUpType): Boolean = gucUp.aktifMi(tip)

    var petBalik: PetFish?
        get() = pet.petBalik
        set(v) { pet.petBalik = v }
    var petIcinYenilenBalik: Int
        get() = pet.yenilenBalikSayisi
        set(v) { pet.yenilenBalikSayisi = v }
    var petSpawnEsigi: Int
        get() = pet.spawnEsigi
        set(v) { pet.spawnEsigi = v }
    var petSpawnMesajZamani: Long
        get() = pet.spawnMesajZamani
        set(v) { pet.spawnMesajZamani = v }

    var soruGosteriliyor: Boolean
        get() = soru.gosteriliyor
        set(v) {
            if (v && !soru.gosteriliyor) {
                val tip = if (saldiri.soruGosteriliyor)
                    ScreenTransitionManager.Tip.RIPPLE
                else ScreenTransitionManager.Tip.VIGNETTE
                soruGecisi.baslat(tip, hedefAlfa = 235, girisMs = 300L, cikisMs = 220L)
            } else if (!v && soru.gosteriliyor) {
                soruGecisi.kapat()
            }
            soru.gosteriliyor = v
        }
    var soruModu: String
        get() = soru.mod
        set(v) { soru.mod = v }
    var mevcutSoru: Question?
        get() = soru.mevcutSoru
        set(v) { soru.mevcutSoru = v }
    var soruSayaci: Int
        get() = soru.sayac
        set(v) { soru.sayac = v }
    val toplamSoruSayisi: Int get() = soru.toplamSoru
    var bonusSoruAktif: Boolean
        get() = soru.bonusSoruAktif
        set(v) { soru.bonusSoruAktif = v }
    var ipucuGorunur: Boolean
        get() = soru.ipucuGorunur
        set(v) { soru.ipucuGorunur = v }
    var geribildirimlndeksi: Int
        get() = soru.geribildirimlndeksi
        set(v) { soru.geribildirimlndeksi = v }
    var dogruGeribildirmi: Boolean
        get() = soru.dogruGeribildirmi
        set(v) { soru.dogruGeribildirmi = v }
    var geribildirimZamanlayici: Long
        get() = soru.geribildirimZamanlayici
        set(v) { soru.geribildirimZamanlayici = v }
    var dahiEfektiGoster: Boolean
        get() = soru.dahiEfektiGoster
        set(v) { soru.dahiEfektiGoster = v }
    var dahiZamanlayici: Long
        get() = soru.dahiZamanlayici
        set(v) { soru.dahiZamanlayici = v }
    var geribildirimiSonlandirCallback: (() -> Unit)?
        get() = soru.geribildirimiSonlandirCallback
        set(v) { soru.geribildirimiSonlandirCallback = v }
    var kucukYasGrubu: Boolean
        get() = soru.kucukYasGrubu
        set(v) { soru.kucukYasGrubu = v }
    var balikSoruN1: Int
        get() = soru.balikN1
        set(v) { soru.balikN1 = v }
    var balikSoruN2: Int
        get() = soru.balikN2
        set(v) { soru.balikN2 = v }
    var balikSoruBmp1: Bitmap?
        get() = soru.balikBmp1
        set(v) { soru.balikBmp1 = v }
    var balikSoruBmp2: Bitmap?
        get() = soru.balikBmp2
        set(v) { soru.balikBmp2 = v }
    var balikSoruCevapGosteriliyor: Boolean
        get() = soru.balikCevapGosteriliyor
        set(v) { soru.balikCevapGosteriliyor = v }

    var bossTitresimSiddeti: Float
        get() = bossEfekt.titresimSiddeti
        set(v) { bossEfekt.titresimSiddeti = v }
    var bossOfkeEkranAlfasi: Int
        get() = bossEfekt.ofkeEkranAlfasi
        set(v) { bossEfekt.ofkeEkranAlfasi = v }
    var bossUyariEkranAlfasi: Int
        get() = bossEfekt.uyariEkranAlfasi
        set(v) { bossEfekt.uyariEkranAlfasi = v }

    var sarsintiZamanlayici: Long
        get() = sarsinti.zamanlayici
        set(v) { sarsinti.zamanlayici = v }
    var sarsintiSiddeti: Float
        get() = sarsinti.siddeti
        set(v) { sarsinti.siddeti = v }
    var sarsintiHedefSiddeti: Float
        get() = sarsinti.hedefSiddeti
        set(v) { sarsinti.hedefSiddeti = v }

    private var _duraklatildi: Boolean = false
    var duraklatildi: Boolean
        get() = _duraklatildi
        set(v) {
            if (v && !_duraklatildi) {
                duraklatGecisi.baslat(
                    ScreenTransitionManager.Tip.SLIDE_UP,
                    hedefAlfa = 215, girisMs = 260L, cikisMs = 200L
                )
            } else if (!v && _duraklatildi) {
                duraklatGecisi.kapat()
            }
            _duraklatildi = v
        }

    private var _oyunBitti: Boolean = false
    var oyunBitti: Boolean
        get() = _oyunBitti
        set(v) {
            if (v && !_oyunBitti) {
                oyunBittiGecisi.baslat(
                    ScreenTransitionManager.Tip.FADE,
                    hedefAlfa = 220, girisMs = 500L, cikisMs = 300L
                )
            } else if (!v && _oyunBitti) {
                oyunBittiGecisi.kapat()
            }
            _oyunBitti = v
        }

    // ── Entity listeleri ──────────────────────────────────────────────────
    var karakter: Character? = null

    val baliklar:          MutableList<Fish>           = mutableListOf()
    val engeller:          MutableList<Obstacle>       = mutableListOf()
    val denizAnalari:      MutableList<Jellyfish>      = mutableListOf()
    val arkaplanBaliklari: MutableList<BackgroundFish> = mutableListOf()

    // FIX-1: CopyOnWriteArrayList — GameLoop thread + ana thread eş zamanlı erişiyor
    val bosslar: MutableList<Boss> = CopyOnWriteArrayList()

    val konfetiler:       MutableList<Confetti>       = mutableListOf()
    val kayanHasarlar:    MutableList<FloatingDamage> = mutableListOf()
    val balikPartikuller: MutableList<FishParticle>   = mutableListOf()
    val carpismaParlama:  MutableList<CollisionFlare>  = mutableListOf()

    // ── Oyun istatistikleri ───────────────────────────────────────────────
    var mevcutCan: Float           = 100f
    var maksimumCan: Float         = 100f
    var skor: Int                  = 0
    var seviye: Int                = 1
    var enYuksekSkor: Int          = 0
    var toplamAltin: Int           = 0
    var seriBalikSayisi: Int       = 0
    val seriBalikHedefi: Int       = 15
    var toplamSeri: Int            = 0
    val seriHedefi: Int            = 5
    var oturumToplamBalik: Int     = 0
    var oturumDogruCevap: Int      = 0
    var oturumKazanilanAltin: Int  = 0
    var oturumBaslangicAltini: Int = 0

    // ── Biyom ────────────────────────────────────────────────────────────
    var mevcutBiyom: OceanBiome    = OceanBiome.YENGEC
    var isikOfseti: Float          = 0f
    var biyomGecisAktif: Boolean   = false
    var biyomGecisAlfasi: Int      = 0
    var biyomGecisKariyor: Boolean = true
    var eskiBiyomRenk: String      = "#004e7f"
    var yeniBiyomRenk: String      = "#004e7f"
    var biyomRenkGecisOrani: Float = 1.0f
    var derinlikZamanOfseti: Float = 0f

    // ── Oyun akış bayrakları ──────────────────────────────────────────────
    var bonusModu: Boolean    = false
    var bonusZamanlayici: Long = 0L

    // ── UI rect'leri ──────────────────────────────────────────────────────
    val duraklatmaButonRect: RectF   = RectF()
    val devamButonRect: RectF        = RectF()
    val menuButonRect: RectF         = RectF()
    val yenidenOynaRect: RectF       = RectF()
    val oyunBittiMenuRect: RectF     = RectF()
    val secenekRectleri: List<RectF> = listOf(RectF(), RectF(), RectF())
    val ipucuIkonRect: RectF         = RectF()
    var ipucuButonRect: RectF        = RectF()

    // ── Joystick ──────────────────────────────────────────────────────────
    var joystickBasili: Boolean  = false
    var joystickPointerId: Int   = -1
    var joystickMerkezX: Float   = 0f
    var joystickMerkezY: Float   = 0f
    var joystickTopX: Float      = 0f
    var joystickTopY: Float      = 0f
    val joystickYaricap: Float   = 150f
    val joystickIcYaricap: Float = 70f

    // ── Görsel efektler ───────────────────────────────────────────────────
    var zaferYaziZamani: Long          = 0L
    var seviyeAtlamaYaziZamani: Long   = 0L
    var kupaBmp: Bitmap?               = null
    var altinAlfa: Int                 = 0
    var altinGeribildirimiZamani: Long = 0L
    var basarimAlfasi: Int             = 0
    var sonBasarim: String             = ""

    // ── Ödül ──────────────────────────────────────────────────────────────
    var odulGosteriliyor: Boolean = false
    var odulZamanlayici: Long     = 0L
    var sonOdulMiktari: Int       = 0
    var aciklamaMetni: String     = ""

    // ── HUD string cache — FIX: hot path string alloc önleme ─────────────
    // Değer değişmediğinde aynı String instance'ı kullanılır
    private var _oncekiSkor = -1
    private var _oncekiAltin = -1
    private var _oncekiSeviye = -1
    var skorMetni: String = "Skor: 0"
        private set
    var altinMetni: String = "💰 0"
        private set
    var seviyeMetni: String = "Seviye: 1"
        private set

    fun hudMetinleriniGuncelle() {
        if (skor != _oncekiSkor) {
            _oncekiSkor = skor
            skorMetni = "Skor: $skor"
        }
        if (toplamAltin != _oncekiAltin) {
            _oncekiAltin = toplamAltin
            altinMetni = "💰 $toplamAltin"
        }
        if (seviye != _oncekiSeviye) {
            _oncekiSeviye = seviye
            seviyeMetni = "Seviye: $seviye"
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // GEÇİŞ GÜNCELLEME
    // ════════════════════════════════════════════════════════════════════

    fun gecisleriGuncelle() {
        soruGecisi.guncelle()
        duraklatGecisi.guncelle()
        oyunBittiGecisi.guncelle()
        saldiriGecisi.guncelle()
    }

    // ════════════════════════════════════════════════════════════════════
    // SIFIRLAMA
    // ════════════════════════════════════════════════════════════════════

    fun tumunuSifirla() {
        saldiri.sifirla()
        gucUp.sifirla()
        pet.sifirla()
        soru.sifirla()
        bossEfekt.sifirla()
        sarsinti.sifirla()

        baliklar.clear()
        engeller.clear()
        denizAnalari.clear()
        konfetiler.clear()
        carpismaParlama.clear()
        balikPartikuller.clear()
        kayanHasarlar.clear()

        // FIX-1: CopyOnWriteArrayList ile güvenli temizleme
        bosslar.forEach { it.bitir() }
        bosslar.clear()

        skor               = 0
        seriBalikSayisi    = 0
        toplamSeri         = 0
        _oyunBitti         = false
        bonusModu          = false
        bonusZamanlayici   = 0L
        _duraklatildi      = false
        oturumToplamBalik  = 0
        oturumDogruCevap   = 0

        // HUD cache sıfırla
        _oncekiSkor    = -1
        _oncekiAltin   = -1
        _oncekiSeviye  = -1
    }
}