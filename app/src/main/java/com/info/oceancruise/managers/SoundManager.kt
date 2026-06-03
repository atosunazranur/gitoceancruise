package com.info.oceancruise.managers
// Yöneticiler katmanı: Ses efektleri burada yönetilir

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.info.oceancruise.R

/**
 * Oyunun kısa ses efektlerini (balık yeme, çarpma vb.) yöneten sınıf.
 * SoundPool kullanır; sesler asenkron yüklenir, hazır olunca çalınır.
 *
 * @param context Ses dosyalarını yüklemek için kullanılan Context
 */
class SoundManager(context: Context) {

    // SoundPool: aynı anda birden fazla kısa ses efekti çalabilir
    private val soundPool: SoundPool

    // Ses ID'leri: yükleme sonrası atanır
    private var balikYemeSesiId = 0
    private var carpmaSesiId = 0
    private var mermiCikisSesiId = 0
    private var hazir = false
    private var yuklenenSayisi = 0
    private val toplamSes = 3
    init {
        // Ses kullanım amacını belirten AudioAttributes nesnesi
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)                         // Oyun içi ses
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)    // Efekt türü
            .build()

        // SoundPool oluşturulur: aynı anda en fazla 5 ses çalabilir
        soundPool = SoundPool.Builder()
            .setMaxStreams(5)
            .setAudioAttributes(audioAttributes)
            .build()

        // Yükleme tamamlandığında tetiklenen callback
        soundPool.setOnLoadCompleteListener { _, _, status ->
            if (status == 0) {
                yuklenenSayisi++
                if (yuklenenSayisi >= toplamSes) hazir = true
                // Tüm sesler yüklendiğinde sistem hazır işaretlenir
            }
        }

        // Ses dosyaları yüklenir (asenkron; callback'te tamamlanır)
        balikYemeSesiId  = soundPool.load(context, R.raw.balikye, 1)
        carpmaSesiId     = soundPool.load(context, R.raw.carpmaefekti, 1)
        mermiCikisSesiId = soundPool.load(context, R.raw.balikye, 1)    }

    /**
     * Balık yendiğinde çağrılır; yeme sesini çalar.
     */
    fun balikYemeSesiCal() {
        efektCal(balikYemeSesiId, oncelik = 1)
    }

    /**
     * Engele veya düşmana çarpıldığında çağrılır; çarpma sesini çalar.
     */
    fun carpmaSesiCal() {
        efektCal(carpmaSesiId, oncelik = 2)
    }
    fun mermiCikisSesiCal() {
        efektCal(mermiCikisSesiId, oncelik = 3)
    }

    /**
     * Belirtilen ses ID'siyle efekt çalar.
     * Sesler henüz yüklenmemişse çalmaz (NullPointerException önlenir).
     *
     * @param sesId    SoundPool'daki ses ID'si
     * @param oncelik  Aynı anda birden fazla ses çalarken öncelik sırası
     */
    private fun efektCal(sesId: Int, oncelik: Int) {
        if (hazir) soundPool.play(sesId, 1f, 1f, oncelik, 0, 1f)
        // sol/sağ ses = 1f/1f (mono), döngü = 0 (tekrar yok), hız = 1f (normal)
    }

    /**
     * Activity/View yok edildiğinde SoundPool kaynakları serbest bırakılır.
     * Bellek sızıntısını önler.
     */
    fun temizle() {
        soundPool.release()
    }
}