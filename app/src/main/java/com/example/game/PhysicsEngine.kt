package com.example.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

data class RigidBody2D(
    val id: Long,
    val itemType: HouseholdItemType,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val rotationRad: Float = 0f,
    val angularVelRad: Float = 0f,
    val wasKicked: Boolean = false,
    val kickCount: Int = 0,
    val frameBounceCount: Int = 0,
    val roomBounceCount: Int = 0,
    val exitedWindow: Boolean = false,
    val exitElapsedSec: Float = 0f,
    val postKickElapsedSec: Float = 0f,
    val restTimerSec: Float = 0f,
    val isToastPopped: Boolean = false,
) {
    val radius: Float get() = itemType.radiusMeters
    val speedMps: Float get() = hypot(vx, vy)
}

data class WindowOpening(
    val wallX: Float = PhysicsEngine.WINDOW_WALL_X,
    val topY: Float = 1.85f,
    val bottomY: Float = 4.95f,
)

sealed interface PhysicsEvent {
    data class SurfaceImpact(val x: Float, val y: Float, val intensity: Float, val isFrameHit: Boolean) : PhysicsEvent
    data class WindowCleared(
        val itemType: HouseholdItemType,
        val isCleanSwish: Boolean,
        val isMidAirVolley: Boolean,
        val launchSpeedMps: Float,
    ) : PhysicsEvent
    data class ShotMissed(val itemType: HouseholdItemType) : PhysicsEvent
}

data class PhysicsStepResult(
    val body: RigidBody2D,
    val outdoorFlyers: List<RigidBody2D>,
    val events: List<PhysicsEvent>,
)

object PhysicsEngine {
    const val WORLD_WIDTH = 10.0f
    const val WORLD_HEIGHT = 7.6f

    const val LEFT_WALL_X = 0.45f
    const val CEILING_Y = 0.35f
    const val FLOOR_Y = 6.35f
    const val WINDOW_WALL_X = 8.60f

    const val KICK_SPAWN_X = 3.15f
    const val KICK_PEDESTAL_Y = 5.45f

    const val GRAVITY = 12.2f
    private const val FIXED_SUBSTEP = 1f / 120f
    private const val SILL_CORNER_RADIUS = 0.11f

    fun spawnBody(id: Long, itemType: HouseholdItemType): RigidBody2D {
        return RigidBody2D(
            id = id,
            itemType = itemType,
            x = KICK_SPAWN_X,
            y = 2.6f,
            vx = 0f,
            vy = 1.5f,
            rotationRad = -0.08f,
            angularVelRad = 0f,
        )
    }

    /**
     * Computes realistic kick velocity from a user's swipe vector (in world-meter coordinates).
     * Heavier objects scale down proportionally by 1 / sqrt(mass) so physics feels tactile.
     */
    fun computeKickVelocity(
        swipeDxMeters: Float,
        swipeDyMeters: Float,
        swipeDurationSec: Float,
        itemType: HouseholdItemType,
    ): Pair<Float, Float> {
        val dist = hypot(swipeDxMeters, swipeDyMeters).coerceAtLeast(0.05f)
        val normX = swipeDxMeters / dist
        val normY = swipeDyMeters / dist

        // Combine swipe distance & flick speed into normalized kick power [0.35 .. 1.0]
        val flickSpeed = dist / swipeDurationSec.coerceIn(0.05f, 0.45f)
        val powerFromDist = (dist / 3.2f).coerceIn(0f, 1f)
        val powerFromFlick = (flickSpeed / 14f).coerceIn(0f, 1f)
        val rawPower = (0.58f * powerFromDist + 0.42f * powerFromFlick).coerceIn(0.32f, 1.0f)

        val baseMaxLaunchSpeed = 19.8f
        val massScale = 1f / sqrt(itemType.massKg.coerceAtLeast(0.35f))
        // Blend massScale so heavy objects still clear the window on good swipes
        val effectiveScale = 0.58f + 0.46f * massScale
        val speed = (6.8f + rawPower * (baseMaxLaunchSpeed - 6.8f)) * effectiveScale

        // Ensure forward kicks have a satisfying upward lift if swiped mostly horizontally
        val vx = (normX * speed).coerceIn(-6.0f, 22.0f)
        val vy = (normY * speed - 1.6f).coerceIn(-19.5f, 8.0f)
        return vx to vy
    }

    fun applyKick(
        body: RigidBody2D,
        vx: Float,
        vy: Float,
    ): RigidBody2D {
        val spinSign = if (vy < -3f) 1f else -1f
        val spin = spinSign * (4.5f + abs(vx) * 0.55f) / sqrt(body.itemType.massKg)
        return body.copy(
            vx = vx,
            vy = vy,
            angularVelRad = spin.coerceIn(-18f, 18f),
            wasKicked = true,
            kickCount = body.kickCount + 1,
            postKickElapsedSec = 0f,
            restTimerSec = 0f,
        )
    }

