package run.thespot.weft.push

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** The desktop operating system whose notification presenter should be used. */
internal enum class DesktopOs {
    MACOS,
    WINDOWS,
    LINUX,
    UNKNOWN,
    ;

    companion object {
        /** Maps a `os.name` system property to a presenter family. */
        fun fromOsName(osName: String): DesktopOs {
            val name = osName.lowercase()
            return when {
                name.contains("mac") || name.contains("darwin") -> MACOS
                name.contains("win") -> WINDOWS
                name.contains("nux") || name.contains("nix") || name.contains("bsd") -> LINUX
                else -> UNKNOWN
            }
        }
    }
}

/** Exit status and merged output of one desktop command. */
internal data class DesktopCommandResult(
    val exitCode: Int,
    val output: String,
) {
    val succeeded: Boolean get() = exitCode == 0
}

/** Runs an OS command. A test replaces this to inspect the commands without a GUI session. */
internal fun interface DesktopCommandRunner {
    suspend fun run(command: List<String>): DesktopCommandResult
}

/**
 * Runs a command with `ProcessBuilder` and a bounded wait.
 *
 * A missing executable is reported as [COMMAND_NOT_FOUND] instead of an exception, because the
 * notification presenters use that answer to decide whether the OS can present notifications at
 * all. Output is merged so a presenter that writes its notification id to stdout or an error to
 * stderr both come back in one read, and a command that hangs is destroyed after the timeout.
 */
internal object SystemDesktopCommandRunner : DesktopCommandRunner {
    private const val TIMEOUT_SECONDS = 15L

    const val COMMAND_NOT_FOUND: Int = 127
    const val TIMEOUT_EXIT_CODE: Int = -1

    override suspend fun run(command: List<String>): DesktopCommandResult = withContext(Dispatchers.IO) {
        val process = try {
            ProcessBuilder(command).redirectErrorStream(true).start()
        } catch (error: IOException) {
            return@withContext DesktopCommandResult(COMMAND_NOT_FOUND, error.message.orEmpty())
        }

        val output = CompletableFuture.supplyAsync {
            process.inputStream.bufferedReader().use { it.readText() }
        }
        val finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) process.destroyForcibly()
        val text = runCatching { output.get(2, TimeUnit.SECONDS) }.getOrDefault("")
        DesktopCommandResult(
            exitCode = if (finished) process.exitValue() else TIMEOUT_EXIT_CODE,
            output = text,
        )
    }
}
