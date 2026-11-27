package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.GameUiState
import com.example.game.JelloAnimState
import com.example.game.PhysicsEngine
import com.example.game.WindowOpening
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class ArenaViewport(
    val canvasWidth: Float,
    val canvasHeight: Float,
) {
    val scale: Float = min(
        canvasWidth / PhysicsEngine.WORLD_WIDTH,
        canvasHeight / PhysicsEngine.WORLD_HEIGHT,
    ).coerceAtLeast(1f)

    val offsetX: Float = (canvasWidth - PhysicsEngine.WORLD_WIDTH * scale) / 2f
    val offsetY: Float = (canvasHeight - PhysicsEngine.WORLD_HEIGHT * scale) * 0.62f

    fun toScreenX(worldX: Float): Float = offsetX + worldX * scale
    fun toScreenY(worldY: Float): Float = offsetY + worldY * scale
    fun toWorldX(screenX: Float): Float = (screenX - offsetX) / scale
    fun toWorldY(screenY: Float): Float = (screenY - offsetY) / scale
}

@Composable
fun ArenaCanvas(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val limeColor = MaterialTheme.colorScheme.primary
    val goldColor = MaterialTheme.colorScheme.tertiary
    val alertColor = MaterialTheme.colorScheme.error

    Canvas(modifier = modifier.fillMaxSize()) {
        val vp = ArenaViewport(size.width, size.height)

        // Subtle screen-shake offset on heavy impacts
        val shakePx = state.screenShake * vp.scale * 0.16f
        val shakeX = if (shakePx > 0.5f) (Random.nextFloat() - 0.5f) * shakePx else 0f
        val shakeY = if (shakePx > 0.5f) (Random.nextFloat() - 0.5f) * shakePx else 0f

        translate(left = shakeX, top = shakeY) {
            // 1. Outdoor Twilight Cityscape (visible through and behind the window)
            drawOutdoorSkyline(vp, state.window, state.windX)

            // 2. Shrinking outdoor flyers (objects already kicked out the window!)
            for (flyer in state.outdoorFlyers) {
                val progress = (flyer.exitElapsedSec / 0.75f).coerceIn(0f, 1f)
                val flyScale = (1f - progress * 0.82f).coerceAtLeast(0.18f)
                val flyAlpha = (1f - progress * 0.9f).coerceAtLeast(0f)
                drawHouseholdObject(
                    body = flyer,
                    cx = vp.toScreenX(flyer.x),
                    cy = vp.toScreenY(flyer.y),
                    radiusPx = flyer.radius * vp.scale * flyScale,
                    alpha = flyAlpha,
                )
            }

            // 3. Living Room Walls, Window Frame, Furniture & Hardwood Floor
            drawLivingRoomInterior(vp, state.window)

            // 4. Kick Mat / Launch Pad glow
            val matX = vp.toScreenX(PhysicsEngine.KICK_SPAWN_X)
            val floorY = vp.toScreenY(PhysicsEngine.FLOOR_Y)
            drawOval(
                color = limeColor.copy(alpha = 0.18f),
                topLeft = Offset(matX - 0.55f * vp.scale, floorY - 0.08f * vp.scale),
                size = Size(1.10f * vp.scale, 0.16f * vp.scale),
            )

            // 5. Dotted Trajectory Preview Arc
            if (state.isAiming && state.aimPreviewPoints.isNotEmpty()) {
                val total = state.aimPreviewPoints.size
                state.aimPreviewPoints.forEachIndexed { index, (wx, wy) ->
                    val frac = 1f - (index.toFloat() / total.toFloat())
                    drawCircle(
                        color = limeColor.copy(alpha = 0.85f * frac),
                        radius = (0.045f + 0.03f * frac) * vp.scale,
                        center = Offset(vp.toScreenX(wx), vp.toScreenY(wy)),
                    )
                }
            }

            // 6. Active Household Object (with soft floor shadow)
            val body = state.activeBody
            val bx = vp.toScreenX(body.x)
            val by = vp.toScreenY(body.y)
            val heightAboveFloor = (PhysicsEngine.FLOOR_Y - (body.y + body.radius)).coerceAtLeast(0f)
            val shadowScale = (1f - heightAboveFloor * 0.15f).coerceIn(0.35f, 1f)
            drawOval(
                color = Color.Black.copy(alpha = 0.34f * shadowScale),
                topLeft = Offset(bx - body.radius * vp.scale * shadowScale, floorY - 0.05f * vp.scale),
                size = Size(body.radius * 2f * vp.scale * shadowScale, 0.11f * vp.scale),
            )
            drawHouseholdObject(
                body = body,
                cx = bx,
                cy = by,
                radiusPx = body.radius * vp.scale,
            )

            // 7. Aim Power Ring around active object when dragging
            if (state.isAiming) {
                drawCircle(
                    color = goldColor.copy(alpha = 0.7f),
                    radius = (body.radius + 0.16f + state.aimPower * 0.14f) * vp.scale,
                    center = Offset(bx, by),
                    style = Stroke(width = 3.5f),
                )
            }

            // 8. Wobbly Translucent Lime Jello Man
            drawJelloCharacter(
                vp = vp,
                anim = state.jelloAnim,
                isAiming = state.isAiming,
                aimPower = state.aimPower,
                targetX = body.x,
                targetY = body.y,
            )

            // 9. Splash & Spark Particles
            for (p in state.particles) {
                val alpha = (p.lifeSec / p.maxLifeSec).coerceIn(0f, 1f)
                drawCircle(
                    color = (if (p.isGold) goldColor else limeColor).copy(alpha = alpha),
                    radius = p.radius * vp.scale,
                    center = Offset(vp.toScreenX(p.x), vp.toScreenY(p.y)),
                )
            }

            // 10. Floating Score Popups
            for (pop in state.popups) {
                drawFloatingPopup(
                    textMeasurer = textMeasurer,
                    text = pop.text,
                    subText = pop.subText,
                    x = vp.toScreenX(pop.x),
                    y = vp.toScreenY(pop.y),
                    alpha = (pop.lifeSec / pop.maxLifeSec).coerceIn(0f, 1f),
                    mainColor = if (pop.subText == "Combo Reset") alertColor else if (pop.isBonus) goldColor else limeColor,
                )
            }
        }
    }
}

