package run.thespot.weft.analytics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeftAnalyticsRulesTest {
    private val rules = WeftAnalyticsRules()

    @Test
    fun anEventInsideEveryLimitIsAcceptedWithoutViolations() {
        val outcome = rules.normalize(
            WeftAnalyticsEvent(
                name = "share_tapped",
                parameters = mapOf(
                    "kind" to WeftAnalyticsValue.Text("record"),
                    "count" to WeftAnalyticsValue.Integer(3),
                    "ratio" to WeftAnalyticsValue.Decimal(0.5),
                    "first" to WeftAnalyticsValue.Flag(true),
                ),
            ),
        )

        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(outcome)
        assertEquals(emptyList(), accepted.violations)
        assertEquals(4, accepted.value.parameters.size)
        assertEquals(WeftAnalyticsValue.Integer(3), accepted.value.parameters["count"])
    }

    @Test
    fun anEventNameOfExactlyFortyCharactersIsAccepted() {
        val name = "a".repeat(WeftAnalyticsRules.MAX_EVENT_NAME_LENGTH)
        assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(rules.normalize(WeftAnalyticsEvent(name)))
    }

    @Test
    fun anEventNamePastFortyCharactersIsRejected() {
        val outcome = rules.normalize(
            WeftAnalyticsEvent("a".repeat(WeftAnalyticsRules.MAX_EVENT_NAME_LENGTH + 1)),
        )

        val rejected = assertIs<WeftAnalyticsOutcome.Rejected>(outcome)
        assertEquals(WeftAnalyticsRule.EventName, rejected.violations.single().rule)
    }

    @Test
    fun anEventNameThatDoesNotStartWithALetterIsRejected() {
        val rejected = assertIs<WeftAnalyticsOutcome.Rejected>(rules.normalize(WeftAnalyticsEvent("1_tap")))
        assertEquals(WeftAnalyticsRule.EventName, rejected.violations.single().rule)
    }

    @Test
    fun aReservedPrefixIsRejected() {
        val rejected = assertIs<WeftAnalyticsOutcome.Rejected>(
            rules.normalize(WeftAnalyticsEvent("firebase_custom")),
        )
        assertTrue(rejected.violations.single().detail.contains("reserved"))
    }

    @Test
    fun anAutomaticallyCollectedEventNameIsRejected() {
        val rejected = assertIs<WeftAnalyticsOutcome.Rejected>(rules.normalize(WeftAnalyticsEvent("session_start")))
        assertTrue(rejected.violations.single().detail.contains("collected automatically"))
    }

    @Test
    fun parametersPastTwentyFiveAreDropped() {
        val parameters = (1..27).associate { index ->
            "p$index" to WeftAnalyticsValue.Integer(index.toLong())
        }

        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(
            rules.normalize(WeftAnalyticsEvent("many_parameters", parameters)),
        )
        assertEquals(WeftAnalyticsRules.MAX_PARAMETER_COUNT, accepted.value.parameters.size)
        assertTrue(accepted.violations.any { it.rule == WeftAnalyticsRule.EventParameterCount })
        assertNull(accepted.value.parameters["p27"])
    }

    @Test
    fun aParameterWithAnInvalidNameIsDroppedAndTheRestKept() {
        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(
            rules.normalize(
                WeftAnalyticsEvent(
                    "mixed",
                    mapOf(
                        "good" to WeftAnalyticsValue.Integer(1),
                        "bad name" to WeftAnalyticsValue.Integer(2),
                    ),
                ),
            ),
        )

        assertEquals(setOf("good"), accepted.value.parameters.keys)
        assertEquals(WeftAnalyticsRule.EventParameter, accepted.violations.single().rule)
    }

    @Test
    fun aLongTextValueIsTruncatedToTheParameterLimit() {
        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(
            rules.normalize(
                WeftAnalyticsEvent(
                    "long_text",
                    mapOf("label" to WeftAnalyticsValue.Text("x".repeat(140))),
                ),
            ),
        )

        val label = assertIs<WeftAnalyticsValue.Text>(accepted.value.parameters["label"])
        assertEquals(WeftAnalyticsRules.MAX_PARAMETER_TEXT_LENGTH, label.value.length)
        assertEquals(WeftAnalyticsRule.ParameterValue, accepted.violations.single().rule)
    }

    @Test
    fun theLongTextParametersKeepTheirOwnLimits() {
        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(
            rules.normalize(
                WeftAnalyticsEvent(
                    "page",
                    mapOf(
                        "page_title" to WeftAnalyticsValue.Text("t".repeat(250)),
                        "page_location" to WeftAnalyticsValue.Text("l".repeat(950)),
                    ),
                ),
            ),
        )

        assertEquals(250, assertIs<WeftAnalyticsValue.Text>(accepted.value.parameters["page_title"]).value.length)
        assertEquals(950, assertIs<WeftAnalyticsValue.Text>(accepted.value.parameters["page_location"]).value.length)
        assertEquals(emptyList(), accepted.violations)
    }

    @Test
    fun controlCharactersAreRemoved() {
        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(
            rules.normalize(
                WeftAnalyticsEvent(
                    "control",
                    mapOf("value" to WeftAnalyticsValue.Text("a\u0000b\u0007c")),
                ),
            ),
        )

        assertEquals("abc", assertIs<WeftAnalyticsValue.Text>(accepted.value.parameters["value"]).value)
    }

    @Test
    fun userPropertiesPastTwentyFiveAreDropped() {
        val properties = (1..26).associate { index -> "property$index" to WeftAnalyticsValue.of(index) }

        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<Map<String, WeftAnalyticsValue>>>(
            rules.normalizeUserProperties(properties),
        )

        assertEquals(WeftAnalyticsRules.MAX_USER_PROPERTY_COUNT, accepted.value.size)
        assertEquals(WeftAnalyticsRule.UserPropertyCount, accepted.violations.single().rule)
    }

    @Test
    fun aUserIdentifierPastTheLimitIsTruncated() {
        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsIdentity>>(
            rules.normalize(WeftAnalyticsIdentity("u".repeat(300))),
        )

        assertEquals(WeftAnalyticsRules.MAX_USER_ID_LENGTH, accepted.value.userId.length)
        assertEquals(WeftAnalyticsRule.UserId, accepted.violations.single().rule)
    }

    @Test
    fun aScreenFollowsTheEventNameRules() {
        val rejected = assertIs<WeftAnalyticsOutcome.Rejected>(
            rules.normalize(WeftAnalyticsScreen("screen view with spaces")),
        )
        assertEquals(WeftAnalyticsRule.EventName, rejected.violations.single().rule)
    }

    @Test
    fun strictOffKeepsTheRepairedValueButReportsNothing() {
        val quiet = WeftAnalyticsRules(strict = false)

        val accepted = assertIs<WeftAnalyticsOutcome.Accepted<WeftAnalyticsEvent>>(
            quiet.normalize(
                WeftAnalyticsEvent("quiet", mapOf("label" to WeftAnalyticsValue.Text("x".repeat(120)))),
            ),
        )

        assertEquals(emptyList(), accepted.violations)
        assertEquals(
            WeftAnalyticsRules.MAX_PARAMETER_TEXT_LENGTH,
            assertIs<WeftAnalyticsValue.Text>(accepted.value.parameters["label"]).value.length,
        )
    }

    @Test
    fun failFastTurnsAViolationIntoAnException() {
        val strictRules = WeftAnalyticsRules(failFast = true)

        assertFailsWith<IllegalArgumentException> {
            strictRules.normalize(WeftAnalyticsEvent("firebase_custom"))
        }
    }
}
