package com.info.oceancruise.data
// Veri katmanı: Okyanus biyomları

import com.info.oceancruise.R

/**
 * Her biyomun kaç ve hangi boss'ların çıkacağı bossResIdleri listesiyle tanımlanır.
 * Liste kaç eleman içeriyorsa o kadar boss aynı anda sahneye girer.
 *
 * obstacleResIdleri → Biyomda rastgele seçilecek engel görselleri listesi
 * maxEngelEkstra    → Seviye atlamada eklenecek maks ekstra engel (0 = ekleme)
 */
enum class OceanBiome(
    val minLevel: Int,
    val obstacleResIdleri: List<Int>,  // Birden fazla engel görseli
    val bossResIdleri: List<Int>,
    val balikResIdleri: List<Int>,
    val bgColor: String,
    val ambientLightAlpha: Int,
    val maxEngelEkstra: Int = 3
) {

    // ── Seviye 1-4 ────────────────────────────────────────────────────────
    YENGEC(
        minLevel          = 1,
        obstacleResIdleri = listOf(
            R.drawable.yengec
        ),
        bossResIdleri     = listOf(R.drawable.boss1),
        balikResIdleri    = listOf(
            R.drawable.sarimbalik,
            R.drawable.pirana1,
            R.drawable.kaplumbaga
        ),
        bgColor           = "#004e7f",
        ambientLightAlpha = 70,
        maxEngelEkstra    = 3
    ),

    // ── Seviye 5-9 ────────────────────────────────────────────────────────
    MERCAN(
        minLevel          = 5,
        obstacleResIdleri = listOf(
            R.drawable.mercanresifi,
            // 2 farklı engel
        ),
        bossResIdleri     = listOf(R.drawable.boss1),
        balikResIdleri    = listOf(
            R.drawable.pembebalik,
            R.drawable.balik3,
            R.drawable.ahtapot,
            R.drawable.dikebaligi,
            R.drawable.sarimbalik,
            R.drawable.pirana1,
            R.drawable.kaplumbaga
        ),
        bgColor           = "#003d6b",
        ambientLightAlpha = 55,
        maxEngelEkstra    = 2
    ),

    // ── Seviye 10-14 ──────────────────────────────────────────────────────
    BOMBE(
        minLevel          = 10,
        obstacleResIdleri = listOf(
            R.drawable.bombe,
        ),
        bossResIdleri     = listOf(R.drawable.boss),
        balikResIdleri    = listOf(
            R.drawable.pembebalonbaligi,
            R.drawable.balonbaligi,
            R.drawable.kaplumbaga,
            R.drawable.pirana,
            R.drawable.pembebalik,
            R.drawable.balik3,
            R.drawable.ahtapot,
            R.drawable.dikebaligi,
            R.drawable.sarimbalik,
            R.drawable.pirana1
        ),
        bgColor           = "#002a50",
        ambientLightAlpha = 40,
        maxEngelEkstra    = 2
    ),

    // ── Seviye 15-19 ──────────────────────────────────────────────────────
    DERIN(
        minLevel          = 15,
        obstacleResIdleri = listOf(
            R.drawable.denizyildizi,
            R.drawable.mercanresifi         // 2 farklı engel
        ),
        bossResIdleri     = listOf(
            R.drawable.pembedenizati,
            R.drawable.boss1
        ),
        balikResIdleri    = listOf(
            R.drawable.smallbalik,
            R.drawable.pirana1,
            R.drawable.kaplumbaga,
            R.drawable.balik2,
            R.drawable.pembebalonbaligi,
            R.drawable.balonbaligi,
            R.drawable.pirana,
            R.drawable.pembebalik,
            R.drawable.balik3,
            R.drawable.ahtapot,
            R.drawable.dikebaligi,
            R.drawable.sarimbalik
        ),
        bgColor           = "#001533",
        ambientLightAlpha = 25,
        maxEngelEkstra    = 0
    ),

    // ── Seviye 20+ ────────────────────────────────────────────────────────
    ABYSS(
        minLevel          = 20,
        obstacleResIdleri = listOf(
            R.drawable.bombe,
            R.drawable.yengec
        ),
        bossResIdleri     = listOf(
            R.drawable.boss,
            R.drawable.boss1
        ),
        balikResIdleri    = listOf(
            R.drawable.sarimbalik,
            R.drawable.pirana1,
            R.drawable.kaplumbaga,
            R.drawable.pembebalik,
            R.drawable.balik3,
            R.drawable.ahtapot,
            R.drawable.dikebaligi,
            R.drawable.pembebalonbaligi,
            R.drawable.balonbaligi,
            R.drawable.pirana,
            R.drawable.balik2,
            R.drawable.smallbalik
        ),
        bgColor           = "#000a1a",
        ambientLightAlpha = 10,
        maxEngelEkstra    = 0
    );

    companion object {
        fun seviyedenBul(seviye: Int): OceanBiome {
            return when {
                seviye >= ABYSS.minLevel  -> ABYSS
                seviye >= DERIN.minLevel  -> DERIN
                seviye >= BOMBE.minLevel  -> BOMBE
                seviye >= MERCAN.minLevel -> MERCAN
                else                      -> YENGEC
            }
        }
    }
}