package com.example.ui.components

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
import com.example.game.HouseholdItemType
import com.example.game.RigidBody2D
import kotlin.math.PI

/**
 * Draws any household object centered at (cx, cy) with pixel radius `r` and rotation.
 */
fun DrawScope.drawHouseholdObject(
    body: RigidBody2D,
    cx: Float,
    cy: Float,
    radiusPx: Float,
    alpha: Float = 1f,
) {
    val deg = body.rotationRad * (180f / PI.toFloat())
    rotate(degrees = deg, pivot = Offset(cx, cy)) {
        when (body.itemType) {
            HouseholdItemType.MAGNET -> drawHorseshoeMagnet(cx, cy, radiusPx, alpha)
            HouseholdItemType.TOASTER -> drawToaster(cx, cy, radiusPx, body.isToastPopped, alpha)
            HouseholdItemType.COFFEE_MUG -> drawCoffeeMug(cx, cy, radiusPx, alpha)
            HouseholdItemType.THROW_PILLOW -> drawThrowPillow(cx, cy, radiusPx, alpha)
            HouseholdItemType.CACTUS -> drawCactus(cx, cy, radiusPx, alpha)
            HouseholdItemType.RUBBER_DUCK -> drawRubberDuck(cx, cy, radiusPx, alpha)
            HouseholdItemType.ALARM_CLOCK -> drawAlarmClock(cx, cy, radiusPx, alpha)
            HouseholdItemType.KETTLEBELL -> drawKettlebell(cx, cy, radiusPx, alpha)
        }
    }
}

private fun DrawScope.drawHorseshoeMagnet(cx: Float, cy: Float, r: Float, alpha: Float) {
    val strokeW = r * 0.44f
    val arcR = r * 0.68f
    // Metallic U-shape body
    val arcPath = Path().apply {
        addArc(
            oval = androidx.compose.ui.geometry.Rect(
                left = cx - arcR,
                top = cy - arcR,
                right = cx + arcR,
                bottom = cy + arcR,
            ),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 180f,
        )
    }
    drawPath(
        path = arcPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFDCE2EA).copy(alpha = alpha),
                Color(0xFF7D899B).copy(alpha = alpha),
                Color(0xFFBFC8D6).copy(alpha = alpha),
            ),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r),
        ),
        style = Stroke(width = strokeW, cap = StrokeCap.Butt),
    )
    // Left & right legs
    val legW = strokeW
    val legH = r * 0.56f
    drawRect(
        color = Color(0xFFE04848).copy(alpha = alpha),
        topLeft = Offset(cx - arcR - legW / 2f, cy),
        size = Size(legW, legH),
    )
    drawRect(
        color = Color(0xFF3A82F6).copy(alpha = alpha),
        topLeft = Offset(cx + arcR - legW / 2f, cy),
        size = Size(legW, legH),
    )
    // Subtle magnetic field spark arcs
    drawArc(
        color = Color(0xFF9DE6FF).copy(alpha = 0.65f * alpha),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(cx - arcR * 0.7f, cy + legH * 0.4f),
        size = Size(arcR * 1.4f, r * 0.5f),
        style = Stroke(width = 2.5f),
    )
}

private fun DrawScope.drawToaster(cx: Float, cy: Float, r: Float, toastPopped: Boolean, alpha: Float) {
    // Popped toast slices behind toaster
    val toastLift = if (toastPopped) r * 0.52f else r * 0.24f
    drawRoundRect(
        color = Color(0xFFD89748).copy(alpha = alpha),
        topLeft = Offset(cx - r * 0.5f, cy - r * 0.45f - toastLift),
        size = Size(r * 0.44f, r * 0.55f),
        cornerRadius = CornerRadius(r * 0.14f),
    )
    drawRoundRect(
        color = Color(0xFFE6AC60).copy(alpha = alpha),
        topLeft = Offset(cx + r * 0.06f, cy - r * 0.45f - toastLift),
        size = Size(r * 0.44f, r * 0.55f),
        cornerRadius = CornerRadius(r * 0.14f),
    )
    // Chrome toaster housing
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFF1F5F9).copy(alpha = alpha),
                Color(0xFF94A3B8).copy(alpha = alpha),
                Color(0xFF64748B).copy(alpha = alpha),
            ),
            startY = cy - r * 0.55f,
            endY = cy + r * 0.75f,
        ),
        topLeft = Offset(cx - r * 0.85f, cy - r * 0.45f),
        size = Size(r * 1.7f, r * 1.15f),
        cornerRadius = CornerRadius(r * 0.28f),
    )
    // Specular highlight stripe
    drawRoundRect(
        color = Color.White.copy(alpha = 0.55f * alpha),
        topLeft = Offset(cx - r * 0.65f, cy - r * 0.30f),
        size = Size(r * 0.22f, r * 0.80f),
        cornerRadius = CornerRadius(r * 0.1f),
    )
    // Lever knob
    drawRoundRect(
        color = Color(0xFF1E293B).copy(alpha = alpha),
        topLeft = Offset(cx + r * 0.76f, cy - r * 0.05f),
        size = Size(r * 0.24f, r * 0.18f),
        cornerRadius = CornerRadius(r * 0.06f),
    )
}

