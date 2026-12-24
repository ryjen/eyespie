package com.micrantha.eyespie.presentation.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared brand artwork drawn with Compose Canvas so it stays crisp at any size.
 *
 * Colors come from the canonical Micrantha Lens palette. This file must not grow
 * an independent app palette: the SVG/store icon and Compose mark are two renderings
 * of the same product identity.
 */

/**
 * Compact Compose rendering of the Micrantha Lens mark: five flower petals around
 * a camera-lens centre. Used in application chrome where loading the store raster
 * would be unnecessary.
 */
@Composable
fun EyespieLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = EyespieBrandColors.Ink,
) {
    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f

        drawCircle(
            color = EyespieBrandColors.Field.copy(alpha = 0.72f),
            radius = radius * 0.94f,
            center = center,
        )

        repeat(5) { index ->
            rotate(index * 72f, pivot = center) {
                val petalCenter = Offset(center.x, center.y - radius * 0.46f)
                drawOval(
                    color = EyespieBrandColors.Petal,
                    topLeft = Offset(
                        petalCenter.x - radius * 0.24f,
                        petalCenter.y - radius * 0.34f,
                    ),
                    size = Size(radius * 0.48f, radius * 0.68f),
                )
                drawOval(
                    color = EyespieBrandColors.PetalInner,
                    topLeft = Offset(
                        petalCenter.x - radius * 0.13f,
                        petalCenter.y - radius * 0.20f,
                    ),
                    size = Size(radius * 0.26f, radius * 0.40f),
                )
            }
        }

        drawCircle(
            color = EyespieBrandColors.Throat,
            radius = radius * 0.34f,
            center = center,
        )
        drawCircle(
            color = EyespieBrandColors.Iris,
            radius = radius * 0.25f,
            center = center,
        )
        drawCircle(
            color = tint,
            radius = radius * 0.15f,
            center = center,
        )
        drawCircle(
            color = EyespieBrandColors.White.copy(alpha = 0.72f),
            radius = radius * 0.045f,
            center = Offset(center.x - radius * 0.055f, center.y - radius * 0.055f),
        )
    }
}

/**
 * Onboarding illustration for [scene]. Each scene gets a small field-guide picture
 * using the canonical Micrantha palette and semantic success color.
 */
enum class BrandScene { Local, Create, Share, Join }

