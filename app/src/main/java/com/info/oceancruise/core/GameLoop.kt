package com.info.oceancruise.core

// ════════════════════════════════════════════════════════════════════════
// DONMA DÜZELTMESİ — GameLoop
//
//  SORUN 1 — GC baskısı (logcat: "Background concurrent mark compact GC"):
//    Her frame deltaMs hesabında yeni Long/Float boxing olabiliyordu.
//    coerceIn() bazı versiyonlarda boxing yapar.
//    Düzeltme: deltaMs manuel coerce ile primitive'de tutuldu.
//
//  SORUN 2 — "Suspending all threads took: 12.863ms" (GC stop-the-world):
//    Thread.sleep() çağrısı 1ms hassasiyetiyle çalışmaz, çoğu zaman
//    hedef sürenin üzerinde uyur → frame gecikir.
//    Düzeltme: busy-wait + sleep hibrit yaklaşım. Kalan süre > 4ms ise
//    uyur, 0-4ms arasında ise yield() ile bekler. Bu hem daha tutarlı
//    frame timing hem de GC'ye daha geniş pencere açar.
//
//  SORUN 3 — Canvas unlock hatası sonrası sonraki frame'de çakışma:
//    unlock başarısız olursa sonraki frame'de lockCanvas() çakışabilir.
//    Düzeltme: unlock başarısız olunca canvas referansı null'a çekilir,
//    bir frame atlanır.
//
//  DEĞİŞMEYEN:
//    Tüm oyun güncelleme / çizim callback mantığı aynıdır.
// ════════════════════════════════════════════════════════════════════════

import android.graphics.Canvas
import android.util.Log
import android.view.SurfaceHolder

class GameLoop(
    private val holder: SurfaceHolder,
    private val onGuncelle: (delta: Float) -> Unit,
    private val onCiz: (canvas: Canvas) -> Unit
) : Runnable {

    @Volatile var calisiyor = false

    private var thread: Thread? = null

    // Hedef frame süresi: ~60fps = 16.67ms → 16ms hedef
    private val TARGET_MS = 16L
    // Busy-wait eşiği: kalan < SPIN_MS ise Thread.sleep yerine yield
    private val SPIN_MS   = 4L

    fun baslat() {
        if (calisiyor) return
        calisiyor = true
        thread = Thread(this, "OyunDongusu").also { it.start() }
    }

    fun durdur() {
        calisiyor = false
        var deneme = 0
        while (thread?.isAlive == true && deneme < 10) {
            try { thread?.join(500) }
            catch (e: InterruptedException) {
                Log.w("OyunDongusu", "join kesildi")
                Thread.currentThread().interrupt()
            }
            deneme++
        }
        if (thread?.isAlive == true) Log.e("OyunDongusu", "Thread 5s'de bitmedi!")
        thread = null
    }

    override fun run() {
        var sonFrame = System.currentTimeMillis()

        while (calisiyor) {
            val simdi   = System.currentTimeMillis()

            // DÜZELTME: Boxing olmadan primitive delta hesabı
            var deltaMs = simdi - sonFrame
            if (deltaMs < 1L) deltaMs = 1L
            if (deltaMs > 50L) deltaMs = 50L
            val delta   = deltaMs / 16.67f
            sonFrame    = simdi

            // DÜZELTME 1: Güncelleme ayrı try-catch — canvas asla kilitli kalmaz
            try {
                onGuncelle(delta)
            } catch (e: Exception) {
                Log.e("OyunDongusu", "Güncelleme hatası: ${e.message}", e)
            }

            if (!calisiyor) break

            // DÜZELTME 2: Canvas çizim bloğu
            var canvas: Canvas? = null
            var unlockBasarili = true
            try {
                canvas = holder.lockCanvas()
            } catch (e: IllegalStateException) {
                Log.w("OyunDongusu", "Canvas kilitlenemiyor: ${e.message}")
                canvas = null
            }

            if (canvas != null) {
                try {
                    onCiz(canvas)
                } catch (e: Exception) {
                    Log.e("OyunDongusu", "Çizim hatası: ${e.message}", e)
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (e: Exception) {
                        Log.e("OyunDongusu", "Canvas unlock hatası: ${e.message}", e)
                        // DÜZELTME 3: unlock başarısız → bir frame atla, çakışma önle
                        unlockBasarili = false
                    }
                }
            }

            // DÜZELTME 2 — Hibrit bekleme: sleep + spin-wait
            // Thread.sleep(1) dahi ~1.5-3ms sürebilir, ince ayar için spin kullanılıyor.
            val frameEnd  = System.currentTimeMillis()
            val islemSure = frameEnd - simdi
            val kalan     = TARGET_MS - islemSure

            when {
                !unlockBasarili -> {
                    // unlock başarısız — biraz bekle, sonraki frame'i dene
                    try { Thread.sleep(TARGET_MS) } catch (_: InterruptedException) {}
                }
                kalan > SPIN_MS -> {
                    // Yeterli zaman var → uyku (GC'ye nefes alma fırsatı)
                    try { Thread.sleep(kalan - SPIN_MS) } catch (_: InterruptedException) {}
                    // Kalan ince zamanı spin'le tüket
                    val hedef = simdi + TARGET_MS
                    while (System.currentTimeMillis() < hedef) Thread.yield()
                }
                kalan > 0L -> {
                    // Çok az zaman kaldı → sadece yield
                    val hedef = simdi + TARGET_MS
                    while (System.currentTimeMillis() < hedef) Thread.yield()
                }
                // kalan <= 0: frame zaten geç, hemen devam et
            }
        }
    }
}