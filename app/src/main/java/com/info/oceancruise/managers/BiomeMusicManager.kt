package com.info.oceancruise.managers

// ════════════════════════════════════════════════════════════════════════
// BiomeMusicManager
//
// Her biyom için farklı bir arka plan müziği çalar.
// Biyom değişince eski müzik durur, yeni müzik başlar.
// Oyun durdurulunca / kapatılınca müzik durur, resume'da devam eder.
//
// KULLANIM:
//   1. res/raw/ klasörüne şu dosyaları koy:
//      music_yengec.mp3  music_mercan.mp3  music_bombe.mp3
//      music_derin.mp3   music_abyss.mp3
//
//   2. GameView veya GameMechanicsManager'da:
//      private val muzikYoneticisi = BiomeMusicManager(context, dataManager)
//
//   3. Biyom değişince (biyomuGuncelle içinde):
//      muzikYoneticisi.biyomMuziginiOyna(durum.mevcutBiyom)
//
//   4. GameView.pause() içinde:
//      muzikYoneticisi.duraklat()
//
//   5. GameView.resume() içinde:
//      muzikYoneticisi.devamEt()
//
//   6. GameView.temizle() içinde:
//      muzikYoneticisi.temizle()
// ════════════════════════════════════════════════════════════════════════

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.info.oceancruise.R
import com.info.oceancruise.data.OceanBiome

class BiomeMusicManager(
    private val context: Context,
    private val dataManager: DataManager
) {
    // Şu an çalan müziğin MediaPlayer'ı
    private var mevcutPlayer: MediaPlayer? = null

    // Şu an hangi biyomun müziği çalıyor (tekrar başlatmayı önler)
    private var mevcutBiyom: OceanBiome? = null

    // Kullanıcı müziği kapattıysa çalmıyoruz
    private val muzikAcikMi: Boolean get() = dataManager.muzikAcikMi()

    // Ses seviyesi (0.0f - 1.0f)
    private val ses = 0.4f  // Oyun efektlerinin üstüne çıkmasın diye biraz kısık

    // ── Her biyom için raw resource ID'si ────────────────────────────────
    private fun biyomResId(biyom: OceanBiome): Int = when (biyom) {
        OceanBiome.YENGEC -> R.raw.arkaplan
        OceanBiome.MERCAN -> R.raw.arkaplan1
        OceanBiome.BOMBE -> R.raw.arkaplan2
        OceanBiome.DERIN -> R.raw.arkaplan3
        OceanBiome.ABYSS -> R.raw.arkaplan4
    }

    // ════════════════════════════════════════════════════════════════════
    // ANA FONKSİYONLAR
    // ════════════════════════════════════════════════════════════════════

    /**
     * Verilen biyomun müziğini başlatır.
     * Zaten aynı biyomun müziği çalıyorsa hiçbir şey yapmaz.
     * Farklı bir biyom gelince eski müziği durdurur, yenisini başlatır.
     */
    fun biyomMuziginiOyna(biyom: OceanBiome) {
        // Aynı biyom zaten çalıyorsa tekrar başlatma
        if (biyom == mevcutBiyom && mevcutPlayer?.isPlaying == true) return

        // Kullanıcı müziği kapattıysa çalma
        if (!muzikAcikMi) return

        eskiPlayerDurdur()

        try {
            val resId = biyomResId(biyom)
            mevcutPlayer = MediaPlayer.create(context, resId)?.apply {
                isLooping = true                // Sonsuz döngü
                setVolume(ses, ses)
                setOnErrorListener { mp, what, extra ->
                    Log.e("BiomeMuzik", "MediaPlayer hata: what=$what extra=$extra")
                    mp.reset()
                    false
                }
                start()
            }
            mevcutBiyom = biyom
            Log.d("BiomeMuzik", "Müzik başlatıldı: ${biyom.name}")
        } catch (e: Exception) {
            Log.e("BiomeMuzik", "Müzik başlatılamadı: ${e.message}")
            mevcutPlayer = null
        }
    }

    /**
     * Oyun duraklatılınca çağır — müziği geçici olarak durdurur.
     * resume() ile kaldığı yerden devam eder.
     */
    fun duraklat() {
        try {
            if (mevcutPlayer?.isPlaying == true) {
                mevcutPlayer?.pause()
            }
        } catch (e: Exception) {
            Log.e("BiomeMuzik", "Duraklat hatası: ${e.message}")
        }
    }

    /**
     * Oyun devam edince çağır — müzik kaldığı yerden devam eder.
     */
    fun devamEt() {
        if (!muzikAcikMi) return
        try {
            val player = mevcutPlayer ?: return
            if (!player.isPlaying) {
                player.start()
            }
        } catch (e: Exception) {
            Log.e("BiomeMuzik", "Devam hatası: ${e.message}")
            // Player bozulduysa biyomu tekrar başlat
            mevcutBiyom?.let { biyomMuziginiOyna(it) }
        }
    }

    /**
     * Activity/GameView yok edilince çağır — tüm kaynakları serbest bırakır.
     */
    fun temizle() {
        eskiPlayerDurdur()
        mevcutBiyom = null
    }

    /**
     * Kullanıcı ayarlardan müziği açıp kapattığında çağır.
     * Kapatınca müzik durur, açınca mevcut biyomdan devam eder.
     */
    fun ayarDegisti() {
        if (muzikAcikMi) {
            mevcutBiyom?.let { biyomMuziginiOyna(it) }
        } else {
            duraklat()
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // YARDIMCI
    // ════════════════════════════════════════════════════════════════════

    private fun eskiPlayerDurdur() {
        try {
            mevcutPlayer?.apply {
                if (isPlaying) stop()
                reset()
                release()
            }
        } catch (e: Exception) {
            Log.e("BiomeMuzik", "Player durdurma hatası: ${e.message}")
        } finally {
            mevcutPlayer = null
        }
    }
}