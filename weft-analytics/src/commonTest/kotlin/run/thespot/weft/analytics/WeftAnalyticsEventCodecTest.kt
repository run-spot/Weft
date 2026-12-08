package run.thespot.weft.analytics

import kotlin.test.Test
import kotlin.test.assertEquals

class WeftAnalyticsEventCodecTest {
    @Test
    fun anEventRoundTripsThroughJson() {
        val event = WeftAnalyticsEvent(
            name = "share_tapped",
            parameters = mapOf(
                "kind" to WeftAnalyticsValue.Text("record"),
                "count" to WeftAnalyticsValue.Integer(2),
                "ratio" to WeftAnalyticsValue.Decimal(0.5),
                "first" to WeftAnalyticsValue.Flag(true),
            ),
        )

        val decoded = WeftAnalyticsEventCodec.decode(WeftAnalyticsEventCodec.encode(event))

        assertEquals(event, decoded)
    }

    @Test
    fun anEventWithoutParametersRoundTrips() {
        val decoded = WeftAnalyticsEventCodec.decode(
            WeftAnalyticsEventCodec.encode(WeftAnalyticsEvent("bare")),
        )

        assertEquals(WeftAnalyticsEvent("bare"), decoded)
    }

    @Test
    fun theEncodedShapeIsTheDocumentedOne() {
        val json = WeftAnalyticsEventCodec.encode(
            WeftAnalyticsEvent("tapped", mapOf("kind" to WeftAnalyticsValue.Text("record"))),
        )

        assertEquals("""{"name":"tapped","parameters":{"kind":"record"}}""", json)
    }

    @Test
    fun aQuotedValueSurvivesEncoding() {
        val event = WeftAnalyticsEvent("quoted", mapOf("text" to WeftAnalyticsValue.Text("a \"b\" c")))

        assertEquals(event, WeftAnalyticsEventCodec.decode(WeftAnalyticsEventCodec.encode(event)))
    }

    @Test
    fun parametersEncodeAsAnObject() {
        val json = WeftAnalyticsEventCodec.encodeParameters(mapOf("a" to WeftAnalyticsValue.of(1)))

        assertEquals("""{"a":1}""", json)
    }
}
