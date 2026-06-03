package com.info.oceancruise.core

import android.app.Activity
import android.view.MotionEvent
import com.info.oceancruise.data.PowerUpType
import com.info.oceancruise.managers.DataManager
import com.info.oceancruise.managers.SkillManager
import com.info.oceancruise.ui.GameState
import com.info.oceancruise.ui.SkillBarRenderer
import com.info.oceancruise.utils.FloatingDamage
import java.lang.ref.WeakReference
import android.graphics.Color
import kotlin.math.hypot

class InputManager(
    private val durum: GameState,
    private val skillManager: SkillManager,
    private val skillBarRenderer: SkillBarRenderer,
    private val questionFlowManager: QuestionFlowManager,
    private val weakActivity: WeakReference<Activity>,
    private val dataManager: DataManager,
    private val oyunuSifirlaCallback: () -> Unit,
    private val getUpgradeHizCarpani: () -> Float = { 1f }
) {
    private val OLUBÖLGE = 12f

    var joystickModu: String = dataManager.joystickModuGetir()

    private val yonMod: Boolean
        get() = joystickModu == DataManager.JOYSTICK_YON

    private val standartMod: Boolean
        get() = joystickModu == DataManager.JOYSTICK_STANDART

    fun isle(event: MotionEvent): Boolean {
        val actionIndex = event.actionIndex
        val tx          = event.getX(actionIndex)
        val ty          = event.getY(actionIndex)
        val pointerId   = event.getPointerId(actionIndex)

        when (event.actionMasked) {

            // ════════════════════════════════════════════════════════════
            // DOKUNMA BAŞLADI
            // ════════════════════════════════════════════════════════════
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {

                if (durum.duraklatildi) {
                    when {
                        durum.devamButonRect.contains(tx, ty)  -> durum.duraklatildi = false
                        durum.menuButonRect.contains(tx, ty)   -> {
                            durum.duraklatildi = false
                            weakActivity.get()?.finish()
                        }
                    }
                    return true
                }

                if (durum.saldiriSoruGosteriliyor) {
                    if (durum.ipucuIkonRect.contains(tx, ty)) {
                        durum.ipucuGorunur = true
                        return true
                    }
                    questionFlowManager.saldiriCevabiniKontrolEt(tx, ty)
                    return true
                }

                if (durum.soruGosteriliyor) {
                    if (durum.ipucuIkonRect.contains(tx, ty)) {
                        durum.ipucuGorunur = true
                        return true
                    }
                    questionFlowManager.cevapKontrolEt(tx, ty)
                    return true
                }

                if (durum.oyunBitti) {
                    when {
                        durum.yenidenOynaRect.contains(tx, ty)   -> oyunuSifirlaCallback()
                        durum.oyunBittiMenuRect.contains(tx, ty) -> weakActivity.get()?.finish()
                    }
                    return true
                }

                val r = skillBarRenderer.butonYaricapi

                if (hypot(
                        (tx - skillBarRenderer.dashMerkezX).toDouble(),
                        (ty - skillBarRenderer.dashMerkezY).toDouble()
                    ).toFloat() < r
                ) {
                    if (skillManager.dashKullan()) {
                        durum.karakter?.let { k ->
                            durum.kayanHasarlar.add(
                                FloatingDamage(
                                    k.worldX, k.worldY - 80f,
                                    "⚡ DASH!", Color.parseColor("#00CFFF")
                                )
                            )
                        }
                    }
                    return true
                }

                if (hypot(
                        (tx - skillBarRenderer.shieldMerkezX).toDouble(),
                        (ty - skillBarRenderer.shieldMerkezY).toDouble()
                    ).toFloat() < r
                ) {
                    if (skillManager.shieldKullan()) {
                        durum.karakter?.isInvincible = true
                        durum.karakter?.let { k ->
                            durum.kayanHasarlar.add(
                                FloatingDamage(
                                    k.worldX, k.worldY - 80f,
                                    "🛡️ KALKAN!", Color.parseColor("#A259FF")
                                )
                            )
                        }
                    }
                    return true
                }

                var powerUpTiklandi = false
                durum.powerUpDokunmaRectleri.forEach { (tipAdi, rect) ->
                    if (!powerUpTiklandi && rect.contains(tx, ty)) {
                        powerUpTiklandi = true
                        val doluluk    = durum.powerUpDoluluklari[tipAdi] ?: 0f
                        val zatenAktif = when (tipAdi) {
                            "MIKNATIZ"  -> durum.gucUpAktifMi(PowerUpType.MIKNATIZ)
                            "BUZ"       -> durum.gucUpAktifMi(PowerUpType.BUZ)
                            "HAYALET"   -> durum.gucUpAktifMi(PowerUpType.HAYALET)
                            "CIFT_SKOR" -> durum.gucUpAktifMi(PowerUpType.CIFT_SKOR)
                            else        -> false
                        }

                        if (doluluk >= 1f && !zatenAktif) {
                            val tip = when (tipAdi) {
                                "MIKNATIZ"  -> PowerUpType.MIKNATIZ
                                "BUZ"       -> PowerUpType.BUZ
                                "HAYALET"   -> PowerUpType.HAYALET
                                "CIFT_SKOR" -> PowerUpType.CIFT_SKOR
                                else        -> null
                            }
                            tip?.let {
                                durum.gucUpBitisZamanlari[tipAdi] =
                                    System.currentTimeMillis() + it.surems
                                durum.powerUpDoluluklari[tipAdi] = 0f
                                durum.gucUpBannerAlfasi = 255
                                if (tipAdi == "BUZ") {
                                    durum.komboSifirlaCallback?.invoke()
                                }

                                val karakter = durum.karakter
                                val yazıX = karakter?.worldX ?: tx
                                val yazıY = (karakter?.worldY ?: ty) - 80f
                                durum.kayanHasarlar.add(
                                    FloatingDamage(
                                        yazıX, yazıY,
                                        "${it.emoji} ${it.baslik.uppercase()}!",
                                        it.renk,
                                        textScale = 1.8f, velY = 1.5f,
                                        fadeSpeed = 2, shakeX = 6f
                                    )
                                )
                            }
                        }
                        return true
                    }
                }

                if (durum.saldiriBarHazir &&
                    !durum.saldiriMermiModuAktif &&
                    !durum.soruGosteriliyor &&
                    !durum.saldiriSoruGosteriliyor &&
                    !durum.oyunBitti &&
                    skillBarRenderer.saldiriBarRect.contains(tx, ty)
                ) {
                    questionFlowManager.saldiriSorusunuBaslat()
                    return true
                }

                if (durum.duraklatmaButonRect.contains(tx, ty)) {
                    durum.duraklatildi = true
                    return true
                }

                if (!durum.joystickBasili) {
                    durum.joystickBasili    = true
                    durum.joystickPointerId = pointerId
                    durum.joystickMerkezX   = tx
                    durum.joystickMerkezY   = ty
                    durum.joystickTopX      = tx
                    durum.joystickTopY      = ty

                    if (standartMod) {
                        durum.karakter?.vx = 0f
                        durum.karakter?.vy = 0f
                    }
                }
            }

            // ════════════════════════════════════════════════════════════
            // PARMAK HAREKET ETTİ — SADECE BİR TANE ACTION_MOVE BLOĞU
            // Hız kaynağı: CharacterType.speed — başka hiçbir yerde sabit değer yok
            // ════════════════════════════════════════════════════════════
            MotionEvent.ACTION_MOVE -> {
                if (durum.duraklatildi || durum.soruGosteriliyor || durum.oyunBitti) return true

                for (i in 0 until event.pointerCount) {
                    if (event.getPointerId(i) == durum.joystickPointerId && durum.joystickBasili) {
                        val mvX  = event.getX(i)
                        val mvY  = event.getY(i)
                        val dx   = mvX - durum.joystickMerkezX
                        val dy   = mvY - durum.joystickMerkezY
                        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()

                        if (dist < durum.joystickYaricap) {
                            durum.joystickTopX = mvX
                            durum.joystickTopY = mvY
                        } else {
                            durum.joystickTopX =
                                durum.joystickMerkezX + (dx / dist) * durum.joystickYaricap
                            durum.joystickTopY =
                                durum.joystickMerkezY + (dy / dist) * durum.joystickYaricap
                        }

                        val karakter = durum.karakter
                        if (karakter != null && !durum.oyunBitti) {
                            // ── Tek hız kaynağı: CharacterType.speed ──────────────
                            val baseSpeed    = karakter.type.speed        // CharacterType'tan
                            val upgradeCarp  = getUpgradeHizCarpani()     // upgrade çarpanı
                            val skillCarp    = if (skillManager.dashAktif)
                                skillManager.dashHizCarpani else 1f

                            when {
                                // ── YÖN MODU ─────────────────────────────────────
                                yonMod -> {
                                    if (dist > OLUBÖLGE) {
                                        val nx = dx / dist
                                        val ny = dy / dist
                                        val tamHiz = baseSpeed * upgradeCarp * skillCarp
                                        karakter.vx += (nx * tamHiz - karakter.vx) * 0.45f
                                        karakter.vy += (ny * tamHiz - karakter.vy) * 0.45f
                                    }
                                }

                                // ── STANDART MOD ──────────────────────────────────
                                standartMod -> {
                                    if (dist > OLUBÖLGE) {
                                        val nx   = dx / dist
                                        val ny   = dy / dist
                                        val oran = ((dist - OLUBÖLGE) /
                                                (durum.joystickYaricap - OLUBÖLGE))
                                            .coerceIn(0f, 1f)
                                        val hedef = baseSpeed * oran * upgradeCarp * skillCarp
                                        karakter.vx += (nx * hedef - karakter.vx) * 0.4f
                                        karakter.vy += (ny * hedef - karakter.vy) * 0.4f
                                    } else {
                                        karakter.vx = 0f
                                        karakter.vy = 0f
                                    }
                                }

                                // ── KUVVET MODU (fallback) ────────────────────────
                                else -> {
                                    if (dist > OLUBÖLGE) {
                                        val nx = dx / dist
                                        val ny = dy / dist
                                        karakter.kuvvetUygula(
                                            nx * 2.8f * skillCarp,
                                            ny * 2.8f * skillCarp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ════════════════════════════════════════════════════════════
            // PARMAK KALDIRILDI
            // ════════════════════════════════════════════════════════════
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (pointerId == durum.joystickPointerId) {
                    durum.joystickBasili    = false
                    durum.joystickPointerId = -1
                    durum.joystickTopX      = durum.joystickMerkezX
                    durum.joystickTopY      = durum.joystickMerkezY

                    if (standartMod) {
                        durum.karakter?.vx = 0f
                        durum.karakter?.vy = 0f
                    }
                }
            }

            // ════════════════════════════════════════════════════════════
            // İPTAL
            // ════════════════════════════════════════════════════════════
            MotionEvent.ACTION_CANCEL -> {
                durum.joystickBasili    = false
                durum.joystickPointerId = -1
                durum.joystickTopX      = durum.joystickMerkezX
                durum.joystickTopY      = durum.joystickMerkezY

                if (standartMod) {
                    durum.karakter?.vx = 0f
                    durum.karakter?.vy = 0f
                }
            }
        }
        return true
    }
}