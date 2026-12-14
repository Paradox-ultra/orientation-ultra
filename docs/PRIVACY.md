# Orientation Ultra — Privacy policy (draft)

_Last updated: 14 December 2026_

Orientation Ultra works entirely on your device.

**Stored on the device (app-private storage, DataStore):** your orientation settings, your
per-app rules (app package name + chosen orientation + on/off + restore behaviour), theme and tile
preferences, and whether onboarding was completed.

**Read while running:** if you turn on per-app rules and allow Usage Access, the app queries
Android's usage events about once a second while the screen is on, and keeps only the package name
of the app currently in front, in memory, to choose a rule. No usage history is written to storage.

**Diagnostics:** a short in-memory event list (no app names) and, only if you switch it on, the
last foreground package. Cleared when the app process ends.

**Sent off the device:** nothing. The app does not declare the internet permission and contains no
analytics, advertising or crash-reporting SDKs.

**Your control:** Settings → Delete all data removes every rule and setting. Uninstalling removes
everything. Permissions can be revoked at any time in Android Settings.

**Contact:** open an issue on the project's GitHub repository.
