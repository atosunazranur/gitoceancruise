package com.info.oceancruise.entities
// Varlıklar katmanı: Haritaya sabit yerleştirilen engel (kaya, mercan vb.)

import android.graphics.*

/**
 * Oyun haritasına rastgele yerleştirilen, temas ettiğinde hasar veren sabit engeli temsil eder.
 *
 * Düzeltme: gorseli_guncelle() → gorseliGuncelle() (Kotlin camelCase kuralı)
 */
class Obstacle(private var bmp: Bitmap, val x: Float, val y: Float) {

    val rect = RectF()

    init {
        val dolgu = 10f
        rect.set(
            x + dolgu,
            y + dolgu,
            (x + bmp.width) - dolgu,
            (y + bmp.height) - dolgu
        )
    }

    /**
     * Biyom değiştiğinde engelin görselini günceller.
     * Rect (hitbox) değişmez; konum aynı kalır.
     *
     * @param yeniBmp Yeni biyoma ait bitmap görseli
     */
    fun gorseliGuncelle(yeniBmp: Bitmap) {
        bmp = yeniBmp
    }

    fun ciz(canvas: Canvas, paint: Paint, camX: Float, camY: Float) {
        canvas.drawBitmap(bmp, x - camX, y - camY, paint)
    }
}