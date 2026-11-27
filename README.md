# plumOS-Y2

[日本語](README_JA.md) · [Latest player update v0.1.1](https://github.com/game-de-it/plumOS-Y2/releases/tag/v0.1.1) · [First-install firmware v0.1.0](https://github.com/game-de-it/plumOS-Y2/releases/tag/v0.1.0)

plumOS-Y2 is a music-player firmware for the **Innioasis Y2 running stock firmware 3.2.8**. It adds a plumOS boot logo and a physical-button-operated player to the Y2 system.

<p align="center"><img src="docs/images/plumos-y2-device.jpg" width="360" alt="Y2 displaying the plumOS boot logo"></p>

## First installation

Download `plumOS-Y2-v0.1.0-Stock328.zip` from the [v0.1.0 release](https://github.com/game-de-it/plumOS-Y2/releases/tag/v0.1.0). This package is for **Y2 with the 3.2.8 stock firmware layout only**. Do not install it on Y1 or a Y2 with an unverified layout.

1. Back up music and keep a working stock-firmware recovery method. Charge the Y2.
2. On a Mac, open the Innioasis Updater and choose **Install from File**. Select the ZIP without extracting it.
3. Follow the Updater's instructions to power off and connect the Y2. Keep the cable connected throughout writing.
4. Once the Updater reports success, disconnect and start the Y2. Check the plumOS logo and player screen.
5. If Android asks for a Home app, choose **Y2 Theme Player** and **Always**.

The package selects the `LOGO` and `ANDROID` partitions. It does not select boot, preloader, recovery or userdata. A firmware write can still fail or make recovery necessary.

For subsequent **player-only** updates, copy the [latest player APK](https://github.com/game-de-it/plumOS-Y2/releases/tag/v0.1.1) to `Updates` through the player’s USB storage setting, safely eject the disk, end sharing, and select **Settings → Update player**. An APK update alone does not change the boot logo.

## Music and controls

- Browse songs, albums and directories; Japanese filenames and long titles are supported.
- Play MP3, M4A, FLAC, WAV, AIFF and other formats supported by the included audio runtime.
- Use ten themes, equalizer presets, shuffle/repeat and A-B repeat.
- Hold previous/next to rewind/fast-forward; seek speed increases every five seconds.
- Adjust wheel sensitivity in Settings. Use the Y2's physical volume buttons for volume.
- Browse **Directories → Internal storage** or **Directories → SD card**. The SD card entry appears when a card is mounted; playback queues the selected folder's music.
- USB storage presents both internal music storage and an inserted SD card to Finder or Windows Explorer. Add or delete music on either disk, safely eject **both**, then end USB sharing before playback.
- Use Bluetooth audio, FM radio, click sound, vibration, brightness and Android settings.

The stock frontend is suppressed while plumOS is in use. The original photo, e-book, calculator and calendar screens are not part of this player. FM reception requires wired earphones as an antenna and airplane mode off.

## Source and licenses

The player source and build tools are in this repository. Original plumOS code is MIT licensed; stock firmware and third-party components retain their own terms. See [Third-Party Notices](THIRD_PARTY_NOTICES.md). The audio libraries match the [LibVLC source package published with plumOS-Y1 v0.10.24](https://github.com/game-de-it/plumOS-Y1/releases/tag/v0.10.24).

This is an independent community project.
