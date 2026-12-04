package com.example.core.model

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

@Serializable
enum class EditorFontFamily(val label: String) {
    SPACE_GROTESK("Space Grotesk"),
    PLUS_JAKARTA("Plus Jakarta"),
    JETBRAINS_MONO("JetBrains Mono"),
    SERIF("Editorial Serif"),
    SANS_SERIF("Clean Sans"),
    MONOSPACE("Monospace")
}

@Serializable
enum class TextAnimationType(val label: String) {
    NONE("Static"),
    FADE("Fade In/Out"),
    SLIDE_UP("Slide Up"),
    ZOOM_POP("Zoom Pop"),
    TYPEWRITER("Typewriter"),
    WORD_BY_WORD("Word by Word"),
    KARAOKE("Karaoke Highlight")
}

@Serializable
enum class TextAlignOption(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

@Serializable
data class TextClipStyle(
    val text: String = "ZaraCut Title",
    val fontFamily: EditorFontFamily = EditorFontFamily.SPACE_GROTESK,
    val fontSizeSp: Float = 30f,
    val fontWeightLevel: Int = 700,
    val colorArgb: Long = 0xFFFFFFFF,
    val gradientEndArgb: Long? = null,
    val outlineColorArgb: Long = 0xFF090B14,
    val outlineEnabled: Boolean = true,
    val shadowEnabled: Boolean = true,
    val backgroundColorArgb: Long? = null,
    val letterSpacingEm: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.15f,
    val alignment: TextAlignOption = TextAlignOption.CENTER,
    val animation: TextAnimationType = TextAnimationType.NONE,
    val isCaption: Boolean = false
)

@Serializable
enum class StickerKind(val label: String) {
    EMOJI("Emoji"),
    SHAPE_CIRCLE("Circle"),
    SHAPE_RECT("Frame"),
    SHAPE_STAR("Star"),
    SHAPE_ARROW("Arrow"),
    SHAPE_BADGE("Pill Badge")
}

@Serializable
enum class StickerAnimation(val label: String) {
    NONE("Static"),
    PULSE("Pulse"),
    BOUNCE("Bounce"),
    SPIN("Spin"),
    FLOAT("Float")
}

@Serializable
data class StickerClipStyle(
    val kind: StickerKind = StickerKind.EMOJI,
    val glyph: String = "✨",
    val tintArgb: Long = 0xFF20D9D2,
    val animation: StickerAnimation = StickerAnimation.PULSE
)

@Serializable
enum class TransitionType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    CROSSFADE("Crossfade"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    PUSH_UP("Push Up"),
    ZOOM_IN("Zoom In"),
    SPIN("Spin"),
    BLUR("Blur"),
    GLITCH("Glitch"),
    LIGHT_LEAK("Light Leak"),
    WIPE_LEFT("Wipe"),
    MASK_CIRCLE("Circle Mask"),
    FLIP_3D("3D Flip")
}

@Serializable
data class TransitionSpec(
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 600L
)

@Serializable
enum class FilterPreset(val label: String) {
    ORIGINAL("Original"),
    CINEMATIC("Cinematic"),
    VINTAGE("Vintage"),
    BLACK_AND_WHITE("B&W Noir"),
    FILM_LOOK("Film 35mm"),
    WARM("Warm Sunset"),
    COOL("Cool Nordic"),
    CYBER_NEON("Cyber Neon"),
    CUSTOM_LUT("Imported LUT")
}

@Serializable
data class ColorGradingSpec(
    val preset: FilterPreset = FilterPreset.ORIGINAL,
    val exposure: Float = 0f,       // -1f..1f
    val contrast: Float = 1f,       // 0.5f..1.8f
    val saturation: Float = 1f,     // 0f..2f
    val temperature: Float = 0f,    // -1f..1f
    val tint: Float = 0f,           // -1f..1f
    val highlights: Float = 0f,     // -1f..1f
    val shadows: Float = 0f,        // -1f..1f
    val whites: Float = 0f,         // -1f..1f
    val blacks: Float = 0f,         // -1f..1f
    val sharpness: Float = 0f,      // 0f..1f
    val clarity: Float = 0f,        // 0f..1f
    val vignette: Float = 0f,       // 0f..1f
    val grain: Float = 0f,          // 0f..1f
    val hslHueShift: Float = 0f,    // -180f..180f
    val shadowWheelTint: Float = 0f,// -1f..1f (blue <-> amber)
    val highlightWheelTint: Float = 0f,
    val lutName: String? = null,
    val lutGainR: Float = 1f,
    val lutGainG: Float = 1f,
    val lutGainB: Float = 1f,
    val lutOffsetR: Float = 0f,
    val lutOffsetG: Float = 0f,
    val lutOffsetB: Float = 0f,
    val showBeforeOriginal: Boolean = false
) {
    val isDefault: Boolean
        get() = preset == FilterPreset.ORIGINAL &&
            exposure == 0f && contrast == 1f && saturation == 1f &&
            temperature == 0f && tint == 0f && highlights == 0f &&
            shadows == 0f && whites == 0f && blacks == 0f &&
            sharpness == 0f && clarity == 0f && vignette == 0f &&
            grain == 0f && hslHueShift == 0f && lutName == null
}

@Serializable
data class SavedColorPreset(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val grading: ColorGradingSpec
)

@Serializable
enum class ShapeMaskType(val label: String) {
    NONE("No Mask"),
    CIRCLE("Circle"),
    OVAL("Oval"),
    ROUNDED_RECT("Rounded"),
    DIAMOND("Diamond"),
    STAR("Star")
}

@Serializable
enum class ClipBlendMode(val label: String) {
    NORMAL("Normal"),
    MULTIPLY("Multiply"),
    SCREEN("Screen"),
    OVERLAY("Overlay"),
    DARKEN("Darken"),
    LIGHTEN("Lighten"),
    PLUS("Linear Dodge")
}

@Serializable
data class MaskSpec(
    val type: ShapeMaskType = ShapeMaskType.NONE,
    val feather: Float = 0f, // 0f..1f
    val scale: Float = 1f    // 0.3f..1.2f
)

@Serializable
enum class EasingCurve(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In-Out"),
    SPRING("Spring");

    fun transform(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> x
            EASE_IN -> x * x
            EASE_OUT -> 1f - (1f - x) * (1f - x)
            EASE_IN_OUT -> if (x < 0.5f) 2f * x * x else 1f - ((-2f * x + 2f).pow(2) / 2f)
            SPRING -> {
                if (x == 0f || x == 1f) x
                else (2f.pow(-8f * x) * sin((x * 10f - 0.75f) * (2f * PI.toFloat() / 3f)) + 1f)
                    .coerceIn(-0.15f, 1.15f)
            }
        }
    }
}

@Serializable
data class ClipKeyframe(
    val id: String = "kf_${UUID.randomUUID().toString().take(8)}",
    val timeOffsetMs: Long,
    val scale: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1.0f,
    val easing: EasingCurve = EasingCurve.EASE_IN_OUT
)

data class EvaluatedClipTransform(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val rotationDegrees: Float,
    val opacity: Float
)
