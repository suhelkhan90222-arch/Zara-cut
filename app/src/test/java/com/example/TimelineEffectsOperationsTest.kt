package com.example

import com.example.core.model.AspectRatioPreset
import com.example.core.model.ClipBlendMode
import com.example.core.model.ColorGradingSpec
import com.example.core.model.EasingCurve
import com.example.core.model.FilterPreset
import com.example.core.model.MaskSpec
import com.example.core.model.MediaKind
import com.example.core.model.ResolutionPreset
import com.example.core.model.ShapeMaskType
import com.example.core.model.StickerAnimation
import com.example.core.model.StickerClipStyle
import com.example.core.model.StickerKind
import com.example.core.model.TextAnimationType
import com.example.core.model.TextClipStyle
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineState
import com.example.core.model.TrackType
import com.example.core.model.TransitionSpec
import com.example.core.model.TransitionType
import com.example.core.model.VideoProject
import com.example.domain.timeline.SubtitleAndLutCodec
import com.example.domain.timeline.TimelineEffectsOperations
import com.example.domain.timeline.TimelineOperations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEffectsOperationsTest {

    private fun baseTimeline(): TimelineState {
        val project = VideoProject(
            id = "proj_m4",
            title = "M4 Test",
            aspectRatio = AspectRatioPreset.RATIO_9_16,
            resolution = ResolutionPreset.RES_1080P,
            frameRate = 30,
            durationMs = 0L,
            thumbnailPath = null,
            timelineManifestJson = "{}",
            createdAt = 1L,
            updatedAt = 1L,
            hasPendingRecovery = false,
            isCloudSynced = false
        )
        val clip = TimelineClip(
            id = "v_clip_1",
            trackId = "",
            mediaUri = "content://media/video1",
            displayName = "Scene1.mp4",
            mediaKind = MediaKind.VIDEO,
            sourceDurationMs = 8_000L
        )
        return TimelineOperations.appendClipsToMatchingTrack(
            TimelineState.defaultForProject(project),
            listOf(clip)
        )
    }

    @Test
    fun `srt and ass subtitle import export and timing shift work`() {
        val srt = """
            1
            00:00:01,500 --> 00:00:03,200
            Welcome to <b>ZaraCut</b>

            2
            00:00:04,000 --> 00:00:06,500
            Multi-track editing
        """.trimIndent()

        val parsedSrt = SubtitleAndLutCodec.parseSubtitles(srt, "demo.srt", "track_t1").getOrThrow()
        assertEquals(2, parsedSrt.size)
        assertEquals(1_500L, parsedSrt[0].timelineStartMs)
        assertEquals(1_700L, parsedSrt[0].durationMs)
        assertEquals("Welcome to ZaraCut", parsedSrt[0].textStyle?.text)

        val exportedAss = SubtitleAndLutCodec.exportAss(parsedSrt)
        assertTrue(exportedAss.contains("[Events]"))
        assertTrue(exportedAss.contains("Dialogue: 0,0:00:01.50,0:00:03.20"))

        val parsedAss = SubtitleAndLutCodec.parseSubtitles(exportedAss, "demo.ass", "track_t1").getOrThrow()
        assertEquals(2, parsedAss.size)
        assertEquals(1_500L, parsedAss[0].timelineStartMs)

        val exportedSrt = SubtitleAndLutCodec.exportSrt(parsedAss)
        assertTrue(exportedSrt.contains("00:00:01,500 --> 00:00:03,200"))

        var state = baseTimeline()
        state = TimelineEffectsOperations.importCaptionClips(state, parsedSrt)
        state = TimelineEffectsOperations.shiftCaptionClips(state, 500L)
        val textClips = TimelineOperations.activeTextClipsAt(state, 2_200L)
        assertEquals(1, textClips.size)
        assertEquals(2_000L, textClips.first().timelineStartMs)
    }

    @Test
    fun `cube lut parser extracts gains offsets and rejects invalid input`() {
        val validCube = """
            TITLE "Neon Teal Cinema"
            LUT_3D_SIZE 2
            0.02 0.01 0.04
            0.90 0.02 0.04
            0.02 0.95 0.05
            0.92 0.96 0.05
            0.03 0.02 0.98
            0.92 0.04 0.99
            0.05 0.96 0.99
            0.94 0.98 1.00
        """.trimIndent()

        val parsed = SubtitleAndLutCodec.parseCubeLut(validCube, "neon.cube").getOrThrow()
        assertEquals(FilterPreset.CUSTOM_LUT, parsed.preset)
        assertEquals("Neon Teal Cinema", parsed.lutName)
        assertTrue(parsed.lutGainB > parsed.lutGainR)

        val invalid = SubtitleAndLutCodec.parseCubeLut("not a lut file", "broken.cube")
        assertTrue(invalid.isFailure)
    }

    @Test
    fun `text stickers overlay layers transitions grading and presets work`() {
        var state = baseTimeline()
        val (withText, textClip) = TimelineEffectsOperations.addTextClip(
            state = state,
            style = TextClipStyle(text = "Intro Hook", animation = TextAnimationType.KARAOKE),
            playheadMs = 1_000L
        )
        state = withText

        val (withSticker, stickerClip) = TimelineEffectsOperations.addStickerClip(
            state = state,
            style = StickerClipStyle(kind = StickerKind.SHAPE_STAR, animation = StickerAnimation.SPIN),
            playheadMs = 1_200L
        )
        state = withSticker

        val pipClip = TimelineClip(
            id = "pip_1",
            trackId = "",
            mediaUri = "content://media/pip_img",
            displayName = "OverlayLogo.png",
            mediaKind = MediaKind.IMAGE,
            sourceDurationMs = 3_000L
        )
        state = TimelineEffectsOperations.appendOverlayClips(state, listOf(pipClip), playheadMs = 1_000L)

        assertEquals(1, TimelineOperations.activeTextClipsAt(state, 1_500L).size)
        assertEquals(1, TimelineOperations.activeStickerClipsAt(state, 1_500L).size)
        assertEquals(1, TimelineOperations.activeOverlayVisualClipsAt(state, 1_500L).size)
        assertEquals(textClip.id, TimelineOperations.activeTextClipsAt(state, 1_500L).first().id)
        assertEquals(stickerClip.id, TimelineOperations.activeStickerClipsAt(state, 1_500L).first().id)

        state = TimelineEffectsOperations.applyTransitionToAllVisualClips(
            state,
            TransitionSpec(TransitionType.LIGHT_LEAK, 800L)
        )
        val mainClip = state.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        assertEquals(TransitionType.LIGHT_LEAK, mainClip.transitionIn.type)

        val customGrading = ColorGradingSpec(preset = FilterPreset.CYBER_NEON, contrast = 1.25f, vignette = 0.4f)
        state = TimelineEffectsOperations.updateClipColorGrading(state, mainClip.id, customGrading)
        state = TimelineEffectsOperations.saveCustomColorPreset(state, "Cyber Look", customGrading)
        assertEquals(1, state.customColorPresets.size)
        assertEquals("Cyber Look", state.customColorPresets.first().name)
        state = TimelineEffectsOperations.deleteCustomColorPreset(state, state.customColorPresets.first().id)
        assertTrue(state.customColorPresets.isEmpty())
    }

    @Test
    fun `compositing masks blend modes and keyframe animation interpolate smoothly`() {
        var state = baseTimeline()
        val clipId = "v_clip_1"
        state = TimelineEffectsOperations.updateClipCompositing(
            state = state,
            clipId = clipId,
            opacity = 0.75f,
            blendMode = ClipBlendMode.SCREEN,
            mask = MaskSpec(type = ShapeMaskType.CIRCLE, scale = 0.8f)
        )

        state = TimelineEffectsOperations.upsertKeyframeAt(
            state = state,
            clipId = clipId,
            timelineTimeMs = 0L,
            scale = 1.0f,
            offsetX = -0.2f,
            offsetY = 0f,
            rotationDegrees = 0f,
            opacity = 0.2f,
            easing = EasingCurve.LINEAR
        )
        state = TimelineEffectsOperations.upsertKeyframeAt(
            state = state,
            clipId = clipId,
            timelineTimeMs = 4_000L,
            scale = 2.0f,
            offsetX = 0.2f,
            offsetY = 0f,
            rotationDegrees = 180f,
            opacity = 1.0f,
            easing = EasingCurve.LINEAR
        )

        val clip = state.tracks.first { it.type == TrackType.VIDEO }.clips.first()
        assertEquals(ClipBlendMode.SCREEN, clip.blendMode)
        assertEquals(ShapeMaskType.CIRCLE, clip.mask.type)
        assertEquals(2, clip.keyframes.size)

        val midEval = clip.evaluateTransformAt(2_000L)
        assertEquals(1.5f, midEval.scale, 0.02f)
        assertEquals(0.0f, midEval.offsetX, 0.02f)
        assertEquals(90f, midEval.rotationDegrees, 1.0f)
        assertEquals(0.6f, midEval.opacity, 0.02f)

        val afterDelete = TimelineEffectsOperations.deleteKeyframe(state, clipId, clip.keyframes.first().id)
        assertEquals(1, afterDelete.tracks.first { it.type == TrackType.VIDEO }.clips.first().keyframes.size)
        assertFalse(EasingCurve.SPRING.transform(0.5f) == 0f)
    }
}
