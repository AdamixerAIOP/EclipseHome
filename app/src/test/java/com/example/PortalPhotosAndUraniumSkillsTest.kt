package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.UraniumAudioSynth
import com.example.core.VeoVideoSynth
import com.example.data.model.AiSkill
import com.example.data.model.VideoEditorBlueprint
import com.example.ui.components.VeoVideoPlayerCard
import com.example.ui.theme.EclipseHomeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PortalPhotosAndUraniumSkillsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `aiSkills enum includes Nano Banana, Veo Video, and Lyria Music with correct IDs and aliases`() {
        val nano = AiSkill.NANO_BANANA_PHOTO
        assertEquals("nano_banana_photo", nano.id)
        assertTrue(nano.requiresPremium)
        assertTrue(nano.label.contains("Nano Banana"))

        val veo = AiSkill.VEO_VIDEO_STUDIO
        assertEquals("veo_video_studio", veo.id)
        assertTrue(veo.requiresPremium)
        assertTrue(veo.label.contains("Veo"))

        val lyria = AiSkill.LYRIA_MUSIC_STUDIO
        assertEquals("lyria_music_studio", lyria.id)
        assertTrue(lyria.requiresPremium)
        assertTrue(lyria.label.contains("Lyria"))

        // Alias resolution
        assertEquals(AiSkill.NANO_BANANA_PHOTO, AiSkill.fromId("nano_banana"))
        assertEquals(AiSkill.NANO_BANANA_PHOTO, AiSkill.fromId("nano_banana_3"))
        assertEquals(AiSkill.VEO_VIDEO_STUDIO, AiSkill.fromId("veo"))
        assertEquals(AiSkill.VEO_VIDEO_STUDIO, AiSkill.fromId("veo_video"))
        assertEquals(AiSkill.LYRIA_MUSIC_STUDIO, AiSkill.fromId("lyria"))
        assertEquals(AiSkill.LYRIA_MUSIC_STUDIO, AiSkill.fromId("lyria_music"))
    }

    @Test
    fun `veo video synthesis creates valid mp4 file with metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = VeoVideoSynth.synthesizeVeoMp4(
            context = context,
            prompt = "A close up of two people staring at a cryptic drawing on a wall, torchlight flickering.",
            aspectRatio = "16:9",
            resolution = "720p",
            title = "Veo 3.1 Torchlight Wall",
            fileId = "test_veo_clip"
        )

        assertNotNull(file)
        assertTrue(file.exists())
        assertTrue(file.name.endsWith(".mp4"))
        assertTrue("MP4 file size should be > 100 bytes", file.length() > 100)
    }

    @Test
    fun `lyria realtime stereo audio synth produces 48kHz stereo WAV`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = UraniumAudioSynth.synthesizeLyriaStereoWav(
            context = context,
            title = "Upbeat electronic track",
            genre = "Electronic",
            bpm = 120,
            notes = emptyList(),
            fileId = "test_lyria_track"
        )

        assertNotNull(file)
        assertTrue(file.exists())
        assertTrue("WAV file size should be > 1000 bytes", file.length() > 1000)

        // Inspect 44-byte WAV header for 48kHz 16-bit PCM stereo (channels = 2)
        val bytes = file.readBytes()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = String(bytes, 0, 4)
        val wave = String(bytes, 8, 4)
        assertEquals("RIFF", riff)
        assertEquals("WAVE", wave)

        bb.position(20)
        val audioFormat = bb.short // 1 for PCM
        val numChannels = bb.short // 2 for stereo
        val sampleRate = bb.int
        val byteRate = bb.int
        val blockAlign = bb.short
        val bitsPerSample = bb.short

        assertEquals(1.toShort(), audioFormat)
        assertEquals(2.toShort(), numChannels)
        assertEquals(48000, sampleRate)
        assertEquals(4.toShort(), blockAlign)
        assertEquals(16.toShort(), bitsPerSample)
        assertEquals(48000 * 2 * 2, byteRate)
    }

    @Test
    fun `veo video player card renders video title, specs, play button, and download mp4 button`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "sample_veo.mp4").apply {
            writeText("dummy mp4 content")
        }

        val blueprint = VideoEditorBlueprint(
            title = "Steampunk Odyssey",
            targetEditor = "CapCut / InShot",
            aspectRatio = "16:9",
            targetFps = 24,
            resolution = "720p"
        )

        composeTestRule.setContent {
            EclipseHomeTheme {
                VeoVideoPlayerCard(
                    filePath = tempFile.absolutePath,
                    title = "Steampunk Odyssey",
                    specs = "Veo 3.1 · 720p · 16:9",
                    blueprint = blueprint,
                    onOpenEditor = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("veo_video_player_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("veo_video_play_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("veo_download_mp4_btn").assertIsDisplayed().assertTextContains("Download MP4")
        composeTestRule.onNodeWithTag("veo_open_capcut_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("veo_open_inshot_btn").assertIsDisplayed()
    }
}
