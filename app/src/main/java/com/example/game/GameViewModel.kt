package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BadgeDefinition
import com.example.data.CompletedRunSummary
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.GameRunEntity
import com.example.data.PlayerStatsEntity
import com.example.data.RecordedRunResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class GamePhase {
    IDLE,
    PLAYING,
    PAUSED,
    ROUND_OVER,
}

data class JelloAnimState(
    val squashX: Float = 1f,
    val stretchY: Float = 1f,
    val wobblePhase: Float = 0f,
    val wobbleAmp: Float = 0.08f,
    val kickProgress: Float = 0f, // 1f at kick impact, decays to 0f
    val kickAngleRad: Float = -0.35f,
    val leanRad: Float = 0f,
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val lifeSec: Float,
    val maxLifeSec: Float,
    val isGold: Boolean,
)

data class FloatingPopup(
    val id: Long,
    val text: String,
    val subText: String?,
    val x: Float,
    val y: Float,
    val lifeSec: Float,
    val maxLifeSec: Float,
    val isBonus: Boolean,
)

data class GameUiState(
    val phase: GamePhase = GamePhase.IDLE,
    val mode: GameMode = GameMode.ARCADE_RUSH,
    val activeBody: RigidBody2D = PhysicsEngine.spawnBody(1L, HouseholdItemType.MAGNET),
    val outdoorFlyers: List<RigidBody2D> = emptyList(),
    val window: WindowOpening = WindowOpening(),
    val windX: Float = 0f,
    val jelloAnim: JelloAnimState = JelloAnimState(),
    val particles: List<Particle> = emptyList(),
    val popups: List<FloatingPopup> = emptyList(),
    val isAiming: Boolean = false,
    val aimPreviewPoints: List<Pair<Float, Float>> = emptyList(),
    val aimPower: Float = 0f,
    val score: Int = 0,
    val comboCount: Int = 0,
    val multiplier: Int = 1,
    val timeRemainingSec: Float = 60f,
    val strikesRemaining: Int = 3,
    val objectsKicked: Int = 0,
    val cleanSwishes: Int = 0,
    val midAirVolleys: Int = 0,
    val maxCombo: Int = 0,
    val heaviestItem: HouseholdItemType? = null,
    val maxSpeedMps: Float = 0f,
    val kickedKettlebell: Boolean = false,
    val kickedMagnet: Boolean = false,
    val screenShake: Float = 0f,
    val hapticTrigger: Int = 0,
    val isNewBest: Boolean = false,
    val newlyUnlockedBadges: List<BadgeDefinition> = emptyList(),
)

