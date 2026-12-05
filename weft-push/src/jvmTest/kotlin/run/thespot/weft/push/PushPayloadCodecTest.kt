package run.thespot.weft.push

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PushPayloadCodecTest {
    @Test
    fun decodesShortEnvelopeKeys() {
        val message = PushPayloadCodec.decode(
            """
            {"messageId":"m-1","type":"chat","title":"Hi","body":"There","route":"/inbox","sentAt":"2026-12-05T12:00:00Z"}
            """.trimIndent(),
        )

        requireNotNull(message)
        assertEquals("m-1", message.messageId)
        assertEquals("chat", message.type)
        assertEquals("Hi", message.title)
        assertEquals("There", message.body)
        assertEquals("/inbox", message.route)
        assertEquals("2026-12-05T12:00:00Z", message.sentAt)
    }

    @Test
    fun decodesReservedFcmKeysAndDataPrefix() {
        val message = PushPayloadCodec.decode(
            """
            {"weft.messageId":"m-2","weft.title":"Reserved","weft.body":"Body","weft.data.orderId":"A-9"}
            """.trimIndent(),
        )

        requireNotNull(message)
        assertEquals("m-2", message.messageId)
        assertEquals("Reserved", message.title)
        assertEquals("Body", message.body)
        assertEquals(mapOf("orderId" to "A-9"), message.data)
    }

    @Test
    fun flattensNestedDataAndScalarTopLevelFields() {
        val message = PushPayloadCodec.decode(
            """
            {"title":"T","body":"B","channel":"ops","data":{"orderId":"A-1","attempt":3,"flag":true}}
            """.trimIndent(),
        )

        requireNotNull(message)
        assertEquals("A-1", message.data["orderId"])
        assertEquals("3", message.data["attempt"])
        assertEquals("true", message.data["flag"])
        assertEquals("ops", message.data["channel"])
    }

    @Test
    fun dropsObjectsAndArraysFromCustomData() {
        val message = PushPayloadCodec.decode(
            """
            {"title":"T","body":"B","nested":{"a":1},"list":[1,2],"data":{"deep":{"a":1}}}
            """.trimIndent(),
        )

        requireNotNull(message)
        assertEquals(emptyMap(), message.data)
    }

    @Test
    fun readsWebPushAlertShape() {
        val message = PushPayloadCodec.decode(
            """
            {"notification":{"title":"Alert","body":"Body"},"alert":"Fallback body"}
            """.trimIndent(),
        )

        requireNotNull(message)
        assertEquals("Alert", message.title)
        assertEquals("Body", message.body)
    }

    @Test
    fun ignoresPayloadsThatAreNotEnvelopes() {
        assertNull(PushPayloadCodec.decode(""))
        assertNull(PushPayloadCodec.decode("   "))
        assertNull(PushPayloadCodec.decode("keep-alive"))
        assertNull(PushPayloadCodec.decode("[1,2,3]"))
        assertNull(PushPayloadCodec.decode("\"text\""))
    }

    @Test
    fun ignoresLocalNotificationEchoes() {
        assertNull(PushPayloadCodec.decode("""{"weft.local":"true","title":"Echo"}"""))
    }

    @Test
    fun encodesCustomDataForTheBrowser() {
        assertEquals("{}", PushPayloadCodec.encodeData(emptyMap()))
        assertEquals(
            """{"orderId":"A-1","note":"line one"}""",
            PushPayloadCodec.encodeData(linkedMapOf("orderId" to "A-1", "note" to "line one")),
        )
    }
}
