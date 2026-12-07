package run.thespot.weft.share

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeftLinkTest {
    @Test
    fun aLinkWithAnAuthorityKeepsItsHost() {
        val link = WeftLink.parse("weft://record/42")

        assertEquals("weft", link.scheme)
        assertEquals("record", link.host)
        assertEquals(listOf("42"), link.path)
        assertNull(link.port)
        assertNull(link.fragment)
    }

    @Test
    fun anAuthorityLessLinkIsADifferentShape() {
        val link = WeftLink.parse("weft:/record/42")

        assertEquals("weft", link.scheme)
        assertNull(link.host)
        assertEquals(listOf("record", "42"), link.path)
    }

    @Test
    fun theSchemeAndHostAreLowercased() {
        val link = WeftLink.parse("HTTPS://Weft.RunTheSpot.COM/Record/42")

        assertEquals("https", link.scheme)
        assertEquals("weft.runthespot.com", link.host)
        assertEquals(listOf("Record", "42"), link.path)
    }

    @Test
    fun theDefaultPortIsNormalizedAway() {
        assertNull(WeftLink.parse("https://weft.runthespot.com:443/record").port)
        assertNull(WeftLink.parse("http://weft.runthespot.com:80/record").port)
        assertEquals(8443, WeftLink.parse("https://weft.runthespot.com:8443/record").port)
    }

    @Test
    fun pathSegmentsArePercentDecodedAsUtf8() {
        val link = WeftLink.parse("weft://record/a%20b/%ED%95%9C")

        assertEquals(listOf("a b", "한"), link.path)
    }

    @Test
    fun repeatedQueryKeysKeepEveryValueInOrder() {
        val link = WeftLink.parse("weft://record/42?tag=a&tag=b&empty=&flag")

        assertEquals(listOf("a", "b"), link.queryParameters("tag"))
        assertEquals(listOf(""), link.queryParameters("empty"))
        assertEquals(listOf(""), link.queryParameters("flag"))
        assertEquals(listOf("tag", "empty", "flag"), link.query.keys.toList())
    }

    @Test
    fun theFragmentIsPreservedAndNotDecoded() {
        val link = WeftLink.parse("weft://record/42?x=1#section%20one")

        assertEquals("section%20one", link.fragment)
        assertEquals("1", link.queryParameter("x"))
    }

    @Test
    fun anEmptyStringIsEmpty() {
        val failure = assertFailsWith<WeftLinkException> { WeftLink.parse("") }

        assertEquals(WeftLinkFailure.Empty, failure.failure)
    }

    @Test
    fun aRelativeTokenHasNoScheme() {
        val failure = assertFailsWith<WeftLinkException> { WeftLink.parse("record/42") }

        assertEquals(WeftLinkFailure.MissingScheme, failure.failure)
    }

    @Test
    fun aSchemeWithoutANameIsMalformed() {
        val failure = assertFailsWith<WeftLinkException> { WeftLink.parse("://record/42") }

        assertEquals(WeftLinkFailure.MalformedLink, failure.failure)
    }

    @Test
    fun aNonNumericPortIsInvalid() {
        val failure = assertFailsWith<WeftLinkException> {
            WeftLink.parse("weft://record:port/42")
        }

        assertEquals(WeftLinkFailure.InvalidPort, failure.failure)
    }

    @Test
    fun aBrokenPercentEscapeIsInvalid() {
        val failure = assertFailsWith<WeftLinkException> {
            WeftLink.parse("weft://record/%zz")
        }

        assertEquals(WeftLinkFailure.InvalidPercentEncoding, failure.failure)
    }

    @Test
    fun aTruncatedPercentEscapeIsInvalid() {
        val failure = assertFailsWith<WeftLinkException> {
            WeftLink.parse("weft://record/42%2")
        }

        assertEquals(WeftLinkFailure.InvalidPercentEncoding, failure.failure)
    }

    @Test
    fun parseOrNullAnswersInsteadOfThrowing() {
        assertNull(WeftLink.parseOrNull("record/42"))
        assertTrue(WeftLink.parseOrNull("weft://record/42") != null)
    }

    @Test
    fun theCanonicalTextParsesBackToTheSameLink() {
        val raw = "weft://record/42/a%20b?tag=a&tag=b#part"
        val first = WeftLink.parse(raw)
        val second = WeftLink.parse(first.toUriString())

        assertEquals(first.copy(raw = ""), second.copy(raw = ""))
        assertEquals(listOf("42", "a b"), second.path)
        assertEquals(listOf("a", "b"), second.queryParameters("tag"))
        assertEquals("part", second.fragment)
    }

    @Test
    fun anAuthorityLessLinkRoundTripsThroughItsCanonicalText() {
        val first = WeftLink.parse("weft:/record/42")
        val second = WeftLink.parse(first.toUriString())

        assertEquals(first.copy(raw = ""), second.copy(raw = ""))
        assertNull(second.host)
        assertEquals(listOf("record", "42"), second.path)
    }
}
