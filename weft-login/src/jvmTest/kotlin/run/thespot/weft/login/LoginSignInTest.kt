package run.thespot.weft.login

import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LoginSignInTest {
    private val tempDirectory: Path = Files.createTempDirectory("weft-login-signin-test")

    @AfterTest
    fun tearDown() {
        if (!Files.exists(tempDirectory)) return
        Files.walk(tempDirectory).use { stream ->
            stream.sorted(java.util.Comparator.reverseOrder()).forEach { path ->
                Files.deleteIfExists(path)
            }
        }
    }

    @Test
    fun beginsOAuthSignInWithPkceChallengeAndPersistedVerifier() = runBlocking {
        val login = WeftLogin.prepare {
            supabaseUrl = "https://example.supabase.co"
            publishableKey = "sb_publishable_test"
            redirectUri = "myapp://auth/callback"
        }
        val storage = JvmLoginStorage(namespace = "test", directory = tempDirectory)
        login.initialize(storage)

        val request = login.beginOAuthSignIn("google")
        val authorizationUrl = request.authorizationUrl
        assertTrue(authorizationUrl.startsWith("https://example.supabase.co/auth/v1/authorize"))
        assertTrue(authorizationUrl.contains("provider=google"))
        assertTrue(authorizationUrl.contains("code_challenge_method=s256"))
        assertTrue(authorizationUrl.contains("redirect_to=myapp%3A%2F%2Fauth%2Fcallback"))

        val parsed = Url(authorizationUrl)
        val challenge = parsed.parameters["code_challenge"]
        assertNotNull(challenge)
        assertEquals(43, challenge.length)

        val verifier = storage.get("oauth.pkce.verifier")
        assertNotNull(verifier)
        assertEquals(43, verifier.length)
        assertEquals(challenge, base64Url(sha256(verifier.encodeToByteArray())))
    }

    @Test
    fun rejectsMismatchedCallbackUrl() = runBlocking {
        val login = WeftLogin.prepare {
            supabaseUrl = "https://example.supabase.co"
            publishableKey = "sb_publishable_test"
            redirectUri = "myapp://auth/callback"
        }
        login.initialize(JvmLoginStorage(namespace = "test", directory = tempDirectory))

        val error = assertFailsWith<LoginException> {
            login.completeOAuthSignIn("myapp://auth/other?code=abc")
        }
        assertEquals("callback_mismatch", error.errorCode)
    }

    @Test
    fun rejectsSecretAndServiceRoleKeysDuringPrepare() {
        assertFailsWith<IllegalArgumentException> {
            WeftLogin.prepare {
                supabaseUrl = "https://example.supabase.co"
                publishableKey = "sb_secret_do_not_ship"
                redirectUri = "myapp://auth/callback"
            }
        }
        assertFailsWith<IllegalArgumentException> {
            WeftLogin.prepare {
                supabaseUrl = "https://example.supabase.co"
                publishableKey = "eyJ.service_role.signature"
                redirectUri = "myapp://auth/callback"
            }
        }
    }
}
