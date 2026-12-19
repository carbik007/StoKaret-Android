# StoKaret 1.6.34 – Auto Update

Use the ORIGINAL signing key of the installed app. Never commit it or its passwords.
Repository Settings → Secrets and variables → Actions → New repository secret:
- ANDROID_KEYSTORE_BASE64: Base64 of original JKS/keystore
- ANDROID_KEYSTORE_PASSWORD
- ANDROID_KEY_ALIAS
- ANDROID_KEY_PASSWORD

PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes('C:\path\original.jks')) | Set-Clipboard`
Paste into GitHub secret, then clear clipboard. Do not send secrets in chat.
After committing and pushing, verify CI on main. Then `git tag v1.6.34` and `git push origin v1.6.34`.
The workflow builds, signs, verifies and publishes StoKaret-1.6.34.apk. No release on ordinary pushes.
Install 1.6.34 over the existing installation only if the signing key matches. Do not uninstall if Android rejects the update. Back up first.
To test automatic detection, publish a subsequent version (1.6.35, versionCode 80) with the same signing key. Launch 1.6.34. Download opens the browser; installation is confirmed in Android. Offline operation remains available. No card/document data is sent to GitHub.
For Google Play installations using a different Play signing key, GitHub APK may not be compatible.

From 1.6.36, you can also use Actions → Signed Android Release → Run workflow (main), entering the exact versionName, e.g. 1.6.36. The tag and public release are created only after the APK builds, passes the existing checks and is signed. Existing tag-triggered releases remain supported.