private fun DrawScope.drawOutdoorSkyline(
    vp: ArenaViewport,
    window: WindowOpening,
    windX: Float,
) {
    val winLeft = vp.toScreenX(window.wallX)
    // Fill entire right side & behind window with evening dusk sky
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF132347),
                Color(0xFF284375),
                Color(0xFF4F699A),
            ),
            startY = 0f,
            endY = size.height,
        ),
        topLeft = Offset(winLeft - 4f, 0f),
        size = Size(size.width - winLeft + 4f, size.height),
    )

    // Distant city buildings visible through the window
    val sillY = vp.toScreenY(window.bottomY)
    val b1X = winLeft + 0.15f * vp.scale
    val b2X = winLeft + 0.65f * vp.scale
    drawRect(
        color = Color(0xFF1B2742),
        topLeft = Offset(b1X, sillY - 1.75f * vp.scale),
        size = Size(0.65f * vp.scale, 2.5f * vp.scale),
    )
    drawRect(
        color = Color(0xFF141E35),
        topLeft = Offset(b2X, sillY - 2.35f * vp.scale),
        size = Size(0.85f * vp.scale, 3.0f * vp.scale),
    )
    // Warm lit city apartment windows
    val litColor = Color(0xFFFFD873).copy(alpha = 0.85f)
    for (row in 0..3) {
        drawRect(
            color = litColor,
            topLeft = Offset(b1X + 0.14f * vp.scale, sillY - (1.45f - row * 0.32f) * vp.scale),
            size = Size(0.14f * vp.scale, 0.16f * vp.scale),
        )
        drawRect(
            color = litColor,
            topLeft = Offset(b2X + 0.18f * vp.scale, sillY - (2.05f - row * 0.36f) * vp.scale),
            size = Size(0.16f * vp.scale, 0.18f * vp.scale),
        )
    }

    // Wind indicator streaks when a breeze is blowing in from the window
    if (windX < -0.4f) {
        val winMidY = vp.toScreenY((window.topY + window.bottomY) * 0.5f)
        for (i in -1..1) {
            val y = winMidY + i * 0.55f * vp.scale
            drawLine(
                color = Color(0xFFBDE3FF).copy(alpha = 0.42f),
                start = Offset(winLeft + 0.7f * vp.scale, y),
                end = Offset(winLeft - 0.9f * vp.scale, y + 0.08f * vp.scale),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawLivingRoomInterior(
    vp: ArenaViewport,
    window: WindowOpening,
) {
    val wallRight = vp.toScreenX(window.wallX)
    val floorY = vp.toScreenY(PhysicsEngine.FLOOR_Y)
    val winTopY = vp.toScreenY(window.topY)
    val winBottomY = vp.toScreenY(window.bottomY)

    // Back living room plaster wall (left of window)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1D273B),
                Color(0xFF28344D),
                Color(0xFF33405C),
            ),
            startY = 0f,
            endY = floorY,
        ),
        topLeft = Offset(0f, 0f),
        size = Size(wallRight, floorY),
    )

    // Framed picture on the back living room wall
    val picX = vp.toScreenX(1.35f)
    val picY = vp.toScreenY(1.85f)
    drawRoundRect(
        color = Color(0xFF141B29),
        topLeft = Offset(picX, picY),
        size = Size(1.35f * vp.scale, 0.95f * vp.scale),
        cornerRadius = CornerRadius(6f),
    )
    drawRect(
        color = Color(0xFF3A4C70),
        topLeft = Offset(picX + 10f, picY + 10f),
        size = Size(1.35f * vp.scale - 20f, 0.95f * vp.scale - 20f),
    )

    // Cozy sofa silhouette on the far left
    val sofaRight = vp.toScreenX(1.15f)
    drawRoundRect(
        color = Color(0xFF3D3347),
        topLeft = Offset(0f, floorY - 1.15f * vp.scale),
        size = Size(sofaRight, 1.15f * vp.scale),
        cornerRadius = CornerRadius(18f),
    )
    drawRoundRect(
        color = Color(0xFF52445E),
        topLeft = Offset(0f, floorY - 0.65f * vp.scale),
        size = Size(sofaRight + 0.25f * vp.scale, 0.55f * vp.scale),
        cornerRadius = CornerRadius(14f),
    )

    // Right wall sections above and below the window opening
    drawRect(
        color = Color(0xFF232E44),
        topLeft = Offset(wallRight, 0f),
        size = Size(size.width - wallRight, winTopY),
    )
    drawRect(
        color = Color(0xFF2B3750),
        topLeft = Offset(wallRight, winBottomY),
        size = Size(size.width - wallRight, floorY - winBottomY),
    )

    // Hardwood floor extending to the bottom of the screen
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF7B4A21),
                Color(0xFF5C3515),
                Color(0xFF3B210B),
            ),
            startY = floorY,
            endY = size.height,
        ),
        topLeft = Offset(0f, floorY),
        size = Size(size.width, size.height - floorY),
    )
    // Hardwood plank seams & baseboard trim
    drawRect(
        color = Color(0xFF4A556E),
        topLeft = Offset(0f, floorY - 0.12f * vp.scale),
        size = Size(wallRight, 0.12f * vp.scale),
    )
    for (i in 1..6) {
        val seamX = vp.toScreenX(i * 1.45f)
        drawLine(
            color = Color(0xFF3A200B).copy(alpha = 0.55f),
            start = Offset(seamX, floorY),
            end = Offset(seamX - 0.35f * vp.scale, size.height),
            strokeWidth = 2.5f,
        )
    }
    // Cozy living-room rug under the action
    drawOval(
        color = Color(0xFF52627E).copy(alpha = 0.6f),
        topLeft = Offset(vp.toScreenX(1.3f), floorY + 0.08f * vp.scale),
        size = Size(4.9f * vp.scale, 0.45f * vp.scale),
    )

    // White casement window frame & sill lip
    val sillThickness = 0.22f * vp.scale
    // Top window header trim
    drawRoundRect(
        color = Color(0xFFE8EEF7),
        topLeft = Offset(wallRight - 0.12f * vp.scale, winTopY - sillThickness),
        size = Size(0.55f * vp.scale, sillThickness),
        cornerRadius = CornerRadius(6f),
    )
    // Bottom windowsill lip
    drawRoundRect(
        color = Color(0xFFF3F7FD),
        topLeft = Offset(wallRight - 0.16f * vp.scale, winBottomY),
        size = Size(0.65f * vp.scale, sillThickness),
        cornerRadius = CornerRadius(6f),
    )
    // Swung-open casement sash glass sheen at top/right edge
    drawRect(
        color = Color(0xFFD6E6FA).copy(alpha = 0.25f),
        topLeft = Offset(wallRight + 0.30f * vp.scale, winTopY),
        size = Size(0.28f * vp.scale, winBottomY - winTopY),
    )
    drawRect(
        color = Color.White.copy(alpha = 0.7f),
        topLeft = Offset(wallRight + 0.30f * vp.scale, winTopY),
        size = Size(0.28f * vp.scale, winBottomY - winTopY),
        style = Stroke(width = 3f),
    )
}

