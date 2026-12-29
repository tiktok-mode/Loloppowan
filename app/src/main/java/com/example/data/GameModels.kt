package com.example.data

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldMatrix
import com.example.ui.theme.SolarAmber

enum class AppScreen {
    MENU,
    GAME,
}

enum class GameMode(val key: String) {
    AR_PEOPLE("ar_people"),
    TRAINING("training"),
}

enum class LaserColorOption(
    val index: Int,
    val beamColor: Color,
    val glowColor: Color,
) {
    CYAN(0, ElectricCyan, Color(0xFF9DFBFF)),
    GREEN(1, EmeraldMatrix, Color(0xFF9BFFCE)),
    CORAL(2, CoralPulse, Color(0xFFFF9DB6)),
    AMBER(3, SolarAmber, Color(0xFFFFE585));

    companion object {
        fun fromIndex(index: Int): LaserColorOption =
            entries.firstOrNull { it.index == index } ?: CYAN
    }
}

@Immutable
data class TargetBox(
    val id: Int,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val isLocked: Boolean = false,
    val isTrainingRing: Boolean = false,
    val hitFlash: Float = 0f,
    val pulsePhase: Float = 0f,
)

@Immutable
data class LaserBeamEffect(
    val id: Long,
    val targetX: Float,
    val targetY: Float,
    val life: Float, // 1f down to 0f
    val isHit: Boolean,
)

@Immutable
data class HitRingEffect(
    val id: Long,
    val x: Float,
    val y: Float,
    val radius: Float,
    val maxRadius: Float,
    val life: Float,
    val isHit: Boolean,
)

@Immutable
data class SparkParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val life: Float,
    val color: Color,
)

@Immutable
data class ScorePopup(
    val id: Long,
    val x: Float,
    val y: Float,
    val label: String,
    val life: Float,
    val isCombo: Boolean,
)

@Immutable
data class GameSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val roundDurationSec: Int = 60,
    val laserColor: LaserColorOption = LaserColorOption.CYAN,
    val highScoreAr: Int = 0,
    val highScoreTraining: Int = 0,
    val lastMode: GameMode = GameMode.AR_PEOPLE,
) {
    fun highScoreFor(mode: GameMode): Int =
        if (mode == GameMode.AR_PEOPLE) highScoreAr else highScoreTraining
}

@Immutable
data class RoundResult(
    val score: Int,
    val hits: Int,
    val shotsFired: Int,
    val bestCombo: Int,
    val isNewRecord: Boolean,
    val mode: GameMode,
) {
    val accuracyPercent: Int
        get() = if (shotsFired <= 0) 0 else ((hits.toFloat() / shotsFired) * 100f).toInt().coerceIn(0, 100)
}

@Immutable
data class GameHudState(
    val isPlaying: Boolean = false,
    val isGameOver: Boolean = false,
    val mode: GameMode = GameMode.AR_PEOPLE,
    val score: Int = 0,
    val timeRemainingSec: Int = 60,
    val ammo: Int = MAX_AMMO,
    val maxAmmo: Int = MAX_AMMO,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val hits: Int = 0,
    val shotsFired: Int = 0,
    val detectedCount: Int = 0,
    val isTargetLocked: Boolean = false,
    val recoilAmount: Float = 0f,
    val hitFlashAlpha: Float = 0f,
    val statusTick: Long = 0L,
    val targets: List<TargetBox> = emptyList(),
    val beams: List<LaserBeamEffect> = emptyList(),
    val rings: List<HitRingEffect> = emptyList(),
    val sparks: List<SparkParticle> = emptyList(),
    val popups: List<ScorePopup> = emptyList(),
    val roundResult: RoundResult? = null,
) {
    companion object {
        const val MAX_AMMO = 10
        const val RELOAD_DURATION_MS = 1050L
    }
}
