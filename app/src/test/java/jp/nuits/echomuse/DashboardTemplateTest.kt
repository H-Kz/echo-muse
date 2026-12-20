package jp.nuits.echomuse

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardTemplateTest {
    @Test
    fun bundledPageMatchesTheTemplateAndHoldsNoPersonalData() {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "dashboard/index.html").isFile }
        fun read(path: String) = File(root, path).readText().replace("\r\n", "\n")
        val template = read("dashboard/index.html")
        assertEquals(template, read("app/src/main/assets/dashboard/index.html"))
        assertTrue(template.contains("const EMBEDDED_EVENTS = [];"))
        assertTrue(template.contains("--safe-bottom:28vh"))
    }
}
