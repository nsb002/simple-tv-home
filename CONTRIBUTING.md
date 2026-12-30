# Contributing

Bug reports, reports from other TVs, translations and code are welcome.

## Reports

Say which TV, Android version, receiver and streaming box you have. `./tv.sh history` shows what the app did. For a CEC problem, the TV's messages around that moment help most:

```bash
.tools/platform-tools/adb logcat -d -s HdmiCecController HdmiControlService PowerManagerService
```

**Read it before you post it.** The history shows when your TV was used. Never post anything from `backups/`, which holds IDs of your TV, or `signing.keystore`.

## Code

- `./test.sh` checks how messages are read, and that every language is complete. `./build.sh` builds the app. GitHub runs both for each pull request.
- If your TV writes its messages differently, add an example to `tests/local/tvsound/ParseTest.java` first. Replace real addresses with invented ones.
- The app uses only Android itself, no libraries and no Gradle. Please keep it that way.
- Never add the INTERNET permission.
- Behavior that switches inputs can annoy people. Give it a setting, and do nothing when in doubt.
- Test on a real TV and say what you tested. Automatic tests cannot tell how a TV and a receiver behave.

[How it works](docs/HOW-IT-WORKS.md) explains the behavior and the files. Contributions are under the [MIT license](LICENSE).
