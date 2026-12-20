package io.xpatch.data

import java.io.File
import java.util.zip.CRC32
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashCatalogTest {

    private fun sealed(prefix: String): String {
        val bytes = prefix.toByteArray(Charsets.UTF_8)
        val checksum = CRC32()
        checksum.update(bytes)
        return prefix + "crc32=" + java.lang.Long.toHexString(checksum.value) +
            "\nbytes=" + bytes.size + "\nXCR1-END\n"
    }

    private fun javaPrefix(): String =
        "XCR1 java\n" +
            "time=123\n" +
            "pid=7\n" +
            "tid=8\n" +
            "process=com.example\n" +
            "thread=main\n" +
            "exception=java.lang.IllegalStateException\n" +
            "message=boom\n" +
            "---\n" +
            "java.lang.IllegalStateException: boom\n"

    @Test
    fun parsesXcr1JavaRecord() {
        val file = File.createTempFile("xcr-java-", ".xcr")
        try {
            file.writeText(sealed(javaPrefix()))
            val report = CrashCatalog.read(file)
            assertTrue(report.readable)
            assertEquals("java", report.kind)
            assertEquals(123L, report.timeMillis)
            assertTrue(report.title.contains("IllegalStateException"))
            assertTrue(report.body.contains("IllegalStateException"))
            assertTrue(report.fields.any { it.value == "com.example" })
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsUnknownRecord() {
        val file = File.createTempFile("xcr-bad-", ".xcr")
        try {
            file.writeText("not a record")
            val report = CrashCatalog.read(file)
            assertFalse(report.readable)
            assertEquals("unreadable", report.kind)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsUnknownKind() {
        val file = File.createTempFile("xcr-kind-", ".xcr")
        try {
            file.writeText(sealed(javaPrefix().replace("XCR1 java", "XCR1 nonsense")))
            assertFalse(CrashCatalog.read(file).readable)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsTruncatedRecord() {
        val file = File.createTempFile("xcr-trunc-", ".xcr")
        try {
            val text = sealed(javaPrefix())
            file.writeText(text.substring(0, text.length - "XCR1-END\n".length))
            assertFalse(CrashCatalog.read(file).readable)
        } finally {
            file.delete()
        }
    }

    @Test
    fun rejectsCrcMismatch() {
        val file = File.createTempFile("xcr-crc-", ".xcr")
        try {
            file.writeText(sealed(javaPrefix()).replace("message=boom", "message=BOOM"))
            assertFalse(CrashCatalog.read(file).readable)
        } finally {
            file.delete()
        }
    }
}
