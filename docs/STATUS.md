# BQ Sqwad Share — implementation status

Updated: 9 November 2026  
Package: `com.bqsqwad.share`  
Current release target: **1.1.0** · minSdk 26 · targetSdk 36  
Current source scope: **offline/local sharing only**

## Product scope for this release

BQ Sqwad Share supports direct transfers between nearby devices and a PIN-protected browser session on the same local Wi-Fi network or hotspot. File transfer does not use a BQ cloud, remote signaling service, WebRTC, TURN, or internet fallback. Internet access is used for third-party advertising/consent services, not for file delivery.

The six-digit receive code is a nearby session identifier, not proof of device identity. It is visible to nearby devices. Both devices now show Nearby's connection verification digits and require explicit approval; users are instructed to compare the digits before accepting.

## QR scan and local hotspot follow-up — 9 November 2026

- Scan success now switches to a temporary joining view, disposes the CameraX scanner, waits briefly, and only then navigates away.
- TransferService now guards notification-icon decoding, foreground startup, and the complete notification update path so service failures stop the service instead of escaping.
- Startup logs the five most recent Android process exit reasons on API 30+.
- Pairing QR now emits v3 with P2P, app-owned local-only hotspot (AP), and existing hotspot/LAN (LAN) modes; v2 P2P payloads remain accepted.
- Host setup selects an existing hotspot first, then Wi-Fi Direct, then Android LocalOnlyHotspot. AP/LAN use the same local TCP listener and do not add internet, cloud, WebRTC, or relay transport.
- AP join uses Android's Wi-Fi prompt and attempts the gateway discovered from that network's default IPv4 route before the advertised host addresses.
- Connectivity pre-flight guidance covers Wi-Fi, Location services on Android 8–12, API-appropriate Nearby/Location permission wording, and an already-active hotspot. The Scan action checks Location and Wi-Fi before opening the camera; a previous host hotspot/P2P group is released before joining another phone. Refreshing a QR while the app owns a LocalOnlyHotspot reuses its SSID/password and keeps AP mode.
- Debug workflow run 42539668707 passed all unit tests, Debug APK assembly, APK output verification, and artifact upload on commit `a8a6ef5`. Artifact `bq-sqwad-share-debug-apk` (40.4 MB) is available from the run page through 23 November 2026.
- Physical-device QR, hotspot, Wi-Fi Direct, and 200 MB transfer tests remain outstanding; no adb crash dump has been supplied, so the original device crash root cause is not yet proven.

## Implemented in source — runtime proof still pending

- **Nearby pairing:** discovery and advertising, permission-aware start/retry states, connection error reporting, explicit approval on both devices, and verification-digit guidance.
- **Resumable file transfer:** stable transfer offers, 16 KB checksummed chunks, receiver-side durable checkpoints, 1 MiB checkpoint batching, final SHA-256 verification, cancellation, and retry from the receiver's committed offset. If Nearby assigns a different endpoint ID, the user must explicitly select the receiving device before resuming.
- **Multi-file and Team Sharing:** selected files can be queued and sent to currently connected, user-selected recipients. Saved teams and background delivery are not included.
- **Folder Transfer:** user-selected SAF folders are packaged into bounded ZIP archives while preserving relative folder paths, then sent through the Nearby flow.
- **Private Vault:** imported files are encrypted with an Android Keystore AES-GCM key; strong biometric authentication is required for import, restore, and permanent deletion. Vault files are outside FileProvider's shared paths.
- **Device Hub:** stable local installation identity and user-managed trusted-device records are stored locally. This is app-level identity, not hardware-backed device attestation.
- **Share to computer:** a phone-hosted, PIN-gated HTTP server serves selected files to a browser on the same local network. The UI warns that the connection is HTTP and must only be used on a trusted private network.
- **Media and storage:** Photos, Videos, Music and Files browsing; media preview; storage overview limited to BQ Sqwad Share-owned files; cache cleaning does not claim to clean the whole phone.
- **Advertising:** UMP consent flow and privacy-options entry point; active banner/native placements; separate rewarded flows for ad-free and temporary premium access. Reward callbacks are only granted after the SDK reward callback. Transfer interstitial and App Open units are reserved and are not requested or displayed.
- **Permissions and platform:** optional camera/Bluetooth hardware declarations, API-specific Nearby/media permissions, optional completion-notification permission, non-exported transfer service and FileProvider, backup disabled, and edge-to-edge activity setup.
- **Release signing:** private keystore configuration is read from Actions secrets or local properties. Release packaging now fails closed if signing credentials are incomplete.

