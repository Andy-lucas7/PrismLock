package com.example.prismlock

import com.example.prismlock.data.VideoTranscoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoTargetSizeTest {
    @Test fun fullHdAndSmallerAreKept() {
        assertNull(VideoTranscoder.targetSize(1920, 1080))
        assertNull(VideoTranscoder.targetSize(1080, 2400))
        assertNull(VideoTranscoder.targetSize(720, 1280))
    }

    @Test fun uhdPortraitAndLandscapeShrinkToShortSide1080() {
        assertEquals(1080 to 1920, VideoTranscoder.targetSize(2160, 3840))
        assertEquals(1920 to 1080, VideoTranscoder.targetSize(3840, 2160))
    }

    @Test fun oddRatiosStayEven() {
        val (w, h) = VideoTranscoder.targetSize(1440, 3201)!!
        assertEquals(1080, w)
        assertEquals(0, h % 2)
    }
}
