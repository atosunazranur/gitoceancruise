package com.info.oceancruise.managers

import android.content.Context
import android.content.SharedPreferences
import com.info.oceancruise.data.PetType

enum class UpgradeTipi(
    val baslik: String,
    val aciklama: String,
    val emoji: String,
    val maliyetler: List<Int>,
    val seviyeEtiketleri: List<String>
) {
    HIZ(
        baslik = "Hız", aciklama = "Maksimum hareket hızını artırır", emoji = "⚡",
        maliyetler = listOf(450, 1000, 1500), seviyeEtiketleri = listOf("+%15", "+%30", "+%50")
    ),
    ZIRH(
        baslik = "Zırh", aciklama = "Engellerden alınan hasarı azaltır", emoji = "🛡️",
        maliyetler = listOf(500, 1500, 2000), seviyeEtiketleri = listOf("-%20", "-%35", "-%50")
    ),
    SKILL_CD(
        baslik = "Skill CD", aciklama = "Dash ve Kalkan bekleme süresini azaltır", emoji = "🔮",
        maliyetler = listOf(550, 2000, 2500), seviyeEtiketleri = listOf("-%20", "-%35", "-%50")
    ),
    MAX_CAN(
        baslik = "Maks Can", aciklama = "Maksimum can puanını artırır", emoji = "❤️",
        maliyetler = listOf(600, 2500, 3000), seviyeEtiketleri = listOf("+25", "+50", "+100")
    ),
    SKILL_SURE(
        baslik = "Skill Süresi", aciklama = "Dash ve Kalkan aktif kalma süresini uzatır", emoji = "⏱️",
        maliyetler = listOf(700, 2200, 3500), seviyeEtiketleri = listOf("+%25", "+%50", "+%100")
    )
}

data class UpgradeDurumu(val tip: UpgradeTipi, val seviye: Int) {
    val maxSeviye = 3
    val tamMax: Boolean       get() = seviye >= maxSeviye
    val sonrakiMaliyet: Int?  get() = if (tamMax) null else tip.maliyetler.getOrNull(seviye)
    val aktifEtiket: String   get() = if (seviye == 0) "—" else tip.seviyeEtiketleri[seviye - 1]
    val sonrakiEtiket: String get() = tip.seviyeEtiketleri.getOrElse(seviye) { "MAX" }
}

class UpgradeManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("OceanCruisePrefs", Context.MODE_PRIVATE)

    // ── Upgrade okuma ─────────────────────────────────────────────────────
    fun seviye(karakterAdi: String, tip: UpgradeTipi): Int =
        prefs.getInt("upg_${karakterAdi}_${tip.name}", 0)

    fun tumDurumlar(karakterAdi: String): List<UpgradeDurumu> =
        UpgradeTipi.values().map { UpgradeDurumu(it, seviye(karakterAdi, it)) }

    fun satinAl(karakterAdi: String, tip: UpgradeTipi): Int {
        val mevcut = seviye(karakterAdi, tip)
        if (mevcut >= 3) return -1
        val maliyet = tip.maliyetler[mevcut]
        val altin   = prefs.getInt("total_gold", 0)
        if (altin < maliyet) return -1
        prefs.edit()
            .putInt("total_gold", altin - maliyet)
            .putInt("upg_${karakterAdi}_${tip.name}", mevcut + 1)
            .apply()
        return maliyet
    }

    // ── Hesaplanan değerler ───────────────────────────────────────────────
    fun hizCarpani(k: String): Float = when (seviye(k, UpgradeTipi.HIZ)) {
        1 -> 1.40f; 2 -> 1.90f; 3 -> 2.60f; else -> 1.00f
    }
    fun hasarAzaltma(k: String): Float = when (seviye(k, UpgradeTipi.ZIRH)) {
        1 -> 0.25f; 2 -> 0.50f; 3 -> 0.75f; else -> 0.00f
    }
    fun skillCooldownCarpani(k: String): Float = when (seviye(k, UpgradeTipi.SKILL_CD)) {
        1 -> 0.80f; 2 -> 0.65f; 3 -> 0.50f; else -> 1.00f
    }
    fun ekstraCan(k: String): Float = when (seviye(k, UpgradeTipi.MAX_CAN)) {
        1 -> 25f; 2 -> 50f; 3 -> 100f; else -> 0f
    }
    fun skillSureCarpani(k: String): Float = when (seviye(k, UpgradeTipi.SKILL_SURE)) {
        1 -> 1.25f; 2 -> 1.50f; 3 -> 2.00f; else -> 1.00f
    }

    fun altiniGetir(): Int = prefs.getInt("total_gold", 0)

    // ════════════════════════════════════════════════════════════════════
    // PET YÖNETİMİ
    // ════════════════════════════════════════════════════════════════════

    fun petSatinAldiMi(p: PetType): Boolean =
        prefs.getBoolean("pet_${p.name}", false)

    /** @return harcanan altın | -1 yetersiz | -2 zaten sahip */
    fun petSatinAl(p: PetType): Int {
        if (petSatinAldiMi(p)) return -2
        val altin = prefs.getInt("total_gold", 0)
        if (altin < p.fiyat) return -1
        prefs.edit()
            .putInt("total_gold", altin - p.fiyat)
            .putBoolean("pet_${p.name}", true)
            .apply()
        return p.fiyat
    }

    fun aktifPetGetir(): PetType? {
        val kayitli = prefs.getString("aktif_pet", null) ?: return null
        return try { PetType.valueOf(kayitli) } catch (_: Exception) { null }
    }

    /**
     * Aktif pet ayarlar.
     * null geçilirse pet deaktif edilir.
     * Satın alınmamış bir pet ayarlanmaya çalışılırsa false döner ve kaydetmez.
     */
    fun aktifPetAyarla(p: PetType?): Boolean {
        if (p != null && !petSatinAldiMi(p)) return false
        prefs.edit().putString("aktif_pet", p?.name).apply()
        return true
    }

    /**
     * Kaydedilmiş aktif pet satın alınmamışsa temizler.
     * Uygulama başlangıcında veya menü açılırken çağrılmalıdır.
     * Böylece hiç satın alınmamış bir pet aktif olarak kalamaz.
     */
    fun aktifPetiDogrula() {
        val aktif = aktifPetGetir() ?: return
        if (!petSatinAldiMi(aktif)) {
            prefs.edit().remove("aktif_pet").apply()
        }
    }

    fun sahipOlunanPetler(): List<PetType> =
        PetType.values().filter { petSatinAldiMi(it) }
}