# Android Auto receiver for the Desay J7 head unit

This is a new, standalone Android app fork based on **Open Headunit**, so it can be signed with
our own APK key and installed as a normal app. It does not use Desay's certificate, `android.uid.system`
or the stock `com.google.android.projection.sink` package. Application id: `com.carlosrpg.androidauto`.
Testing steps and coexistence with the stock app: [testing.md](testing.md).

## Target car

- Jaecoo J7 / `msmnile_gvmq`, Android 11 (API 30), firmware `G7PH_CHERY_T1EJ_INT_VS_SOP6`
- Centre screen: portrait 12.3/13.2" panel (T1EJ main video modes 1080x1920, 720x1280, 800x480)
- Instrument cluster: Android display **2**, 1920x720, composited by the QNX cluster HMI into its
  fixed navigation oval. Android apps cannot resize that oval; only its content can be driven.
- To make the QNX cluster show Android display 2, the car needs the `carlan` signals (same recipe as
  `jconfig-carbus` `ClusterNavigation` / QuickSettings `ClusterProjection`):
  - `NAVIGATION_DISPLAY_AREA` (721702) area `10` while active, `0` when removing
  - `NAVIGATION_DISPLAY_TO_CLUSTER` (721699) with `displayCluster=true` / `frontDesk=true`
    every time it is sent
  - Whole recipe: see `jconfig-carbus` and `QuickSettings/app/src/main/java/com/carlosrpg/cherry/quicksettings/cluster/ClusterProjection.kt`
- The car's cluster media widgets read metadata over VDBus (`SVVDSMedia`), separately from this
  app; this fork only needs to show the Android Auto picture.

## Why this base

Open Headunit already implements:

