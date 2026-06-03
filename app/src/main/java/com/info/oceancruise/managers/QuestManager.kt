package com.info.oceancruise.managers

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.*

// ════════════════════════════════════════════════════════════════════════
// VERİ MODELLERİ
// ════════════════════════════════════════════════════════════════════════

/**
 * Tek bir görevin tüm durumunu taşıyan veri sınıfı.
 */
data class GorevBilgisi(
    val id: String,
    val baslik: String,
    val aciklama: String,
    val mevcutDeger: Int,
    val hedefDeger: Int,
    val odulAltin: Int,
    val tamamlandi: Boolean,
    val odulAlindi: Boolean,
    val oncekiGorevId: String? = null,
    val zincirAdi: String? = null,
    val zincirSirasi: Int? = null,
    val zincirKilitli: Boolean = false,
    val kategoriIkon: String = "🎯"
) {
    val ilerlemeYuzdesi: Float
        get() = (mevcutDeger.toFloat() / hedefDeger.toFloat()).coerceIn(0f, 1f)

    val odulAlinabilir: Boolean
        get() = tamamlandi && !odulAlindi && !zincirKilitli

    val durumEtiketi: String
        get() = when {
            zincirKilitli  -> "🔒 Öncekini tamamla"
            odulAlindi     -> "✅ Tamamlandı"
            tamamlandi     -> "🎁 Ödül al"
            else           -> "%${(ilerlemeYuzdesi * 100).toInt()}"
        }

    val kartRengi: String
        get() = when {
            odulAlindi     -> "#1a2a1a"
            odulAlinabilir -> "#1a2a1a"
            zincirKilitli  -> "#0d0d1a"
            tamamlandi     -> "#1a2a1a"
            else           -> "#0d1a2e"
        }

    val kartKenarligi: String
        get() = when {
            odulAlinabilir -> "#2ECC71"
            odulAlindi     -> "#2a3a2a"
            zincirKilitli  -> "#222244"
            else           -> "#1a3a5a"
        }
}

/**
 * Bir zincirin genel özetini taşır.
 */
data class ZincirOzeti(
    val zincirAdi: String,
    val zincirBasligi: String,
    val tamamlananAdim: Int,
    val toplamAdim: Int,
    val aktifGorevId: String?
) {
    val ilerlemeOrani: Float
        get() = (tamamlananAdim.toFloat() / toplamAdim.toFloat()).coerceIn(0f, 1f)
}

// ════════════════════════════════════════════════════════════════════════
// ZİNCİR TANIMLARI
// ════════════════════════════════════════════════════════════════════════

private object ZincirTanimlar {

    /** Balık avlama zinciri — 5 adım */
    val AVCI_ZINCIRI = listOf(
        "balik_50", "balik_100", "balik_250", "balik_500", "balik_1000"
    )

    /** Doğru cevap zinciri — 5 adım */
    val BILGIN_ZINCIRI = listOf(
        "soru_10", "soru_25", "soru_50", "soru_100", "soru_250"
    )

    /** Hayatta kalma zinciri — 5 adım (boss olmadan hayatta kalınan dakika) */
    val HAYATTA_KALMA_ZINCIRI = listOf(
        "hayatta_5", "hayatta_15", "hayatta_30", "hayatta_60", "hayatta_120"
    )


    val BASLIKLAR = mapOf(
        "avci_zinciri"          to "⚔️ Avcı Yolu",
        "bilgin_zinciri"        to "🧠 Bilgin Yolu",
        "hayatta_kalma_zinciri" to "💪 Hayatta Kalma Yolu",
    )

    val ID_HARITASI: Map<String, Pair<String, Int>> by lazy {
        val harita = mutableMapOf<String, Pair<String, Int>>()
        AVCI_ZINCIRI.forEachIndexed           { idx, id -> harita[id] = "avci_zinciri"          to idx }
        BILGIN_ZINCIRI.forEachIndexed         { idx, id -> harita[id] = "bilgin_zinciri"        to idx }
        HAYATTA_KALMA_ZINCIRI.forEachIndexed  { idx, id -> harita[id] = "hayatta_kalma_zinciri" to idx }
        harita
    }

