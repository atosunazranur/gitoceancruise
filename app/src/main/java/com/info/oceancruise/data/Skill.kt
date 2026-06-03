package com.info.oceancruise.data

// ════════════════════════════════════════════════════════════════════════
// SKILL — Dash / Shield veri modeli
// YENİ: sureCarpani → aktif kalma süresini uzatır (UpgradeYoneticisi'nden gelir)
// ════════════════════════════════════════════════════════════════════════

enum class SkillType { DASH, SHIELD }

data class Skill(
    val type: SkillType,
    val chargeMax: Float,
    var chargeCurrent: Float = 0f,
    val cooldownMs: Long,
    /** Temel aktif kalma süresi (ms). Gerçek süre = durationMs * sureCarpani */
    val durationMs: Long,
    var lastUsedTime: Long  = 0L,
    var activeUntil: Long   = 0L,
    // Upgrade: cooldown azaltma çarpanı (1.0 = normal, 0.5 = %50 azaltma)
    var cooldownCarpani: Float = 1.0f,
    // ── YENİ ──────────────────────────────────────────────────────────────
    // Upgrade: aktif süre uzatma çarpanı (1.0 = normal, 2.0 = 2 kat)
    var sureCarpani: Float = 1.0f
) {
    val chargeRatio: Float get() = (chargeCurrent / chargeMax).coerceIn(0f, 1f)

    val isOnCooldown: Boolean
        get() = System.currentTimeMillis() - lastUsedTime < (cooldownMs * cooldownCarpani).toLong()

    val isActive: Boolean get() = System.currentTimeMillis() < activeUntil

    val isReady: Boolean get() = chargeCurrent >= chargeMax && !isOnCooldown && !isActive

    val cooldownRatio: Float get() {
        if (!isOnCooldown) return 0f
        val gercekCooldown = (cooldownMs * cooldownCarpani).toLong()
        return 1f - ((System.currentTimeMillis() - lastUsedTime).toFloat() / gercekCooldown)
            .coerceIn(0f, 1f)
    }

    // ── YENİ: Gerçek aktif süre (upgrade dahil) ───────────────────────────
    val gercekSureMs: Long get() = (durationMs * sureCarpani).toLong()

    fun activate() {
        val now          = System.currentTimeMillis()
        lastUsedTime     = now
        // Süre upgrade'i buraya yansır
        activeUntil      = now + gercekSureMs
        chargeCurrent    = 0f
    }

    fun addCharge(amount: Float) {
        if (!isActive) chargeCurrent = (chargeCurrent + amount).coerceAtMost(chargeMax)
    }

    fun sifirla() {
        chargeCurrent = 0f; activeUntil = 0L; lastUsedTime = 0L
    }
}