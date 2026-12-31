package com.maar.shield

import android.content.Context
import java.security.MessageDigest

/** 5 unlock passwords, stored only as salted SHA-256 hashes. All needed every time. */
object Unlock {
    private const val SALT = "maar-shield-v1"
    private val HASHES = listOf(
        "c1b8a1fa784ceaf1ee4d999265a600c474750c36ffd70ddb5caebbce6abcbbb9",
        "f73ce284518c33b991cefefc0be1bf85bee239191d70863d3f5238127d3b8d56",
        "d927ba07020d240ecaa517f2273c86acb4672c965ebbcacfb0bcb3157e1937af",
        "926b089a63e4aa4956b0d7b58b04154b38d763afa997a09fb6527bce1e49a106",
        "ed3af4880966bba288ab2159be69d88b9dd601d81b3bc652057fe5b7060d6edd"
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
