package com.maar.shield

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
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
    private val phoneDisplay = "+44 7440 445929"
    private val waLink = "https://wa.me/447440445929"
    private lateinit var status: TextView
    private lateinit var onBtn: Button
    private lateinit var offBtn: Button
    private lateinit var lockBtn: Button

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(56, 140, 56, 56)
            setBackgroundColor(0xFF0F0F1A.toInt())
        }
        fun tv(t: String, size: Float, color: Int) = TextView(this).apply {
            text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }
        root.addView(tv("MAAR Shield", 30f, 0xFFFFFFFF.toInt()))
        root.addView(tv("Blocks pornography, 18+ websites, companion AI apps and adult games on this device.", 15f, 0xFFB0B0C8.toInt()))
        status = tv("", 22f, 0xFF4ADE80.toInt()).also { root.addView(it) }
        onBtn = Button(this).apply { text = "Turn ON"; setOnClickListener { confirmOn() } }
        offBtn = Button(this).apply { text = "Turn OFF"; setOnClickListener { showUnlock { stopShield() } } }
        lockBtn = Button(this).apply { setOnClickListener { onLockClick() } }
        root.addView(onBtn); root.addView(offBtn); root.addView(lockBtn)
        root.addView(tv("Tip: in VPN settings tap the gear next to MAAR Shield and enable " +
            "\"Always-on VPN\" and \"Block connections without VPN\".", 13f, 0xFF8888A8.toInt()))
        setContentView(root)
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
            Toast.makeText(this, "Tap Turn ON first", Toast.LENGTH_SHORT).show()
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
        status.text = if (on) "Protection is ON" else "Protection is OFF"
        status.setTextColor(if (on) 0xFF4ADE80.toInt() else 0xFFF87171.toInt())
        onBtn.isEnabled = !on
        offBtn.isEnabled = on
        lockBtn.text = when {
            BlockerVpnService.locked() -> "Lock it down: ON ✓"
            BlockerVpnService.alwaysOn() -> "Lock it down: also turn on Block connections"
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
                    Toast.makeText(this, "Step 2: enable \"MAAR Shield guard\" under Installed apps, then come back and tap Turn ON again", Toast.LENGTH_LONG).show()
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
