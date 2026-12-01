package com.mrpythonist.droiddm.core.integration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [MediaTypeClassifier]: a real file is recognised, a
 * web page and a protected stream are refused, and the unknown stays
 * unknown instead of guessed.
 */
class MediaTypeClassifierTest {

    @Test
    fun `video mime type classifies as video`() {
        val result = MediaTypeClassifier.classify("video/mp4", null)
        assertTrue(result is Classification.Supported)
        assertEquals(SupportedMedia.VIDEO, (result as Classification.Supported).media)
    }

    @Test
    fun `audio extension classifies as audio without a mime type`() {
        val result = MediaTypeClassifier.classify(null, "mp3")
        assertTrue(result is Classification.Supported)
        assertEquals(SupportedMedia.AUDIO, (result as Classification.Supported).media)
    }

    @Test
    fun `pdf classifies as document`() {
        val result = MediaTypeClassifier.classify("application/pdf", "pdf")
        assertEquals(SupportedMedia.DOCUMENT, (result as Classification.Supported).media)
    }

    @Test
    fun `zip and apk classify as archive and app`() {
        assertEquals(
            SupportedMedia.ARCHIVE,
            (MediaTypeClassifier.classify("application/zip", null) as Classification.Supported).media,
        )
        assertEquals(
            SupportedMedia.APP,
            (MediaTypeClassifier.classify(
                "application/vnd.android.package-archive",
                "apk",
            ) as Classification.Supported).media,
        )
    }

    @Test
    fun `image classifies as image`() {
        assertEquals(
            SupportedMedia.IMAGE,
            (MediaTypeClassifier.classify("image/png", null) as Classification.Supported).media,
        )
    }

    @Test
    fun `server mime type wins over a disagreeing extension`() {
        // A .txt name on a video response is a video, not a document.
        val result = MediaTypeClassifier.classify("video/mp4", "txt")
        assertEquals(SupportedMedia.VIDEO, (result as Classification.Supported).media)
    }

    @Test
    fun `html mime type is a web page, not a file`() {
        val result = MediaTypeClassifier.classify("text/html; charset=utf-8", null)
        assertTrue(result is Classification.WebPage)
    }

    @Test
    fun `html extension is a web page even without a mime type`() {
        assertTrue(MediaTypeClassifier.classify(null, "html") is Classification.WebPage)
        assertTrue(MediaTypeClassifier.classify(null, "php") is Classification.WebPage)
    }

    @Test
    fun `hls playlist is a protected stream`() {
        val result = MediaTypeClassifier.classify("application/x-mpegurl", "m3u8")
        assertTrue(result is Classification.ProtectedStream)
    }

    @Test
    fun `dash manifest extension is a protected stream`() {
        assertTrue(MediaTypeClassifier.classify(null, "mpd") is Classification.ProtectedStream)
    }

    @Test
    fun `unknown mime and unknown extension stay unknown`() {
        assertEquals(
            Classification.Unknown,
            MediaTypeClassifier.classify("application/x-unknown-thing", "xyz"),
        )
        assertEquals(Classification.Unknown, MediaTypeClassifier.classify(null, null))
    }

    @Test
    fun `generic binary is a downloadable other file`() {
        assertEquals(
            SupportedMedia.OTHER,
            (MediaTypeClassifier.classify("application/octet-stream", "bin")
                as Classification.Supported).media,
        )
    }
}
