# Setup guide

Allow about half an hour. You can go back at any time, see [Undo everything](#undo-everything) and [Factory reset](#factory-reset).

## 1. Prepare the TV

1. Open Settings > System > About and press OK on the build entry seven times. This turns on developer options.
2. Open Settings > System > Developer options and turn on **USB debugging**. On many TVs this also allows connections over the network. If yours has a separate **Wireless debugging** page, see [TVs with a pairing code](#tvs-with-a-pairing-code).
3. Find the TV's address in Settings > Network & Internet. It looks like `192.168.1.50`.

Anyone on your network can ask to connect while debugging is on, although the TV shows a question first. Turn it off when you finish.

### TVs with a pairing code

Do this after step 2. On the Wireless debugging page, choose to pair with a code and use the address and port shown there:

```bash
./tv.sh pair 192.168.1.50:37123
```

Then connect with the address and port of the main Wireless debugging page. That port is different, and it changes each time the page is turned on. This route has not been tested.

```bash
./tv.sh connect 192.168.1.50:41234
```

## 2. Build the app

```bash
./setup.sh
./build.sh
```

`setup.sh` downloads the build tools into `.tools`. `build.sh` makes `simple-tv-home.apk`, and the first time also `signing.keystore`. **Keep a copy of that file somewhere safe**: the TV only accepts updates signed with it. It is left out of git.

## 3. Install it

```bash
./tv.sh connect 192.168.1.50
./tv.sh backup
./tv.sh install
```

Accept the question on the TV and tick "Always allow". The backup is a list of settings and apps to look things up in, not something that can be restored automatically.

The app gets these permissions, which only a computer can give:

| Permission | Why |
|---|---|
| Read logs | To notice the TV's HDMI-CEC messages, remote settings button and sleep |
| Dump, usage stats | To know which app and input are on screen |
| Write secure settings | To switch System Audio Control off during a shutdown |
| Display over other apps | To open an input from the background |

The app has no network permission, so it cannot send what it reads anywhere. Its history, which shows when the TV was used, is a file on the TV.

## 4. Choose your devices

Open **Customize** on the new home screen.

A green dot on the home screen marks each input that the TV reports as active. For a device behind a receiver, the dot can also mean that only the receiver is on. **Mark active inputs** turns the dots off.

For each HDMI input:

- **Show on the home screen:** an input that is hidden in the TV's own input list cannot be opened, so it stays off until you show it there. If the TV then still opens another input, restart the TV.
- **Position:** left and right move it on the home screen. At first, the main device comes first and the others follow by number.
- **Use the TV's name:** shows the name set in the TV's own input list, or else the one that the device gives itself, such as "Apple TV". Changes in the TV's list appear the next time the home screen opens. Typing a **Name** turns this off for that input only.
- **Device without HDMI-CEC:** turn this on for a PC, console or other device that does not use HDMI-CEC and is plugged straight into the TV. After it turns off, a press on the main device's remote brings the main device back. A device with HDMI-CEC that works, such as a console or a PC with a CEC adapter, does not need it.

Under Automatic help:

- **Main device:** the one behind the receiver whose sound is repaired, usually a streaming box. On Automatic, the app keeps the first HDMI-CEC device that it sees on screen, and prefers one behind a receiver. If that is the wrong one, choose the HDMI port that the receiver is plugged into. To make it search again, move through the choices back to Automatic.
- **Follow devices:** the home screen makes way for any device that asks for the TV through HDMI-CEC.

Then turn everything off and on again once. **History** shows what the app did.

## 5. Make it the home screen (optional)

```bash
./tv.sh home simple
```

This turns off Google's home screen and its setup helper, which otherwise takes over the Home button.

- **The TV may forget its Wi-Fi.** Enter the password again in TV settings.
- Google's settings panel goes away with it. The remote's settings button opens TCL's quick settings instead, or the TV's Settings on other brands.
- Voice search and remote buttons for apps may do nothing.

## 6. TV and receiver settings

These worked on the tested setup.

| Where | Setting | Value |
|---|---|---|
| TV | HDMI-CEC control | On |
| TV | Device standby in sync, or auto power off | On |
| TV | eARC | On, if the receiver supports it |
| TV | Quick start | On. Without it the TV starts slowly |
| TV | Power on to | Last input used |
| Receiver | HDMI control, ARC | On |
| Apple TV | Control TVs and Receivers | On |

If a power menu shows up on the TV when the streaming box turns it off:

```bash
./tv.sh popup off
```

This also turns off the menu for a long press on the power button.

## 7. Remove ads and apps (optional)

```bash
./tv.sh apps
```

```bash
./tv.sh disable com.netflix.ninja
```

A disabled app keeps its data, and `enable` brings it back. Do not disable anything you do not recognize: some packages are needed for inputs, sound or starting up. These were safe to disable on the tested TCL TV:

| App | What it is |
|---|---|
| `com.tcl.bi` | Usage statistics |
| `com.tcl.messagebox`, `com.tcl.esticker` | Messages and shop stickers |
| `com.tcl.channelplus`, `com.tcl.tv.plus` | TCL's channels |
| `com.tcl.usercenter`, `com.tcl.smartalexa` | TCL account, Alexa |
| `com.tcl.guard` | A cleaner that closes background apps, **including this one** |

## 8. Your own background

Use a JPEG, PNG or WebP picture; 1920 x 1080 works best. It is darkened a little so the text stays readable.

```bash
./tv.sh background ~/Pictures/forest.jpg
```

Then choose it in Customize > Background.

## 9. Finish

Turn off USB debugging on the TV. The app keeps its permissions and keeps working. Turn debugging on again only to update the app.

## Update the app

Turn USB debugging on, then:

```bash
git pull
./build.sh
./tv.sh install
```

The app keeps its settings, as long as `signing.keystore` is the same file.

## When something is wrong

| Problem | Try |
|---|---|
| The sound still comes from the TV | Customize > Repair the sound now. If that works, look at History to see what happened at the start |
| Status says "Run tv.sh install" | A permission is missing. Run `./tv.sh install` again |
| The app does not start with the TV | Look for an auto-start or cleaner setting in the TV, and allow Simple TV Home |
| The home screen shows for a moment after a device turns off | This is expected for a "Device without HDMI-CEC": it lets the main device know that it is off screen. Turn that setting off to stop it |
| The TV has the wrong sound while its home screen is open | This is expected. Opening the streaming box gives the sound back |
| `install` says the signatures do not match | The app was built with another `signing.keystore`. Run `./tv.sh uninstall` first; the app's settings are lost |

## Undo everything

```bash
./tv.sh uninstall
```

This brings Google's home screen back and removes the app. Then, if you used them:

```bash
./tv.sh popup on
```

```bash
./tv.sh enable com.netflix.ninja
```

Run `enable` for each app you disabled. The names are in `backups/`, in the file `apps-disabled.txt`, if you ran `./tv.sh backup` afterwards. `popup on` returns the two power settings to the TV's defaults; if yours had other values, they are in the first backup.

Delete the project folder to remove the build tools, but keep `signing.keystore` if you may update the app later.

## Factory reset

Undo is enough to remove this project. A factory reset (in the TV's Settings) goes further: it erases everything on the TV.

This project only changes settings and apps in the TV's user storage, never its system software, so a reset should bring back the factory state. This follows from how Android works; it was not tried on the tested TV.

| After a factory reset | |
|---|---|
| Comes back | Google's home screen and setup, apps that were disabled, the original CEC, power and developer settings |
| Is erased | Simple TV Home with its settings and pictures, Wi-Fi passwords, accounts, app sign-ins and usually the picture settings |
| Stays as it is | The version of the TV's software: updates are not undone. Settings of the receiver, streaming box and PC |
| Depends on the TV | Apps that came with the TV but are not part of its system. If they are missing, install them from Google Play |

Before a reset, write down your picture settings: `./tv.sh backup` does not include all of them. The files in `backups/` are for reading only and cannot be put back automatically.

To set everything up again afterwards, start at [step 1](#1-prepare-the-tv). The build tools and `simple-tv-home.apk` on your computer can be used again, so step 2 can be skipped. Remember `./tv.sh popup off` and the apps you had disabled, above all a cleaner such as `com.tcl.guard`.