    fun oncekiGorevIdBul(gorevId: String): String? {
        val (zincirAdi, sira) = ID_HARITASI[gorevId] ?: return null
        if (sira == 0) return null
        val zincir = when (zincirAdi) {
            "avci_zinciri"          -> AVCI_ZINCIRI
            "bilgin_zinciri"        -> BILGIN_ZINCIRI
            "hayatta_kalma_zinciri" -> HAYATTA_KALMA_ZINCIRI
            else                    -> return null
        }
        return zincir.getOrNull(sira - 1)
    }
}

// ════════════════════════════════════════════════════════════════════════
// GÖREV YÖNETİCİSİ
// ════════════════════════════════════════════════════════════════════════

/**
 * Tüm görev verilerini yöneten sınıf.
 *
 * YENİ GÖREVLER:
 *   Günlük:
 *     • 🕐 Günlük Kaşif        → Bir oyun seansında 3 dakika hayatta kal
 *     • 🌙 Gece Avcısı         → Gece eventi sırasında 20 balık ye
 *     • ⛈️ Fırtına Savaşçısı  → Fırtına eventi sırasında 10 balık ye
 *     • 🌊 Event Hayatta Kalma → Herhangi bir event sırasında 60 saniye hayatta kal
 *
 *   Zincir:
 *     • 💪 Hayatta Kalma Yolu  → 5, 15, 30, 60, 120 dakika toplam hayatta kalma
 *     • 🌊 Okyanus Olayları    → 5, 15, 30 event tamamlama
 */
class QuestManager(context: Context) {

    private val gorevPrefs: SharedPreferences =
        context.getSharedPreferences("OceanCruiseMissions", Context.MODE_PRIVATE)

    private val oyunPrefs: SharedPreferences =
        context.getSharedPreferences("OceanCruisePrefs", Context.MODE_PRIVATE)

    // ════════════════════════════════════════════════════════════════════
    // HEDEFLER
    // ════════════════════════════════════════════════════════════════════

    // Günlük görev hedefleri
    val gunlukBalikHedefi        = 50
    val gunlukDogruHedefi        = 10
    val gunlukBossHedefi         = 1
    val gunlukSeriHedefi         = 3
    val gunlukAltinHedefi        = 200
    val gunlukHayattaKalmaHedefi = 180   // saniye (3 dakika)
    val gunlukGeceBalikHedefi    = 20    // gece eventi sırasında balık
    val gunlukFirtinaBalikHedefi = 10    // fırtına sırasında balık
    val gunlukEventSureHedefi    = 60    // saniye (herhangi event sırasında)

    // ════════════════════════════════════════════════════════════════════
    // BİRİKİMLİ (KALICI) SAYAÇLAR
    // ════════════════════════════════════════════════════════════════════

    var toplamYenilenBalik: Int
        get() = gorevPrefs.getInt("toplamYenilenBalik", 0)
        set(deger) { gorevPrefs.edit().putInt("toplamYenilenBalik", deger).apply() }

    var toplamDogruCevap: Int
        get() = gorevPrefs.getInt("toplamDogruCevap", 0)
        set(deger) { gorevPrefs.edit().putInt("toplamDogruCevap", deger).apply() }

    /** Toplam hayatta kalınan dakika (sıfırlanmaz) */
    var toplamHayattaKalinDakika: Int
        get() = gorevPrefs.getInt("toplamHayattaKalinDakika", 0)
        set(v) { gorevPrefs.edit().putInt("toplamHayattaKalinDakika", v).apply() }

    /** Toplam tamamlanan event sayısı (sıfırlanmaz) */
    var toplamTamamlananEvent: Int
        get() = gorevPrefs.getInt("toplamTamamlananEvent", 0)
        set(v) { gorevPrefs.edit().putInt("toplamTamamlananEvent", v).apply() }

    // ════════════════════════════════════════════════════════════════════
    // GÜNLÜK SAYAÇLAR
    // ════════════════════════════════════════════════════════════════════

