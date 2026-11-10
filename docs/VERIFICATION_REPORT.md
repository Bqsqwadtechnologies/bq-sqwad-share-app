# BQ Sqwad Share — technical verification report

Updated: 9 November 2026  
Current branch: `main`  
Current app source commit at report time: `a8a6ef5fe47749c796e9a603d5437551e65947db`  
Build environment: GitHub Actions, JDK 17, Android SDK 36

## Automated evidence

| Debug APK + all unit tests | `a8a6ef5fe47749c796e9a603d5437551e65947db` · run [42539668707](https://github.com/Bqsqwadtechnologies/bq-sqwad-share-app/actions/runs/42539668707) | Success | `./gradlew test --continue --stacktrace`, `:app:assembleDebug`, APK output verification, and artifact upload all passed. Artifact `bq-sqwad-share-debug-apk`, 40.4 MB, SHA-256 `3f290ea9c4710cfe9c856173d83abff1f722389e4586aca2fa00e26729709753`, expires 23 November 2026. |
| Documentation follow-up build | `19e6f2755a066319fb78c6ac2ce848c187054761` · run [42540003540](https://github.com/Bqsqwadtechnologies/bq-sqwad-share-app/actions/runs/42540003540) | Success | Documentation-only commit; all unit tests, Debug APK assembly, output verification, and artifact upload passed again. |

| Debug APK + unit tests | `48c86940029bcca08f229e1066b1aafea0cd32ae` · run [42538619747](https://github.com/Bqsqwadtechnologies/bq-sqwad-share-app/actions/runs/42538619747) | Success | Earlier successful build; later pre-flight and service-hardening changes were verified by run 42539668707. |

| Check | Commit / run | Result | Interpretation |
|---|---|---|---|
| Debug APK | `4f0f1bb77dbbf32d44a53a6d4eea7d8336492393` · run [42345077903](https://github.com/Bqsqwadtechnologies/bq-sqwad-share-app/actions/runs/42345077903) | Success | This is an older commit, not the current source. It does not verify later changes. |
| Release unit tests | `ee5fa024c10cd872a693089c54988cc304de22f0` · run [42371254826](https://github.com/Bqsqwadtechnologies/bq-sqwad-share-app/actions/runs/42371254826) | Success | The test step passed on that earlier commit. Newer tests and code still need a fresh run. |
| Release APK/AAB compile | Same Release run | Failed | Kotlin compilation stopped before APK/AAB creation. |
| Keystore decode | Same Release run | Success | The Actions secret was present and decoded to a non-empty temporary keystore file. |
| Release signing configuration validation | Same Release run | Success | Gradle reached `validateSigningRelease`; this does not prove a final artifact was signed. |

### Compile errors found in the failed Release run

The failed run reported unresolved references in:

- `ShareViewModel.kt`: settings Flow was accessed as though it were a StateFlow.
- `MediaLibraryScreen.kt`: Dialog APIs were imported from the wrong package.
- `ShareAppRoot.kt`: AdMob consent state was referenced outside the relevant composable scope, the clipboard action used an outdated ViewModel method, and a stale rewarded-ad method name remained.

Those source issues have since been addressed. The later Debug workflow run 42539668707 passed all unit tests, Debug APK assembly, output verification, and artifact upload on app source commit `a8a6ef5`. This does not convert the older Release failure into a successful Release build.

## Current Actions configuration

- Debug and Release workflows are manually dispatched; pushes to `main` do not automatically run them.
- The Release workflow now runs the full Gradle test task and uses versionCode `3` / versionName `1.1.0` for this release.
- Release signing requires `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. Never put these values in source control or chat.
- Release packaging is configured to fail if the private signing credentials are missing.
- The failed run produced no APK/AAB artifact, so no artifact-signature verification has yet been performed.

## Requested QR and hotspot acceptance checks

These checks require physical Android devices. They were not run by GitHub Actions because this session has no attached handset or adb device access. Source and unit-test coverage are not treated as device acceptance.

| # | Requested check | Status | Reason / evidence |
|---|---|---|---|
| 1 | Host Wi-Fi ON/hotspot OFF; second phone scans and connects using P2P or AP | Not run | Requires two physical phones and camera/Wi-Fi Direct or Wi-Fi Network Specifier interaction. |
| 2 | Host's existing hotspot ON; receiver joins it manually and scans (LAN mode) | Not run | Requires two phones and an actual tethering hotspot. |
| 3 | Receiver Wi-Fi ON but not joined to host hotspot; show the join-hotspot message without closing | Not run | The LAN path returns the explicit join-hotspot message in source; the UI state and no-crash behaviour need a device test. |
| 4 | Deny camera permission, open Scan, and confirm permission UI remains stable | Not run | Runtime camera permission denial/retry needs Android system UI on a device. |
| 5 | Deny Nearby devices permission and confirm a clear message/no crash | Not run | Runtime permission denial/retry needs Android 13+ system UI on a device. |
| 6 | Expired, random, and v2 QR; scanner remains alive and Retry works | Partial | Parser unit tests cover expired, foreign/random, and v2 QR. Scanner lifecycle, retry, and camera behaviour still need a device test. |
| 7 | Rotate and background the phone during join without a crash | Not run | Requires real Activity, camera, Wi-Fi prompt, and process lifecycle interaction. |
| 8 | Transfer a 200 MB file in each working mode and verify progress/completion | Not run | Requires two devices and actual P2P, AP, and LAN transfers; no throughput or completion claim is made. |

## Required real-device verification

1. Install the latest Debug APK on at least two supported Android devices.
2. Test Nearby permission grant, denial, retry, revocation, and re-grant on supported API levels.
3. Start Receive on one device and Send on the other. Confirm both devices display the same Nearby verification digits and require explicit approval.
4. Test wrong receive code, declined connection, blocked peer, lost connection, reconnect, resume offset, cancellation, and retry.
5. Send multiple files and a large file; verify names, sizes, final SHA-256 integrity, history records, and that sender originals remain untouched.
6. Test Folder Transfer with nested folders, duplicate names, empty folders, large archives, and low-storage conditions.
7. Test Private Vault import, restore, deletion, biometric cancellation, lockout, and biometric-enrolment changes on a device with strong biometrics.
8. Test the local browser bridge from a second device on the same Wi-Fi/hotspot. Confirm the HTTP/private-network warning, PIN rejection, upload/download, and stop-on-exit behaviour.
9. Test media permissions on Android 13–15, including Android 14 selected-photo access; test camera denial and QR scanning.
10. Test UMP consent, privacy-options entry, ad-free and premium reward callbacks, and all active banner/native placements with test devices. Confirm no ads interrupt pairing or active transfers.
11. Run TalkBack, large-font, contrast, orientation, and touch-target checks.
12. Run the current Release workflow, verify APK/AAB signatures, and compare the upload certificate with the expected Play Console upload certificate before distributing artifacts.

## Release blockers

- The latest Debug build and tests passed; a fresh signed Release build and signature verification are still required.
- Real-device transfer, Vault, browser, permissions, ads, and accessibility tests are required.
- Privacy Policy and Terms public URLs must be verified, and legal/Data Safety declarations must be reconciled with actual SDK and app behaviour.
- Google Play Console declarations, store listing, target audience, and final upload acceptance must be completed by the account owner.

This report is an evidence record, not a security certification, legal opinion, or Google Play approval.

## QR scanner and connectivity follow-up — 10 November 2026

### Source changes now present on main
- CameraX 1.6.2 replaces 1.4.1 across the CameraX artifacts. ML Kit bundled barcode scanning remains 17.3.0.
- ImageAnalysis uses a 16:9 ResolutionSelector and a filter that prefers candidates nearest 1280×720 while capping at 1920×1080 where such candidates are available.
- Google Code Scanner 16.1.0 is integrated as a fallback, with install-time module download metadata. Its scan result uses the same payload validation and join callback as CameraX.
- A next-launch crash report dialog reads `filesDir/last_crash.txt`; selected Android process exit reasons are persisted when no report file exists.
- Location-services advice/gating is limited to API 32 and below. Unit tests cover API 32 and API 33–36.
- Hotspot detection no longer treats `wlan1` alone as a hotspot; LAN mode requires a usable local IPv4 address before it is selected.
- Pairing payload encoding compacts the fingerprint and only includes host MAC for P2P.
- Target SDK 36 now carries the requested warning not to raise to 37 without implementing and requesting `ACCESS_LOCAL_NETWORK`.

### Device-only checks — NOT RUN
- The scanner has not been opened on a physical handset with the new CameraX version. Three consecutive scans, rapid Back/navigation, camera permission denial, and Google scanner fallback remain unverified.
- Android API 8/9, 12, 13/14, 15 (including 16 KB page-size), 16, and 17 device matrix remains untested.
- Android 13+ with Location OFF and Android 12L or lower with Location OFF remain untested on device.
- P2P, app-owned AP, existing hotspot/LAN, and 200 MB transfer tests remain untested.
- Home dock source placement is bottom-of-Column after HorizontalPager, but device position after fresh install/rotation/selection clearing and overlap with any bottom banner remain unverified. No device screenshot is available; none is fabricated here.
- Release minification/R8 scanner execution remains unverified until a release build and handset scan are completed.

### Crash root cause
**Not reproduced / not yet diagnosed.** No unmodified handset stack trace has been received. CameraX 1.6.2 addresses a documented Android 17 bindToLifecycle crash class, but there is no evidence yet that this exact issue caused the reported app closure. The next-launch report dialog is intended to collect evidence if the failure recurs.

Google Code Scanner uses an unbundled Play-services module. Google Play services may download that module the first time it is needed if it was not downloaded during app installation. This module download does not add a cloud or internet transfer path to BQ Sqwad Share's local file-transfer protocol.
