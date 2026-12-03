package run.thespot.weft.login

import kotlin.test.Test
import kotlin.test.assertEquals

class Sha256Test {
    @Test
    fun matchesFips1804ShortVectors() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            sha256(ByteArray(0)).toLowerHex(),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256("abc".encodeToByteArray()).toLowerHex(),
        )
    }

    @Test
    fun matchesRfc7636AppendixBPkcePair() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val challenge = base64Url(sha256(verifier.encodeToByteArray()))
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", challenge)
    }

    @Test
    fun handlesBlockBoundariesAndMultiBlockInputs() {
        assertEquals(
            "b35439a4ac6f0948b6d6f9e3c6af0f5f590ce20f1bde7090ef7970686ec6738a",
            sha256("a".repeat(56).encodeToByteArray()).toLowerHex(),
        )
        assertEquals(
            "ffe054fe7ae0cb6dc65c3af9b61d5209f439851db43d0ba5997337df154668eb",
            sha256("a".repeat(64).encodeToByteArray()).toLowerHex(),
        )
        assertEquals(
            "295cbb667c2d2380418d4c7576c666c4f1690de2a2433f0e301bd5923377f8ed",
            sha256("0123456789".repeat(20).encodeToByteArray()).toLowerHex(),
        )
    }

    @Test
    fun encodesBase64UrlWithoutPaddingAcrossTrailingByteCounts() {
        assertEquals("", base64Url(ByteArray(0)))
        assertEquals("Zg", base64Url("f".encodeToByteArray()))
        assertEquals("Zm8", base64Url("fo".encodeToByteArray()))
        assertEquals("Zm9v", base64Url("foo".encodeToByteArray()))
        assertEquals("Zm9vYg", base64Url("foob".encodeToByteArray()))
        assertEquals("Zm9vYmE", base64Url("fooba".encodeToByteArray()))
        assertEquals("Zm9vYmFy", base64Url("foobar".encodeToByteArray()))
        assertEquals("-_-_", base64Url(byteArrayOf(0xfb.toByte(), 0xff.toByte(), 0xbf.toByte())))
    }

    private fun ByteArray.toLowerHex(): String {
        val hexDigits = "0123456789abcdef"
        val builder = StringBuilder(size * 2)
        for (byte in this) {
            val unsigned = byte.toInt() and 0xff
            builder.append(hexDigits[unsigned ushr 4])
            builder.append(hexDigits[unsigned and 0x0f])
        }
        return builder.toString()
    }
}
