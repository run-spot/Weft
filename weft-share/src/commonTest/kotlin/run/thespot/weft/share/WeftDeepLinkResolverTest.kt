package run.thespot.weft.share

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal data class RecordRoute(val id: String) : NavKey

internal data class NumberedRoute(val id: Long) : NavKey

internal data class SectionRoute(val section: String, val source: String?) : NavKey

internal class RecordDeepLinks(
    private val failOnRoute: Boolean = false,
) : WeftDeepLinkEntry {
    override val deepLinks: List<WeftDeepLink<out NavKey>> = listOf(
        weftDeepLink<RecordRoute>(
            WeftLinkPattern(
                scheme = "weft",
                host = "record",
                path = listOf(WeftLinkSegment.Parameter("id")),
            ),
        ) { parameters ->
            if (failOnRoute) error("the record route builder failed")
            parameters.string("id")?.let(::RecordRoute)
        },
        weftDeepLink<RecordRoute>(
            WeftLinkPattern(
                scheme = "https",
                host = "weft.runthespot.com",
                path = listOf(
                    WeftLinkSegment.Literal("record"),
                    WeftLinkSegment.Parameter("id"),
                ),
            ),
        ) { parameters -> parameters.string("id")?.let(::RecordRoute) },
    )
}

internal class NumberDeepLinks : WeftDeepLinkEntry {
    override val deepLinks: List<WeftDeepLink<out NavKey>> = listOf(
        weftDeepLink<NumberedRoute>(
            WeftLinkPattern(
                scheme = "weft",
                host = "n",
                path = listOf(WeftLinkSegment.Parameter("id", WeftLinkParameterType.Long)),
            ),
        ) { parameters -> parameters.long("id")?.let(::NumberedRoute) },
    )
}

internal class SectionDeepLinks : WeftDeepLinkEntry {
    override val deepLinks: List<WeftDeepLink<out NavKey>> = listOf(
        weftDeepLink<SectionRoute>(
            WeftLinkPattern(
                scheme = "weft",
                host = "section",
                path = listOf(WeftLinkSegment.Parameter("name")),
                requiredQuery = setOf("source"),
            ),
        ) { parameters ->
            parameters.string("name")?.let { SectionRoute(it, parameters.query("source")) }
        },
    )
}

class WeftDeepLinkResolverTest {
    private val resolver = WeftDeepLinkResolver(
        entries = listOf(RecordDeepLinks(), NumberDeepLinks(), SectionDeepLinks()),
        config = WeftDeepLinkConfig(httpsHosts = setOf("weft.runthespot.com")),
    )

