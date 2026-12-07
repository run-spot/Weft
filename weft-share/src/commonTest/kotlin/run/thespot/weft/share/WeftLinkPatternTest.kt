package run.thespot.weft.share

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeftLinkPatternTest {
    private val recordPattern = WeftLinkPattern(
        scheme = "weft",
        host = "record",
        path = listOf(WeftLinkSegment.Parameter("id")),
    )

    @Test
    fun aParameterBindsTheSegment() {
        val link = WeftLink.parse("weft://record/42")

        val parameters = recordPattern.bind(link)

        assertNotNull(parameters)
        assertEquals("42", parameters.string("id"))
        assertEquals(42, parameters.int("id"))
    }

    @Test
    fun aLiteralMustMatchExactly() {
        val pattern = WeftLinkPattern(
            scheme = "weft",
            host = "record",
            path = listOf(WeftLinkSegment.Literal("detail"), WeftLinkSegment.Parameter("id")),
        )

        assertNull(pattern.bind(WeftLink.parse("weft://record/summary/42")))
        assertNotNull(pattern.bind(WeftLink.parse("weft://record/detail/42")))
    }

    @Test
    fun anAuthorityLessPatternOnlyMatchesAnAuthorityLessLink() {
        val pattern = WeftLinkPattern(
            scheme = "weft",
            host = null,
            path = listOf(WeftLinkSegment.Literal("record"), WeftLinkSegment.Parameter("id")),
        )

        assertNotNull(pattern.bind(WeftLink.parse("weft:/record/42")))
        assertNull(pattern.bind(WeftLink.parse("weft://record/42")))
    }

    @Test
    fun anIntegerParameterThatIsNotANumberDoesNotBind() {
        val pattern = WeftLinkPattern(
            scheme = "weft",
            host = "record",
            path = listOf(WeftLinkSegment.Parameter("id", WeftLinkParameterType.Integer)),
        )

        assertNull(pattern.bind(WeftLink.parse("weft://record/abc")))
        assertEquals(
            "42",
            pattern.bind(WeftLink.parse("weft://record/42"))?.string("id"),
        )
    }

    @Test
    fun aFlagParameterAcceptsOnlyTheFlagLiterals() {
        val pattern = WeftLinkPattern(
            scheme = "weft",
            host = "record",
            path = listOf(WeftLinkSegment.Parameter("shared", WeftLinkParameterType.Flag)),
        )

        assertEquals(true, pattern.bind(WeftLink.parse("weft://record/true"))?.flag("shared"))
        assertEquals(true, pattern.bind(WeftLink.parse("weft://record/1"))?.flag("shared"))
        assertEquals(false, pattern.bind(WeftLink.parse("weft://record/0"))?.flag("shared"))
        assertNull(pattern.bind(WeftLink.parse("weft://record/maybe")))
    }

    @Test
    fun aRequiredQueryKeyDecidesTheMatch() {
        val pattern = WeftLinkPattern(
            scheme = "weft",
            host = "record",
            path = listOf(WeftLinkSegment.Parameter("id")),
            requiredQuery = setOf("source"),
        )

        assertNull(pattern.bind(WeftLink.parse("weft://record/42")))
        val bound = pattern.bind(WeftLink.parse("weft://record/42?source=push"))
        assertEquals("push", bound?.query("source"))
    }

    @Test
    fun theQueryTravelsWithTheBinding() {
        val bound = recordPattern.bind(WeftLink.parse("weft://record/42?tag=a&tag=b"))

        assertEquals(listOf("a", "b"), bound?.queryAll("tag"))
        assertNull(bound?.query("missing"))
    }

    @Test
    fun aPatternNeedsAHostOrAPath() {
        assertFailsWith<IllegalArgumentException> {
            WeftLinkPattern(scheme = "weft", host = null, path = emptyList())
        }
    }

    @Test
    fun aPatternCannotBindOneNameTwice() {
        assertFailsWith<IllegalArgumentException> {
            WeftLinkPattern(
                scheme = "weft",
                host = "record",
                path = listOf(
                    WeftLinkSegment.Parameter("id"),
                    WeftLinkSegment.Parameter("id"),
                ),
            )
        }
    }

    @Test
    fun theLiteralCountRanksThePattern() {
        val literalHeavy = WeftLinkPattern(
            scheme = "weft",
            host = "record",
            path = listOf(WeftLinkSegment.Literal("detail"), WeftLinkSegment.Parameter("id")),
        )

        assertTrue(literalHeavy.literalCount == 1)
        assertTrue(recordPattern.literalCount == 0)
    }

    @Test
    fun twoPatternsWithTheSameShapeShareAnAmbiguityKey() {
        val renamed = WeftLinkPattern(
            scheme = "weft",
            host = "record",
            path = listOf(WeftLinkSegment.Parameter("recordId")),
        )

        assertEquals(ambiguityKey(recordPattern), ambiguityKey(renamed))
    }
}
