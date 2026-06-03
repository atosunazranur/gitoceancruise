package com.info.oceancruise.managers

import com.info.oceancruise.data.Skill
import com.info.oceancruise.data.SkillType

class SkillManager {

    val dash = Skill(
        type = SkillType.DASH, chargeMax = 100f,
        cooldownMs = 15_000L, durationMs = 15_000L
    )
    val shield = Skill(
        type = SkillType.SHIELD, chargeMax = 150f,
        cooldownMs = 15_000L, durationMs = 15_000L
    )

    val dashAktif:    Boolean get() = dash.isActive
    val shieldAktif:  Boolean get() = shield.isActive
    val dashHizCarpani: Float get() = if (dash.isActive) 1.60f else 1f

    fun balikYendi()  { dash.addCharge(3f);  shield.addCharge(2f)  }
    fun dogruCevap()  { dash.addCharge(15f); shield.addCharge(10f) }

    fun sureCarpaniniUygula(carpan: Float) {
        dash.sureCarpani   = carpan
        shield.sureCarpani = carpan
    }
    fun dashKullan(): Boolean {
        if (!dash.isReady) return false
        dash.activate(); return true
    }
    fun shieldKullan(): Boolean {
        if (!shield.isReady) return false
        shield.activate(); return true
    }
    fun sifirla() { dash.sifirla(); shield.sifirla() }

    // ── YENİ: Upgrade sistemi entegrasyonu ────────────────────────────────
    /**
     * Upgrade'den gelen cooldown çarpanını her iki skill'e uygular.
     * GameView.surfaceCreated() içinde upgrade değerleri yüklendikten sonra çağrılır.
     *
     * @param carpan 1.0f = normal | 0.80f = -%20 | 0.65f = -%35 | 0.50f = -%50
     */
    fun cooldownCarpaniniUygula(carpan: Float) {
        dash.cooldownCarpani   = carpan
        shield.cooldownCarpani = carpan
    }
}