- Android Auto head-unit side over USB and wireless (without root or a phone companion app)
- AASDK head-unit TLS identity in `app/src/main/res/raw/{cert,privkey}` (the public aasdk
  Google Automotive Link-issued JVC Kenwood certificate/key, valid to 2045 — not Desay's cert).
  **The APK signing key is separate**; build with our own key in `key.properties` or env vars.
- A **second Android Auto screen**: `AuxDisplayProfilePolicy` announces either
  `DISPLAY_TYPE_AUXILIARY` or `DISPLAY_TYPE_CLUSTER`, and `SecondScreenHub` / `AuxDisplayPresentation`
  already render it on an Android display (`Output.ANDROID_DISPLAY`) using the chosen display ID.
- `settings.auxOutput = ANDROID_DISPLAY`, `settings.auxDisplayId = 2`,
  `settings.auxDisplayRole = AuxDisplayProfilePolicy.Role.CLUSTER` is the intended configuration path
  once the cluster display is visible to the app and the QNX cluster is switched on.

The stock Desay receiver was reviewed and rejected as a base: its cluster path is present but
disabled (`Config` does not override `IConfig.getClusterVideoInfo()`, default returns null;
`ClusterProjectionManager` is a no-op; only display 0 MAIN is advertised) and the APK is
Desay-signed with `sharedUserId="android.uid.system"` and signature-protected CLS integration.

## J7 integration status

1. **Cluster display switch — implemented (first pass)**
   - `secondscreen/J7ClusterSwitch.kt` (with the vendored `vdbus-client` module) sends the same
     carlan handshake as `jconfig-carbus`: on display 2 presentation show it sends
     `displayToCluster(false)` once, then `NAVIGATION_DISPLAY_AREA=10`, then
     `NAVIGATION_DISPLAY_TO_CLUSTER` (displayCluster=true, frontDesk=true); on close it sends
     area `0`. It is wired into `AapProjectionActivity.showAuxDisplay()/dismissAuxDisplay()` and
     is contained on non-Desay units.
   - The existing Open Headunit second-screen settings choose output `Android display`, display
     **2**, role `CLUSTER` (or `AUXILIARY` + map/turn card); the presentation is still hosted by
     `AapProjectionActivity`. See [testing.md](testing.md) for the on-car steps.
2. **Fork identity and signing — done**
   - `applicationId = com.carlosrpg.androidauto`; shortcuts updated. Own release key in CI
     (`RELEASE_KEYSTORE_BASE64` / password secrets); `key.properties` is ignored.
   - Keep AGPL-3.0 notices; no upstream keystore.
3. **Open items after first car test**
   - On J7, verify an ordinary app can see display 2 via `DisplayManager`; if it is private,
     fallback to launching an Activity on display 2 with `setLaunchDisplayId` or request access.
   - Keep the projection activity alive/foreground while the cluster stream is shown; confirm the
     QNX oval switches on `J7ClusterSwitch.toCluster()` and returns on `toCenter()`.
   - Verify the phone picks Maps/Waze cluster content under `DISPLAY_TYPE_CLUSTER`; if not, test
     `AUXILIARY` with map/turn-card content.
   - Wireless (Native Mode / Headunit Server etc.) after wired USB works; upstream notes Android
     Auto 17.4+ legacy wireless trigger limits.

## Reference projects / what was borrowed

| Project | Role | License |
|---|---|---|
| [andreknieriem/open-headunit](https://github.com/andreknieriem/open-headunit) | Base fork; mature Android AA receiver with second-screen/cluster announcement and Android-display output | AGPL-3.0 |
| [mossyhub/openautolink](https://github.com/mossyhub/openautolink) | AAOS head-unit AA/CarPlay receiver; reference for driver-display/secondary presentations and cluster/auxiliary selection | GPL-3.0 |
| [shihabal3amri/DiAuto](https://github.com/shihabal3amri/DiAuto) | Open Headunit fork; AA map on BYD cluster display (reference for cluster display/window handling) | AGPL-3.0 |
| [zutaozhong-hash/DiAuto-Pro](https://github.com/zutaozhong-hash/DiAuto-Pro) | BYD cluster mirror variants (Presentation vs launchDisplayId, viewport geometry) | AGPL-3.0 (fork of DiAuto) |
| [stf-ftw/LibAuto](https://github.com/stf-ftw/LibAuto) | Minimal Android USB AA receiver with aasdk-2.1; useful clean reference for certificate/transport code | GPL-3.0 |
| [opencardev/aasdk](https://github.com/opencardev/aasdk) | Public GAL-issued JVC Kenwood head-unit TLS certificate/key used by open receivers | GPL-3.0 |
| [prototux/AARE](https://github.com/prototux/AARE) | Phone-side AA replacement and documentation of head-unit/phone certificate trust, cluster video channel; not a head-unit receiver | GPL-3.0 |

### Certificate note

- APK signing: our own key is fine and expected for a sideloaded app.
- Android Auto TLS (head unit -> phone): Google's Android Auto phone app checks the head unit
  certificate against the **Google Automotive Link** root. A self-signed head-unit cert will not
  satisfy it. Open-source receivers use the publicly shipped `aasdk` head-unit certificate/key
  (subject JVC Kenwood, issuer Google Automotive Link, valid to 2045). This fork keeps that asset
  from upstream (`app/src/main/res/raw/cert`, `privkey`).
- Do not reuse Desay's cert / private key or repackage the stock APK with our signing key.

## Stock app findings (REA)

Reviewed `product/app/SVAndroidAuto/SVAndroidAuto.apk` (`com.google.android.projection.sink`,
version `c7a3c63_2026-03-05-g7ph-v41`, sha256 `633fc076…896b`) with REA/JADX:

- package is signed by DesaySV (`f51e54a4…2b03b5`), `android.uid.system`; exported
  `AndroidAutoService` uses signature permission `com.desaysv.permission.ACCESS_ANDROID_AUTO_SERVICE`
- `Config` has 31 methods and no `getClusterVideoInfo()` override; `IConfig.getClusterVideoInfo()`
  returns null; 8 static call sites reference the interface method
- `ClusterVideoSinkAdapter` (display id 1, `DISPLAY_TYPE_CLUSTER`), `ClusterProjectionManager`,
  `ClusterPresentation` (display 2) exist but never run because the config is null
- evidence IDs: `ev_90168d609fe9c6dd5af52122c180a7e0ee2b96423cc8d561ab9b7fd018080c26`
  (Config class), `ev_07de32c03b323245c25d20013fc0ed90aada54139c3a4b226fd94af6242cd977`
  (`IConfig.getClusterVideoInfo`), `ev_97a142bab3384687d3028d7ddbc47ebb053c9c8fcae15cee452118ce92f6a641`
  (references), `ev_8420cd40de7563dd7b01b8a04ebd0b141239561574d610ee56b42e14f1090c81`
  (APK signature)
