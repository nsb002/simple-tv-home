# How it works

HDMI-CEC is a slow line inside the HDMI cables on which devices tell each other what they do. Android writes these messages in its log. The app follows the log and reacts to a few of them.

In the examples, the TV is `0`, the receiver `5` and the streaming box `4`. The box has the address `31:00`: port 3 of the TV, then port 1 of the receiver. The app learns the real addresses when the box announces itself.

## Stolen sound

After a start, the TV may tell the receiver to play the TV's own sound although the box is on screen. Two causes were found:

1. A "switch to the TV" left over from the last shutdown runs late: `calling delayed deviceSelect id:0`.
2. The TV asks for the sound of its own address, `<System Audio Mode Request> 05:70:00:00`, and does not correct it. The app waits 12 seconds, because the TV often does.

**Repair:** open the home screen, wait until the TV announces itself (`<Active Source> 0F:82:00:00`, about 2 seconds), then open the input again. The TV now sends `<Set Stream Path> 0F:86:31:00`, the box answers that it is the source, and the receiver follows. Going back before the TV's announcement has no effect. The app checks for the Set Stream Path message and tries once more if it is missing. It leaves the home screen alone if you are using it, because opening the input from there has the same effect.

## The second click

While turning off, the TV changes to its own sound, which wakes the receiver that the box just turned off. The app sets `hdmi_system_audio_control_enabled` to 0 at "Going to sleep" and back to 1 one second after `onStandbyCompleted`. If the power is cut in between, it does so at the next start. If you turned System Audio Control off yourself, the app leaves it off.

## Returning from a device without HDMI-CEC

A streaming box asks for the screen (`<Image View On>`) at a button press only if it knows that it is not on screen. Changing to an input without CEC does not always tell it. When such a device turns off, the app waits 4 seconds in case it was only a change of picture format, opens the home screen until the TV announces itself, and returns to the device's input. It never changes to the box by itself.

A device with HDMI-CEC announces itself when it takes the screen, so the box already knows.

## Following devices

A device that wants the screen sends `<Image View On>`, then `<Active Source>` with its address. The TV usually switches by itself, but not always from the home screen, so the app then opens the port in that address.

The TV sends `<Routing Change>` or `<Set Stream Path>` when its input is changed, also from its own input menu. When a device takes the screen by itself, only the device's `<Active Source>` is seen. The home screen uses both to know which input you came from.

## Languages

The texts are in `app/res/values` (English), `values-fr` and `values-es`. To add a language, copy the file to a folder with its code and translate it. The history is always in English.

## Files

| File | Role |
|---|---|
| `TvService` | Follows the log, all automatic behaviors |
| `Parse` | Reads the TV's messages. `./test.sh` checks it with invented examples |
| `Inputs` | Finds the HDMI inputs and opens them |
| `HomeActivity`, `SettingsActivity`, `HistoryActivity`, `Ui` | The screens |
| `Backgrounds`, `Prefs`, `History`, `Shell` | Pictures, settings, history, command line tools |
| `BootReceiver`, `CheckJob` | Start with the TV; start again within 15 minutes if stopped |
| `tools/Artwork.java` | Draws the backgrounds, icon and banner |

To draw the pictures again:

```bash
.tools/jdk/Contents/Home/bin/java tools/Artwork.java app/res/drawable-nodpi
```

On Linux the path is `.tools/jdk/bin/java`.
