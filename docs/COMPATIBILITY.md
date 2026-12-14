# Compatibility, limitations and known issues

## Feasibility summary

| Approach | Available to a normal Play app? | Used? |
|---|---|---|
| `Activity.setRequestedOrientation` | Yes, but only for the app's **own** activities. | No (would only rotate this app). |
| `Settings.System.USER_ROTATION` via `WRITE_SETTINGS` | Yes (special access), but only affects apps that **don't** request an orientation and can't force 180° where the device disables it. | No — overlay covers more cases with one permission. |
| Overlay window with `LayoutParams.screenOrientation` (`SYSTEM_ALERT_WINDOW`) | Yes. The overlay permission alone does not rotate anything; the *window's orientation request* does, and the window manager weighs it like other visible windows. | **Yes** — it is a request, verified after every change. |
| Accessibility service | Possible, but adds no orientation capability and is a sensitive, policy-restricted API. | No. |
| Hidden APIs / `IWindowManager.freezeRotation` / root | Not available to normal apps. | No. |
| Foreground-app detection: `UsageStatsManager.queryEvents` | Yes, with Usage Access. | **Yes**, 1 s polling, only while rules are on and the screen is on. |

## Known limitations

- **Apps can win.** Games, video players, camera apps and some launchers request their own
  orientation; on many devices that request beats ours. The status card then shows *Ignored*.
- **Upside-down portrait** is disabled on many phones. The app verifies the exact rotation and
  reports *Ignored* rather than claiming success.
- **Swapped landscape rotations** on some OEM builds: handled by verifying and retrying the other
  landscape variant once.
- **Lock screen, setup wizard, some system dialogs** keep their own orientation.
- **Large screens on Android 16+** (smallest width ≥ 600 dp): Android may ignore orientation
  requests by design. Foldables can change behaviour when unfolded.
- **Split-screen / multi-window:** the most recently resumed app's rule wins.
- **Picture-in-picture:** the full-screen app's rule applies.
- **Notification shade** (`com.android.systemui`) is ignored so pulling down Quick Settings doesn't
  drop an app's rule.
- **Background start:** if Android refuses to start the foreground service (e.g. from the tile on
  some Android 14/15 builds), the lock still applies while the process is alive; Diagnostics logs it.
- **Aggressive OEM battery management** (Samsung "sleeping apps", Xiaomi autostart) can kill the
  service. Settings → Battery optimisation links to the right screen.
- **Rule detection delay:** up to ~1 s after an app switch.

## Manual device test matrix (fill in with real results)

| Device | Android | Lock portrait | Lock landscape | Flip 180° (portrait) | Flip 180° (landscape) | Per-app rule | Tile | Notes |
|---|---|---|---|---|---|---|---|---|
| Samsung Galaxy F55 (One UI) | 16 | | | | | | | |
| Samsung Galaxy A13 | 14 | | | | | | | |
| Redmi 9 Prime (MIUI) | 10–11 | | | | | | | |
| Pixel / AOSP emulator | 15 | | | | | | | |
| Tablet / large screen | 14+ | | | | | | | |

## Known issues (v1.0.0)

1. Instrumented UI tests exist but are not run in CI (no emulator in the workflow).
2. Sensor-based modes are reported as *Requested*; there is no single rotation to verify.
3. The device test matrix above has not been filled in yet; results are OEM-dependent.
4. `targetSdk` is 35. Targeting 36 changes large-screen orientation behaviour; re-test before bumping.
