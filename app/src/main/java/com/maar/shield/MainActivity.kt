package com.maar.shield

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val BG = 0xFF0F1115.toInt()
    private val CARD = 0xFF1B1F27.toInt()
    private val MUTED = 0xFF9AA0AE.toInt()
    private val phoneDisplay = "+44 7440 445929"
    private val waLink = "https://wa.me/447440445929"
    private lateinit var status: TextView
    private lateinit var hint: TextView
    private lateinit var hero: LinearLayout
    private lateinit var orb: TextView
    private lateinit var lockBtn: Button

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(vararg colors: Int, radius: Int = 24) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR, if (colors.size == 1) intArrayOf(colors[0], colors[0]) else colors
    ).apply { cornerRadius = dp(radius).toFloat() }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun LinearLayout.add(v: View, top: Int = 0, w: Int = -1, h: Int = -2) =
        addView(v, LinearLayout.LayoutParams(w, h).apply { topMargin = dp(top) })

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        root.add(label("MAAR Shield", 20f, Color.WHITE, true))

        hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(36), dp(24), dp(28))
        }
        orb = label("\u23FB", 56f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener { if (Unlock.enabled(this@MainActivity)) showUnlock { stopShield() } else confirmOn() }
        }
        hero.add(orb, 0, dp(148), dp(148))
        status = label("", 28f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        hero.add(status, 24)
        hint = label("", 15f, 0xDDFFFFFF.toInt()).apply { gravity = Gravity.CENTER }
        hero.add(hint, 8)
        root.add(hero, 20)

        lockBtn = Button(this).apply {
            isAllCaps = false; textSize = 16f; setTextColor(Color.WHITE)
            stateListAnimator = null
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setOnClickListener { onLockClick() }
        }
        root.add(lockBtn, 16)
        root.add(label("In VPN settings, tap the gear next to MAAR Shield and turn on \"Always-on VPN\". Keep \"Block connections without VPN\" OFF, or the internet stops.", 13f, MUTED), 10)

        root.add(label("While protection is on", 18f, Color.WHITE, true), 32)
        listOf(
            "Adult websites" to "Pornography and 18+ sites are blocked",
            "Other VPNs" to "VPN apps, searches and sites are blocked",
            "Apps and games" to "Companion AI apps and adult games are closed",
            "Removal" to "Turning off needs all 5 passwords"
        ).forEach { (title, detail) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = shape(CARD, radius = 16)
                setPadding(dp(18), dp(14), dp(18), dp(14))
            }
            card.add(label(title, 16f, Color.WHITE, true))
            card.add(label(detail, 13f, MUTED), 4)
            root.add(card, 10)
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(BG)
            fitsSystemWindows = true
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        // make sure the service is running so it can report the Always-on state
        if (Unlock.enabled(this) && VpnService.prepare(this) == null)
            startService(Intent(this, BlockerVpnService::class.java))
        refresh()
        lockBtn.postDelayed({ refresh() }, 700)
    }

    private fun onLockClick() {
        if (!Unlock.enabled(this)) {
            Toast.makeText(this, "Turn protection on first", Toast.LENGTH_SHORT).show()
        } else if (BlockerVpnService.locked()) {
            showUnlock {
                Unlock.grantUnlock(this, 90_000)
                openVpnSettings()
            }
        } else {
            Unlock.grantSetup(this, 90_000) // closes early once both switches are on
            openVpnSettings()
        }
    }

    private fun openVpnSettings() = startActivity(Intent(Settings.ACTION_VPN_SETTINGS))

    private fun refresh() {
        val on = Unlock.enabled(this)
        status.text = if (on) "Protection is on" else "Protection is off"
        hint.text = if (on) "To turn it off, tap the button and enter all 5 passwords."
            else "Tap the button to protect this phone."
        hero.background = if (on) shape(0xFF3D5AFE.toInt(), 0xFF0E9F7E.toInt(), radius = 32)
            else shape(0xFF3A2440.toInt(), 0xFF8E2F45.toInt(), radius = 32)
        orb.background = RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),
            shape(0x26FFFFFF, radius = 74).apply { setStroke(dp(if (on) 8 else 2), 0x66FFFFFF) }, null)
        orb.contentDescription = if (on) "Turn protection off" else "Turn protection on"
        lockBtn.background = RippleDrawable(ColorStateList.valueOf(0x55FFFFFF),
            shape(if (BlockerVpnService.locked()) 0xFF14533F.toInt() else 0xFF3D5AFE.toInt(), radius = 30), null)
        lockBtn.text = when {
            BlockerVpnService.cutsInternet() -> "No internet? Turn OFF Block connections"
            BlockerVpnService.locked() -> "Lock it down: ON ✓"
            else -> "Lock it down: OFF (Always-on VPN)"
        }
    }

    private fun confirmOn() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Read before turning on")
            .setMessage("Be careful: as soon as you turn this on, it blocks 18+ / pornographic websites, companion AI apps and adult games.\n\n" +
                "To turn it off you must contact $phoneDisplay on WhatsApp and you will need all 5 passwords.\n\n" +
                "While it is on, no other VPN can be connected.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("I understand, turn ON") { _, _ ->
                if (!isAdmin()) {
                    Toast.makeText(this, "Step 1: activate uninstall protection", Toast.LENGTH_LONG).show()
                    startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminName())
                        .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Stops MAAR Shield being uninstalled without the 5 passwords."))
                    return@setPositiveButton
                }
                if (!guardOn()) {
                    Toast.makeText(this, "Step 2: enable \"MAAR Shield guard\" under Installed apps, then come back and tap the power button again", Toast.LENGTH_LONG).show()
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    return@setPositiveButton
                }
                val i = VpnService.prepare(this)
                if (i != null) startActivityForResult(i, 1) else startShield()
            }.show()
    }

    @Deprecated("fine for a framework Activity")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 1 && res == RESULT_OK) startShield()
    }

    private fun adminName() = ComponentName(this, AdminReceiver::class.java)
    private fun isAdmin() = (getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager).isAdminActive(adminName())
    private fun guardOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.contains("$packageName/")
    }

    private fun startShield() {
        Unlock.setEnabled(this, true)
        startService(Intent(this, BlockerVpnService::class.java))
        refresh()
    }

    private fun showUnlock(onSuccess: () -> Unit) {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 0, 48, 0) }
        val boxes = (1..Unlock.TOTAL).map { n ->
            EditText(this).apply {
                hint = "Password $n"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFF888888.toInt())
            }.also { list.addView(it) }
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Enter all 5 passwords")
            .setMessage("To get them, message $phoneDisplay on WhatsApp.")
            .setView(ScrollView(this).apply { addView(list) })
            .setNeutralButton("Open WhatsApp") { _, _ ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waLink)))
            }
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Submit") { _, _ ->
                if (Unlock.check(boxes.map { it.text.toString() })) onSuccess()
                else { Toast.makeText(this, "All 5 passwords must be correct", Toast.LENGTH_SHORT).show(); showUnlock(onSuccess) }
            }.show()
    }

    private fun stopShield() {
        startService(Intent(this, BlockerVpnService::class.java).setAction(BlockerVpnService.ACTION_STOP))
        Unlock.setEnabled(this, false)
        try { (getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager).removeActiveAdmin(adminName()) } catch (_: Exception) {}
        Toast.makeText(this, "Protection turned off. App can now be uninstalled.", Toast.LENGTH_LONG).show()
        refresh()
        // Android keeps Always-on until it is switched off in Settings
        if (BlockerVpnService.alwaysOn()) openVpnSettings()
    }
}
