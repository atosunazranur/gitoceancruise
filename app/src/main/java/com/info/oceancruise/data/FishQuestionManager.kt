package com.info.oceancruise.data

import kotlin.random.Random

/**
 * 0-6 yaş grubuna özel görsel soru modeli.
 *
 * n1         → Sol gruptaki balık sayısı (1-5)
 * n2         → Sağ gruptaki balık sayısı (1-5)
 * dogruCevap → n1 + n2 (2-10 arası)
 * secenekler → 3 şık: doğru cevap + 2 yanlış, karıştırılmış
 */
data class BalikSorusu(
    val n1: Int,
    val n2: Int,
    val dogruCevap: Int,
    val secenekler: List<Int>
)

/**
 * 0-6 yaş grubu için görsel toplama soruları üretir.
 *
 * Kural seti:
 *   • n1 ve n2 her biri 1-5 arası → ekranda 2-10 balık görünür
 *   • Toplam 10'u geçmez → küçük çocuklar için yönetilebilir
 *   • Yanlış şıklar ±1 veya ±2 sapmayla üretilir (çok uzak olunca trivial olur)
 *   • Negatif ve tekrar eden şıklar filtrelenir
 */
class FishQuestionManager {

    // 0-6 yaş için toplam ≤ 10 olan tüm (n1, n2) çiftleri
    private val soruHavuzu: List<Pair<Int, Int>> = listOf(
        1 to 1, 1 to 2, 2 to 1, 1 to 3, 3 to 1,
        2 to 2, 1 to 4, 4 to 1, 2 to 3, 3 to 2,
        1 to 5, 5 to 1, 2 to 4, 4 to 2, 3 to 3
    )

    // Karma sırayla gezmek için deste (tüm çiftler birer kez kullanılınca yeniden karıştırılır)
    private var deste: MutableList<Pair<Int, Int>> = mutableListOf()

    /**
     * Bir sonraki soruyu üretir.
     * Tüm çiftler tüketilince deste yeniden karıştırılır.
     */
    fun yeniSoruUret(): BalikSorusu {
        if (deste.isEmpty()) {
            deste = soruHavuzu.shuffled().toMutableList()
        }
        val (n1, n2) = deste.removeFirst()
        return olustur(n1, n2)
    }

    /**
     * Belirtilen değerlerden doğrudan soru üretir (test veya özel durum için).
     *
     * @param n1 Sol grup balık sayısı
     * @param n2 Sağ grup balık sayısı
     */
    fun olustur(n1: Int, n2: Int): BalikSorusu {
        val dogru = n1 + n2

        val yanlislar = mutableSetOf<Int>()

        // ±1 ve ±2 sapmalardan 2 yanlış şık seç
        val adaylar = listOf(dogru - 1, dogru + 1, dogru - 2, dogru + 2)
            .shuffled()
            .filter { it > 0 && it != dogru }

        for (aday in adaylar) {
            if (yanlislar.size >= 2) break
            yanlislar.add(aday)
        }

        // Çok nadir durumda (dogru=1) ±aday bulunamazsa fallback
        while (yanlislar.size < 2) {
            val fallback = Random.nextInt(1, 11)
            if (fallback != dogru) yanlislar.add(fallback)
        }

        val secenekler = (yanlislar.toList() + dogru).shuffled()

        return BalikSorusu(
            n1         = n1,
            n2         = n2,
            dogruCevap = dogru,
            secenekler = secenekler
        )
    }
}