private fun DrawScope.drawCoffeeMug(cx: Float, cy: Float, r: Float, alpha: Float) {
    // Handle
    drawCircle(
        color = Color(0xFFF1EDE4).copy(alpha = alpha),
        radius = r * 0.42f,
        center = Offset(cx + r * 0.65f, cy + r * 0.05f),
        style = Stroke(width = r * 0.22f),
    )
    // Mug body
    drawRoundRect(
        color = Color(0xFFF8F4EC).copy(alpha = alpha),
        topLeft = Offset(cx - r * 0.68f, cy - r * 0.72f),
        size = Size(r * 1.32f, r * 1.48f),
        cornerRadius = CornerRadius(r * 0.22f),
    )
    // Stripe accent
    drawRect(
        color = Color(0xFFE07A3C).copy(alpha = alpha),
        topLeft = Offset(cx - r * 0.68f, cy + r * 0.15f),
        size = Size(r * 1.32f, r * 0.22f),
    )
    // Dark coffee rim
    drawOval(
        color = Color(0xFF4B2E1E).copy(alpha = alpha),
        topLeft = Offset(cx - r * 0.56f, cy - r * 0.76f),
        size = Size(r * 1.08f, r * 0.26f),
    )
}

private fun DrawScope.drawThrowPillow(cx: Float, cy: Float, r: Float, alpha: Float) {
    val pillowColor = Color(0xFFE8734A).copy(alpha = alpha)
    val shadowColor = Color(0xFFB54A28).copy(alpha = alpha)
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(pillowColor, shadowColor),
            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
            radius = r * 1.3f,
        ),
        topLeft = Offset(cx - r * 0.88f, cy - r * 0.82f),
        size = Size(r * 1.76f, r * 1.64f),
        cornerRadius = CornerRadius(r * 0.45f),
    )
    // Tufted button center & diagonal stitch lines
    drawLine(
        color = Color(0xFFFFD5C2).copy(alpha = 0.6f * alpha),
        start = Offset(cx - r * 0.5f, cy - r * 0.45f),
        end = Offset(cx + r * 0.5f, cy + r * 0.45f),
        strokeWidth = 2.5f,
    )
    drawLine(
        color = Color(0xFFFFD5C2).copy(alpha = 0.6f * alpha),
        start = Offset(cx + r * 0.5f, cy - r * 0.45f),
        end = Offset(cx - r * 0.5f, cy + r * 0.45f),
        strokeWidth = 2.5f,
    )
    drawCircle(
        color = Color(0xFFFFE7DB).copy(alpha = alpha),
        radius = r * 0.16f,
        center = Offset(cx, cy),
    )
}

private fun DrawScope.drawCactus(cx: Float, cy: Float, r: Float, alpha: Float) {
    // Cactus trunk + side arms
    val green = Color(0xFF3E9C4B).copy(alpha = alpha)
    drawRoundRect(
        color = green,
        topLeft = Offset(cx - r * 0.28f, cy - r * 0.92f),
        size = Size(r * 0.56f, r * 1.1f),
        cornerRadius = CornerRadius(r * 0.28f),
    )
    drawRoundRect(
        color = green,
        topLeft = Offset(cx - r * 0.65f, cy - r * 0.55f),
        size = Size(r * 0.42f, r * 0.26f),
        cornerRadius = CornerRadius(r * 0.12f),
    )
    drawRoundRect(
        color = green,
        topLeft = Offset(cx - r * 0.65f, cy - r * 0.78f),
        size = Size(r * 0.22f, r * 0.42f),
        cornerRadius = CornerRadius(r * 0.11f),
    )
    // Terracotta pot
    val potPath = Path().apply {
        moveTo(cx - r * 0.55f, cy + r * 0.10f)
        lineTo(cx + r * 0.55f, cy + r * 0.10f)
        lineTo(cx + r * 0.40f, cy + r * 0.88f)
        lineTo(cx - r * 0.40f, cy + r * 0.88f)
        close()
    }
    drawPath(potPath, color = Color(0xFFC9643B).copy(alpha = alpha))
    drawRoundRect(
        color = Color(0xFFE0794E).copy(alpha = alpha),
        topLeft = Offset(cx - r * 0.62f, cy + r * 0.02f),
        size = Size(r * 1.24f, r * 0.22f),
        cornerRadius = CornerRadius(r * 0.06f),
    )
    // Flower bloom
    drawCircle(
        color = Color(0xFFFACC15).copy(alpha = alpha),
        radius = r * 0.16f,
        center = Offset(cx, cy - r * 0.92f),
    )
}