## Explicitly not shipped in this release

- Multi-hop offline relay forwarding, its Nearby scheduler, authenticated route/acknowledgement protocol, and Windows relay client. OfflineRelayStore and relay crypto code are foundations only and are not connected to the live Nearby transfer path.
- Internet-based long-distance transfer, WebRTC, STUN/TURN, remote signaling, cloud file storage, or internet fallback.
- Automatic App Open or transfer-completion interstitial ads.
- Persistent saved teams or background team delivery.

The `signaling/` directory is retained as a historical/future experiment only. It is not part of the Android app and must not be deployed for this offline-only release.

## Known verification gaps

- The latest Debug build and all unit tests passed on commit `a8a6ef5`; a signed Release build and signature verification remain outstanding.
- Two-device transfer, interruption/reconnect, cancellation, simultaneous multi-file send, low-storage behaviour, and API-level permission handling still require real-device tests.
- Private Vault requires strong-biometric device testing, including cancellation, lockout, and biometric-enrolment changes.
- The local browser bridge needs same-Wi-Fi/hotspot testing from Android, iOS Safari, and desktop browsers.
- AdMob/UMP consent, privacy options, reward callbacks, and each active placement need test-device verification.
- TalkBack, large font scaling, contrast, touch-target, and accessibility checks remain outstanding.
- Public Privacy Policy and Terms URLs have not yet been verified. Legal pages and the Data Safety draft must be reconciled with the verified implementation before publication/submission.
- Google Play Console declarations and final release signing/artifact verification remain outstanding.

See `docs/VERIFICATION_REPORT.md` for the current CI evidence and manual test plan. Source implementation is not proof of runtime correctness or policy approval.


## Send/Receive screen correction — 2026-11-09

- Send is now the only role that automatically starts and advertises a host session; Receive no longer creates a competing QR/host session.
- Send QR is presented in a centered card with a prominent connection code, clipboard copy action, expiry countdown, and refresh action.
- Receive directs the user to the existing QR scanner instead of starting a sender session.
- The scanner torch control is positioned above the scan frame with a high-contrast blue background.
- **Known limitation:** six-digit code-only discovery is not implemented by the current transport. The code is a pairing check inside the authenticated QR payload, not a routable address. Receive therefore continues to use QR scanning; the UI explicitly communicates this rather than pretending that code-only Connect works.
- Background transfer and multi-recipient concurrency are not changed by this UI patch. Existing transport currently serializes outgoing transfers; no performance claims are made.
- Build and two-device runtime verification are pending.

## QR scanner resilience and Android connectivity corrections — 10 November 2026

- CameraX dependencies are upgraded together to **1.6.2**; ML Kit bundled barcode scanning remains **17.3.0**. ImageAnalysis now prefers 16:9 sizes nearest 1280×720 and filters out sizes above 1920×1080 when the camera offers capped candidates.
- Added Google Code Scanner fallback using Google Play services SDK **16.1.0**. It is available when camera permission is denied and on CameraX error states; it uses the same pairing-payload validation and join callback. The Play-services scanner module may be downloaded by Google Play services on first use if it was not installed at app-install time. File transfers remain offline/local only.
- The app now presents a copy/share crash-report dialog on the next launch when a saved Java/Kotlin crash or selected Android process-exit reason is available. This improves evidence collection; it does not capture every native crash or OS termination.
- Location services are required by pre-flight guidance only on API 32 and below. Android 13+ uses the Nearby devices permission path without a Location-services toggle gate.
- Hotspot detection no longer treats `wlan1` alone as proof of an access point. Existing-hotspot LAN hosting is selected only when a local IPv4 candidate is available; otherwise host setup falls through to Wi-Fi Direct.
- Pairing QR payloads omit fingerprint spaces and omit the host MAC for AP/LAN modes to reduce encoded length. The parser still accepts the existing v2 and v3 formats.
- The Home source already places `HomeConnectionDock` after the weighted `HorizontalPager`, as the last child of the Home `Column`, with navigation-bar padding. The Send/Receive expansion is above the logo. This is source inspection only; no device screenshot or bottom-ad overlap test is available.
- **Unverified:** no physical-device crash trace has been supplied, and the new scanner, Google fallback, Location-off flow, transfer modes, Home dock position, and release/R8 scanner path have not been tested on a handset. Do not interpret CI success as proof of device behaviour.