    /**
     * Predicts trajectory arc points for visual aim feedback using exact physics drag & gravity.
     */
    fun predictTrajectory(
        startX: Float,
        startY: Float,
        vx0: Float,
        vy0: Float,
        itemType: HouseholdItemType,
        windX: Float,
        steps: Int = 22,
        dtPerDot: Float = 0.032f,
    ): List<Pair<Float, Float>> {
        val points = ArrayList<Pair<Float, Float>>(steps)
        var px = startX
        var py = startY
        var pvx = vx0
        var pvy = vy0
        for (i in 0 until steps) {
            val dragFactor = max(0f, 1f - itemType.airDrag * dtPerDot)
            pvx = (pvx + (windX / itemType.massKg) * dtPerDot) * dragFactor
            pvy = (pvy + GRAVITY * dtPerDot) * dragFactor
            px += pvx * dtPerDot
            py += pvy * dtPerDot
            if (px > WINDOW_WALL_X + 0.9f || py > FLOOR_Y) break
            points.add(px to py)
        }
        return points
    }

    fun stepSimulation(
        activeBody: RigidBody2D,
        outdoorFlyers: List<RigidBody2D>,
        window: WindowOpening,
        windX: Float,
        deltaSec: Float,
    ): PhysicsStepResult {
        val clampedDt = deltaSec.coerceIn(0f, 0.05f)
        var body = activeBody
        val events = mutableListOf<PhysicsEvent>()

        var remaining = clampedDt
        while (remaining > 1e-5f) {
            val dt = min(remaining, FIXED_SUBSTEP)
            if (!body.exitedWindow) {
                body = stepSingleBody(body, window, windX, dt, events)
            }
            remaining -= dt
        }

        // Step outdoor flyers (shrinking ballistic arc outside the window)
        val updatedFlyers = outdoorFlyers.mapNotNull { flyer ->
            val nextElapsed = flyer.exitElapsedSec + clampedDt
            if (nextElapsed >= 0.75f) {
                null
            } else {
                val nextVy = flyer.vy + GRAVITY * clampedDt
                flyer.copy(
                    x = flyer.x + flyer.vx * clampedDt,
                    y = flyer.y + nextVy * clampedDt,
                    vy = nextVy,
                    rotationRad = flyer.rotationRad + flyer.angularVelRad * clampedDt,
                    exitElapsedSec = nextElapsed,
                )
            }
        }

        return PhysicsStepResult(
            body = body,
            outdoorFlyers = updatedFlyers,
            events = events,
        )
    }

