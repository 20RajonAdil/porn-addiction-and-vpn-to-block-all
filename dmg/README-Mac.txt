MAAR Shield for Mac
====================
What this is: a Mac equivalent of the Android app, same idea (filtered DNS,
password-locked off switch via WhatsApp), adapted to what a Mac app can
actually do — there is no Android-style "device admin" or VPN kill switch here.

Install (if you downloaded this instead of a release DMG):
1. Unzip MAARShield-mac.zip.
2. Drag MAARShield.app to Applications (first time: right-click > Open, since
   it isn't notarized by Apple).
3. Open it. Turn ON sets your Wi-Fi's DNS to 1.1.1.3 / 1.0.0.3 (Cloudflare's
   family filter) and re-applies it every 60 seconds so it can't be silently
   switched back.

Turning off needs all 5 passwords from the same WhatsApp number as the
Android app.

Limits (same gap as on Android, worth knowing):
- This only filters apps that use the Mac's system DNS. Chrome/Firefox's
  "Secure DNS" and any VPN app bypass it. If that matters, block outbound
  VPN ports and DNS-over-HTTPS at the router instead.
- It does not block installing a browser's own DNS setting or a VPN app;
  there's no equivalent of Android's uninstall-protection here, since macOS
  doesn't offer that kind of app lock-down. Anyone with normal admin rights
  can remove /Applications/MAARShield.app directly.
- If your Mac's DNS is already filtered at the router (from the Android
  guide), this app is redundant for this Mac — useful mainly if the Mac
  sometimes leaves that network.

Turning this into a real .dmg:
I can't produce Apple's actual disk-image format on the Linux machine I run
on, so you're getting a .zip. To turn the .app into a proper .dmg on your
Mac (built-in tool, no Xcode needed), open Terminal and run:

  hdiutil create -volname "MAAR Shield" -srcfolder MAARShield.app -ov -format UDZO MAARShield.dmg

That's the same command the Android app's own installer-building workflow
would use if it built a Mac version.
