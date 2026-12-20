package jp.nuits.echomuse.protocol

import java.io.File
import jp.nuits.echomuse.service.DashboardHtmlStore
import jp.nuits.echomuse.service.EchoMuseRuntime
import jp.nuits.echomuse.service.EchoMuseUiState
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DashboardHtmlCommandTest {
    private lateinit var root: File
    private lateinit var dashboard: DashboardHtmlStore
    private lateinit var original: DashboardHtmlStore
    private val page = "<!DOCTYPE html><html><body>時計 ☀️</body></html>"

    @Before
    fun setUp() {
        root = java.nio.file.Files.createTempDirectory("dashboard-test").toFile()
        dashboard = DashboardHtmlStore(File(root, "dashboard"))
        original = EchoMuseRuntime.dashboardHtml
        EchoMuseRuntime.dashboardHtml = dashboard
        EchoMuseRuntime.attachStoreForTest(null, EchoMuseUiState())
    }

    @After
    fun tearDown() {
        EchoMuseRuntime.dashboardHtml = original
        EchoMuseRuntime.attachStoreForTest(null, EchoMuseUiState())
        root.deleteRecursively()
    }

    private fun get(owner: String? = null) =
        EchoMuseRuntime.executeDeviceCommand("dashboard.html.get", JSONObject(), owner)

    private fun update(html: Any?, expected: String? = null, owner: String? = null, before: (() -> Unit)? = null) =
        EchoMuseRuntime.executeDeviceCommand(
            "dashboard.html.update",
            JSONObject().put("html", html).put("expected_sha256", expected),
            owner,
            before,
        )

    @Test
    fun updateRoundTripsKeepsBackupAndSignalsReload() {
        assertEquals("dashboard html not found", get().getString("error"))
        val first = update(page)
        assertTrue(first.getBoolean("ok"))
        assertEquals(1, dashboard.revision.value)
        val read = get().getJSONObject("payload")
        assertEquals(page, read.getString("html"))
        assertEquals(first.getJSONObject("payload").getString("sha256"), read.getString("sha256"))
        assertEquals(page.toByteArray().size, read.getInt("bytes"))
        assertTrue(read.getLong("modified_at_ms") > 0)

        val next = "\n<HTML lang=ja>v2</HTML>"
        assertTrue(update(next, read.getString("sha256").uppercase()).getBoolean("ok"))
        assertEquals(next, dashboard.index.readText())
        assertEquals(page, File(dashboard.dir, "index.html.bak").readText())
        assertEquals(2, dashboard.revision.value)
        assertEquals(setOf("index.html", "index.html.bak"), dashboard.dir.list()!!.toSet())
    }

    @Test
    fun staleHashIsRejectedAndReplyCarriesCurrentHash() {
        val current = update(page).getJSONObject("payload").getString("sha256")
        val result = update("<html>other</html>", "0".repeat(64))
        assertEquals("conflict", result.getString("error"))
        assertEquals(current, result.getJSONObject("payload").getString("sha256"))
        assertEquals(page, dashboard.index.readText())
        assertEquals(1, dashboard.revision.value)

        val reply = linkResultMessage("id-1", result)
        assertFalse(reply.getBoolean("ok"))
        assertEquals("conflict", reply.getString("error"))
        assertEquals(current, reply.getJSONObject("payload").getString("sha256"))
        assertFalse(linkResultMessage("id-2", JSONObject().put("ok", false).put("error", "x")).has("payload"))
    }

    @Test
    fun invalidPagesAreRejectedWithoutTouchingFiles() {
        update(page)
        val config = File(dashboard.dir, "config.js").apply { writeText("secret") }
        val limit = DashboardHtmlStore.MAX_BYTES
        assertEquals("html too large", update("<html>" + "あ".repeat(limit / 3)).getString("error"))
        for (bad in listOf("", "   ", "plain text", "x".repeat(2000) + "<html>", 42, null)) {
            assertEquals("invalid html", update(bad).getString("error"))
        }
        assertEquals(page, dashboard.index.readText())
        assertEquals("secret", config.readText())
        assertEquals(1, dashboard.revision.value)
        assertTrue(update("<html>" + "x".repeat(limit - 6)).getBoolean("ok"))
    }

    @Test
    fun otherOwnersCannotReadOrReplaceThePage() {
        val store = GadgetStateStore(File(root, "state"))
        val pairing = SavedPairing("a", "r", "device", "", "", "", "", 0, "", "gadget-112233", pairingId = "owner-1")
        store.saveNewPairing(pairing)
        val owner = store.loadPairing()!!.ownerKey()
        EchoMuseRuntime.attachStoreForTest(store, EchoMuseUiState(pairedOwnerKey = owner))
        assertTrue(update(page, owner = owner).getBoolean("ok"))
        assertTrue(get(owner).getBoolean("ok"))
        for (result in listOf(get("stranger"), update("<html>bad</html>", owner = "stranger"))) {
            assertFalse(result.getBoolean("ok"))
            assertEquals("unpaired", result.getString("error"))
            assertFalse(result.has("payload"))
        }
        // Re-pairing while the update is in flight must not let the previous owner through.
        val raced = update("<html>late</html>", owner = owner) {
            store.saveNewPairing(pairing.copy(refreshToken = "r2", pairingId = "owner-2"))
        }
        assertEquals("unpaired", raced.getString("error"))
        assertEquals(page, dashboard.index.readText())
        assertEquals(setOf("index.html"), dashboard.dir.list()!!.toSet())
    }
}
