package com.maar.shield

import android.content.Context
import java.security.MessageDigest

/** 5 unlock passwords, stored only as salted SHA-256 hashes. All needed every time. */
object Unlock {
    private const val SALT = "maar-shield-v1"
    private val HASHES = listOf(
        "a8174f989ab7c93a21e151b90df19a759da07ec2377ab021a193112451a47b32",
        "6715181ceabbf8e9800b1eb1bade7a13769b68855855aa30a5961f213fef3560",
        "a18e593406888e20e0cdb8034e0175d2bb1ef500add8d3b52ca6165cebac3785",
        "efe7ef6f1468a68b8c744473c58a34e5af59aa5e861074cdfdeaddc7a902d65e",
        "d8d1f9c5b3e0b64e644a99e4a079bc6de9159f7df772f44a21ce02a748535c75"
    )
    const val TOTAL = 5

    private fun prefs(c: Context) = c.getSharedPreferences("shield", Context.MODE_PRIVATE)

    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256").digest((SALT + s.trim().uppercase()).toByteArray())
            .joinToString("") { "%02x".format(it) }

    /** true only if all 5 are correct, each in its own box; needed every time */
    fun check(inputs: List<String>) = inputs.map { hash(it) } == HASHES

    fun enabled(c: Context) = prefs(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("enabled", v).apply()
    // "setup" opens VPN screens only until the lock is on; "unlock" is given only after all 5 passwords
    fun setupUntil(c: Context) = prefs(c).getLong("grace", 0L)
    fun unlockUntil(c: Context) = prefs(c).getLong("unlockGrace", 0L)
    fun grantSetup(c: Context, ms: Long) = prefs(c).edit()
        .putLong("grace", System.currentTimeMillis() + ms).putLong("unlockGrace", 0L).apply()
    fun grantUnlock(c: Context, ms: Long) = prefs(c).edit()
        .putLong("unlockGrace", System.currentTimeMillis() + ms).apply()
}
