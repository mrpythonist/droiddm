package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [DownloadQueue], [IntegrityVerifier],
 * [DownloadHistoryCodec], [DownloadMetadataCodec], [MiniJson], and
 * [SystemDownloadManager]'s status mapping. No Android classes.
 */
class DownloadQueueTest {

    private fun task(url: String, id: String = url) = DownloadTask(
        id = id,
        url = url,
        fileName = "file.bin",
        mimeType = null,
        state = DownloadState.QUEUED,
    )

    @Test
    fun `same url twice is a duplicate while active`() {
        val queue = DownloadQueue(maxConcurrent = 2)
        assertTrue(queue.enqueue(task("https://example.com/a.mp3")) is DownloadQueue.EnqueueResult.Accepted)
        val duplicate = queue.enqueue(task("https://example.com/a.mp3", id = "other"))
        assertTrue(duplicate is DownloadQueue.EnqueueResult.Duplicate)
        assertEquals(1, queue.size())
    }

    @Test
    fun `same url after completion is allowed again`() {
        val queue = DownloadQueue(maxConcurrent = 2)
        queue.enqueue(task("https://example.com/a.mp3"))
        queue.update(task("https://example.com/a.mp3").copy(state = DownloadState.COMPLETED))
        assertTrue(queue.enqueue(task("https://example.com/a.mp3", id = "second")) is DownloadQueue.EnqueueResult.Accepted)
    }

    @Test
    fun `concurrency limit gates nextToStart`() {
        val queue = DownloadQueue(maxConcurrent = 1)
        queue.enqueue(task("https://example.com/a.mp3", id = "a"))
        queue.enqueue(task("https://example.com/b.mp3", id = "b"))
        assertEquals("a", queue.nextToStart()?.id)
        queue.update(task("https://example.com/a.mp3", id = "a").copy(state = DownloadState.DOWNLOADING))
        assertNull(queue.nextToStart())
        queue.update(task("https://example.com/a.mp3", id = "a").copy(state = DownloadState.COMPLETED))
        assertEquals("b", queue.nextToStart()?.id)
    }

    @Test
    fun `queued tasks start in order`() {
        val queue = DownloadQueue(maxConcurrent = 2)
        queue.enqueue(task("https://example.com/a.mp3", id = "a"))
        queue.enqueue(task("https://example.com/b.mp3", id = "b"))
        queue.enqueue(task("https://example.com/c.mp3", id = "c"))
        assertEquals("a", queue.nextToStart()?.id)
        queue.update(task("https://example.com/a.mp3", id = "a").copy(state = DownloadState.DOWNLOADING))
        assertEquals("b", queue.nextToStart()?.id)
    }

    @Test
    fun `paused tasks do not start`() {
        val queue = DownloadQueue(maxConcurrent = 2)
        queue.enqueue(task("https://example.com/a.mp3", id = "a"))
        queue.update(task("https://example.com/a.mp3", id = "a").copy(state = DownloadState.PAUSED))
        assertNull(queue.nextToStart())
    }
}

class IntegrityVerifierTest {

    @Test
    fun `sha256 of empty input is the known vector`() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            IntegrityVerifier.sha256Hex(ByteArray(0)),
        )
    }

    @Test
    fun `sha256 of abc is the known vector`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            IntegrityVerifier.sha256Hex("abc".toByteArray(Charsets.UTF_8)),
        )
    }

    @Test
    fun `verify passes with no expectation and fails on mismatch`() {
        val hash = IntegrityVerifier.sha256Hex("hello".toByteArray(Charsets.UTF_8))
        assertTrue(IntegrityVerifier.verify(null, hash))
        assertTrue(IntegrityVerifier.verify(hash.uppercase(), hash))
        assertFalse(IntegrityVerifier.verify("00" + hash.substring(2), hash))
    }

    @Test
    fun `digest header parsing`() {
        // SHA-256 of "abc" in base64.
        val base64 = java.util.Base64.getEncoder()
            .encodeToString("abc".toByteArray(Charsets.UTF_8).let {
                java.security.MessageDigest.getInstance("SHA-256").digest(it)
            })
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            IntegrityVerifier.parseDigestHeader("SHA-256=$base64"),
        )
        assertNull(IntegrityVerifier.parseDigestHeader("MD5=abc"))
        assertNull(IntegrityVerifier.parseDigestHeader(null))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            IntegrityVerifier.expectedFromHeaders(mapOf("Digest" to "sha-256=$base64")),
        )
    }
}

class DownloadHistoryCodecTest {

    private fun record(id: String, state: DownloadState = DownloadState.COMPLETED) =
        DownloadHistoryRecord(
            id = id,
            url = "https://example.com/$id.pdf",
            fileName = "$id.pdf",
            bytesDownloaded = 1234,
            totalBytes = 1234,
            state = state,
            errorMessage = if (state == DownloadState.FAILED) "boom" else null,
            sha256 = "deadbeef",
            finishedAtMs = 1_000L,
        )

    @Test
    fun `round trip preserves records`() {
        val records = listOf(record("a"), record("b", DownloadState.FAILED))
        val decoded = DownloadHistoryCodec.decode(DownloadHistoryCodec.encode(records))
        assertEquals(records, decoded)
    }

    @Test
    fun `empty list round trips`() {
        assertEquals(emptyList<DownloadHistoryRecord>(), DownloadHistoryCodec.decode("[]"))
        assertEquals("[]", DownloadHistoryCodec.encode(emptyList()))
    }

    @Test
    fun `corrupt json decodes to empty`() {
        assertEquals(emptyList<DownloadHistoryRecord>(), DownloadHistoryCodec.decode("not json"))
        assertEquals(emptyList<DownloadHistoryRecord>(), DownloadHistoryCodec.decode(""))
    }

