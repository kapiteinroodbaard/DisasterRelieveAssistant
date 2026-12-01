package org.disasterrelieveassistant.sync.relay

import org.disasterrelieveassistant.core.crypto.Crypto
import java.math.BigInteger

/**
 * BIP-340 Schnorr-handtekeningen over secp256k1, voor Nostr-events. Eenvoudige BigInteger-implementatie zonder
 * bescherming tegen timing-aanvallen: we gebruiken alleen wegwerpsleutels (één per batch), dus er valt niets te lekken.
 */
object Schnorr {
    private val P = BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEFFFFFC2F", 16)
    private val N = BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141", 16)
    private val G = Point(
        BigInteger("79BE667EF9DCBBAC55A06295CE870B07029BFCDB2DCE28D959F2815B16F81798", 16),
        BigInteger("483ADA7726A3C4655DA4FBFC0E1108A8FD17B448A68554199C47D08FFB10D4B8", 16),
    )
    private val SEVEN = BigInteger.valueOf(7)

    private class Point(val x: BigInteger, val y: BigInteger)

    private fun add(a: Point?, b: Point?): Point? {
        if (a == null) return b
        if (b == null) return a
        if (a.x == b.x && a.y != b.y) return null
        val lam = if (a.x == b.x) {
            BigInteger.valueOf(3).multiply(a.x.pow(2)).multiply(a.y.shiftLeft(1).modInverse(P)).mod(P)
        } else {
            b.y.subtract(a.y).multiply(b.x.subtract(a.x).modInverse(P)).mod(P)
        }
        val x = lam.pow(2).subtract(a.x).subtract(b.x).mod(P)
        return Point(x, lam.multiply(a.x.subtract(x)).subtract(a.y).mod(P))
    }

    private fun mul(p: Point?, k: BigInteger): Point? {
        var r: Point? = null
        var q = p
        for (i in 0 until k.bitLength()) {
            if (k.testBit(i)) r = add(r, q)
            q = add(q, q)
        }
        return r
    }

    private fun bytes(x: BigInteger): ByteArray {
        val b = x.toByteArray()
        return when {
            b.size == 32 -> b
            b.size > 32 -> b.copyOfRange(b.size - 32, b.size)
            else -> ByteArray(32 - b.size) + b
        }
    }

    private fun int(b: ByteArray) = BigInteger(1, b)

    private fun liftX(x: BigInteger): Point? {
        if (x >= P) return null
        val c = x.modPow(BigInteger.valueOf(3), P).add(SEVEN).mod(P)
        val y = c.modPow(P.add(BigInteger.ONE).shiftRight(2), P)
        if (y.modPow(BigInteger.TWO, P) != c) return null
        return Point(x, if (y.testBit(0)) P.subtract(y) else y)
    }

    private fun taggedHash(tag: String, msg: ByteArray): ByteArray {
        val t = Crypto.sha256(tag.toByteArray())
        return Crypto.sha256(t + t + msg)
    }

    /** Nieuwe willekeurige privésleutel (32 bytes). */
    fun newPrivateKey(): ByteArray {
        while (true) {
            val k = Crypto.randomBytes(32)
            val d = int(k)
            if (d.signum() > 0 && d < N) return k
        }
    }

    /** X-coördinaat van de publieke sleutel (32 bytes). */
    fun publicKey(privateKey: ByteArray): ByteArray = bytes(mul(G, int(privateKey))!!.x)

    fun sign(privateKey: ByteArray, msg: ByteArray, aux: ByteArray = Crypto.randomBytes(32)): ByteArray {
        val d0 = int(privateKey)
        require(d0.signum() > 0 && d0 < N) { "ongeldige privésleutel" }
        val pk = mul(G, d0)!!
        val d = if (pk.y.testBit(0)) N.subtract(d0) else d0
        val t = bytes(d).also { val h = taggedHash("BIP0340/aux", aux); for (i in it.indices) it[i] = (it[i].toInt() xor h[i].toInt()).toByte() }
        val k0 = int(taggedHash("BIP0340/nonce", t + bytes(pk.x) + msg)).mod(N)
        require(k0.signum() != 0) { "nonce is nul" }
        val r = mul(G, k0)!!
        val k = if (r.y.testBit(0)) N.subtract(k0) else k0
        val e = int(taggedHash("BIP0340/challenge", bytes(r.x) + bytes(pk.x) + msg)).mod(N)
        return bytes(r.x) + bytes(k.add(e.multiply(d)).mod(N))
    }

    fun verify(publicKey: ByteArray, msg: ByteArray, sig: ByteArray): Boolean {
        if (publicKey.size != 32 || sig.size != 64) return false
        val pk = liftX(int(publicKey)) ?: return false
        val r = int(sig.copyOfRange(0, 32))
        val s = int(sig.copyOfRange(32, 64))
        if (r >= P || s >= N) return false
        val e = int(taggedHash("BIP0340/challenge", sig.copyOfRange(0, 32) + publicKey + msg)).mod(N)
        val point = add(mul(G, s), mul(pk, N.subtract(e))) ?: return false
        return !point.y.testBit(0) && point.x == r
    }
}