private fun DrawScope.drawRubberDuck(cx: Float, cy: Float, r: Float, alpha: Float) {
    val yellow = Color(0xFFFFD629).copy(alpha = alpha)
    // Body
    drawOval(
        color = yellow,
        topLeft = Offset(cx - r * 0.84f, cy - r * 0.15f),
        size = Size(r * 1.62f, r * 0.96f),
    )
    // Head
    drawCircle(
        color = yellow,
        radius = r * 0.48f,
        center = Offset(cx + r * 0.26f, cy - r * 0.38f),
    )
    // Orange beak
    drawOval(
        color = Color(0xFFFF7A1A).copy(alpha = alpha),
        topLeft = Offset(cx + r * 0.58f, cy - r * 0.42f),
        size = Size(r * 0.42f, r * 0.22f),
    )
    // Wing & eye
    drawOval(
        color = Color(0xFFE5B400).copy(alpha = alpha),
        topLeft = Offset(cx - r * 0.42f, cy + r * 0.05f),
        size = Size(r * 0.72f, r * 0.45f),
    )
    drawCircle(
        color = Color(0xFF1A1A1A).copy(alpha = alpha),
        radius = r * 0.09f,
        center = Offset(cx + r * 0.44f, cy - r * 0.48f),
    )
}

private fun DrawScope.drawAlarmClock(cx: Float, cy: Float, r: Float, alpha: Float) {
    // Brass twin bells
    drawCircle(
        color = Color(0xFFF2B938).copy(alpha = alpha),
        radius = r * 0.26f,
        center = Offset(cx - r * 0.52f, cy - r * 0.65f),
    )
    drawCircle(
        color = Color(0xFFF2B938).copy(alpha = alpha),
        radius = r * 0.26f,
        center = Offset(cx + r * 0.52f, cy - r * 0.65f),
    )
    // Clock housing
    drawCircle(
        color = Color(0xFF2CB5AC).copy(alpha = alpha),
        radius = r * 0.75f,
        center = Offset(cx, cy + r * 0.06f),
    )
    // Face
    drawCircle(
        color = Color(0xFFFFFBF0).copy(alpha = alpha),
        radius = r * 0.56f,
        center = Offset(cx, cy + r * 0.06f),
    )
    // Hands
    drawLine(
        color = Color(0xFF1E293B).copy(alpha = alpha),
        start = Offset(cx, cy + r * 0.06f),
        end = Offset(cx, cy - r * 0.34f),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color(0xFFE04848).copy(alpha = alpha),
        start = Offset(cx, cy + r * 0.06f),
        end = Offset(cx + r * 0.32f, cy + r * 0.18f),
        strokeWidth = 3f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawKettlebell(cx: Float, cy: Float, r: Float, alpha: Float) {
    // Thick iron handle
    drawArc(
        color = Color(0xFF475569).copy(alpha = alpha),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.52f, cy - r * 0.92f),
        size = Size(r * 1.04f, r * 0.82f),
        style = Stroke(width = r * 0.22f, cap = StrokeCap.Round),
    )
    // Heavy cast ball
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF64748B).copy(alpha = alpha),
                Color(0xFF1E293B).copy(alpha = alpha),
            ),
            center = Offset(cx - r * 0.22f, cy - r * 0.1f),
            radius = r * 0.95f,
        ),
        radius = r * 0.74f,
        center = Offset(cx, cy + r * 0.16f),
    )
    // Gold weight ring emblem
    drawCircle(
        color = Color(0xFFFACC15).copy(alpha = 0.85f * alpha),
        radius = r * 0.26f,
        center = Offset(cx, cy + r * 0.16f),
        style = Stroke(width = 3f),
    )
}