private fun DrawScope.drawJelloCharacter(
    vp: ArenaViewport,
    anim: JelloAnimState,
    isAiming: Boolean,
    aimPower: Float,
    targetX: Float,
    targetY: Float,
) {
    val baseWorldX = 1.85f + anim.kickProgress * 0.28f
    val baseWorldY = PhysicsEngine.FLOOR_Y
    val cx = vp.toScreenX(baseWorldX)
    val bottomY = vp.toScreenY(baseWorldY)

    val jelloW = 1.48f * vp.scale * anim.squashX
    val jelloH = 1.56f * vp.scale * anim.stretchY
    val bodyCenterY = bottomY - jelloH * 0.64f
    val legW = jelloW * 0.19f
    val footH = jelloH * 0.08f

    // 1. Left support leg planted firmly on the floor
    val leftLegX = cx - jelloW * 0.28f
    drawRoundRect(
        color = Color(0xFF72C911).copy(alpha = 0.92f),
        topLeft = Offset(leftLegX, bottomY - jelloH * 0.28f),
        size = Size(legW, jelloH * 0.28f),
        cornerRadius = CornerRadius(14f),
    )
    drawRoundRect(
        color = Color(0xFF83DC1A).copy(alpha = 0.95f),
        topLeft = Offset(leftLegX - legW * 0.1f, bottomY - footH),
        size = Size(legW * 1.45f, footH),
        cornerRadius = CornerRadius(12f),
    )

    val leanDeg = anim.leanRad * (180f / PI.toFloat())
    rotate(degrees = leanDeg, pivot = Offset(cx, bottomY)) {
        // 1. Left arm (back balance arm with gelatin hand)
        val leftShoulderX = cx - jelloW * 0.42f
        val leftShoulderY = bodyCenterY - jelloH * 0.02f
        val leftArmSwing = -22f + sin(anim.wobblePhase) * 6f - anim.kickProgress * 24f
        rotate(degrees = leftArmSwing, pivot = Offset(leftShoulderX, leftShoulderY)) {
            drawRoundRect(
                color = Color(0xFF7FD918).copy(alpha = 0.90f),
                topLeft = Offset(leftShoulderX - jelloW * 0.36f, leftShoulderY - jelloH * 0.06f),
                size = Size(jelloW * 0.40f, jelloH * 0.13f),
                cornerRadius = CornerRadius(16f),
            )
            drawCircle(
                color = Color(0xFF98EB2C).copy(alpha = 0.92f),
                radius = jelloW * 0.085f,
                center = Offset(leftShoulderX - jelloW * 0.36f, leftShoulderY),
            )
        }

        // 2. Right kicking leg — starts planted on the floor beside the left leg, winds up on aim, snaps out on kick
        val hipX = cx + jelloW * 0.18f
        val hipY = bottomY - jelloH * 0.24f
        val kickDeg = anim.kickAngleRad * (180f / PI.toFloat())
        val legRotDeg = when {
            anim.kickProgress > 0.01f -> (-90f + kickDeg) * anim.kickProgress
            isAiming -> 20f * aimPower
            else -> 0f
        }
        val legLen = jelloH * (0.28f + anim.kickProgress * 0.36f)
        rotate(degrees = legRotDeg, pivot = Offset(hipX, hipY)) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF8CE61E).copy(alpha = 0.92f),
                        Color(0xFFB7FF4F).copy(alpha = 0.90f),
                    )
                ),
                topLeft = Offset(hipX - legW * 0.5f, hipY - jelloH * 0.04f),
                size = Size(legW, legLen),
                cornerRadius = CornerRadius(18f),
            )
            // Gelatin foot at the end of the leg
            drawRoundRect(
                color = Color(0xFFB7FF4F).copy(alpha = 0.95f),
                topLeft = Offset(hipX - legW * 0.45f, hipY - jelloH * 0.04f + legLen - footH),
                size = Size(legW * 1.45f, footH),
                cornerRadius = CornerRadius(12f),
            )
        }

        // Translucent scalloped lime Jello-mold torso
        val topW = jelloW * 0.80f
        val botW = jelloW
        val topY = bottomY - jelloH * 1.12f
        val botY = bottomY - jelloH * 0.24f
        val wobbleSkew = sin(anim.wobblePhase) * anim.wobbleAmp * jelloW * 0.14f

        val jelloPath = Path().apply {
            moveTo(cx - topW * 0.5f + wobbleSkew, topY + jelloH * 0.12f)
            cubicTo(
                cx - topW * 0.45f + wobbleSkew, topY - jelloH * 0.04f,
                cx + topW * 0.45f + wobbleSkew, topY - jelloH * 0.04f,
                cx + topW * 0.5f + wobbleSkew, topY + jelloH * 0.12f,
            )
            lineTo(cx + botW * 0.5f, botY - jelloH * 0.10f)
            cubicTo(
                cx + botW * 0.52f, botY + jelloH * 0.05f,
                cx - botW * 0.52f, botY + jelloH * 0.05f,
                cx - botW * 0.5f, botY - jelloH * 0.10f,
            )
            close()
        }

        drawPath(
            path = jelloPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFC2FF5C).copy(alpha = 0.92f),
                    Color(0xFF84DC18).copy(alpha = 0.88f),
                    Color(0xFF549E04).copy(alpha = 0.94f),
                ),
                center = Offset(cx - jelloW * 0.12f, bodyCenterY - jelloH * 0.12f),
                radius = jelloH * 0.85f,
            ),
        )

        // Vertical gelatin mold ridges for that authentic glossy Bundt texture
        for (ridge in -2..2) {
            val rx = cx + ridge * (jelloW * 0.15f) + wobbleSkew * 0.5f
            drawLine(
                color = Color(0xFFDEFF99).copy(alpha = 0.28f),
                start = Offset(rx, topY + jelloH * 0.10f),
                end = Offset(rx + ridge * 6f, botY - jelloH * 0.08f),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
            )
        }

        // Wet gelatin specular shine
        drawOval(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset(cx - jelloW * 0.28f + wobbleSkew, topY + jelloH * 0.10f),
            size = Size(jelloW * 0.18f, jelloH * 0.12f),
        )

        // Grumpy Jello Man facial expression (tracks target slightly)
        val lookShiftX = ((targetX - baseWorldX) * 0.015f).coerceIn(0f, 0.08f) * jelloW
        val lookShiftY = ((targetY - 4.0f) * 0.01f).coerceIn(-0.04f, 0.04f) * jelloH
        val faceX = cx + jelloW * 0.08f + wobbleSkew * 0.7f + lookShiftX
        val faceY = bodyCenterY - jelloH * 0.08f + lookShiftY

        // Eyes
        val eyeR = jelloW * 0.085f
        drawCircle(color = Color(0xFFE9FFB8), radius = eyeR, center = Offset(faceX - jelloW * 0.14f, faceY))
        drawCircle(color = Color(0xFFE9FFB8), radius = eyeR, center = Offset(faceX + jelloW * 0.14f, faceY))
        drawCircle(color = Color(0xFF1A2C05), radius = eyeR * 0.48f, center = Offset(faceX - jelloW * 0.12f, faceY))
        drawCircle(color = Color(0xFF1A2C05), radius = eyeR * 0.48f, center = Offset(faceX + jelloW * 0.16f, faceY))

        // Angry furrowed V-brows
        drawLine(
            color = Color(0xFF284706),
            start = Offset(faceX - jelloW * 0.24f, faceY - jelloH * 0.09f),
            end = Offset(faceX - jelloW * 0.04f, faceY - jelloH * 0.03f),
            strokeWidth = 6f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF284706),
            start = Offset(faceX + jelloW * 0.24f, faceY - jelloH * 0.09f),
            end = Offset(faceX + jelloW * 0.04f, faceY - jelloH * 0.03f),
            strokeWidth = 6f,
            cap = StrokeCap.Round,
        )

        // Grumpy curved scowl mouth
        drawArc(
            color = Color(0xFF284706),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(faceX - jelloW * 0.14f, faceY + jelloH * 0.09f),
            size = Size(jelloW * 0.28f, jelloH * 0.11f),
            style = Stroke(width = 5.5f, cap = StrokeCap.Round),
        )

        // 2. Right arm (front arm extending toward the window with gelatin hand)
        val rightShoulderX = cx + jelloW * 0.38f + wobbleSkew * 0.4f
        val rightShoulderY = bodyCenterY - jelloH * 0.06f
        val rightArmSwing = -16f - sin(anim.wobblePhase) * 5f - anim.kickProgress * 26f +
            (if (isAiming && anim.kickProgress == 0f) 14f * aimPower else 0f)
        rotate(degrees = rightArmSwing, pivot = Offset(rightShoulderX, rightShoulderY)) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF86DF1B).copy(alpha = 0.92f),
                        Color(0xFFB5FF4C).copy(alpha = 0.92f),
                    )
                ),
                topLeft = Offset(rightShoulderX - jelloW * 0.04f, rightShoulderY - jelloH * 0.06f),
                size = Size(jelloW * 0.38f, jelloH * 0.13f),
                cornerRadius = CornerRadius(16f),
            )
            drawCircle(
                color = Color(0xFFB5FF4C).copy(alpha = 0.95f),
                radius = jelloW * 0.085f,
                center = Offset(rightShoulderX + jelloW * 0.34f, rightShoulderY),
            )
        }
    }
}

private fun DrawScope.drawFloatingPopup(
    textMeasurer: TextMeasurer,
    text: String,
    subText: String?,
    x: Float,
    y: Float,
    alpha: Float,
    mainColor: Color,
) {
    val mainStyle = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        color = mainColor.copy(alpha = alpha),
    )
    val mainResult = textMeasurer.measure(text, mainStyle)
    drawText(
        textLayoutResult = mainResult,
        topLeft = Offset(x - mainResult.size.width / 2f, y),
    )

    if (!subText.isNullOrBlank()) {
        val subStyle = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = alpha * 0.92f),
        )
        val subResult = textMeasurer.measure(subText, subStyle)
        drawText(
            textLayoutResult = subResult,
            topLeft = Offset(x - subResult.size.width / 2f, y + mainResult.size.height + 2f),
        )
    }
}
