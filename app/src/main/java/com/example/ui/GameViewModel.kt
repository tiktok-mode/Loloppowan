package com.example.ui

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.FeedbackManager
import com.example.data.AppScreen
import com.example.data.GameHudState
import com.example.data.GameMode
import com.example.data.GamePreferences
import com.example.data.GameSettings
import com.example.data.HitRingEffect
import com.example.data.LaserBeamEffect
import com.example.data.LaserColorOption
import com.example.data.RoundResult
import com.example.data.ScorePopup
import com.example.data.SparkParticle
import com.example.data.TargetBox
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = GamePreferences(application.applicationContext)
    private val feedback = FeedbackManager(application.applicationContext)

    val settings: StateFlow<GameSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GameSettings(),
    )

    private val _currentScreen = MutableStateFlow(AppScreen.MENU)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _hudState = MutableStateFlow(GameHudState())
    val hudState: StateFlow<GameHudState> = _hudState.asStateFlow()

    private var gameLoopJob: Job? = null
    private var timerJob: Job? = null
    private var reloadStartMs: Long = 0L
    private var lastHitMs: Long = 0L
    private var lastRealDetectionMs: Long = 0L
    private var effectIdCounter: Long = 1L

    private var viewportWidth: Float = 1080f
    private var viewportHeight: Float = 2200f

    // Latest raw detections from CameraX ML Kit (AR_PEOPLE mode only)
    private var rawDetectedTargets: List<TargetBox> = emptyList()
    private var smoothedTargets: List<TargetBox> = emptyList()

    // Training mode moving holographic drones
    private data class TrainingDrone(
        val id: Int,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var radius: Float,
        var phase: Float,
        var hitFlash: Float = 0f,
    )

    private val trainingDrones = mutableListOf<TrainingDrone>()
    private var nextDroneId = 1

    fun selectMode(mode: GameMode) {
        viewModelScope.launch {
            prefs.setLastMode(mode)
        }
        _hudState.update { it.copy(mode = mode) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setSoundEnabled(enabled) }
    }

    fun toggleSound() {
        val next = !settings.value.soundEnabled
        viewModelScope.launch { prefs.setSoundEnabled(next) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setVibrationEnabled(enabled) }
    }

    fun setRoundDuration(seconds: Int) {
        viewModelScope.launch { prefs.setRoundDuration(seconds) }
    }

    fun setLaserColor(option: LaserColorOption) {
        viewModelScope.launch { prefs.setLaserColor(option) }
    }

    fun updateViewportSize(width: Float, height: Float) {
        if (width > 1f && height > 1f) {
            viewportWidth = width
            viewportHeight = height
        }
    }

    fun startGame(mode: GameMode = settings.value.lastMode) {
        stopLoops()
        val duration = settings.value.roundDurationSec
        rawDetectedTargets = emptyList()
        smoothedTargets = emptyList()
        trainingDrones.clear()
        lastHitMs = 0L
        lastRealDetectionMs = 0L
        reloadStartMs = 0L

        if (mode == GameMode.TRAINING) {
            repeat(3) { spawnTrainingDrone() }
        }

        _hudState.value = GameHudState(
            isPlaying = true,
            isGameOver = false,
            mode = mode,
            score = 0,
            timeRemainingSec = duration,
            ammo = GameHudState.MAX_AMMO,
            maxAmmo = GameHudState.MAX_AMMO,
            isReloading = false,
            reloadProgress = 0f,
            combo = 0,
            bestCombo = 0,
            hits = 0,
            shotsFired = 0,
            detectedCount = 0,
            isTargetLocked = false,
            roundResult = null,
        )
        _currentScreen.value = AppScreen.GAME
        startLoops()
    }

    fun returnToMenu() {
        stopLoops()
        rawDetectedTargets = emptyList()
        smoothedTargets = emptyList()
        trainingDrones.clear()
        _hudState.update { it.copy(isPlaying = false, isGameOver = false) }
        _currentScreen.value = AppScreen.MENU
    }

    fun onRealTargetsUpdated(targets: List<TargetBox>) {
        if (_hudState.value.mode != GameMode.AR_PEOPLE) return
        if (targets.isNotEmpty()) {
            lastRealDetectionMs = System.currentTimeMillis()
            rawDetectedTargets = targets
        } else {
            val elapsed = System.currentTimeMillis() - lastRealDetectionMs
            if (elapsed > 320L) {
                rawDetectedTargets = emptyList()
            }
        }
    }

    fun fireAt(screenX: Float? = null, screenY: Float? = null) {
        val state = _hudState.value
        if (!state.isPlaying || state.isGameOver) return

        val curSettings = settings.value
        if (state.isReloading) {
            feedback.playEmpty(curSettings.soundEnabled, curSettings.vibrationEnabled)
            return
        }

        if (state.ammo <= 0) {
            startReload()
            return
        }

        val aimX = screenX ?: (viewportWidth * 0.5f)
        val aimY = screenY ?: (viewportHeight * 0.46f)

        val now = System.currentTimeMillis()
        val hitTarget = findTargetAt(aimX, aimY, state.targets)
        val isHit = hitTarget != null

        val newCombo = if (isHit) {
            if (now - lastHitMs <= 3400L) state.combo + 1 else 1
        } else {
            0
        }
        if (isHit) lastHitMs = now

        val multiplier = newCombo.coerceIn(1, 5)
        val gainedPoints = if (isHit) 100 * multiplier else 0

        if (isHit) {
            feedback.playLaser(curSettings.soundEnabled, false)
            feedback.playHit(newCombo, curSettings.soundEnabled, curSettings.vibrationEnabled)
        } else {
            feedback.playLaser(curSettings.soundEnabled, curSettings.vibrationEnabled)
        }

        val beamX = hitTarget?.centerX ?: aimX
        val beamY = hitTarget?.centerY ?: aimY
        val laserColor = curSettings.laserColor.beamColor

        val newBeam = LaserBeamEffect(
            id = effectIdCounter++,
            targetX = beamX,
            targetY = beamY,
            life = 1f,
            isHit = isHit,
        )
        val newRing = HitRingEffect(
            id = effectIdCounter++,
            x = beamX,
            y = beamY,
            radius = if (isHit) 18f else 10f,
            maxRadius = if (isHit) 145f else 62f,
            life = 1f,
            isHit = isHit,
        )
        val sparkCount = if (isHit) 18 else 6
        val newSparks = List(sparkCount) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val speed = if (isHit) Random.nextFloat() * 16f + 6f else Random.nextFloat() * 6f + 2f
            val color: Color = when {
                isHit && it % 3 == 0 -> SolarAmber
                isHit && it % 2 == 0 -> CoralPulse
                else -> laserColor
            }
            SparkParticle(
                x = beamX,
                y = beamY,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                size = if (isHit) Random.nextFloat() * 7f + 4f else Random.nextFloat() * 4f + 2.5f,
                life = 1f,
                color = color,
            )
        }

        val updatedPopups = if (isHit) {
            val label = if (multiplier > 1) "+$gainedPoints  x$multiplier" else "+$gainedPoints"
            state.popups + ScorePopup(
                id = effectIdCounter++,
                x = beamX,
                y = (beamY - 56f).coerceAtLeast(120f),
                label = label,
                life = 1f,
                isCombo = multiplier > 1,
            )
        } else {
            state.popups
        }

        // Flash & respawn training drone or mark real target hit flash
        if (isHit && hitTarget != null) {
            if (state.mode == GameMode.TRAINING) {
                val idx = trainingDrones.indexOfFirst { it.id == hitTarget.id }
                if (idx >= 0) {
                    trainingDrones.removeAt(idx)
                    spawnTrainingDrone()
                }
            } else {
                smoothedTargets = smoothedTargets.map {
                    if (it.id == hitTarget.id) it.copy(hitFlash = 1f) else it
                }
            }
        }

        val remainingAmmo = (state.ammo - 1).coerceAtLeast(0)
        _hudState.update { cur ->
            cur.copy(
                score = cur.score + gainedPoints,
                ammo = remainingAmmo,
                combo = newCombo,
                bestCombo = maxOf(cur.bestCombo, newCombo),
                hits = if (isHit) cur.hits + 1 else cur.hits,
                shotsFired = cur.shotsFired + 1,
                recoilAmount = 1f,
                hitFlashAlpha = if (isHit) 0.42f else cur.hitFlashAlpha,
                beams = (cur.beams + newBeam).takeLast(6),
                rings = (cur.rings + newRing).takeLast(10),
                sparks = (cur.sparks + newSparks).takeLast(70),
                popups = updatedPopups.takeLast(8),
            )
        }

        if (remainingAmmo == 0) {
            startReload()
        }
    }

    fun startReload() {
        val state = _hudState.value
        if (!state.isPlaying || state.isGameOver || state.isReloading) return
        if (state.ammo >= state.maxAmmo) return
        reloadStartMs = System.currentTimeMillis()
        feedback.playReload(settings.value.soundEnabled)
        _hudState.update { it.copy(isReloading = true, reloadProgress = 0f) }
    }

    private fun startLoops() {
        gameLoopJob = viewModelScope.launch {
            var lastTime = System.currentTimeMillis()
            while (isActive) {
                val now = System.currentTimeMillis()
                val dt = ((now - lastTime).coerceIn(8L, 48L)) / 1000f
                lastTime = now
                stepSimulation(dt, now)
                delay(16L)
            }
        }

        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val state = _hudState.value
                if (!state.isPlaying || state.isGameOver) break
                val next = (state.timeRemainingSec - 1).coerceAtLeast(0)
                if (next <= 0) {
                    finishRound()
                    break
                } else {
                    _hudState.update { it.copy(timeRemainingSec = next) }
                }
            }
        }
    }

    private fun stopLoops() {
        gameLoopJob?.cancel()
        gameLoopJob = null
        timerJob?.cancel()
        timerJob = null
    }

    private fun stepSimulation(dt: Float, now: Long) {
        val state = _hudState.value
        if (!state.isPlaying || state.isGameOver) return

        val reticleX = viewportWidth * 0.5f
        val reticleY = viewportHeight * 0.46f

        // 1. Update reload progress
        var isReloading = state.isReloading
        var reloadProgress = state.reloadProgress
        var ammo = state.ammo
        if (isReloading) {
            val elapsed = now - reloadStartMs
            reloadProgress = (elapsed.toFloat() / GameHudState.RELOAD_DURATION_MS).coerceIn(0f, 1f)
            if (elapsed >= GameHudState.RELOAD_DURATION_MS) {
                isReloading = false
                reloadProgress = 0f
                ammo = state.maxAmmo
            }
        }

        // 2. Combo expiry check
        val combo = if (state.combo > 0 && now - lastHitMs > 3400L) 0 else state.combo

        // 3. Update targets smoothly
        val activeTargets = if (state.mode == GameMode.TRAINING) {
            updateTrainingDrones(dt, reticleX, reticleY)
        } else {
            updateRealTargets(dt, reticleX, reticleY)
        }

        val locked = activeTargets.any { it.isLocked }

        // 4. Decay effects
        val beams = state.beams.mapNotNull { b ->
            val nl = b.life - dt * 5.2f
            if (nl > 0f) b.copy(life = nl) else null
        }
        val rings = state.rings.mapNotNull { r ->
            val nl = r.life - dt * 2.7f
            if (nl > 0f) {
                val t = 1f - nl
                r.copy(life = nl, radius = r.maxRadius * (0.2f + 0.8f * t))
            } else null
        }
        val sparks = state.sparks.mapNotNull { s ->
            val nl = s.life - dt * 2.6f
            if (nl > 0f) {
                s.copy(
                    x = s.x + s.vx * (dt * 60f),
                    y = s.y + s.vy * (dt * 60f),
                    vx = s.vx * 0.94f,
                    vy = s.vy * 0.94f + 0.25f,
                    life = nl,
                )
            } else null
        }
        val popups = state.popups.mapNotNull { p ->
            val nl = p.life - dt * 1.45f
            if (nl > 0f) p.copy(y = p.y - dt * 120f, life = nl) else null
        }

        val recoil = (state.recoilAmount - dt * 7.5f).coerceAtLeast(0f)
        val hitFlash = (state.hitFlashAlpha - dt * 2.6f).coerceAtLeast(0f)

        _hudState.update { cur ->
            cur.copy(
                ammo = ammo,
                isReloading = isReloading,
                reloadProgress = reloadProgress,
                combo = combo,
                targets = activeTargets,
                detectedCount = activeTargets.size,
                isTargetLocked = locked,
                recoilAmount = recoil,
                hitFlashAlpha = hitFlash,
                beams = beams,
                rings = rings,
                sparks = sparks,
                popups = popups,
                statusTick = now,
            )
        }
    }

    private fun updateRealTargets(dt: Float, reticleX: Float, reticleY: Float): List<TargetBox> {
        val raw = rawDetectedTargets
        if (raw.isEmpty()) {
            smoothedTargets = emptyList()
            return emptyList()
        }

        val alpha = (dt * 12f).coerceIn(0.22f, 0.72f)
        val next = raw.map { incoming ->
            val prev = smoothedTargets.minByOrNull {
                abs(it.centerX - incoming.centerX) + abs(it.centerY - incoming.centerY)
            }
            val matches = prev != null &&
                (abs(prev.centerX - incoming.centerX) < viewportWidth * 0.28f) &&
                (abs(prev.centerY - incoming.centerY) < viewportHeight * 0.28f)

            val cx = if (matches) lerp(prev.centerX, incoming.centerX, alpha) else incoming.centerX
            val cy = if (matches) lerp(prev.centerY, incoming.centerY, alpha) else incoming.centerY
            val w = if (matches) lerp(prev.width, incoming.width, alpha) else incoming.width
            val h = if (matches) lerp(prev.height, incoming.height, alpha) else incoming.height
            val flash = if (matches) (prev.hitFlash - dt * 3.5f).coerceAtLeast(0f) else 0f
            val phase = if (matches) prev.pulsePhase + dt * 5f else 0f
            val isLocked = isPointInsideTarget(reticleX, reticleY, cx, cy, w, h, extraPadding = 24f)

            TargetBox(
                id = incoming.id,
                centerX = cx,
                centerY = cy,
                width = w,
                height = h,
                isLocked = isLocked,
                isTrainingRing = false,
                hitFlash = flash,
                pulsePhase = phase,
            )
        }
        smoothedTargets = next
        return next
    }

    private fun updateTrainingDrones(dt: Float, reticleX: Float, reticleY: Float): List<TargetBox> {
        val minX = viewportWidth * 0.14f
        val maxX = viewportWidth * 0.86f
        val minY = viewportHeight * 0.22f
        val maxY = viewportHeight * 0.68f

        return trainingDrones.map { d ->
            d.x += d.vx * dt
            d.y += d.vy * dt
            d.phase += dt * 4f
            d.hitFlash = (d.hitFlash - dt * 3f).coerceAtLeast(0f)

            if (d.x < minX) {
                d.x = minX
                d.vx = abs(d.vx)
            } else if (d.x > maxX) {
                d.x = maxX
                d.vx = -abs(d.vx)
            }
            if (d.y < minY) {
                d.y = minY
                d.vy = abs(d.vy)
            } else if (d.y > maxY) {
                d.y = maxY
                d.vy = -abs(d.vy)
            }

            val size = d.radius * 2f
            val isLocked = hypot(reticleX - d.x, reticleY - d.y) <= (d.radius + 32f)
            TargetBox(
                id = d.id,
                centerX = d.x,
                centerY = d.y,
                width = size,
                height = size,
                isLocked = isLocked,
                isTrainingRing = true,
                hitFlash = d.hitFlash,
                pulsePhase = d.phase,
            )
        }
    }

    private fun spawnTrainingDrone() {
        val radius = Random.nextFloat() * 24f + 78f
        val x = Random.nextFloat() * (viewportWidth * 0.64f) + viewportWidth * 0.18f
        val y = Random.nextFloat() * (viewportHeight * 0.36f) + viewportHeight * 0.24f
        val speedX = (Random.nextFloat() * 140f + 95f) * if (Random.nextBoolean()) 1f else -1f
        val speedY = (Random.nextFloat() * 90f + 45f) * if (Random.nextBoolean()) 1f else -1f
        trainingDrones.add(
            TrainingDrone(
                id = nextDroneId++,
                x = x,
                y = y,
                vx = speedX,
                vy = speedY,
                radius = radius,
                phase = Random.nextFloat() * 6.28f,
            )
        )
    }

    private fun findTargetAt(x: Float, y: Float, targets: List<TargetBox>): TargetBox? {
        return targets
            .filter { target ->
                if (target.isTrainingRing) {
                    hypot(x - target.centerX, y - target.centerY) <= (target.width * 0.56f + 30f)
                } else {
                    isPointInsideTarget(
                        x, y,
                        target.centerX, target.centerY,
                        target.width, target.height,
                        extraPadding = 34f,
                    )
                }
            }
            .minByOrNull { hypot(x - it.centerX, y - it.centerY) }
    }

    private fun isPointInsideTarget(
        px: Float,
        py: Float,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        extraPadding: Float,
    ): Boolean {
        val halfW = w * 0.5f + extraPadding
        val halfH = h * 0.5f + extraPadding
        return px in (cx - halfW)..(cx + halfW) && py in (cy - halfH)..(cy + halfH)
    }

    private fun finishRound() {
        stopLoops()
        val state = _hudState.value
        val curSettings = settings.value
        feedback.playGameOver(curSettings.soundEnabled, curSettings.vibrationEnabled)

        viewModelScope.launch {
            val isNewRecord = prefs.updateHighScoreIfBetter(state.mode, state.score)
            val result = RoundResult(
                score = state.score,
                hits = state.hits,
                shotsFired = state.shotsFired,
                bestCombo = state.bestCombo,
                isNewRecord = isNewRecord,
                mode = state.mode,
            )
            _hudState.update {
                it.copy(
                    isPlaying = false,
                    isGameOver = true,
                    timeRemainingSec = 0,
                    roundResult = result,
                )
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    override fun onCleared() {
        super.onCleared()
        stopLoops()
        feedback.release()
    }
}
