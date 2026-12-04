package com.example.feature.editor

import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.os.Build
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.core.design.TechChip
import com.example.core.model.ClipBlendMode
import com.example.core.model.ColorGradingSpec
import com.example.core.model.EditorFontFamily
import com.example.core.model.FilterPreset
import com.example.core.model.MaskSpec
import com.example.core.model.MediaKind
import com.example.core.model.ShapeMaskType
import com.example.core.model.StickerAnimation
import com.example.core.model.StickerClipStyle
import com.example.core.model.StickerKind
import com.example.core.model.TextAlignOption
import com.example.core.model.TextAnimationType
import com.example.core.model.TextClipStyle
import com.example.core.model.TimelineClip
import com.example.core.model.TransitionType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun buildColorMatrix(grading: ColorGradingSpec): ColorMatrix {
    if (grading.showBeforeOriginal) return ColorMatrix()

    val result = ColorMatrix()

    // 1. Preset / LUT base tone
    val presetMatrix = when (grading.preset) {
        FilterPreset.ORIGINAL -> ColorMatrix()
        FilterPreset.CINEMATIC -> ColorMatrix(
            floatArrayOf(
                1.08f, 0.02f, -0.02f, 0f, -6f,
                0.0f, 1.03f, 0.02f, 0f, -2f,
                -0.02f, 0.04f, 1.10f, 0f, 4f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FilterPreset.VINTAGE -> ColorMatrix(
            floatArrayOf(
                1.06f, 0.14f, 0.04f, 0f, 12f,
                0.04f, 0.98f, 0.04f, 0f, 8f,
                0.02f, 0.08f, 0.80f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FilterPreset.BLACK_AND_WHITE -> ColorMatrix().apply { setToSaturation(0f) }
        FilterPreset.FILM_LOOK -> ColorMatrix(
            floatArrayOf(
                1.10f, 0.04f, 0f, 0f, 6f,
                0f, 1.02f, 0.03f, 0f, 4f,
                0.02f, 0.02f, 0.94f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FilterPreset.WARM -> ColorMatrix(
            floatArrayOf(
                1.14f, 0f, 0f, 0f, 14f,
                0f, 1.02f, 0f, 0f, 4f,
                0f, 0f, 0.88f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FilterPreset.COOL -> ColorMatrix(
            floatArrayOf(
                0.90f, 0f, 0f, 0f, -6f,
                0f, 1.00f, 0f, 0f, 2f,
                0f, 0f, 1.16f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FilterPreset.CYBER_NEON -> ColorMatrix(
            floatArrayOf(
                1.12f, 0f, 0.14f, 0f, -8f,
                0f, 1.06f, 0.08f, 0f, 0f,
                0.10f, 0.06f, 1.24f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        FilterPreset.CUSTOM_LUT -> ColorMatrix(
            floatArrayOf(
                grading.lutGainR, 0f, 0f, 0f, grading.lutOffsetR * 255f,
                0f, grading.lutGainG, 0f, 0f, grading.lutOffsetG * 255f,
                0f, 0f, grading.lutGainB, 0f, grading.lutOffsetB * 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    result.timesAssign(presetMatrix)

    // 2. Saturation
    if (grading.saturation != 1f) {
        val sat = ColorMatrix().apply { setToSaturation(grading.saturation.coerceIn(0f, 2f)) }
        result.timesAssign(sat)
    }

    // 3. Hue shift (luminance-preserving RGB hue rotation)
    if (abs(grading.hslHueShift) > 0.5f) {
        val rad = grading.hslHueShift * (PI.toFloat() / 180f)
        val c = cos(rad)
        val s = sin(rad)
        val hue = ColorMatrix(
            floatArrayOf(
                0.213f + 0.787f * c - 0.213f * s, 0.715f - 0.715f * c - 0.715f * s, 0.072f - 0.072f * c + 0.928f * s, 0f, 0f,
                0.213f - 0.213f * c + 0.143f * s, 0.715f + 0.285f * c + 0.140f * s, 0.072f - 0.072f * c - 0.283f * s, 0f, 0f,
                0.213f - 0.213f * c - 0.787f * s, 0.715f - 0.715f * c + 0.715f * s, 0.072f + 0.928f * c + 0.072f * s, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.timesAssign(hue)
    }

    // 4. Contrast, Exposure, Highlights/Shadows/Whites/Blacks, Clarity, Temperature & Tint
    val c = (grading.contrast + grading.clarity * 0.22f).coerceIn(0.4f, 2.2f)
    val t = 128f * (1f - c)
    val expOffset = grading.exposure * 58f + grading.whites * 22f + grading.highlights * 14f
    val shadowLift = grading.shadows * 22f + grading.blacks * 18f
    val totalOffset = t + expOffset + shadowLift
    val tempShift = grading.temperature * 26f
    val tintShift = grading.tint * 22f

    val toneMatrix = ColorMatrix(
        floatArrayOf(
            c, 0f, 0f, 0f, totalOffset + tempShift + grading.highlightWheelTint * 14f,
            0f, c, 0f, 0f, totalOffset - tintShift,
            0f, 0f, c, 0f, totalOffset - tempShift + grading.shadowWheelTint * 16f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    result.timesAssign(toneMatrix)
    return result
}

private class ClipMaskAndCropShape(
    private val cropLeft: Float,
    private val cropTop: Float,
    private val cropRight: Float,
    private val cropBottom: Float,
    private val mask: MaskSpec,
    private val wipeFraction: Float = 1f,
    private val circleRevealFraction: Float = 1f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val l = (cropLeft.coerceIn(0f, 0.9f) * size.width)
        val t = (cropTop.coerceIn(0f, 0.9f) * size.height)
        val rawR = (cropRight.coerceIn(cropLeft + 0.1f, 1f) * size.width)
        val r = l + ((rawR - l) * wipeFraction.coerceIn(0.02f, 1f))
        val b = (cropBottom.coerceIn(cropTop + 0.1f, 1f) * size.height)
        val rect = Rect(l, t, r, b)

        if (circleRevealFraction < 0.99f) {
            val radius = (min(rect.width, rect.height) * 0.72f) * circleRevealFraction.coerceIn(0.05f, 1f)
            val path = Path().apply {
                addOval(Rect(rect.center.x - radius, rect.center.y - radius, rect.center.x + radius, rect.center.y + radius))
            }
            return Outline.Generic(path)
        }

        val scaledW = rect.width * mask.scale.coerceIn(0.3f, 1.15f)
        val scaledH = rect.height * mask.scale.coerceIn(0.3f, 1.15f)
        val cx = rect.center.x
        val cy = rect.center.y
        val mRect = Rect(cx - scaledW / 2f, cy - scaledH / 2f, cx + scaledW / 2f, cy + scaledH / 2f)

        return when (mask.type) {
            ShapeMaskType.NONE -> Outline.Rectangle(rect)
            ShapeMaskType.CIRCLE -> {
                val radius = min(mRect.width, mRect.height) / 2f
                Outline.Generic(Path().apply {
                    addOval(Rect(cx - radius, cy - radius, cx + radius, cy + radius))
                })
            }
            ShapeMaskType.OVAL -> Outline.Generic(Path().apply { addOval(mRect) })
            ShapeMaskType.ROUNDED_RECT -> Outline.Rounded(
                RoundRect(mRect, CornerRadius(min(mRect.width, mRect.height) * 0.16f))
            )
            ShapeMaskType.DIAMOND -> Outline.Generic(Path().apply {
                moveTo(cx, mRect.top)
                lineTo(mRect.right, cy)
                lineTo(cx, mRect.bottom)
                lineTo(mRect.left, cy)
                close()
            })
            ShapeMaskType.STAR -> Outline.Generic(buildStarPath(cx, cy, min(mRect.width, mRect.height) / 2f))
        }
    }
}

private fun buildStarPath(cx: Float, cy: Float, outerR: Float): Path {
    val innerR = outerR * 0.45f
    return Path().apply {
        for (i in 0 until 10) {
            val angle = -PI / 2.0 + i * (PI / 5.0)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private data class TransitionVisualState(
    val alpha: Float = 1f,
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val scale: Float = 1f,
    val rotationZ: Float = 0f,
    val rotationY: Float = 0f,
    val blurPx: Float = 0f,
    val lightLeakAlpha: Float = 0f,
    val wipeFraction: Float = 1f,
    val circleFraction: Float = 1f
)

private fun evaluateTransitionVisuals(
    clip: TimelineClip,
    playheadMs: Long,
    widthPx: Float,
    heightPx: Float
): TransitionVisualState {
    val spec = clip.transitionIn
    if (spec.type == TransitionType.NONE || spec.durationMs <= 0L) return TransitionVisualState()
    val elapsed = playheadMs - clip.timelineStartMs
    if (elapsed < 0L || elapsed >= spec.durationMs) return TransitionVisualState()

    val t = (elapsed.toFloat() / spec.durationMs.toFloat()).coerceIn(0f, 1f)
    val eased = 1f - (1f - t) * (1f - t)
    val inv = 1f - eased

    return when (spec.type) {
        TransitionType.NONE -> TransitionVisualState()
        TransitionType.FADE, TransitionType.DISSOLVE, TransitionType.CROSSFADE ->
            TransitionVisualState(alpha = eased)
        TransitionType.SLIDE_LEFT ->
            TransitionVisualState(translationX = widthPx * inv, alpha = 0.3f + 0.7f * eased)
        TransitionType.SLIDE_RIGHT ->
            TransitionVisualState(translationX = -widthPx * inv, alpha = 0.3f + 0.7f * eased)
        TransitionType.PUSH_UP ->
            TransitionVisualState(translationY = heightPx * inv, alpha = 0.3f + 0.7f * eased)
        TransitionType.ZOOM_IN ->
            TransitionVisualState(scale = 0.55f + 0.45f * eased, alpha = eased)
        TransitionType.SPIN ->
            TransitionVisualState(rotationZ = -180f * inv, scale = 0.65f + 0.35f * eased, alpha = eased)
        TransitionType.BLUR ->
            TransitionVisualState(blurPx = 28f * inv, alpha = 0.4f + 0.6f * eased)
        TransitionType.GLITCH -> {
            val jitter = if (((elapsed / 45L) % 2L) == 0L) 18f * inv else -18f * inv
            TransitionVisualState(translationX = jitter, scale = 1f + 0.08f * inv, alpha = 0.7f + 0.3f * eased)
        }
        TransitionType.LIGHT_LEAK ->
            TransitionVisualState(lightLeakAlpha = 0.75f * sin(t * PI).toFloat(), alpha = 0.5f + 0.5f * eased)
        TransitionType.WIPE_LEFT ->
            TransitionVisualState(wipeFraction = eased)
        TransitionType.MASK_CIRCLE ->
            TransitionVisualState(circleFraction = eased)
        TransitionType.FLIP_3D ->
            TransitionVisualState(rotationY = 90f * inv, alpha = 0.35f + 0.65f * eased)
    }
}

private fun ClipBlendMode.toComposeBlendMode(): BlendMode = when (this) {
    ClipBlendMode.NORMAL -> BlendMode.SrcOver
    ClipBlendMode.MULTIPLY -> BlendMode.Multiply
    ClipBlendMode.SCREEN -> BlendMode.Screen
    ClipBlendMode.OVERLAY -> BlendMode.Overlay
    ClipBlendMode.DARKEN -> BlendMode.Darken
    ClipBlendMode.LIGHTEN -> BlendMode.Lighten
    ClipBlendMode.PLUS -> BlendMode.Plus
}

@Composable
fun MultiLayerPreviewStage(
    uiState: VideoEditorUiState,
    onAttachTextureView: (TextureView) -> Unit,
    onDetachTextureView: (TextureView) -> Unit,
    modifier: Modifier = Modifier
) {
    val timeline = uiState.timeline ?: return
    val ratio = timeline.aspectRatio.widthRatio.toFloat() / timeline.aspectRatio.heightRatio.toFloat()
    val baseClip = uiState.activeVisualClip
    val overlayClips = uiState.activeOverlayClips
    val stickerClips = uiState.activeStickerClips
    val textClips = uiState.activeTextClips

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val hasAnyVisual = baseClip != null || overlayClips.isNotEmpty() || stickerClips.isNotEmpty() || textClips.isNotEmpty()

        if (!hasAnyVisual) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = if (timeline.totalDurationMs == 0L) {
                        "Tap Media, Text, or Stickers below to begin"
                    } else {
                        "No visible layer at playhead"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // 1. Base visual layer
            if (baseClip != null) {
                RenderVisualLayer(
                    clip = baseClip,
                    playheadMs = uiState.playheadMs,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isFitPreview = uiState.isFitPreview,
                    isBaseVideoSurface = baseClip.mediaKind == MediaKind.VIDEO,
                    thumbnail = uiState.thumbnails[baseClip.id],
                    onAttachTextureView = onAttachTextureView,
                    onDetachTextureView = onDetachTextureView
                )
            }

            // 2. Overlay / PIP layers
            overlayClips.forEach { overlay ->
                RenderVisualLayer(
                    clip = overlay,
                    playheadMs = uiState.playheadMs,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    isFitPreview = uiState.isFitPreview,
                    isBaseVideoSurface = false,
                    thumbnail = uiState.thumbnails[overlay.id],
                    onAttachTextureView = onAttachTextureView,
                    onDetachTextureView = onDetachTextureView
                )
            }

            // 3. Sticker & Shape layers
            stickerClips.forEach { stickerClip ->
                RenderStickerLayer(
                    clip = stickerClip,
                    playheadMs = uiState.playheadMs,
                    widthPx = widthPx,
                    heightPx = heightPx
                )
            }

            // 4. Text & Caption layers
            textClips.forEach { textClip ->
                RenderTextLayer(
                    clip = textClip,
                    playheadMs = uiState.playheadMs,
                    widthPx = widthPx,
                    heightPx = heightPx
                )
            }

            // Status badges for active base clip
            if (baseClip != null) {
                val badges = buildList {
                    if (baseClip.isFreezeFrame) add("FREEZE")
                    if (baseClip.isReversed) add("REV")
                    if (abs(baseClip.effectiveSpeed - 1f) >= 0.05f) {
                        add("${String.format("%.1f", baseClip.effectiveSpeed)}x")
                    }
                    if (!baseClip.colorGrading.isDefault && !baseClip.colorGrading.showBeforeOriginal) {
                        add(baseClip.colorGrading.lutName ?: baseClip.colorGrading.preset.label)
                    }
                    if (baseClip.colorGrading.showBeforeOriginal) add("BEFORE")
                }
                if (badges.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        TechChip(label = badges.joinToString(" • "))
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderVisualLayer(
    clip: TimelineClip,
    playheadMs: Long,
    widthPx: Float,
    heightPx: Float,
    isFitPreview: Boolean,
    isBaseVideoSurface: Boolean,
    thumbnail: Bitmap?,
    onAttachTextureView: (TextureView) -> Unit,
    onDetachTextureView: (TextureView) -> Unit
) {
    val eval = clip.evaluateTransformAt(playheadMs)
    val trans = evaluateTransitionVisuals(clip, playheadMs, widthPx, heightPx)
    val colorMatrix = buildColorMatrix(clip.colorGrading)

    val layerModifier = Modifier
        .fillMaxSize()
        .clip(
            ClipMaskAndCropShape(
                cropLeft = clip.cropLeft,
                cropTop = clip.cropTop,
                cropRight = clip.cropRight,
                cropBottom = clip.cropBottom,
                mask = clip.mask,
                wipeFraction = trans.wipeFraction,
                circleRevealFraction = trans.circleFraction
            )
        )
        .then(
            if (clip.blendMode != ClipBlendMode.NORMAL) {
                Modifier.drawWithContent {
                    val paint = Paint().apply { blendMode = clip.blendMode.toComposeBlendMode() }
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(size.toRect(), paint)
                        drawContent()
                        canvas.restore()
                    }
                }
            } else {
                Modifier
            }
        )
        .graphicsLayer {
            compositingStrategy = if (clip.blendMode != ClipBlendMode.NORMAL) {
                CompositingStrategy.Offscreen
            } else {
                CompositingStrategy.Auto
            }
            alpha = (eval.opacity * trans.alpha).coerceIn(0f, 1f)
            rotationZ = eval.rotationDegrees + trans.rotationZ
            rotationY = trans.rotationY
            scaleX = eval.scale * trans.scale * (if (clip.flipHorizontal) -1f else 1f)
            scaleY = eval.scale * trans.scale * (if (clip.flipVertical) -1f else 1f)
            translationX = (eval.offsetX * widthPx) + trans.translationX
            translationY = (eval.offsetY * heightPx) + trans.translationY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val cfEffect = if (!clip.colorGrading.isDefault && !clip.colorGrading.showBeforeOriginal) {
                    AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(colorMatrix.values))
                } else {
                    null
                }
                val blurEffect = if (trans.blurPx > 0.5f) {
                    AndroidRenderEffect.createBlurEffect(trans.blurPx, trans.blurPx, android.graphics.Shader.TileMode.CLAMP)
                } else {
                    null
                }
                renderEffect = when {
                    cfEffect != null && blurEffect != null ->
                        AndroidRenderEffect.createChainEffect(cfEffect, blurEffect).asComposeRenderEffect()
                    cfEffect != null -> cfEffect.asComposeRenderEffect()
                    blurEffect != null -> blurEffect.asComposeRenderEffect()
                    else -> null
                }
            }
        }

    Box(modifier = layerModifier) {
        when {
            isBaseVideoSurface -> {
                AndroidView(
                    factory = { ctx -> TextureView(ctx).also { onAttachTextureView(it) } },
                    onRelease = { tv -> onDetachTextureView(tv) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            clip.mediaKind == MediaKind.VIDEO && thumbnail != null -> {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = clip.displayName,
                    contentScale = if (isFitPreview) ContentScale.Fit else ContentScale.Crop,
                    colorFilter = if (!clip.colorGrading.showBeforeOriginal) ColorFilter.colorMatrix(colorMatrix) else null,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                AsyncImage(
                    model = clip.mediaUri,
                    contentDescription = clip.displayName,
                    contentScale = if (isFitPreview) ContentScale.Fit else ContentScale.Crop,
                    colorFilter = if (!clip.colorGrading.showBeforeOriginal) ColorFilter.colorMatrix(colorMatrix) else null,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Vignette, Film Grain, and Light Leak transition overlays
        val grading = clip.colorGrading
        if ((!grading.showBeforeOriginal && (grading.vignette > 0.02f || grading.grain > 0.02f)) || trans.lightLeakAlpha > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (!grading.showBeforeOriginal && grading.vignette > 0.02f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = grading.vignette * 0.85f)),
                            center = center,
                            radius = size.maxDimension * 0.72f
                        )
                    )
                }
                if (!grading.showBeforeOriginal && grading.grain > 0.02f) {
                    val step = 18
                    val seed = ((playheadMs / 40L) % 97L).toInt()
                    val dotAlpha = (grading.grain * 0.25f).coerceIn(0f, 0.28f)
                    for (x in 0 until size.width.toInt() step step) {
                        for (y in 0 until size.height.toInt() step step) {
                            if (((x * 31 + y * 17 + seed) % 7) == 0) {
                                drawCircle(
                                    color = Color.White.copy(alpha = dotAlpha),
                                    radius = 1.4f,
                                    center = Offset(x.toFloat(), y.toFloat())
                                )
                            }
                        }
                    }
                }
                if (trans.lightLeakAlpha > 0.02f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF8A3D).copy(alpha = trans.lightLeakAlpha),
                                Color(0xFFFF3B82).copy(alpha = trans.lightLeakAlpha * 0.5f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.2f, size.height * 0.2f),
                            radius = size.maxDimension * 0.85f
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun RenderStickerLayer(
    clip: TimelineClip,
    playheadMs: Long,
    widthPx: Float,
    heightPx: Float
) {
    val style = clip.stickerStyle ?: StickerClipStyle()
    val eval = clip.evaluateTransformAt(playheadMs)
    val localMs = (playheadMs - clip.timelineStartMs).coerceAtLeast(0L)
    val phase = (localMs % 1600L) / 1600f

    val animScale = when (style.animation) {
        StickerAnimation.PULSE -> 1f + 0.12f * sin(phase * 2f * PI).toFloat()
        StickerAnimation.BOUNCE -> 1f + 0.08f * abs(sin(phase * 2f * PI)).toFloat()
        else -> 1f
    }
    val animRotation = if (style.animation == StickerAnimation.SPIN) phase * 360f else 0f
    val animFloatY = if (style.animation == StickerAnimation.FLOAT) sin(phase * 2f * PI).toFloat() * 14f else 0f
    val animBounceY = if (style.animation == StickerAnimation.BOUNCE) -abs(sin(phase * 2f * PI)).toFloat() * 18f else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = eval.opacity
                scaleX = eval.scale * animScale
                scaleY = eval.scale * animScale
                rotationZ = eval.rotationDegrees + animRotation
                translationX = eval.offsetX * widthPx
                translationY = (eval.offsetY * heightPx) + animFloatY + animBounceY
            },
        contentAlignment = Alignment.Center
    ) {
        val tint = Color(style.tintArgb.toInt())
        when (style.kind) {
            StickerKind.EMOJI -> {
                Text(text = style.glyph, fontSize = 52.sp)
            }
            StickerKind.SHAPE_CIRCLE -> Canvas(Modifier.size(84.dp)) {
                drawCircle(color = tint.copy(alpha = 0.28f))
                drawCircle(color = tint, style = Stroke(width = 6f))
            }
            StickerKind.SHAPE_RECT -> Canvas(Modifier.size(96.dp, 68.dp)) {
                drawRoundRect(
                    color = tint.copy(alpha = 0.22f),
                    cornerRadius = CornerRadius(18f, 18f)
                )
                drawRoundRect(
                    color = tint,
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(width = 6f)
                )
            }
            StickerKind.SHAPE_STAR -> Canvas(Modifier.size(88.dp)) {
                val path = buildStarPath(size.width / 2f, size.height / 2f, size.minDimension / 2f)
                drawPath(path, color = tint.copy(alpha = 0.35f))
                drawPath(path, color = tint, style = Stroke(width = 5f))
            }
            StickerKind.SHAPE_ARROW -> Canvas(Modifier.size(96.dp, 54.dp)) {
                val yMid = size.height / 2f
                drawLine(tint, Offset(12f, yMid), Offset(size.width - 14f, yMid), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(size.width - 34f, yMid - 18f), Offset(size.width - 12f, yMid), strokeWidth = 10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(size.width - 34f, yMid + 18f), Offset(size.width - 12f, yMid), strokeWidth = 10f, cap = StrokeCap.Round)
            }
            StickerKind.SHAPE_BADGE -> {
                Box(
                    modifier = Modifier
                        .background(tint.copy(alpha = 0.25f), RoundedCornerShape(50))
                        .border(2.dp, tint, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = style.glyph.ifBlank { "PRO" },
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun RenderTextLayer(
    clip: TimelineClip,
    playheadMs: Long,
    widthPx: Float,
    heightPx: Float
) {
    val style = clip.textStyle ?: TextClipStyle(text = clip.displayName)
    val eval = clip.evaluateTransformAt(playheadMs)
    val progress = ((playheadMs - clip.timelineStartMs).toFloat() / clip.durationMs.coerceAtLeast(1L).toFloat())
        .coerceIn(0f, 1f)

    val animAlpha = if (style.animation == TextAnimationType.FADE) {
        when {
            progress < 0.2f -> (progress / 0.2f)
            progress > 0.8f -> ((1f - progress) / 0.2f)
            else -> 1f
        }.coerceIn(0f, 1f)
    } else 1f

    val animScale = if (style.animation == TextAnimationType.ZOOM_POP && progress < 0.25f) {
        0.7f + 0.3f * (progress / 0.25f)
    } else 1f

    val animSlideY = if (style.animation == TextAnimationType.SLIDE_UP && progress < 0.25f) {
        (1f - progress / 0.25f) * 32f
    } else 0f

    val displayedRaw = when (style.animation) {
        TextAnimationType.TYPEWRITER -> {
            val count = (style.text.length * (progress * 1.3f).coerceIn(0.05f, 1f)).toInt()
            style.text.take(count.coerceIn(1, style.text.length.coerceAtLeast(1)))
        }
        TextAnimationType.WORD_BY_WORD -> {
            val words = style.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) style.text
            else {
                val idx = (words.size * progress).toInt().coerceIn(0, words.lastIndex)
                words[idx]
            }
        }
        else -> style.text
    }

    val fontFamily = when (style.fontFamily) {
        EditorFontFamily.SPACE_GROTESK -> FontFamily(Font(R.font.space_grotesk))
        EditorFontFamily.PLUS_JAKARTA -> FontFamily(Font(R.font.plus_jakarta_sans))
        EditorFontFamily.JETBRAINS_MONO -> FontFamily(Font(R.font.jetbrains_mono))
        EditorFontFamily.SERIF -> FontFamily.Serif
        EditorFontFamily.SANS_SERIF -> FontFamily.SansSerif
        EditorFontFamily.MONOSPACE -> FontFamily.Monospace
    }
    val textAlign = when (style.alignment) {
        TextAlignOption.LEFT -> TextAlign.Start
        TextAlignOption.CENTER -> TextAlign.Center
        TextAlignOption.RIGHT -> TextAlign.End
    }
    val weight = FontWeight(style.fontWeightLevel.coerceIn(300, 900))
    val primaryColor = Color(style.colorArgb.toInt())
    val gradientColor = style.gradientEndArgb?.let { Color(it.toInt()) }
    val shadow = if (style.shadowEnabled) {
        Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(2f, 3f), blurRadius = 6f)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (eval.opacity * animAlpha).coerceIn(0f, 1f)
                scaleX = eval.scale * animScale
                scaleY = eval.scale * animScale
                rotationZ = eval.rotationDegrees
                translationX = eval.offsetX * widthPx
                translationY = (eval.offsetY * heightPx) + animSlideY
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val bgModifier = if (style.backgroundColorArgb != null) {
            Modifier
                .background(Color(style.backgroundColorArgb.toInt()), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        } else Modifier

        Box(modifier = bgModifier) {
            if (style.animation == TextAnimationType.KARAOKE) {
                val words = style.text.split(" ")
                val activeCount = ((words.size + 0.4f) * progress).toInt().coerceIn(0, words.size)
                val annotated = buildAnnotatedString {
                    words.forEachIndexed { idx, word ->
                        withStyle(
                            SpanStyle(
                                color = if (idx < activeCount) Color(0xFF20D9D2) else primaryColor
                            )
                        ) {
                            append(word)
                        }
                        if (idx < words.lastIndex) append(" ")
                    }
                }
                Text(
                    text = annotated,
                    fontFamily = fontFamily,
                    fontSize = style.fontSizeSp.sp,
                    fontWeight = weight,
                    letterSpacing = style.letterSpacingEm.em,
                    lineHeight = (style.fontSizeSp * style.lineHeightMultiplier).sp,
                    textAlign = textAlign,
                    style = TextStyle(shadow = shadow)
                )
            } else {
                val brush = if (gradientColor != null) {
                    Brush.linearGradient(listOf(primaryColor, gradientColor))
                } else null
                if (style.outlineEnabled) {
                    Text(
                        text = displayedRaw,
                        fontFamily = fontFamily,
                        fontSize = style.fontSizeSp.sp,
                        fontWeight = weight,
                        letterSpacing = style.letterSpacingEm.em,
                        lineHeight = (style.fontSizeSp * style.lineHeightMultiplier).sp,
                        textAlign = textAlign,
                        color = Color(style.outlineColorArgb.toInt()),
                        style = TextStyle(drawStyle = Stroke(width = 4f))
                    )
                }
                Text(
                    text = displayedRaw,
                    fontFamily = fontFamily,
                    fontSize = style.fontSizeSp.sp,
                    fontWeight = weight,
                    letterSpacing = style.letterSpacingEm.em,
                    lineHeight = (style.fontSizeSp * style.lineHeightMultiplier).sp,
                    textAlign = textAlign,
                    style = if (brush != null) {
                        TextStyle(brush = brush, shadow = shadow)
                    } else {
                        TextStyle(color = primaryColor, shadow = shadow)
                    }
                )
            }
        }
    }
}
