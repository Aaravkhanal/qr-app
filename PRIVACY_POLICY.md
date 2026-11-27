# Privacy Policy

**Effective date:** November 27, 2026

Aarav Khanal built **QRious** as a free app for scanning and creating codes. These features work offline and are available without an account. QRious does not include ads or analytics.

## Optional Google sign-in

When you choose Google sign-in in a configured build, Google and Firebase Authentication process the information needed to verify and manage your account. This can include your email address, account identifier, and authentication information. QRious uses this information for account access. QR content, scan history, templates, and logos are not synced to the account.

To remove your account, open **Settings → QRious account → Delete QRious account**. QRious may ask you to verify your Google identity again. This removes your Firebase Authentication account for QRious. To request deletion outside the app, email **khanalaarav2063@gmail.com** with the subject **QRious account deletion** and identify the email address associated with your QRious account. Never send a password or verification code. Local history remains on the device and can be removed separately in History.

## Processing on your device

- Camera frames are processed temporarily on your device to identify QR codes and barcodes. Camera frames are not saved by the app.
- Images selected through the system gallery picker are decoded on your device. The app does not copy the selected image into its private storage or upload it.
- Generated QR images remain in memory until you save or share them. Saving uses Android MediaStore on Android 10 and newer and the system document picker on Android 7–9.
- Browser, map, contact, email, SMS, phone, sharing, and Wi-Fi actions are handed to compatible system or third-party apps through Android intents. Those apps apply their own privacy policies. Modern Android Wi-Fi addition requires system or user confirmation.

## Local history

When **Save to history** is enabled, the app stores non-sensitive scanned and generated values in a local Room database. Consecutive duplicate values are not stored again. History stays on the device until you delete an item, clear all history, uninstall the app, or clear the app's data.

Sensitive payload categories are excluded from history even when the setting is enabled. These include Wi-Fi credentials, contacts, email, telephone numbers, SMS, UPI payments, and calendar events. QRious removes old history entries it recognizes as sensitive. If you explicitly save a Business template, the form fields you enter are stored locally, including any credentials in those fields. You can delete saved templates from Create.

You can disable all future history storage in **Settings → Privacy → Save to history**. Disabling the setting does not remove existing non-sensitive history; use **Clear History** for that.

## Backups

Application backup is disabled. The local history database, preferences, cached share images, and other private app files are not intentionally included in cloud backup.

## Permissions

- **Camera:** scans codes through the camera.
- **Vibration:** provides optional scan feedback.
- **Biometric authentication:** unlocks local History when enabled.
- **Internet:** supports optional Google sign-in and account management.

The app does not request location, broad storage, or Wi-Fi control permissions. Selecting, saving, opening, sharing, or adding content may display an Android system or another app's confirmation screen.

## Temporary shared files

Sharing a generated QR code creates a uniquely named image in the app's cache and grants the selected receiving app temporary read access. Old share-cache images are periodically removed and are also removable by Android as cache data.

## Changes and contact

This policy may be updated when the app's behavior changes. The effective date above identifies the current version. Questions can be sent to **khanalaarav2063@gmail.com**.
