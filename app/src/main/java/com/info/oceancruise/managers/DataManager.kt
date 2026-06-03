package com.info.oceancruise.managers

// ════════════════════════════════════════════════════════════════════════
// DÜZELTMELER:
//  FIX-3 : enYuksekSkoruKaydet() ve altiniKaydet() artık commit() kullanıyor
//           (apply() async — oyun kapanırken veri kaybı riski vardı)
//  FIX-3b: karakterKiliAc() da commit() kullanıyor (altın + kilit atomik)
//  FIX-3c: upgradeleriUygula() commit() ile yazıyor
//  NOT   : Rutin/sık kayıtlar (seviye, quest sayaçları) apply() ile kalıyor
//          çünkü performans kritik — veri kaybı riski düşük
// ════════════════════════════════════════════════════════════════════════

import android.content.Context
import android.content.SharedPreferences

class DataManager(context: Context) {

    companion object {
        private const val OYUN_PREFS = "OceanCruisePrefs"
        private const val AYAR_PREFS = "GameSettings"

        const val JOYSTICK_STANDART = "STANDART"
        const val JOYSTICK_YON      = "YON"
    }

    private val oyunPrefs: SharedPreferences =
        context.getSharedPreferences(OYUN_PREFS, Context.MODE_PRIVATE)

    private val ayarPrefs: SharedPreferences =
        context.getSharedPreferences(AYAR_PREFS, Context.MODE_PRIVATE)

    // ════════════════════════════════════════════════════════════════════
    // SKOR
    // ════════════════════════════════════════════════════════════════════

    fun enYuksekSkoruGetir(): Int = oyunPrefs.getInt("high_score", 0)

    /**
     * FIX-3: commit() — oyun kapanırken (onPause/onDestroy) çağrılıyor.
     * apply() async olduğu için process kill'de veri kaybolabiliyordu.
     */
    fun enYuksekSkoruKaydet(skor: Int) {
        if (skor > enYuksekSkoruGetir()) {
            oyunPrefs.edit().putInt("high_score", skor).commit()  // commit(), apply() değil
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ALTIN
    // ════════════════════════════════════════════════════════════════════

    fun altiniGetir(): Int = oyunPrefs.getInt("total_gold", 0)

    /**
     * FIX-3: commit() — altın kaybı kritik, anında yazılmalı.
     */
    fun altiniKaydet(miktar: Int) {
        oyunPrefs.edit().putInt("total_gold", miktar).commit()  // commit()
    }

    fun menuAltiniGetir(): Int = altiniGetir()

    // ════════════════════════════════════════════════════════════════════
    // SEVİYE ve SKOR DURUMU
    // ════════════════════════════════════════════════════════════════════

    fun seviyeyiGetir(): Int = oyunPrefs.getInt("saved_game_level", 1)

    fun karakterSeviyesiniGetir(karakterAdi: String): Int =
        oyunPrefs.getInt("level_$karakterAdi", 1)

    fun skoriGetir(): Int = oyunPrefs.getInt("saved_score", 0)

    /** Rutin kayıt — apply() yeterli, sık çağrılıyor */
    fun oyunDurumuKaydet(seviye: Int, skor: Int) {
        oyunPrefs.edit()
            .putInt("saved_game_level", seviye)
            .putInt("saved_score", skor)
            .apply()
    }

    /** Rutin kayıt — apply() yeterli */
    fun karakterSeviyesiKaydet(karakterAdi: String, seviye: Int) {
        oyunPrefs.edit().putInt("level_$karakterAdi", seviye).apply()
    }

    // ════════════════════════════════════════════════════════════════════
    // KİLİT / SATIN ALMA
    // ════════════════════════════════════════════════════════════════════

    fun karakterKiliAcik(karakterAdi: String): Boolean =
        oyunPrefs.getBoolean("unlocked_$karakterAdi", false)

    /**
     * FIX-3b: commit() — alım işlemi (altın düşülüyor + kilit açılıyor)
     * atomik olmalı. apply() ile ikisi farklı zamanda yazılabilirdi.
     */
    fun karakterKiliAc(karakterAdi: String, yeniAltin: Int) {
        oyunPrefs.edit()
            .putBoolean("unlocked_$karakterAdi", true)
            .putInt("total_gold", yeniAltin)
            .commit()  // commit()
    }

    // ════════════════════════════════════════════════════════════════════
    // AYARLAR
    // ════════════════════════════════════════════════════════════════════

    fun muzikAcikMi(): Boolean = ayarPrefs.getBoolean("music", true)

    fun sfxAcikMi(): Boolean = ayarPrefs.getBoolean("sfx", true)

    /** Ayarlar değişimi — apply() yeterli */
    fun ayariKaydet(anahtar: String, deger: Boolean) {
        ayarPrefs.edit().putBoolean(anahtar, deger).apply()
    }

    // ════════════════════════════════════════════════════════════════════
    // JOYSTİCK MODU
    // ════════════════════════════════════════════════════════════════════

    fun joystickModuGetir(): String =
        ayarPrefs.getString("joystick_mode", JOYSTICK_STANDART) ?: JOYSTICK_STANDART

    fun joystickModunuKaydet(mod: String) {
        ayarPrefs.edit().putString("joystick_mode", mod).apply()
    }

    fun joystickStandartMi(): Boolean = joystickModuGetir() == JOYSTICK_STANDART

    // ════════════════════════════════════════════════════════════════════
    // BULUT ENTEGRASYONU
    // ════════════════════════════════════════════════════════════════════

    /** Buluttan gelen kilit açma — altın düşülmez, commit() ile anında yaz */
    fun karakterKilitAcBuluttan(karakterAdi: String) {
        oyunPrefs.edit()
            .putBoolean("unlocked_$karakterAdi", true)
            .commit()  // commit()
    }

    /** Tüm upgrade verilerini Map olarak döner (bulut kaydı için) */
    fun tumUpgradeleriGetir(): Map<String, Int> {
        val sonuc = mutableMapOf<String, Int>()
        val karakterler = listOf("TERS","YILANBAL","BALINA","YUUNUS","YUNUSBALIK","BALIK")
        val tipler = listOf("HIZ","ZIRH","SKILL_CD","MAX_CAN","SKILL_SURE")
        karakterler.forEach { k ->
            tipler.forEach { t ->
                val deger = oyunPrefs.getInt("upg_${k}_${t}", 0)
                if (deger > 0) sonuc["upg_${k}_${t}"] = deger
            }
        }
        return sonuc
    }

    fun tumYerelVerileriTemizle() {
        // commit() — temizleme anında yazılsın
        oyunPrefs.edit().clear().commit()
        ayarPrefs.edit()
            .remove("aktif_pet")
            .commit()
    }

    /**
     * FIX-3c: Buluttan gelen upgrade'leri commit() ile yaz
     * (uygulama hemen kapanabilir)
     */
    fun upgradeleriUygula(upgradeler: Map<String, Int>) {
        val editor = oyunPrefs.edit()
        upgradeler.forEach { (k, v) -> editor.putInt(k, v) }
        editor.commit()  // commit()
    }
}