    @Test
    fun `a corrupt record is skipped, the rest survive`() {
        val good = DownloadHistoryCodec.encode(listOf(record("a")))
        val mixed = "[" + good.removePrefix("[").removeSuffix("]") +
            ",{\"id\":\"broken\"}]"
        assertEquals(listOf(record("a")), DownloadHistoryCodec.decode(mixed))
    }

    @Test
    fun `encode caps at 100 records`() {
        val many = (1..150).map { record("r$it") }
        val decoded = DownloadHistoryCodec.decode(DownloadHistoryCodec.encode(many))
        assertEquals(100, decoded.size)
        assertEquals("r1", decoded.first().id)
    }

    @Test
    fun `quotes and newlines in names survive the codec`() {
        val weird = record("q").copy(fileName = "my \"quoted\"\nfile.pdf")
        assertEquals(listOf(weird), DownloadHistoryCodec.decode(DownloadHistoryCodec.encode(listOf(weird))))
    }

    @Test
    fun `public Uri survives the codec`() {
        val published = record("p").copy(
            publicUri = "content://media/external/downloads/42",
        )
        assertEquals(
            listOf(published),
            DownloadHistoryCodec.decode(DownloadHistoryCodec.encode(listOf(published))),
        )
    }

    @Test
    fun `old records without a public Uri decode to null`() {
        val json = DownloadHistoryCodec.encode(listOf(record("o")))
            .replace(",\"publicUri\":null", "")
        val decoded = DownloadHistoryCodec.decode(json)
        assertEquals(listOf(record("o")), decoded)
        assertNull(decoded.first().publicUri)
    }
}

class DownloadMetadataCodecTest {

    @Test
    fun `round trip preserves metadata`() {
        val metadata = DownloadMetadata(
            url = "https://example.com/f.mp4",
            etag = "\"v2\"",
            totalBytes = 9_999L,
            bytesDownloaded = 4_000L,
            fileName = "f.mp4",
        )
        assertEquals(metadata, DownloadMetadataCodec.decode(DownloadMetadataCodec.encode(metadata)))
    }

    @Test
    fun `null etag and total survive`() {
        val metadata = DownloadMetadata(
            url = "https://example.com/f",
            etag = null,
            totalBytes = null,
            bytesDownloaded = 10L,
            fileName = "f",
        )
        assertEquals(metadata, DownloadMetadataCodec.decode(DownloadMetadataCodec.encode(metadata)))
    }

    @Test
    fun `bad json returns null`() {
        assertNull(DownloadMetadataCodec.decode("garbage"))
        assertNull(DownloadMetadataCodec.decode("{\"url\": \"https://example.com\"}"))
    }
}

class MiniJsonTest {

    @Test
    fun `object round trip with escapes`() {
        val json = MiniJson.objectOf(
            MiniJson.stringField("a", "x\"y\\z\nw"),
            MiniJson.longField("n", 42L),
            MiniJson.stringField("nil", null),
        )
        val parsed = MiniJson.parseObject(json)
        assertEquals("x\"y\\z\nw", parsed?.get("a"))
        assertEquals("42", parsed?.get("n"))
        assertNull(parsed?.get("nil"))
        assertTrue(parsed?.containsKey("nil") == true)
    }

    @Test
    fun `array splitting handles commas inside strings`() {
        val json = MiniJson.arrayOf(
            MiniJson.objectOf(MiniJson.stringField("a", "x,y")),
            MiniJson.objectOf(MiniJson.stringField("a", "z")),
        )
        val items = MiniJson.splitObjectArray(json)
        assertEquals(2, items?.size)
        assertEquals("x,y", MiniJson.parseObject(items!![0])?.get("a"))
    }

    @Test
    fun `malformed input returns null`() {
        assertNull(MiniJson.parseObject("[1,2]"))
        assertNull(MiniJson.parseObject("{\"a\": }"))
        assertNull(MiniJson.splitObjectArray("{\"a\":1}"))
    }
}

class SystemDownloadManagerTest {

    @Test
    fun `status mapping`() {
        assertEquals(
            DownloadState.QUEUED,
            SystemDownloadManager.mapStatus(android.app.DownloadManager.STATUS_PENDING),
        )
        assertEquals(
            DownloadState.DOWNLOADING,
            SystemDownloadManager.mapStatus(android.app.DownloadManager.STATUS_RUNNING),
        )
        assertEquals(
            DownloadState.PAUSED,
            SystemDownloadManager.mapStatus(android.app.DownloadManager.STATUS_PAUSED),
        )
        assertEquals(
            DownloadState.COMPLETED,
            SystemDownloadManager.mapStatus(android.app.DownloadManager.STATUS_SUCCESSFUL),
        )
        assertEquals(
            DownloadState.FAILED,
            SystemDownloadManager.mapStatus(android.app.DownloadManager.STATUS_FAILED),
        )
    }

    @Test
    fun `failure reason mapping`() {
        assertTrue(
            SystemDownloadManager.mapFailure(
                android.app.DownloadManager.ERROR_INSUFFICIENT_SPACE,
            ) is DownloadError.InsufficientStorage,
        )
        assertTrue(
            SystemDownloadManager.mapFailure(
                android.app.DownloadManager.ERROR_FILE_ERROR,
            ) is DownloadError.Unknown,
        )
        assertTrue(
            SystemDownloadManager.mapFailure(
                android.app.DownloadManager.ERROR_HTTP_DATA_ERROR,
            ) is DownloadError.Network,
        )
    }
}
