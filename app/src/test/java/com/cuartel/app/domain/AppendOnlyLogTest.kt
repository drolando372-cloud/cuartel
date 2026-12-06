package com.cuartel.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AppendOnlyLogTest {
    @Test fun keepsMoreThanTheOld1500LineLimit() {
        val dir = Files.createTempDirectory("cuartel-log").toFile()
        try {
            val log = AppendOnlyLog(File(dir, "history.log"))
            repeat(1605) { log.append("event-$it") }
            val rows = log.read().lineSequence().filter { it.isNotBlank() }.toList()
            assertEquals(1605, rows.size)
            assertEquals("event-0", rows.first())
            assertEquals("event-1604", rows.last())
        } finally { dir.deleteRecursively() }
    }

    @Test fun appendUniquePreventsDuplicateSessionSet() {
        val dir = Files.createTempDirectory("cuartel-log-idempotent").toFile()
        try {
            val log = AppendOnlyLog(File(dir, "history.log"))
            assertTrue(log.appendUnique("2026-12-05|session|Flexiones|8|9|CLEAN|3|false|2|session_0_2", "session_0_2"))
            assertFalse(log.appendUnique("2026-12-05|session|Flexiones|8|9|CLEAN|3|false|2|session_0_2", "session_0_2"))
            assertFalse(AppendOnlyLog(File(dir, "history.log")).appendUnique(
                "2026-12-05|session|Flexiones|8|9|CLEAN|3|false|2|session_0_2", "session_0_2"
            ))
            assertEquals(1, log.read().lineSequence().filter { it.isNotBlank() }.count())
        } finally { dir.deleteRecursively() }
    }

    @Test fun appendAfterLegacyTextWithoutTrailingNewlineStartsANewRow() {
        val dir = Files.createTempDirectory("cuartel-log-migration").toFile()
        try {
            val log = AppendOnlyLog(File(dir, "history.log"))
            log.replace("legacy-event")
            log.append("new-event")
            assertEquals(listOf("legacy-event", "new-event"), log.read().lineSequence().filter { it.isNotBlank() }.toList())
        } finally { dir.deleteRecursively() }
    }

}
