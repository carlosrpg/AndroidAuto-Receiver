# Testing on the J7

Repository: https://github.com/carlosrpg/AndroidAuto-Receiver — download the APK from
[Releases](https://github.com/carlosrpg/AndroidAuto-Receiver/releases).

Target: Jaecoo J7 head unit (`G7PH_CHERY_T1EJ_INT_VS_SOP6`, Android 11 / API 30), phone with Android Auto.
App id: `com.carlosrpg.androidauto` (installs alongside the stock Desay app).

## Install

Download the APK from GitHub Releases and install it on the head unit (file manager / package
installer). GitHub-reported `targetSdk` is 36; this is the upstream Open Headunit build and installs
on the J7's Android 11. Own release key; updates must come from the same GitHub repo/releases.

No permission is granted only by adb for the core test. Grant the runtime prompts in the app:
microphone, location, notifications/nearby if asked. USB access is a normal Android dialog when the
phone is plugged in. Optional special permissions ("Display over other apps", "Modify system
settings", storage/export) are used only for overlay/brightness/log-export features; they can be
granted from Android settings or, for convenience:

```bash
adb shell pm grant com.carlosrpg.androidauto android.permission.RECORD_AUDIO
adb shell pm grant com.carlosrpg.androidauto android.permission.ACCESS_FINE_LOCATION
adb shell pm grant com.carlosrpg.androidauto android.permission.ACCESS_COARSE_LOCATION
adb shell appops set com.carlosrpg.androidauto SYSTEM_ALERT_WINDOW allow
```

`READ_LOGS` is declared up to API 32 but is not needed; the app logs its own lines.

## Coexisting with the stock Android Auto app

The stock `com.google.android.projection.sink` is a system app and cannot be uninstalled. It starts
its own foreground service at boot and may compete for the phone over USB/wireless. For a clean test:

1. On the phone: remove/forget the car from Android Auto's paired cars/Bluetooth so the phone does
   not auto-project to the stock receiver.
2. On the head unit, temporarily disable the stock app for user 0 (reversible, no uninstall):

```bash
adb shell pm disable-user --user 0 com.google.android.projection.sink
# restore later:
adb shell pm enable com.google.android.projection.sink
```

If `pm disable-user` is refused, use `adb shell am force-stop com.google.android.projection.sink`
before each session (the stock service restarts at boot). The stock icons may stay visible and do
nothing while disabled. Both apps cannot hold the same phone Android Auto session; one session per
phone.

## First connection (USB wired)

Start wired before wireless/native mode:

1. In Open Headunit: accept disclaimer/onboarding; choose **USB cable** as connection mode and
   disable wireless for now.
2. Plug the phone into the head unit's USB data port. The app's USB device list should show the
   phone; select it and accept the Android USB permission dialog. Stock app disabled as above.
3. Android Auto should start on the built-in/centre display. Verify touch and audio.

## Cluster / second display

Open Headunit already supports a second Android Auto screen. Our J7 fork adds the Desay `carlan`
handshake: when the second screen is shown on Android display **2**, `J7ClusterSwitch` sends
`NAVIGATION_DISPLAY_AREA=10` and `NAVIGATION_DISPLAY_TO_CLUSTER` (displayCluster=true, frontDesk=true)
to the car's `carlan` VDBus service, and area `0` when the presentation closes. That is the same
handshake as `jconfig-carbus` / `QuickSettings`.

1. In Open Headunit: **Settings → Displays**:
   - Projection display: **Built-in** (leave the centre screen on display 0).
   - **Second Android Auto screen** → **Android display** (the label may be longer, e.g. "Android
     display / HDMI").
   - **Second display** → pick the cluster panel, **display 2** / 1920x720 (name shown by the app).
   - **Role** → **Instrument cluster (Android Auto chooses)**. Try this first; if the phone shows
     nothing, try **Auxiliary display** with **Content** = Map or Turn card.
   - The changes apply at the **next connection**: disconnect/reconnect the phone or restart the
     app's projection.
2. Start Android Auto and open Google Maps or Waze on the phone/projection; start a route. The
   cluster's navigation oval should switch to show the second Android Auto stream, while the main
   screen keeps Android Auto.
3. If the cluster stays on gauges or the second screen is black, check:
   - app log lines: `DisplayTargets: projecting on display ... [displays...]` shows which displays
     the app can see (does it list display 2, 1920x720?),
   - `AapProjectionActivity: the auxiliary display is up on 2`,
   - `J7ClusterSwitch: requested cluster navigation area (display 2)`,
   - and that the phone's Android Auto/Waze or Maps supports the cluster/auxiliary stream.

Do not send `NAVIGATION_DISPLAY_TO_CLUSTER` with area 10 while the stock app is actively driving
the cluster; our switch owns it only while the presentation is shown and gives area 0 back on close.

## Does regular Waze / Google Maps provide the cluster content?

Yes, when the receiver advertises a second display:
- **Role = CLUSTER** makes the phone choose its instrument-cluster session (the default nav app's
  cluster view, or Android Auto's turn card). Google Maps and Waze are the phone-side providers and
  need to be running/navigating for current guidance; this is not the full Android Auto UI.
- **Role = AUXILIARY** lets the receiver ask for a map (`KEYCODE_NAVIGATION`) or turn card
  (`KEYCODE_TURN_CARD`, auxiliary only); Google Maps' map view is the usual choice.
The receiver only forwards the phone's second H.264 stream to display 2; it does not draw the map.
On the J7 the QNX cluster HMI still only shows its fixed navigation oval, not the whole cluster.

## Wireless (only after USB works)

Bluetooth pairing alone is not Android Auto. For wireless use Open Headunit's wireless modes:
Native Mode (BT handshake + Wi-Fi Direct/hotspot), Headunit Server on the phone (port 5277), a USB
wireless AA dongle, or Wireless Helper (AA <= 17.3). AA 17.4+ can block legacy triggers. Keep the
stock app disabled while testing, and remove the head unit pairing from the phone first.
