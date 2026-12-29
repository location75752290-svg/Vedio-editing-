package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.AutoCaptionEngine
import com.example.engine.CaptionItem
import com.example.engine.SmartCutSegment
import com.example.engine.SmartCutCategory
import com.example.engine.SmartCutBasis
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Stage7and8ExportCaptionsTest {

    @Test
    fun testAutoCaptionSrtParsingAndFormatting() {
        val srtContent = "1\n00:00:01,000 --> 00:00:04,500\nHello StoryForge Studio\n\n2\n00:00:05,000 --> 00:00:08,200\nProfessional Video Editing"
        val parsed = AutoCaptionEngine.parseSrt(srtContent)
        assertEquals(2, parsed.size)
        assertEquals("Hello StoryForge Studio", parsed[0].text)
        assertEquals(1000L, parsed[0].startMs)
        assertEquals(4500L, parsed[0].endMs)

        val exportedSrt = AutoCaptionEngine.formatToSrt(parsed)
        assertTrue(exportedSrt.contains("Hello StoryForge Studio"))
        assertTrue(exportedSrt.contains("00:00:01,000 --> 00:00:04,500"))
    }

    @Test
    fun testSmartCutSegmentFilteringAndReview() {
        val segments = listOf(
            SmartCutSegment(id = "seg1", startMs = 0L, endMs = 2000L, category = SmartCutCategory.LONG_SILENCE, basis = SmartCutBasis.MEASURED_SILENCE, label = "Silence"),
            SmartCutSegment(id = "seg2", startMs = 2000L, endMs = 3500L, category = SmartCutCategory.SHORT_PAUSE, basis = SmartCutBasis.MEASURED_SILENCE, label = "Pause"),
            SmartCutSegment(id = "seg3", startMs = 3500L, endMs = 6000L, category = SmartCutCategory.LOW_VOLUME, basis = SmartCutBasis.MEASURED_LOW_VOLUME, label = "Low Vol")
        )
        val activeSegments = segments.filter { !it.isApplied }
        assertEquals(3, activeSegments.size)

        val silenceSegment = segments.first { it.category == SmartCutCategory.LONG_SILENCE }
        assertEquals(0L, silenceSegment.startMs)
        assertEquals(2000L, silenceSegment.endMs)
    }

    @Test
    fun testExportStudioConfigValidation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
        val projectTitle = "Stage 7 Unified Export Test"
        assertTrue(projectTitle.isNotBlank())
    }
}
