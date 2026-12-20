# QR Scanner (Luzari)

Minimalistischer QR-Code-Scanner für Android.

1. App öffnen – Kamera startet sofort
2. QR-Code scannen – Inhalt wird angezeigt (Links, E-Mails, Telefonnummern anklickbar; Text markier- und kopierbar)
3. „Neu scannen“ – fertig

## Technik
- Kotlin, CameraX, ML Kit Barcode Scanning (offline, Modell in der App)
- Android 8.0+ (minSdk 26)

## Build
Jeder Push auf `main` baut per GitHub Actions eine APK und legt sie als Release ab
(`QR-Scanner-v<Version>-build<Nr>.apk`). Der direkte Download-Link steht in der Zusammenfassung des Workflow-Laufs.

Version anheben: `versionCode` und `versionName` in `app/build.gradle.kts`.