    @Test
    fun aCustomSchemeLinkResolvesToItsRoute() {
        val resolution = resolver.resolve("weft://record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("42"), resolution.route)
        assertEquals(WeftDeepLinkMode.Push, resolution.deepLink.mode)
    }

    @Test
    fun aUniversalLinkToAnOwnedHostResolves() {
        val resolution = resolver.resolve("https://weft.runthespot.com/record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("42"), resolution.route)
    }

    @Test
    fun anHttpLinkMatchesTheHttpsPattern() {
        val resolution = resolver.resolve("http://weft.runthespot.com/record/7")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("7"), resolution.route)
    }

    @Test
    fun aWebLinkToAForeignHostIsNotALink() {
        val resolution = resolver.resolve("https://example.com/record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Unhandled)
        assertEquals(WeftDeepLinkMiss.NotALink, resolution.miss)
    }

    @Test
    fun anUnknownSchemeIsASchemeMiss() {
        val resolution = resolver.resolve("other://record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Unhandled)
        assertEquals(WeftDeepLinkMiss.NoSchemeMatch, resolution.miss)
    }

    @Test
    fun anUnknownHostIsAHostMiss() {
        val resolution = resolver.resolve("weft://elsewhere/42")

        assertTrue(resolution is WeftDeepLinkResolution.Unhandled)
        assertEquals(WeftDeepLinkMiss.HostMismatch, resolution.miss)
    }

    @Test
    fun anUnknownPathIsAPathMiss() {
        val resolution = resolver.resolve("weft://record/42/detail")

        assertTrue(resolution is WeftDeepLinkResolution.Unhandled)
        assertEquals(WeftDeepLinkMiss.PathMismatch, resolution.miss)
    }

    @Test
    fun aMissingRequiredQueryKeyIsReportedAsSuch() {
        val resolution = resolver.resolve("weft://section/news")

        assertTrue(resolution is WeftDeepLinkResolution.Unhandled)
        assertEquals(WeftDeepLinkMiss.QueryRequired, resolution.miss)
    }

    @Test
    fun aRequiredQueryKeyBindsTheRoute() {
        val resolution = resolver.resolve("weft://section/news?source=push")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(SectionRoute("news", "push"), resolution.route)
    }

    @Test
    fun aTypedParameterThatDoesNotConvertIsRejected() {
        val resolution = resolver.resolve("weft://n/not-a-number")

        assertTrue(resolution is WeftDeepLinkResolution.Rejected)
        assertEquals(WeftDeepLinkFailure.InvalidParameter, resolution.failure)
        assertEquals("id", resolution.detail)
    }

    @Test
    fun aMalformedLinkIsRejected() {
        val resolution = resolver.resolve("record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Rejected)
        assertEquals(WeftDeepLinkFailure.MalformedLink, resolution.failure)
        assertEquals(null, resolution.link)
    }

    @Test
    fun aRouteBuilderThatThrowsIsRejectedNotCrashed() {
        val throwing = WeftDeepLinkResolver(
            entries = listOf(RecordDeepLinks(failOnRoute = true)),
        )

        val resolution = throwing.resolve("weft://record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Rejected)
        assertEquals(WeftDeepLinkFailure.RouteBuildFailed, resolution.failure)
    }

    @Test
    fun theResultDoesNotDependOnTheEntryOrder() {
        val entries = listOf(RecordDeepLinks(), NumberDeepLinks(), SectionDeepLinks())
        val orderings = listOf(
            entries,
            entries.reversed(),
            listOf(entries[1], entries[2], entries[0]),
        )

        val routes = orderings.map { ordering ->
            val candidate = WeftDeepLinkResolver(
                entries = ordering,
                config = WeftDeepLinkConfig(httpsHosts = setOf("weft.runthespot.com")),
            ).resolve("weft://record/42")
            (candidate as WeftDeepLinkResolution.Resolved).route
        }

        assertEquals(listOf<NavKey>(RecordRoute("42"), RecordRoute("42"), RecordRoute("42")), routes)
    }

    @Test
    fun twoPatternsThatMatchTheSameLinksAreRefused() {
        assertFailsWith<IllegalArgumentException> {
            WeftDeepLinkResolver(
                entries = listOf(RecordDeepLinks(), RecordDeepLinks()),
            )
        }
    }

    @Test
    fun aLongerLiteralPatternWinsOverAShorterOne() {
        val entry = object : WeftDeepLinkEntry {
            override val deepLinks: List<WeftDeepLink<out NavKey>> = listOf(
                weftDeepLink<RecordRoute>(
                    WeftLinkPattern(
                        scheme = "weft",
                        host = "record",
                        path = listOf(
                            WeftLinkSegment.Parameter("first"),
                            WeftLinkSegment.Parameter("second"),
                        ),
                    ),
                ) { RecordRoute("generic") },
                weftDeepLink<RecordRoute>(
                    WeftLinkPattern(
                        scheme = "weft",
                        host = "record",
                        path = listOf(
                            WeftLinkSegment.Literal("detail"),
                            WeftLinkSegment.Parameter("id"),
                        ),
                    ),
                ) { parameters -> parameters.string("id")?.let(::RecordRoute) },
            )
        }
        val candidate = WeftDeepLinkResolver(entries = listOf(entry))

        val resolution = candidate.resolve("weft://record/detail/42")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("42"), resolution.route)
    }

    @Test
    fun anAbsolutePushRouteIsParsedAsWritten() {
        val resolution = resolver.resolvePushRoute("weft://record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("42"), resolution.route)
    }

    @Test
    fun aPushRouteWithALeadingSlashIsPromoted() {
        val resolution = resolver.resolvePushRoute("/record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("42"), resolution.route)
    }

    @Test
    fun aBarePushTokenIsPromotedWithTheDefaultScheme() {
        val resolution = resolver.resolvePushRoute("record/42")

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(RecordRoute("42"), resolution.route)
    }

    @Test
    fun thePushDataBecomesQueryValues() {
        val resolution = resolver.resolvePushRoute("section/news", mapOf("source" to "push"))

        assertTrue(resolution is WeftDeepLinkResolution.Resolved)
        assertEquals(SectionRoute("news", "push"), resolution.route)
    }

    @Test
    fun anEmptyPushRouteIsRejected() {
        val resolution = resolver.resolvePushRoute("   ")

        assertTrue(resolution is WeftDeepLinkResolution.Rejected)
        assertEquals(WeftDeepLinkFailure.MalformedLink, resolution.failure)
    }
}
