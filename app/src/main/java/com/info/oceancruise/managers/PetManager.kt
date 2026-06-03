package com.info.oceancruise.managers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Context
import com.info.oceancruise.data.PetType
import com.info.oceancruise.entities.PetFish
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.utils.BitmapScaler

class PetManager(
    private val context: Context,
    private val upgradeManager: UpgradeManager
) {

    val aktifPet: PetType? get() = upgradeManager.aktifPetGetir()

    // ── Ahtapot dondurma zamanlayıcısı ───────────────────────────────────
    private var ahtapotSonAtiZamani    = 0L
    private var ahtapotDondurmaBaslama = 0L
    private val AHTAPOT_ARALIK_MS      = 8_000L
    private val AHTAPOT_DONMA_SURE_MS  = 5_000L

    // ── Köpekbalığı saldırı zamanlayıcısı ────────────────────────────────
    private var kopekSonSaldiriZamani  = 0L
    private val KOPEK_ARALIK_MS        = 2_000L

    // ════════════════════════════════════════════════════════════════════
    // SORGULAR
    // ════════════════════════════════════════════════════════════════════

    fun aktifMi(tip: PetType): Boolean = aktifPet == tip

    fun engelHasarAzaltmaEkstrasi(): Float =
        if (aktifMi(PetType.KAPLUMBAGA)) 0.20f else 0f

    val kaplumbagaMermiBlokIhtimali: Double
        get() = if (aktifMi(PetType.KAPLUMBAGA)) 0.40 else 0.30

    val powerupDolumCarpani: Float
        get() = if (aktifMi(PetType.MUREKKEPBALIGI)) 2.0f else 1.0f

    val nadiBalikMiknatizMesafesi: Float
        get() = if (aktifMi(PetType.MUREKKEPBALIGI)) 600f else 0f

    // ════════════════════════════════════════════════════════════════════
    // PET BALIK OLUŞTURMA — sadece menüden aktif edilmişse
    // ════════════════════════════════════════════════════════════════════

    /**
     * Oyun başlarken veya sıfırlanırken çağrılır.
     * Menüden aktif edilmiş bir pet varsa PetFish entity'si oluşturur
     * ve durum.petBalik'e atar. Pet yoksa petBalik null kalır.
     */
    fun petBalikOlustur(durum: GameState, bmpListesi: List<Bitmap>) {
        val tip = aktifPet
        if (tip == null || bmpListesi.isEmpty()) {
            durum.petBalik = null
            return
        }

        // Pet'in kendi drawable'ına karşılık gelen bitmap'i seç,
        // bulunamazsa listedeki herhangi birini kullan
        val petBmp = petBitmapGetir() ?: bmpListesi.random()

        val karakter = durum.karakter
        val baslangicX = karakter?.worldX?.minus(80f) ?: 3000f
        val baslangicY = karakter?.worldY ?: 2000f

        durum.petBalik = PetFish(petBmp, baslangicX, baslangicY)
    }

    // ════════════════════════════════════════════════════════════════════
    // GÜNCELLEME
    // ════════════════════════════════════════════════════════════════════

    fun guncelle(bossAktif: Boolean): PetGuncelleSonucu {
        val simdi = System.currentTimeMillis()
        var ahtapotDonduruyor = false
        var kopekSaldiriHasari = 0f

        when (aktifPet) {

            PetType.AHTAPOT -> {
                if (simdi - ahtapotSonAtiZamani >= AHTAPOT_ARALIK_MS) {
                    ahtapotSonAtiZamani    = simdi
                    ahtapotDondurmaBaslama = simdi
                }
                ahtapotDonduruyor = (simdi - ahtapotDondurmaBaslama) < AHTAPOT_DONMA_SURE_MS
            }

            PetType.KOPEKBALIGI -> {
                if (bossAktif && simdi - kopekSonSaldiriZamani >= KOPEK_ARALIK_MS) {
                    kopekSonSaldiriZamani = simdi
                    kopekSaldiriHasari    = 2.5f
                }
            }

            else -> {}
        }

        return PetGuncelleSonucu(
            ahtapotDonduruyor   = ahtapotDonduruyor,
            kopekBossHasarYuzde = kopekSaldiriHasari
        )
    }

    // ════════════════════════════════════════════════════════════════════
    // YUNUS — Doğru cevap callback'i
    // ════════════════════════════════════════════════════════════════════

    fun dogruCevapBonusu(): Int = if (aktifMi(PetType.YUNUS)) 50 else 0

    val yunusSkillSarji: Float get() = if (aktifMi(PetType.YUNUS)) 10f else 0f

    // ════════════════════════════════════════════════════════════════════
    // SIFIRLAMA
    // ════════════════════════════════════════════════════════════════════

    fun sifirla() {
        ahtapotSonAtiZamani    = 0L
        ahtapotDondurmaBaslama = 0L
        kopekSonSaldiriZamani  = 0L
    }

    // ════════════════════════════════════════════════════════════════════
    // PET BİTMAP
    // ════════════════════════════════════════════════════════════════════

    fun petBitmapGetir(): Bitmap? {
        val tip = aktifPet ?: return null
        return try {
            val resId = context.resources.getIdentifier(
                tip.drawableAdi, "drawable", context.packageName
            )
            if (resId == 0) return null
            BitmapScaler.dpIleOlcekle(
                context,
                BitmapFactory.decodeResource(context.resources, resId),
                60
            )
        } catch (_: Exception) { null }
    }
}

data class PetGuncelleSonucu(
    val ahtapotDonduruyor: Boolean = false,
    val kopekBossHasarYuzde: Float = 0f
)