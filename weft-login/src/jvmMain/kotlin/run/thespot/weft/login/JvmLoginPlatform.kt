package run.thespot.weft.login

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom

/**
 * File-backed [LoginStorage] for JVM Desktop applications.
 *
 * Desktop JVM runtimes have no cross-platform equivalent of Android Keystore or Apple Keychain, so
 * protection relies on the operating-system user profile and owner-only POSIX permissions
 * (`rwx------` on the directory and `rw-------` on the file, applied when the filesystem supports
 * POSIX attributes). Tokens are stored as plain JSON values in the user profile; full-disk
 * encryption (such as FileVault or BitLocker) is the recommended at-rest boundary. Never log
 * stored token values.
 */
public class JvmLoginStorage(
    namespace: String = "default",
    private val directory: Path = defaultLoginDirectory(),
) : StatefulLoginStorage {
    private val namespaceId: String = base64Url(sha256(namespace.encodeToByteArray()))
    private val storageFile: Path = directory.resolve("weft-login-$namespaceId.json")
    private val json: Json = Json { ignoreUnknownKeys = true }
    private val lock: Any = Any()

    /** Returns the stored value for [key], or `null` when absent or when the file is unreadable. */
    public override suspend fun get(key: String): String? = synchronized(lock) {
        readAll()[key]
    }

    /** Persists [value] under [key] using an atomic sibling-file replacement. */
    public override suspend fun put(key: String, value: String): Unit = synchronized(lock) {
        val values = readAll()
        values[key] = value
        writeAll(values)
    }

    /** Removes [key] and deletes the backing file once no entries remain. */
    public override suspend fun remove(key: String): Unit = synchronized(lock) {
        val values = readAll()
        values.remove(key)
        writeAll(values)
    }

    /**
     * Reports whether the profile directory and the storage file can be read and written.
     *
     * The JVM has no platform lock that hides the file, so the only unusable shapes are a
     * read-only or unreadable path. It never creates the directory or the file.
     */
    public override suspend fun availability(): LoginStorageAvailability {
        val parent = storageFile.parent ?: return LoginStorageAvailability.Unsupported
        return try {
            when {
                Files.exists(storageFile) && !Files.isReadable(storageFile) -> LoginStorageAvailability.Locked
                Files.exists(parent) && !Files.isWritable(parent) -> LoginStorageAvailability.Locked
                !Files.exists(parent) -> LoginStorageAvailability.Available
                else -> LoginStorageAvailability.Available
            }
        } catch (_: Exception) {
            LoginStorageAvailability.Unsupported
        }
    }

    private fun readAll(): MutableMap<String, String> {
        if (!Files.exists(storageFile)) return mutableMapOf()
        return runCatching {
            val raw = Files.readAllBytes(storageFile).decodeToString()
            val root = json.parseToJsonElement(raw).jsonObject
            val values = mutableMapOf<String, String>()
            root.forEach { (entryKey, element) ->
                val primitive = element as? JsonPrimitive
                if (primitive != null && primitive.isString) {
                    values[entryKey] = primitive.content
                }
            }
            values
        }.getOrElse {
            mutableMapOf()
        }
    }

    private fun writeAll(values: Map<String, String>) {
        try {
            if (values.isEmpty()) {
                Files.deleteIfExists(storageFile)
                return
            }
            Files.createDirectories(directory)
            runCatching {
                Files.setPosixFilePermissions(directory, OWNER_DIRECTORY_PERMISSIONS)
            }
            val tempFile = Files.createTempFile(directory, "weft-login-$namespaceId-", ".tmp")
            try {
                runCatching {
                    Files.setPosixFilePermissions(tempFile, OWNER_FILE_PERMISSIONS)
                }
                val encoded = JsonObject(values.mapValues { (_, entryValue) -> JsonPrimitive(entryValue) }).toString()
                Files.write(tempFile, encoded.encodeToByteArray())
                runCatching {
                    Files.setPosixFilePermissions(tempFile, OWNER_FILE_PERMISSIONS)
                }
                try {
                    Files.move(
                        tempFile,
                        storageFile,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(tempFile, storageFile, StandardCopyOption.REPLACE_EXISTING)
                }
            } catch (error: Throwable) {
                runCatching { Files.deleteIfExists(tempFile) }
                throw error
            }
        } catch (error: Exception) {
            throw IllegalStateException("Could not write Weft login storage.", error)
        }
    }

    private companion object {
        val OWNER_DIRECTORY_PERMISSIONS = PosixFilePermissions.fromString("rwx------")
        val OWNER_FILE_PERMISSIONS = PosixFilePermissions.fromString("rw-------")
    }
}

internal fun defaultLoginDirectory(): Path {
    val home = System.getProperty("user.home")
        ?.takeIf(String::isNotBlank)
        ?: throw IllegalStateException("System property 'user.home' is unavailable.")
    return Paths.get(home, ".weft", "login")
}

internal actual fun createLoginHttpClient(): HttpClient = HttpClient(OkHttp)

internal actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { SecureRandom().nextBytes(it) }

internal actual fun platformEpochSeconds(): Long = System.currentTimeMillis() / 1_000L