class GameViewModel(
    private val repository: GameRepository,
) : ViewModel() {

    val playerStats: StateFlow<PlayerStatsEntity> = repository.playerStats
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PlayerStatsEntity(),
        )

    val recentRuns: StateFlow<List<GameRunEntity>> = repository.recentRuns
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var nextBodyId = 2L
    private var nextPopupId = 1L
    private var lastItemType: HouseholdItemType? = null
    private var runSaved = false

    private var dragStartWorldX = 0f
    private var dragStartWorldY = 0f
    private var dragStartTimeNanos = 0L

    fun startNewRun(mode: GameMode) {
        runSaved = false
        val firstItem = pickNextItem(objectsKicked = 0, forceStarter = true)
        _uiState.value = GameUiState(
            phase = GamePhase.PLAYING,
            mode = mode,
            activeBody = PhysicsEngine.spawnBody(nextBodyId++, firstItem),
            window = WindowOpening(),
            windX = 0f,
            timeRemainingSec = 60f,
            strikesRemaining = 3,
        )
    }

    fun pauseGame() {
        _uiState.update { state ->
            if (state.phase == GamePhase.PLAYING) state.copy(phase = GamePhase.PAUSED, isAiming = false, aimPreviewPoints = emptyList())
            else state
        }
    }

    fun resumeGame() {
        _uiState.update { state ->
            if (state.phase == GamePhase.PAUSED) state.copy(phase = GamePhase.PLAYING)
            else state
        }
    }

    fun finishRunEarly() {
        val current = _uiState.value
        if (current.phase == GamePhase.PLAYING || current.phase == GamePhase.PAUSED) {
            concludeRun()
        }
    }

    fun resetToIdle() {
        _uiState.update { it.copy(phase = GamePhase.IDLE, isAiming = false, aimPreviewPoints = emptyList()) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearRunHistory()
        }
    }

    private fun canKickBody(body: RigidBody2D): Boolean {
        if (body.exitedWindow) return false
        if (!body.wasKicked) return true
        // Allow Mid-Air Volley when rebounding or dropping low
        return (body.vx < 1.8f || body.frameBounceCount > 0 || body.roomBounceCount > 0) && body.kickCount < 4
    }

    fun onDragStart(worldX: Float, worldY: Float) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING) return
        if (!canKickBody(state.activeBody)) return

        dragStartWorldX = worldX
        dragStartWorldY = worldY
        dragStartTimeNanos = System.nanoTime()
        _uiState.update {
            it.copy(
                isAiming = true,
                aimPower = 0.35f,
                jelloAnim = it.jelloAnim.copy(
                    squashX = 1.12f,
                    stretchY = 0.88f,
                    leanRad = -0.14f,
                ),
            )
        }
    }

    fun onDragMove(worldX: Float, worldY: Float) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || !state.isAiming) return
        if (!canKickBody(state.activeBody)) return

        val dx = worldX - dragStartWorldX
        val dy = worldY - dragStartWorldY
        val dist = hypot(dx, dy)
        if (dist < 0.08f) return

        // Use a standardized drag duration (~0.22s) for live trajectory preview
        val (vx, vy) = PhysicsEngine.computeKickVelocity(dx, dy, 0.22f, state.activeBody.itemType)
        val preview = PhysicsEngine.predictTrajectory(
            startX = state.activeBody.x,
            startY = state.activeBody.y,
            vx0 = vx,
            vy0 = vy,
            itemType = state.activeBody.itemType,
            windX = state.windX,
        )
        val power = (dist / 3.2f).coerceIn(0.25f, 1.0f)
        val angle = atan2(vy, vx)

        _uiState.update {
            it.copy(
                aimPreviewPoints = preview,
                aimPower = power,
                jelloAnim = it.jelloAnim.copy(
                    squashX = 1f + power * 0.16f,
                    stretchY = 1f - power * 0.14f,
                    leanRad = -0.08f - power * 0.16f,
                    kickAngleRad = angle.coerceIn(-1.2f, 0.5f),
                ),
            )
        }
    }

    fun onDragEnd(worldX: Float, worldY: Float) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING || !state.isAiming) return

        val dx = worldX - dragStartWorldX
        val dy = worldY - dragStartWorldY
        val dist = hypot(dx, dy)

        if (dist < 0.14f || !canKickBody(state.activeBody)) {
            _uiState.update {
                it.copy(
                    isAiming = false,
                    aimPreviewPoints = emptyList(),
                    jelloAnim = it.jelloAnim.copy(squashX = 1f, stretchY = 1f, leanRad = 0f),
                )
            }
            return
        }

        val elapsedSec = ((System.nanoTime() - dragStartTimeNanos) / 1_000_000_000f).coerceIn(0.05f, 0.45f)
        val (vx, vy) = PhysicsEngine.computeKickVelocity(dx, dy, elapsedSec, state.activeBody.itemType)
        val kickedBody = PhysicsEngine.applyKick(state.activeBody, vx, vy)
        val kickAngle = atan2(vy, vx).coerceIn(-1.25f, 0.45f)

        val splashParticles = spawnKickSplash(
            originX = kickedBody.x - 0.25f,
            originY = kickedBody.y,
            vx = vx,
            vy = vy,
        )

        _uiState.update { current ->
            current.copy(
                activeBody = kickedBody,
                isAiming = false,
                aimPreviewPoints = emptyList(),
                particles = (current.particles + splashParticles).takeLast(70),
                screenShake = (current.screenShake + 0.22f).coerceAtMost(0.45f),
                hapticTrigger = current.hapticTrigger + 1,
                jelloAnim = current.jelloAnim.copy(
                    squashX = 0.80f,
                    stretchY = 1.22f,
                    wobbleAmp = 0.24f,
                    kickProgress = 1f,
                    kickAngleRad = kickAngle,
                    leanRad = 0.24f,
                ),
            )
        }
    }

    fun onDragCancel() {
        _uiState.update {
            it.copy(
                isAiming = false,
                aimPreviewPoints = emptyList(),
                jelloAnim = it.jelloAnim.copy(squashX = 1f, stretchY = 1f, leanRad = 0f),
            )
        }
    }

    fun onFrame(deltaSec: Float) {
        val state = _uiState.value
        if (state.phase != GamePhase.PLAYING) return

        val dt = deltaSec.coerceIn(0f, 0.05f)

        // Step timer for Arcade Rush
        var nextTime = state.timeRemainingSec
        if (state.mode == GameMode.ARCADE_RUSH) {
            nextTime = max(0f, nextTime - dt)
            if (nextTime <= 0f) {
                concludeRun()
                return
            }
        }

        // Step physics
        val step = PhysicsEngine.stepSimulation(
            activeBody = state.activeBody,
            outdoorFlyers = state.outdoorFlyers,
            window = state.window,
            windX = state.windX,
            deltaSec = dt,
        )

        var nextBody = step.body
        var nextFlyers = step.outdoorFlyers
        var nextScore = state.score
        var nextCombo = state.comboCount
        var nextMultiplier = state.multiplier
        var nextObjectsKicked = state.objectsKicked
        var nextSwishes = state.cleanSwishes
        var nextVolleys = state.midAirVolleys
        var nextMaxCombo = state.maxCombo
        var nextHeaviest = state.heaviestItem
        var nextMaxSpeed = state.maxSpeedMps
        var nextKettlebell = state.kickedKettlebell
        var nextMagnet = state.kickedMagnet
        var nextStrikes = state.strikesRemaining
        var nextWindow = state.window
        var nextWindX = state.windX
        var nextShake = max(0f, state.screenShake - dt * 1.4f)
        var nextHaptic = state.hapticTrigger

        val newParticles = mutableListOf<Particle>()
        val newPopups = mutableListOf<FloatingPopup>()

        for (event in step.events) {
            when (event) {
                is PhysicsEvent.SurfaceImpact -> {
                    nextShake = max(nextShake, event.intensity * 0.28f)
                    if (event.isFrameHit) {
                        newParticles += spawnSparks(event.x, event.y, count = 6, isGold = false)
                    }
                }

                is PhysicsEvent.WindowCleared -> {
                    nextFlyers = nextFlyers + nextBody
                    nextCombo += 1
                    nextMaxCombo = max(nextMaxCombo, nextCombo)
                    nextMultiplier = (1 + nextCombo / 2).coerceAtMost(5)
                    nextObjectsKicked += 1

                    var pts = event.itemType.basePoints
                    val tags = mutableListOf<String>()
                    if (event.isCleanSwish) {
                        nextSwishes += 1
                        pts += 60
                        tags.add("CLEAN SWISH!")
                    }
                    if (event.isMidAirVolley) {
                        nextVolleys += 1
                        pts += 85
                        tags.add("MID-AIR VOLLEY!")
                    }
                    val totalPts = pts * nextMultiplier
                    nextScore += totalPts

                    if (state.mode == GameMode.ARCADE_RUSH && nextCombo > 0 && nextCombo % 5 == 0) {
                        nextTime = min(75f, nextTime + 3f)
                        tags.add("+3s FEVER!")
                    }

                    if (nextHeaviest == null || event.itemType.massKg > nextHeaviest.massKg) {
                        nextHeaviest = event.itemType
                    }
                    nextMaxSpeed = max(nextMaxSpeed, event.launchSpeedMps)
                    if (event.itemType == HouseholdItemType.KETTLEBELL) nextKettlebell = true
                    if (event.itemType == HouseholdItemType.MAGNET) nextMagnet = true

                    newParticles += spawnSparks(state.window.wallX, nextBody.y, count = 14, isGold = true)
                    newPopups += FloatingPopup(
                        id = nextPopupId++,
                        text = "+$totalPts",
                        subText = tags.joinToString(" • ").ifEmpty { "${nextMultiplier}x COMBO" },
                        x = state.window.wallX - 1.1f,
                        y = nextBody.y.coerceIn(1.2f, 4.8f),
                        lifeSec = 1.05f,
                        maxLifeSec = 1.05f,
                        isBonus = event.isCleanSwish || event.isMidAirVolley,
                    )

                    nextShake = max(nextShake, 0.30f)
                    nextHaptic += 1

                    // Escalate breeze / subtle window variation as objects cleared grows
                    val difficulty = (nextObjectsKicked / 4).coerceAtMost(5)
                    nextWindX = if (difficulty >= 1) {
                        Random.nextFloat() * (difficulty * -0.95f)
                    } else 0f
                    if (state.mode == GameMode.ENDLESS && difficulty >= 2) {
                        val centerShift = (Random.nextFloat() - 0.5f) * 0.9f
                        val halfSpan = (1.55f - difficulty * 0.08f).coerceAtLeast(1.12f)
                        val center = (3.4f + centerShift).coerceIn(2.6f, 4.1f)
                        nextWindow = WindowOpening(
                            wallX = PhysicsEngine.WINDOW_WALL_X,
                            topY = center - halfSpan,
                            bottomY = center + halfSpan,
                        )
                    }

                    // Spawn next household item immediately
                    val nextType = pickNextItem(objectsKicked = nextObjectsKicked, forceStarter = false)
                    nextBody = PhysicsEngine.spawnBody(nextBodyId++, nextType)
                }

                is PhysicsEvent.ShotMissed -> {
                    nextCombo = 0
                    nextMultiplier = 1
                    newPopups += FloatingPopup(
                        id = nextPopupId++,
                        text = "MISSED!",
                        subText = "Combo Reset",
                        x = nextBody.x.coerceIn(1.5f, 7.2f),
                        y = (nextBody.y - 0.6f).coerceIn(1.5f, 5.4f),
                        lifeSec = 0.9f,
                        maxLifeSec = 0.9f,
                        isBonus = false,
                    )
                    if (state.mode == GameMode.ENDLESS) {
                        nextStrikes -= 1
                    }
                    val nextType = pickNextItem(objectsKicked = nextObjectsKicked, forceStarter = false)
                    nextBody = PhysicsEngine.spawnBody(nextBodyId++, nextType)
                }
            }
        }

        // Update Jello spring & wobble animation
        val anim = state.jelloAnim
        val nextWobblePhase = anim.wobblePhase + dt * 11f
        val nextWobbleAmp = (anim.wobbleAmp - dt * 0.25f).coerceAtLeast(0.04f)
        val nextKickProgress = (anim.kickProgress - dt * 4.4f).coerceAtLeast(0f)
        val targetSquash = if (state.isAiming) anim.squashX else 1f + sin(nextWobblePhase) * nextWobbleAmp * 0.45f
        val targetStretch = if (state.isAiming) anim.stretchY else 1f - sin(nextWobblePhase) * nextWobbleAmp * 0.45f
        val nextSquash = anim.squashX + (targetSquash - anim.squashX) * min(1f, dt * 14f)
        val nextStretch = anim.stretchY + (targetStretch - anim.stretchY) * min(1f, dt * 14f)
        val nextLean = if (state.isAiming) anim.leanRad else anim.leanRad * max(0f, 1f - dt * 8f)

        // Update particles
        val updatedParticles = (state.particles + newParticles).mapNotNull { p ->
            val life = p.lifeSec - dt
            if (life <= 0f) null
            else p.copy(
                x = p.x + p.vx * dt,
                y = p.y + p.vy * dt,
                vy = p.vy + 9.8f * dt,
                lifeSec = life,
            )
        }.takeLast(80)

        // Update floating popups
        val updatedPopups = (state.popups + newPopups).mapNotNull { pop ->
            val life = pop.lifeSec - dt
            if (life <= 0f) null
            else pop.copy(
                y = pop.y - 0.85f * dt,
                lifeSec = life,
            )
        }

        _uiState.update { current ->
            current.copy(
                activeBody = nextBody,
                outdoorFlyers = nextFlyers,
                window = nextWindow,
                windX = nextWindX,
                jelloAnim = anim.copy(
                    squashX = nextSquash,
                    stretchY = nextStretch,
                    wobblePhase = nextWobblePhase,
                    wobbleAmp = nextWobbleAmp,
                    kickProgress = nextKickProgress,
                    leanRad = nextLean,
                ),
                particles = updatedParticles,
                popups = updatedPopups,
                score = nextScore,
                comboCount = nextCombo,
                multiplier = nextMultiplier,
                timeRemainingSec = nextTime,
                strikesRemaining = nextStrikes,
                objectsKicked = nextObjectsKicked,
                cleanSwishes = nextSwishes,
                midAirVolleys = nextVolleys,
                maxCombo = nextMaxCombo,
                heaviestItem = nextHeaviest,
                maxSpeedMps = nextMaxSpeed,
                kickedKettlebell = nextKettlebell,
                kickedMagnet = nextMagnet,
                screenShake = nextShake,
                hapticTrigger = nextHaptic,
            )
        }

        if (state.mode == GameMode.ENDLESS && nextStrikes <= 0) {
            concludeRun()
        }
    }

    private fun concludeRun() {
        val snapshot = _uiState.value
        _uiState.update {
            it.copy(
                phase = GamePhase.ROUND_OVER,
                isAiming = false,
                aimPreviewPoints = emptyList(),
            )
        }
        if (!runSaved && (snapshot.score > 0 || snapshot.objectsKicked > 0)) {
            runSaved = true
            viewModelScope.launch {
                val result: RecordedRunResult = repository.recordCompletedRun(
                    CompletedRunSummary(
                        mode = snapshot.mode,
                        score = snapshot.score,
                        objectsKicked = snapshot.objectsKicked,
                        cleanSwishes = snapshot.cleanSwishes,
                        midAirVolleys = snapshot.midAirVolleys,
                        maxCombo = snapshot.maxCombo,
                        heaviestItemName = snapshot.heaviestItem?.displayName ?: "None",
                        maxSpeedMps = snapshot.maxSpeedMps,
                        kickedKettlebell = snapshot.kickedKettlebell,
                        kickedMagnet = snapshot.kickedMagnet,
                    )
                )
                _uiState.update {
                    it.copy(
                        isNewBest = result.isNewBest,
                        newlyUnlockedBadges = result.newlyUnlockedBadges,
                    )
                }
            }
        }
    }

    private fun pickNextItem(objectsKicked: Int, forceStarter: Boolean): HouseholdItemType {
        if (forceStarter) {
            lastItemType = HouseholdItemType.MAGNET
            return HouseholdItemType.MAGNET
        }
        val pool = if (objectsKicked < 3) {
            listOf(
                HouseholdItemType.MAGNET,
                HouseholdItemType.TOASTER,
                HouseholdItemType.COFFEE_MUG,
                HouseholdItemType.THROW_PILLOW,
                HouseholdItemType.RUBBER_DUCK,
            )
        } else {
            HouseholdItemType.entries
        }
        val filtered = pool.filter { it != lastItemType }
        val chosen = filtered.random()
        lastItemType = chosen
        return chosen
    }

    private fun spawnKickSplash(originX: Float, originY: Float, vx: Float, vy: Float): List<Particle> {
        val baseAngle = atan2(vy, vx)
        return List(10) {
            val spread = (Random.nextFloat() - 0.5f) * 1.1f
            val speed = 2.5f + Random.nextFloat() * 4.5f
            val angle = baseAngle + spread
            Particle(
                x = originX,
                y = originY,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                radius = 0.04f + Random.nextFloat() * 0.05f,
                lifeSec = 0.42f + Random.nextFloat() * 0.25f,
                maxLifeSec = 0.65f,
                isGold = false,
            )
        }
    }

    private fun spawnSparks(x: Float, y: Float, count: Int, isGold: Boolean): List<Particle> {
        return List(count) {
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val speed = 1.8f + Random.nextFloat() * 4.2f
            Particle(
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 1.5f,
                radius = 0.045f + Random.nextFloat() * 0.055f,
                lifeSec = 0.45f + Random.nextFloat() * 0.30f,
                maxLifeSec = 0.75f,
                isGold = isGold,
            )
        }
    }

    class Factory(private val repository: GameRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(repository) as T
        }
    }
}
