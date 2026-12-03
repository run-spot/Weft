package run.thespot.weft.login

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JvmLoginStorageTest {
    private val tempDirectory: Path = Files.createTempDirectory("weft-login-storage-test")

    @AfterTest
    fun tearDown() {
        deleteRecursively(tempDirectory)
    }

    @Test
    fun roundTripsOverwritesAndRemovesValues() = runBlocking {
        val storage = JvmLoginStorage(namespace = "primary", directory = tempDirectory)

        assertNull(storage.get("session"))

        storage.put("session", "first-token")
        assertEquals("first-token", storage.get("session"))

        storage.put("session", "updated-token")
        assertEquals("updated-token", storage.get("session"))

        val expectedFile = tempDirectory.resolve(
            "weft-login-${base64Url(sha256("primary".encodeToByteArray()))}.json",
        )
        assertTrue(Files.isRegularFile(expectedFile))

        storage.remove("session")
        assertNull(storage.get("session"))
        assertTrue(!Files.exists(expectedFile))
    }

    @Test
    fun isolatesNamespacesInSameDirectory() = runBlocking {
        val first = JvmLoginStorage(namespace = "project-a", directory = tempDirectory)
        val second = JvmLoginStorage(namespace = "project-b", directory = tempDirectory)

        first.put("session", "token-a")
        second.put("session", "token-b")

        assertEquals("token-a", first.get("session"))
        assertEquals("token-b", second.get("session"))

        first.remove("session")
        assertNull(first.get("session"))
        assertEquals("token-b", second.get("session"))
    }

    @Test
    fun returnsNullWhenBackingFileIsCorrupt() = runBlocking {
        val namespace = "corrupt-case"
        val file = tempDirectory.resolve(
            "weft-login-${base64Url(sha256(namespace.encodeToByteArray()))}.json",
        )
        Files.write(file, "{not-valid-json".encodeToByteArray())

        val storage = JvmLoginStorage(namespace = namespace, directory = tempDirectory)
        assertNull(storage.get("session"))

        storage.put("session", "recovered")
        assertEquals("recovered", storage.get("session"))
    }

    private fun deleteRecursively(root: Path) {
        if (!Files.exists(root)) return
        Files.walk(root).use { stream ->
            stream.sorted(java.util.Comparator.reverseOrder()).forEach { path ->
                Files.deleteIfExists(path)
            }
        }
    }
}
