package io.github.cryptorodeo.bouncer.otp

object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** Upper-cases and drops the spaces and '=' padding that people often paste in. */
    fun normalize(input: String): String = input.uppercase().filterNot { it == ' ' || it == '=' }

    fun isValid(input: String): Boolean =
        runCatching { decode(input) }.getOrNull()?.isNotEmpty() == true

    fun decode(input: String): ByteArray {
        var buffer = 0
        var bitsLeft = 0
        val output = ArrayList<Byte>()

        for (char in normalize(input)) {
            val value = ALPHABET.indexOf(char)
            require(value >= 0) { "Invalid Base32 character: $char" }

            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                output.add((buffer shr bitsLeft).toByte())
            }
        }
        return output.toByteArray()
    }
}
