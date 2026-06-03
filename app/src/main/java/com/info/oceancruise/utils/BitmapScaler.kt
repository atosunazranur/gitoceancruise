package com.info.oceancruise.utils
// Yardımcılar katmanı: Bitmap ölçekleme işlemleri burada toplanır

import android.content.Context
// Ekran yoğunluğunu (density) okumak için Context gerekir

import android.graphics.Bitmap
// Ölçeklenecek ve döndürülecek görsel tipi

/**
 * Bitmap görsellerini dp birimiyle ölçeklendirmek için kullanılan yardımcı nesne.
 * Tüm görsel yükleme işlemlerinde bu nesne çağrılır; böylece ölçekleme mantığı
 * tek bir yerde tutulur ve tekrar yazılmaz.
 */
object BitmapScaler {

    /**
     * Verilen bitmap'i, cihazın ekran yoğunluğuna göre dp → px'e çevirerek ölçekler.
     * En-boy oranı korunur; yalnızca genişlik dp cinsinden belirtilir.
     *
     * @param context  Ekran yoğunluğunu almak için kullanılan Context
     * @param bitmap   Ölçeklenecek orijinal görsel
     * @param dp       Hedef genişlik (density-independent pixel cinsinden)
     * @return         Ölçeklendirilmiş yeni Bitmap nesnesi
     */
    fun dpIleOlcekle(context: Context, bitmap: Bitmap, dp: Int): Bitmap {

        val px = dp * context.resources.displayMetrics.density
        // dp değerini, cihazın ekran yoğunluğuna göre gerçek piksel (px) değerine çevirir

        val enBoyOrani = bitmap.width.toFloat() / bitmap.height.toFloat()
        // Orijinal bitmap'in en-boy oranı hesaplanır (oranı bozmamak için)

        return Bitmap.createScaledBitmap(
            bitmap,
            px.toInt(),                     // Hedef genişlik (px)
            (px / enBoyOrani).toInt(),       // Oran korunarak hesaplanan hedef yükseklik
            true                            // Bilinear filtering: daha kaliteli ölçekleme
        )
    }
}
