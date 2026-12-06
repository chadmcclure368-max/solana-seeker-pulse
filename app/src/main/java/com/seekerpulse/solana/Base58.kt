package com.seekerpulse.solana

/** Pure-Kotlin Solana Base58 encoder for MWA public keys & Ed25519 signatures. */
object Base58 {
    private const val ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"

    fun encode(input: ByteArray): String {
        if (input.isEmpty()) return ""
        var zeros = 0
        while (zeros < input.size && input[zeros].toInt() == 0) {
            zeros++
        }
        val copy = input.copyOf()
        val encoded = CharArray(copy.size * 2)
        var outputStart = encoded.size
        var inputStart = zeros
        while (inputStart < copy.size) {
            var remainder = 0
            for (i in inputStart until copy.size) {
                val digit = copy[i].toInt() and 0xFF
                val temp = remainder * 256 + digit
                copy[i] = (temp / 58).toByte()
                remainder = temp % 58
            }
            if (copy[inputStart].toInt() == 0) {
                inputStart++
            }
            encoded[--outputStart] = ALPHABET[remainder]
        }
        while (outputStart < encoded.size && encoded[outputStart] == ALPHABET[0]) {
            outputStart++
        }
        repeat(zeros) {
            encoded[--outputStart] = ALPHABET[0]
        }
        return String(encoded, outputStart, encoded.size - outputStart)
    }

    fun shortAddress(addr: String): String {
        return if (addr.length > 12) "${addr.take(6)}...${addr.takeLast(5)}" else addr
    }
}
