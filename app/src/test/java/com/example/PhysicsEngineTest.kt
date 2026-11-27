package com.example

import com.example.game.HouseholdItemType
import com.example.game.PhysicsEngine
import com.example.game.PhysicsEvent
import com.example.game.WindowOpening
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsEngineTest {

    @Test
    fun strongSwipeLaunchesObjectOutWindow() {
        val window = WindowOpening()
        var body = PhysicsEngine.spawnBody(1L, HouseholdItemType.COFFEE_MUG)
        // Let it settle near the kick mat
        body = body.copy(y = PhysicsEngine.FLOOR_Y - body.radius, vy = 0f)

        val (vx, vy) = PhysicsEngine.computeKickVelocity(
            swipeDxMeters = 3.0f,
            swipeDyMeters = -1.6f,
            swipeDurationSec = 0.14f,
            itemType = HouseholdItemType.COFFEE_MUG,
        )
        body = PhysicsEngine.applyKick(body, vx, vy)

        var cleared = false
        var steps = 0
        while (steps < 180 && !cleared) {
            val result = PhysicsEngine.stepSimulation(
                activeBody = body,
                outdoorFlyers = emptyList(),
                window = window,
                windX = 0f,
                deltaSec = 1f / 60f,
            )
            body = result.body
            if (result.events.any { it is PhysicsEvent.WindowCleared }) {
                cleared = true
            }
            steps++
        }

        assertTrue("Expected Coffee Mug to clear the open window", cleared)
    }

    @Test
    fun heavierKettlebellLaunchesSlowerThanRubberDuckForSameSwipe() {
        val (duckVx, duckVy) = PhysicsEngine.computeKickVelocity(2.4f, -1.2f, 0.18f, HouseholdItemType.RUBBER_DUCK)
        val (bellVx, bellVy) = PhysicsEngine.computeKickVelocity(2.4f, -1.2f, 0.18f, HouseholdItemType.KETTLEBELL)

        assertTrue("Lighter Rubber Duck should launch faster horizontally than 5kg Kettlebell", duckVx > bellVx)
        assertTrue("Lighter Rubber Duck should have stronger upward velocity than Kettlebell", duckVy < bellVy)
    }

    @Test
    fun horizontalLowShotHitsWallOrSillAndBouncesBack() {
        val window = WindowOpening()
        var body = PhysicsEngine.spawnBody(2L, HouseholdItemType.MAGNET).copy(
            x = 7.8f,
            y = PhysicsEngine.FLOOR_Y - 0.4f,
            vx = 8.0f,
            vy = 0f,
            wasKicked = true,
        )

        var hitFrame = false
        for (i in 0 until 30) {
            val result = PhysicsEngine.stepSimulation(
                activeBody = body,
                outdoorFlyers = emptyList(),
                window = window,
                windX = 0f,
                deltaSec = 1f / 60f,
            )
            body = result.body
            if (result.events.any { it is PhysicsEvent.SurfaceImpact && it.isFrameHit }) {
                hitFrame = true
                break
            }
        }

        assertTrue("Low shot below windowsill should hit the wall and bounce back", hitFrame && body.vx < 0f)
    }
}