    private fun stepSingleBody(
        initial: RigidBody2D,
        window: WindowOpening,
        windX: Float,
        dt: Float,
        events: MutableList<PhysicsEvent>,
    ): RigidBody2D {
        var x = initial.x
        var y = initial.y
        var vx = initial.vx
        var vy = initial.vy
        var rot = initial.rotationRad
        var omega = initial.angularVelRad
        var frameBounces = initial.frameBounceCount
        var roomBounces = initial.roomBounceCount
        var toastPopped = initial.isToastPopped

        val item = initial.itemType
        val r = item.radiusMeters

        // Apply forces: gravity, breeze/wind (stronger near the window), and magnet quirk
        var ax = (windX / item.massKg) * (if (x > 5.0f) 1.0f else 0.35f)
        var ay = GRAVITY

        if (item == HouseholdItemType.MAGNET && x > 6.2f && initial.wasKicked) {
            // Subtle magnetic tug toward the steel casement corners
            val targetCornerY = if (abs(y - window.topY) < abs(y - window.bottomY)) window.topY else window.bottomY
            val dx = window.wallX - x
            val dy = targetCornerY - y
            val distSq = (dx * dx + dy * dy).coerceAtLeast(0.35f)
            val pull = 2.6f / distSq
            ax += (dx / sqrt(distSq)) * pull
            ay += (dy / sqrt(distSq)) * pull
        }

        val drag = max(0f, 1f - item.airDrag * dt)
        vx = (vx + ax * dt) * drag
        vy = (vy + ay * dt) * drag

        x += vx * dt
        y += vy * dt
        rot += omega * dt

        // 1. Floor collision
        if (y + r > FLOOR_Y) {
            y = FLOOR_Y - r
            if (vy > 0f) {
                val impact = vy
                vy = -vy * item.restitution
                // Surface friction couples horizontal motion and rolling rotation
                vx *= 0.86f
                omega = (omega * 0.7f) + (vx / r) * 0.3f
                if (abs(vy) < 0.75f) vy = 0f
                if (impact > 2.4f) {
                    if (initial.wasKicked) roomBounces++
                    if (item == HouseholdItemType.TOASTER && impact > 4.5f) toastPopped = true
                    events.add(PhysicsEvent.SurfaceImpact(x, FLOOR_Y, (impact / 12f).coerceIn(0.2f, 1f), false))
                }
            }
        }

        // 2. Ceiling collision
        if (y - r < CEILING_Y) {
            y = CEILING_Y + r
            if (vy < 0f) {
                val impact = abs(vy)
                vy = -vy * item.restitution
                vx *= 0.92f
                if (initial.wasKicked) roomBounces++
                if (impact > 2.2f) {
                    events.add(PhysicsEvent.SurfaceImpact(x, CEILING_Y, (impact / 12f).coerceIn(0.2f, 1f), false))
                }
            }
        }

        // 3. Left wall collision
        if (x - r < LEFT_WALL_X) {
            x = LEFT_WALL_X + r
            if (vx < 0f) {
                val impact = abs(vx)
                vx = -vx * item.restitution
                if (initial.wasKicked) roomBounces++
                if (impact > 2.2f) {
                    events.add(PhysicsEvent.SurfaceImpact(LEFT_WALL_X, y, (impact / 12f).coerceIn(0.2f, 1f), false))
                }
            }
        }

        // 4. Right window wall & sill corner collisions
        // Above window header or below window sill
        val inWindowSpan = y > window.topY && y < window.bottomY
        if (!inWindowSpan && x + r > window.wallX && x - r < window.wallX + 0.35f) {
            if (vx > 0f) {
                val impact = vx
                x = window.wallX - r
                vx = -vx * item.restitution
                omega = -omega * 0.6f + (vy / r) * 0.25f
                frameBounces++
                if (item == HouseholdItemType.TOASTER && impact > 4.0f) toastPopped = true
                events.add(PhysicsEvent.SurfaceImpact(window.wallX, y, (impact / 12f).coerceIn(0.25f, 1f), true))
            }
        } else {
            // Corner circle colliders for the top header lip & bottom windowsill lip
            val corners = listOf(window.topY, window.bottomY)
            for (cy in corners) {
                val dx = x - window.wallX
                val dy = y - cy
                val dist = hypot(dx, dy)
                val minDist = r + SILL_CORNER_RADIUS
                if (dist < minDist && dist > 1e-4f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    x = window.wallX + nx * minDist
                    y = cy + ny * minDist
                    val vn = vx * nx + vy * ny
                    if (vn < 0f) {
                        val impact = -vn
                        vx -= (1f + item.restitution) * vn * nx
                        vy -= (1f + item.restitution) * vn * ny
                        omega += sign(ny) * impact * 1.4f
                        frameBounces++
                        if (item == HouseholdItemType.TOASTER && impact > 3.8f) toastPopped = true
                        events.add(PhysicsEvent.SurfaceImpact(window.wallX, cy, (impact / 11f).coerceIn(0.3f, 1f), true))
                    }
                }
            }
        }

        // 5. Window exit detection!
        if (x - r * 0.25f > window.wallX && y > window.topY - 0.1f && y < window.bottomY + 0.1f && vx > 0.2f) {
            val isCleanSwish = frameBounces == 0
            val isMidAirVolley = initial.kickCount >= 2
            events.add(
                PhysicsEvent.WindowCleared(
                    itemType = item,
                    isCleanSwish = isCleanSwish,
                    isMidAirVolley = isMidAirVolley,
                    launchSpeedMps = hypot(vx, vy),
                )
            )
            return initial.copy(
                x = x,
                y = y,
                vx = vx,
                vy = vy,
                rotationRad = rot,
                angularVelRad = omega,
                frameBounceCount = frameBounces,
                roomBounceCount = roomBounces,
                exitedWindow = true,
                exitElapsedSec = 0f,
                isToastPopped = toastPopped,
            )
        }

        // 6. Track post-kick miss / rest timeout
        val postKickTime = if (initial.wasKicked) initial.postKickElapsedSec + dt else 0f
        val isSlowOnFloor = initial.wasKicked && y + r >= FLOOR_Y - 0.04f && hypot(vx, vy) < 0.75f
        val restTimer = if (isSlowOnFloor) initial.restTimerSec + dt else 0f

        if (initial.wasKicked && (restTimer >= 0.45f || postKickTime >= 4.2f)) {
            events.add(PhysicsEvent.ShotMissed(item))
        }

        return initial.copy(
            x = x,
            y = y,
            vx = vx,
            vy = vy,
            rotationRad = rot,
            angularVelRad = omega,
            frameBounceCount = frameBounces,
            roomBounceCount = roomBounces,
            postKickElapsedSec = postKickTime,
            restTimerSec = restTimer,
            isToastPopped = toastPopped,
        )
    }
}
