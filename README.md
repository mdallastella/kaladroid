# Kaladroid

Kaladroid is a native Android client for [Kala](https://github.com/mdallastella/kala),
a self-hosted task manager. View your open tasks, add new ones, and get reminders
on your phone even when the app is closed.

## Get started

You'll need Android 12 or later and an account on a Kala server reachable
from your phone over HTTPS.

1. Open a signed Kaladroid APK on your phone to install it, or
   [build from source](#build-from-source).
2. In the Kala web app, go to **Settings → Access tokens & MCP** and create
   a personal access token for this device.
3. Open Kaladroid. Enter your **Server address** (for example,
   `kala.example.com`) and paste the full **Access token**, including
   the `kala_pat_` prefix. Tap **Connect**.
4. Allow notifications to receive reminders.

## Tasks and reminders

**Open tasks** uses your Kala account's open-task filter. Each task shows
its details, including any due date, reminder, and tags. If the server is
unreachable, you can still read the last synced list.

Tap **+** to add a task using Kala's quick-add syntax. For example, try
`Call Sam #work due:fri remind:thu 9:00`. Check the preview, then tap **Add**.

Kaladroid schedules reminders on your phone, so reminders already synced
can fire offline. From a notification, you can dismiss a reminder or snooze
it for 10 minutes or an hour. Adding tasks, dismissing reminders, and
snoozing require a connection. Failed changes aren't queued for later.

The list refreshes when you return to it. Kaladroid also requests a background
sync every 15 minutes. Android can delay that work, so reminders set on
another device shortly before they're due may arrive late.

## Permissions

- **Notifications** let Kaladroid display reminders.
- **Alarms & reminders** lets Kaladroid schedule exact alarms. Without this
  access, reminders may arrive a few minutes late.
- **Nearby devices** allows access to a Kala server on your local network
  when Android requires it. If the connection is blocked, tap
  **Open app settings** to grant access.
- **Internet access** lets Kaladroid communicate with your Kala server.
- **Run at startup** lets Kaladroid reschedule cached reminders after a reboot.

## Privacy

Kaladroid stores your server address and token in app-private preferences
and caches tasks on your device. It sends quick-add text to your Kala server
as you type to generate the preview, even if you never tap **Add**.

**Disconnect** removes the token and cached tasks from the device and keeps
the server address for next time. Your tasks stay on the server. To revoke
the token, use **Settings → Access tokens & MCP** in Kala.

## Build from source

Install JDK 21 and Android SDK Platform 37.2. From the repository root, run

```sh
./gradlew check
./gradlew :app:assembleDebug
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. To install
it directly on a connected development device or emulator, run
`./gradlew :app:installDebug`.

For signed release builds and signature verification, see [RELEASE.md](RELEASE.md).

## License

Kaladroid is available under the [MIT License](LICENSE).