    private var gunlukBalikSayisi: Int
        get()  = gorevPrefs.getInt("gunlukBalikSayisi", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukBalikSayisi", v).apply()

    private var gunlukDogruSayisi: Int
        get()  = gorevPrefs.getInt("gunlukDogruSayisi", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukDogruSayisi", v).apply()

    private var gunlukBossSayisi: Int
        get()  = gorevPrefs.getInt("gunlukBossSayisi", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukBossSayisi", v).apply()

    private var gunlukSeriSayisi: Int
        get()  = gorevPrefs.getInt("gunlukSeriSayisi", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukSeriSayisi", v).apply()

    private var gunlukAltinKazanilan: Int
        get()  = gorevPrefs.getInt("gunlukAltinKazanilan", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukAltinKazanilan", v).apply()

    /** Bugün hayatta kalınan toplam saniye */
    private var gunlukHayattaKalinSaniye: Int
        get()  = gorevPrefs.getInt("gunlukHayattaKalinSaniye", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukHayattaKalinSaniye", v).apply()

    /** Bugün gece eventi sırasında yenilen balık */
    private var gunlukGeceBalikSayisi: Int
        get()  = gorevPrefs.getInt("gunlukGeceBalikSayisi", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukGeceBalikSayisi", v).apply()

    /** Bugün fırtına eventi sırasında yenilen balık */
    private var gunlukFirtinaBalikSayisi: Int
        get()  = gorevPrefs.getInt("gunlukFirtinaBalikSayisi", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukFirtinaBalikSayisi", v).apply()

    /** Bugün herhangi bir event sırasında hayatta kalınan saniye */
    private var gunlukEventSureSaniye: Int
        get()  = gorevPrefs.getInt("gunlukEventSureSaniye", 0)
        set(v) = gorevPrefs.edit().putInt("gunlukEventSureSaniye", v).apply()

    // ── Ödül alındı bayrakları ─────────────────────────────────────────

    private var balikOdulAlindi: Boolean
        get()  = gorevPrefs.getBoolean("balikOdulAlindi", false)
        set(v) = gorevPrefs.edit().putBoolean("balikOdulAlindi", v).apply()

    private var soruOdulAlindi: Boolean
        get()  = gorevPrefs.getBoolean("soruOdulAlindi", false)
        set(v) = gorevPrefs.edit().putBoolean("soruOdulAlindi", v).apply()

    private var bossOdulAlindi: Boolean
        get()  = gorevPrefs.getBoolean("bossOdulAlindi", false)
        set(v) = gorevPrefs.edit().putBoolean("bossOdulAlindi", v).apply()

    private var seriOdulAlindi: Boolean
        get()  = gorevPrefs.getBoolean("seriOdulAlindi", false)
        set(v) = gorevPrefs.edit().putBoolean("seriOdulAlindi", v).apply()

    private var altinOdulAlindi: Boolean
        get()  = gorevPrefs.getBoolean("altinOdulAlindi", false)
        set(v) = gorevPrefs.edit().putBoolean("altinOdulAlindi", v).apply()

    private var hayattaKalmaOdulAlindi: Boolean
        get()  = gorevPrefs.getBoolean("hayattaKalmaOdulAlindi", false)
        set(v) = gorevPrefs.edit().putBoolean("hayattaKalmaOdulAlindi", v).apply()



    // ── Anlık oyun oturumu sayacı (kaydedilmez, sadece bu session için) ──
    // OyunMekanigiYoneticisi her saniye çağırır
    private var oturumSaniyeSayaci = 0
    private var sonSaniyeZamani = System.currentTimeMillis()

    // ════════════════════════════════════════════════════════════════════
    // BAŞLATICI
    // ════════════════════════════════════════════════════════════════════

    init {
        gunlukGorevleriSifirla()
    }

    // ════════════════════════════════════════════════════════════════════
    // GÜNLÜK SIFIRLAMA
    // ════════════════════════════════════════════════════════════════════

    private fun gunlukGorevleriSifirla() {
        val sonTarih = gorevPrefs.getString("sonGuncellenmeTarihi", "")
        val bugun    = bugunTarihi()

        if (sonTarih != bugun) {
            gorevPrefs.edit()
                .putInt("gunlukBalikSayisi",        0)
                .putInt("gunlukDogruSayisi",         0)
                .putInt("gunlukBossSayisi",          0)
                .putInt("gunlukSeriSayisi",          0)
                .putInt("gunlukAltinKazanilan",      0)
                .putInt("gunlukHayattaKalinSaniye",  0)
                .putInt("gunlukGeceBalikSayisi",     0)
                .putInt("gunlukFirtinaBalikSayisi",  0)
                .putInt("gunlukEventSureSaniye",     0)
                .putBoolean("balikOdulAlindi",           false)
                .putBoolean("soruOdulAlindi",            false)
                .putBoolean("bossOdulAlindi",            false)
                .putBoolean("seriOdulAlindi",            false)
                .putBoolean("altinOdulAlindi",           false)
                .putBoolean("hayattaKalmaOdulAlindi",    false)
                .putBoolean("geceBalikOdulAlindi",       false)
                .putBoolean("firtinaBalikOdulAlindi",    false)
                .putBoolean("eventSureOdulAlindi",       false)
                .putString("sonGuncellenmeTarihi", bugun)
                .apply()
        }
    }

    private fun bugunTarihi(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    // ════════════════════════════════════════════════════════════════════
    // OLAY GÜNCELLEME — Oyun içinden çağrılır
    // ════════════════════════════════════════════════════════════════════

    /** Bir balık yenildiğinde çağrılır */
    fun balikEklendi() {
        gunlukGorevleriSifirla()
        gunlukBalikSayisi++
        toplamYenilenBalik++
    }

    /**
     * Bir balık yenildiğinde, aktif event bilgisiyle birlikte çağrılır.
     * Gece/fırtına event sayaçlarını günceller.
     *
     * @param aktifEvent Mevcut OceanEventType (string olarak: "NIGHT", "STORM", "GOLD_RAIN", "NONE")
     */
    fun balikEklendiEventli(aktifEvent: String) {
        balikEklendi()
        when (aktifEvent) {
            "NIGHT" -> gunlukGeceBalikSayisi++
            "STORM" -> gunlukFirtinaBalikSayisi++
        }
    }

    /** Bir soru doğru yanıtlandığında çağrılır */
    fun dogruCevapEklendi() {
        gunlukGorevleriSifirla()
        gunlukDogruSayisi++
        toplamDogruCevap++
    }

    /** Bir boss yenildiğinde çağrılır */
    fun bossYenildi() {
        gunlukGorevleriSifirla()
        gunlukBossSayisi++
    }

    /** Bir seri tamamlandığında çağrılır */
    fun seriTamamlandi() {
        gunlukGorevleriSifirla()
        gunlukSeriSayisi++
    }

    /** Altın kazanıldığında çağrılır */
    fun altinKazanildi(miktar: Int) {
        gunlukGorevleriSifirla()
        gunlukAltinKazanilan += miktar
    }

    /**
     * Her saniye OyunMekanigiYoneticisi tarafından çağrılır.
     * Hayatta kalma ve event süresi sayaçlarını günceller.
     *
     * @param bossAktif   Boss sahnedeyse true (boss varken hayatta kalma sayılmaz)
     * @param aktifEvent  Mevcut event türü string olarak ("NONE", "NIGHT", "STORM", "GOLD_RAIN")
     */
    fun saniyeGecti(bossAktif: Boolean = false, aktifEvent: String = "NONE") {
        if (bossAktif) return  // Boss varken hayatta kalma görevi sayılmaz

        gunlukHayattaKalinSaniye++

        // Her 60 saniyede bir kalıcı dakika sayacını artır
        if (gunlukHayattaKalinSaniye % 60 == 0) {
            toplamHayattaKalinDakika++
        }

        // Event sırasındaysa event süre sayacını artır
        if (aktifEvent != "NONE") {
            gunlukEventSureSaniye++

            // Her tamamlanan event dakikasında kalıcı sayacı artır
            // (Event başına sayılır; eventSuresiMs / 60_000 kadar dakika)
            // Basitleştirmek için: event başlangıcı/bitişini OceanEventManager takip eder,
            // burada sadece "event sırasında geçen saniye" kaydedilir.
        }
    }



    // ════════════════════════════════════════════════════════════════════
    // GÖREV LİSTESİ
    // ════════════════════════════════════════════════════════════════════

    fun tumGorevleriGetir(): List<GorevBilgisi> {
        val liste = mutableListOf<GorevBilgisi>()

        // ── Günlük görevler ───────────────────────────────────────────────
        liste.add(gunlukBalikGoreviOlustur())
        liste.add(gunlukSoruGoreviOlustur())
        liste.add(gunlukBossGoreviOlustur())
        liste.add(gunlukSeriGoreviOlustur())
        liste.add(gunlukAltinGoreviOlustur())
        liste.add(gunlukHayattaKalmaGoreviOlustur())

        // ── Kalıcı başarım zincirleri ─────────────────────────────────────
        liste.addAll(balikBasarimlariniOlustur())
        liste.addAll(soruBasarimlariniOlustur())
        liste.addAll(hayattaKalmaBasarimlariniOlustur())

        // ── Zincir kilidi bilgisini ekle ──────────────────────────────────
        val odulAlinanIdler: Set<String> = liste
            .filter { it.odulAlindi }
            .map    { it.id }
            .toSet()

        return liste.map { gorev ->
            val oncekiId   = ZincirTanimlar.oncekiGorevIdBul(gorev.id)
            val kilitli    = oncekiId != null && oncekiId !in odulAlinanIdler
            val (zincirAdi, zincirSirasi) =
                ZincirTanimlar.ID_HARITASI[gorev.id] ?: (null to null)
            gorev.copy(
                oncekiGorevId = oncekiId,
                zincirAdi     = zincirAdi,
                zincirSirasi  = zincirSirasi,
                zincirKilitli = kilitli
            )
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ZİNCİR ÖZETLERİ
    // ════════════════════════════════════════════════════════════════════

    fun zincirOzetleriniGetir(): List<ZincirOzeti> {
        val gorevler = tumGorevleriGetir()
        val gorevMap = gorevler.associateBy { it.id }

        return listOf(
            ZincirTanimlar.AVCI_ZINCIRI          to "avci_zinciri",
            ZincirTanimlar.BILGIN_ZINCIRI         to "bilgin_zinciri",
            ZincirTanimlar.HAYATTA_KALMA_ZINCIRI  to "hayatta_kalma_zinciri",
        ).map { (zincirIdleri, zincirAdi) ->
            val zincirGorevleri = zincirIdleri.mapNotNull { gorevMap[it] }
            val tamamlanan      = zincirGorevleri.count { it.odulAlindi }
            val aktifGorevId = zincirGorevleri
                .firstOrNull { !it.zincirKilitli && !it.odulAlindi }
                ?.id
            ZincirOzeti(
                zincirAdi      = zincirAdi,
                zincirBasligi  = ZincirTanimlar.BASLIKLAR[zincirAdi] ?: zincirAdi,
                tamamlananAdim = tamamlanan,
                toplamAdim     = zincirGorevleri.size,
                aktifGorevId   = aktifGorevId
            )
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ÖDÜL ALMA
    // ════════════════════════════════════════════════════════════════════

    fun odulAl(gorevId: String): Int {
        val gorevler = tumGorevleriGetir()
        val gorev    = gorevler.find { it.id == gorevId } ?: return 0
        if (gorev.zincirKilitli)   return 0
        if (!gorev.odulAlinabilir) return 0

        when (gorevId) {
            "gunluk_balik"          -> balikOdulAlindi         = true
            "gunluk_soru"           -> soruOdulAlindi           = true
            "gunluk_boss"           -> bossOdulAlindi           = true
            "gunluk_seri"           -> seriOdulAlindi           = true
            "gunluk_altin"          -> altinOdulAlindi          = true
            "gunluk_hayatta_kalma"  -> hayattaKalmaOdulAlindi   = true

            else -> gorevPrefs.edit()
                .putBoolean("odul_$gorevId", true)
                .apply()
        }

        val mevcutAltin = oyunPrefs.getInt("total_gold", 0)
        oyunPrefs.edit()
            .putInt("total_gold", mevcutAltin + gorev.odulAltin)
            .apply()

        return gorev.odulAltin
    }

    // ════════════════════════════════════════════════════════════════════
    // GÖREV OLUŞTURUCULAR — Günlük (mevcut)
    // ════════════════════════════════════════════════════════════════════

    private fun gunlukBalikGoreviOlustur() = GorevBilgisi(
        id           = "gunluk_balik",
        baslik       = "🐟 Günlük Avcı",
        aciklama     = "Bugün $gunlukBalikHedefi balık ye",
        mevcutDeger  = gunlukBalikSayisi.coerceAtMost(gunlukBalikHedefi),
        hedefDeger   = gunlukBalikHedefi,
        odulAltin    = 50,
        tamamlandi   = gunlukBalikSayisi >= gunlukBalikHedefi,
        odulAlindi   = balikOdulAlindi,
        kategoriIkon = "🐟"
    )

    private fun gunlukSoruGoreviOlustur() = GorevBilgisi(
        id           = "gunluk_soru",
        baslik       = "📝 Günlük Bilgin",
        aciklama     = "Bugün $gunlukDogruHedefi soruyu doğru yanıtla",
        mevcutDeger  = gunlukDogruSayisi.coerceAtMost(gunlukDogruHedefi),
        hedefDeger   = gunlukDogruHedefi,
        odulAltin    = 100,
        tamamlandi   = gunlukDogruSayisi >= gunlukDogruHedefi,
        odulAlindi   = soruOdulAlindi,
        kategoriIkon = "📝"
    )

    private fun gunlukBossGoreviOlustur() = GorevBilgisi(
        id           = "gunluk_boss",
        baslik       = "⚔️ Günlük Savaşçı",
        aciklama     = "Bugün $gunlukBossHedefi boss'u yık",
        mevcutDeger  = gunlukBossSayisi.coerceAtMost(gunlukBossHedefi),
        hedefDeger   = gunlukBossHedefi,
        odulAltin    = 150,
        tamamlandi   = gunlukBossSayisi >= gunlukBossHedefi,
        odulAlindi   = bossOdulAlindi,
        kategoriIkon = "⚔️"
    )

    private fun gunlukSeriGoreviOlustur() = GorevBilgisi(
        id           = "gunluk_seri",
        baslik       = "🎯 Günlük Seri Avcısı",
        aciklama     = "Bugün $gunlukSeriHedefi seri tamamla",
        mevcutDeger  = gunlukSeriSayisi.coerceAtMost(gunlukSeriHedefi),
        hedefDeger   = gunlukSeriHedefi,
        odulAltin    = 75,
        tamamlandi   = gunlukSeriSayisi >= gunlukSeriHedefi,
        odulAlindi   = seriOdulAlindi,
        kategoriIkon = "🎯"
    )

    private fun gunlukAltinGoreviOlustur() = GorevBilgisi(
        id           = "gunluk_altin",
        baslik       = "💰 Günlük Hazineci",
        aciklama     = "Bugün $gunlukAltinHedefi altın kazan",
        mevcutDeger  = gunlukAltinKazanilan.coerceAtMost(gunlukAltinHedefi),
        hedefDeger   = gunlukAltinHedefi,
        odulAltin    = 80,
        tamamlandi   = gunlukAltinKazanilan >= gunlukAltinHedefi,
        odulAlindi   = altinOdulAlindi,
        kategoriIkon = "💰"
    )

    // ════════════════════════════════════════════════════════════════════
    // GÖREV OLUŞTURUCULAR — Günlük (YENİ)
    // ════════════════════════════════════════════════════════════════════

    /**
     * 🕐 Günlük Kaşif: Bir seansta 3 dakika boss olmadan hayatta kal.
     * Boss aktifken saniye sayılmaz.
     */
    private fun gunlukHayattaKalmaGoreviOlustur() = GorevBilgisi(
        id           = "gunluk_hayatta_kalma",
        baslik       = "🕐 Günlük Kaşif",
        aciklama     = "Boss olmadan ${gunlukHayattaKalmaHedefi / 60} dakika hayatta kal",
        mevcutDeger  = gunlukHayattaKalinSaniye.coerceAtMost(gunlukHayattaKalmaHedefi),
        hedefDeger   = gunlukHayattaKalmaHedefi,
        odulAltin    = 90,
        tamamlandi   = gunlukHayattaKalinSaniye >= gunlukHayattaKalmaHedefi,
        odulAlindi   = hayattaKalmaOdulAlindi,
        kategoriIkon = "🕐"
    )



    // ════════════════════════════════════════════════════════════════════
    // GÖREV OLUŞTURUCULAR — Kalıcı Başarım Zincirleri
    // ════════════════════════════════════════════════════════════════════

    private fun balikBasarimlariniOlustur(): List<GorevBilgisi> {
        val tanimlar = listOf(
            Triple("balik_50",   "🐟 İlk Avcı",          50),
            Triple("balik_100",  "🏆 Acemi Avcı",         100),
            Triple("balik_250",  "🎣 Usta Avcı",          250),
            Triple("balik_500",  "🔱 Denizlerin Hakimi",  500),
            Triple("balik_1000", "👑 Okyanus Efsanesi",   1000)
        )
        val ikonlar = listOf("🐟", "🏆", "🎣", "🔱", "👑")
        return tanimlar.mapIndexed { idx, (id, baslik, hedef) ->
            GorevBilgisi(
                id           = id,
                baslik       = baslik,
                aciklama     = "$hedef balık ye",
                mevcutDeger  = toplamYenilenBalik.coerceAtMost(hedef),
                hedefDeger   = hedef,
                odulAltin    = hedef / 5,
                tamamlandi   = toplamYenilenBalik >= hedef,
                odulAlindi   = gorevPrefs.getBoolean("odul_$id", false),
                kategoriIkon = ikonlar[idx]
            )
        }
    }

    private fun soruBasarimlariniOlustur(): List<GorevBilgisi> {
        val tanimlar = listOf(
            Triple("soru_10",  "📝 Öğrenci",          10),
            Triple("soru_25",  "🧠 Matematik Dehası",  25),
            Triple("soru_50",  "🎓 Zeki Yunuslar",     50),
            Triple("soru_100", "👨‍🏫 Profesör",         100),
            Triple("soru_250", "🔬 Dahi",              250)
        )
        return tanimlar.map { (id, baslik, hedef) ->
            GorevBilgisi(
                id          = id,
                baslik      = baslik,
                aciklama    = "$hedef soruyu doğru yanıtla",
                mevcutDeger = toplamDogruCevap.coerceAtMost(hedef),
                hedefDeger  = hedef,
                odulAltin   = hedef * 2,
                tamamlandi  = toplamDogruCevap >= hedef,
                odulAlindi  = gorevPrefs.getBoolean("odul_$id", false)
            )
        }
    }

    /**
     * 💪 Hayatta Kalma Yolu — 5 adım.
     * Toplam hayatta kalınan dakika birikimli olarak izlenir.
     */
    private fun hayattaKalmaBasarimlariniOlustur(): List<GorevBilgisi> {
        val tanimlar = listOf(
            Triple("hayatta_5",   "🌱 Deniz Yavrusu",    5),
            Triple("hayatta_15",  "🐬 Deniz Gezgini",    15),
            Triple("hayatta_30",  "🌊 Derin Kaşif",      30),
            Triple("hayatta_60",  "⚓ Denizci Kaptan",   60),
            Triple("hayatta_120", "🔱 Okyanusun Efendisi", 120)
        )
        return tanimlar.map { (id, baslik, hedefDakika) ->
            GorevBilgisi(
                id           = id,
                baslik       = baslik,
                aciklama     = "Toplamda $hedefDakika dakika hayatta kal",
                mevcutDeger  = toplamHayattaKalinDakika.coerceAtMost(hedefDakika),
                hedefDeger   = hedefDakika,
                odulAltin    = hedefDakika * 3,
                tamamlandi   = toplamHayattaKalinDakika >= hedefDakika,
                odulAlindi   = gorevPrefs.getBoolean("odul_$id", false),
                kategoriIkon = "💪"
            )
        }
    }



    // ════════════════════════════════════════════════════════════════════
    // YARDIMCI
    // ════════════════════════════════════════════════════════════════════

    fun gunlukIlerlemeMetniniGetir(): String {
        val balikDurum = if (balikOdulAlindi) "TAMAMLANDI" else "$gunlukBalikSayisi/$gunlukBalikHedefi"
        val soruDurum  = if (soruOdulAlindi)  "TAMAMLANDI" else "$gunlukDogruSayisi/$gunlukDogruHedefi"
        return "🐟: $balikDurum | 📝: $soruDurum"
    }

    fun basarimlariGetir(): List<String> =
        tumGorevleriGetir()
            .filter { it.tamamlandi }
            .map    { it.baslik }
}