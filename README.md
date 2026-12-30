# Simple TV Home

A quiet home screen for Google TV and Android TV: a clock, your HDMI inputs and nothing else. It also fixes a few HDMI-CEC problems between a TV, an AV receiver and a streaming box.

![Home screen](docs/home.jpg)

- **Simple home screen:** no ads or suggestions. Choose the background, and the name, order and visibility of each input. Home selects the input you came from, and Back returns to it.
- **Repairs stolen sound:** when the TV takes the sound away from the receiver after a start, the app gives it back to the streaming box.
- **Quiet shutdown:** stops the TV from waking the receiver while everything turns off.
- **Follows your devices:** the home screen makes way for a device that asks for the TV through HDMI-CEC. After a device without HDMI-CEC turns off, such as many PCs, a press on the streaming box's remote brings the box back.
- **Works alone:** it starts with the TV, and no computer is needed after setup.
- **English, French and Spanish:** it follows the TV's language.
- **Private:** the app has no network permission.

![Settings](docs/settings.jpg)

## Will it work on my TV?

It was made and tested with one setup: a TCL Q550G Google TV (Android 11), a Yamaha RX-V385 receiver on eARC, an Apple TV 4K plugged into the receiver, and a PC plugged into the TV.

**Android 11 is the only version tested.** Older versions cannot install it. On newer ones the home screen should work, but the automatic help probably does not: Android 13 restricts reading the log, and newer versions describe the screen differently.

| Part | Other TVs with Android 11 |
|---|---|
| Home screen and inputs | Should work on TVs that use Android's standard TV inputs |
| Sound repair, quiet shutdown, following devices | Rely on messages in the TV's log, which differ between brands. Likely on similar TCL models, unknown elsewhere |

Each automatic help can be turned off in the settings.

## Start here

You need a Mac or a Linux computer on the same network as the TV, and about 1 GB of space for the build tools. Replace the address with your TV's.

```bash
git clone https://github.com/nsb002/simple-tv-home.git
cd simple-tv-home
./setup.sh
./build.sh
./tv.sh connect 192.168.1.50
./tv.sh backup
./tv.sh install
```

The [guide](docs/GUIDE.md) explains each step, the TV and receiver settings, and how to undo everything. [How it works](docs/HOW-IT-WORKS.md) has the details of the HDMI-CEC problems and their fixes.

## Can I go back?

Yes. `./tv.sh uninstall` brings Google's home screen back and removes the app. The project never changes the TV's system software, so a factory reset also works. Read [what a reset does and does not bring back](docs/GUIDE.md#factory-reset) first, because it erases everything on the TV.

## Help and contributions

Reports from other TVs are the most useful help, including "it works". See [CONTRIBUTING](CONTRIBUTING.md) and the [list of changes](CHANGELOG.md).

This is a hobby project without any warranty. It is not affiliated with Google, TCL, Yamaha, Apple or Valve; their names only describe what it was tested with.

## License

[MIT](LICENSE). The backgrounds are drawn by [tools/Artwork.java](tools/Artwork.java) and have the same license.