@Composable
fun OnboardingIllustration(
    scene: BrandScene,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
) {
    Canvas(modifier = modifier.size(width = 240.dp, height = height).clip(RoundedCornerShape(22.dp))) {
        val w = size.width
        val h = size.height
        when (scene) {
            BrandScene.Local -> drawLocalScene(w, h)
            BrandScene.Create -> drawCreateScene(w, h)
            BrandScene.Share -> drawShareScene(w, h)
            BrandScene.Join -> drawJoinScene(w, h)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLocalScene(w: Float, h: Float) {
    val horizon = h * 0.68f
    drawRect(EyespieBrandColors.PetalInner.copy(alpha = 0.16f), Offset(0f, 0f), Size(w, horizon))
    drawRect(Success.copy(alpha = 0.18f), Offset(0f, horizon), Size(w, h - horizon))

    val mountains = Path().apply {
        moveTo(w * 0.10f, horizon)
        lineTo(w * 0.30f, horizon - h * 0.26f)
        lineTo(w * 0.50f, horizon)
        moveTo(w * 0.42f, horizon)
        lineTo(w * 0.66f, horizon - h * 0.36f)
        lineTo(w * 0.90f, horizon)
    }
    drawPath(mountains, EyespieBrandColors.Ink.copy(alpha = 0.55f))
    drawCircle(
        EyespieBrandColors.Iris,
        radius = h * 0.09f,
        center = Offset(w * 0.80f, horizon * 0.45f),
    )

    drawMarker(Offset(w * 0.48f, h * 0.59f), h * 0.11f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMarker(center: Offset, radius: Float) {
    val ink = EyespieBrandColors.Ink
    drawPath(
        Path().apply {
            moveTo(center.x - radius * 0.87f, center.y + radius * 0.48f)
            lineTo(center.x + radius * 0.87f, center.y + radius * 0.48f)
            lineTo(center.x, center.y + radius * 1.95f)
            close()
        },
        ink,
    )
    drawCircle(ink, radius, center)
    drawCircle(EyespieBrandColors.Field, radius * 0.46f, center)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCreateScene(w: Float, h: Float) {
    drawRect(EyespieBrandColors.Petal.copy(alpha = 0.20f), Offset(0f, 0f), Size(w, h))

    val center = Offset(w * 0.5f, h * 0.55f)
    val lensRadius = h * 0.20f
    drawCircle(EyespieBrandColors.Throat, lensRadius * 1.25f, center)
    drawCircle(EyespieBrandColors.Iris, lensRadius, center)
    drawCircle(EyespieBrandColors.Pupil, lensRadius * 0.58f, center)
    drawCircle(
        EyespieBrandColors.White.copy(alpha = 0.75f),
        lensRadius * 0.13f,
        Offset(center.x - lensRadius * 0.20f, center.y - lensRadius * 0.20f),
    )

    drawMarker(Offset(w * 0.76f, h * 0.26f), h * 0.09f)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawShareScene(w: Float, h: Float) {
    drawRect(EyespieBrandColors.PetalInner.copy(alpha = 0.14f), Offset(0f, 0f), Size(w, h))
    val documentWidth = w * 0.24f
    val documentX = w * 0.16f
    val documentY = h * 0.32f
    drawRect(EyespieBrandColors.Ink, Offset(documentX, documentY), Size(documentWidth, h * 0.30f))
    drawLine(
        EyespieBrandColors.White.copy(alpha = 0.72f),
        Offset(documentX + documentWidth * 0.2f, documentY + h * 0.07f),
        Offset(documentX + documentWidth * 0.8f, documentY + h * 0.07f),
        strokeWidth = w * 0.012f,
    )
    drawLine(
        EyespieBrandColors.White.copy(alpha = 0.72f),
        Offset(documentX + documentWidth * 0.2f, documentY + h * 0.14f),
        Offset(documentX + documentWidth * 0.8f, documentY + h * 0.14f),
        strokeWidth = w * 0.012f,
    )

    val phoneX = w * 0.70f
    // Keep a clear run and margin between the file and the receiving device.
    drawArrow(
        Offset(documentX + documentWidth + w * 0.035f, documentY + h * 0.15f),
        Offset(phoneX - w * 0.035f, documentY + h * 0.15f),
        Success,
        w * 0.014f,
    )
    drawHandoffPhone(phoneX, h * 0.24f, w * 0.20f, h * 0.46f, Success)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawJoinScene(w: Float, h: Float) {
    drawLocalScene(w, h)
    val lens = Offset(w * 0.48f, h * 0.63f)
    val radius = h * 0.25f
    val stroke = h * 0.042f
    drawLine(
        EyespieBrandColors.Pupil,
        lens + Offset(radius * 0.8f, radius * 0.6f),
        lens + Offset(radius * 1.6f, radius * 1.16f),
        strokeWidth = stroke * 1.65f,
        cap = StrokeCap.Round,
    )
    drawCircle(EyespieBrandColors.Field, radius, lens, style = Stroke(stroke * 1.7f))
    drawCircle(EyespieBrandColors.Pupil, radius, lens, style = Stroke(stroke))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHandoffPhone(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    accent: Color,
) {
    drawRoundRect(
        EyespieBrandColors.Pupil,
        topLeft = Offset(x, y),
        size = Size(width, height),
        cornerRadius = CornerRadius(width * 0.12f),
    )
    drawRoundRect(
        EyespieBrandColors.Field,
        topLeft = Offset(x + width * 0.10f, y + height * 0.12f),
        size = Size(width * 0.80f, height * 0.73f),
        cornerRadius = CornerRadius(width * 0.05f),
    )
    drawCircle(
        accent,
        radius = width * 0.11f,
        center = Offset(x + width * 0.50f, y + height * 0.49f),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArrow(
    from: Offset,
    to: Offset,
    color: Color,
    width: Float,
) {
    drawLine(color, from, to, strokeWidth = width, cap = StrokeCap.Round)
    val angle = kotlin.math.atan2(to.y - from.y, to.x - from.x)
    val len = minOf(width * 4f, (to - from).getDistance() * 0.32f)
    val left = angle + PI.toFloat() * 0.80f
    val right = angle - PI.toFloat() * 0.80f
    drawLine(
        color,
        to,
        Offset(to.x + len * cos(left), to.y + len * sin(left)),
        strokeWidth = width,
        cap = StrokeCap.Round,
    )
    drawLine(
        color,
        to,
        Offset(to.x + len * cos(right), to.y + len * sin(right)),
        strokeWidth = width,
        cap = StrokeCap.Round,
    )
}
