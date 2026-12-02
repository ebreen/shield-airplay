# Shield AirPlay

![Shield AirPlay — 4K AirPlay Receiver for NVIDIA Shield & Android TV](docs/hero.jpg)

[![Latest release](https://img.shields.io/github/v/release/ebreen/shield-airplay)](https://github.com/ebreen/shield-airplay/releases/latest)
[![GPLv3](https://img.shields.io/badge/license-GPLv3-blue.svg)](LICENSE)

A free, open-source AirPlay receiver for **NVIDIA Shield and Android TV**. No ads, subscriptions, analytics, or paid feature gates.

## Download

**[Download the latest signed APK →](https://github.com/ebreen/shield-airplay/releases/latest)**

Release downloads include the APK, corresponding source, and SHA-256 checksums. Previous releases remain available for rollback.

## What it does

- **Cast 4K video:** AirPlay URL/HLS playback with fast-start 4K buffering, auto frame-rate matching (`24p`/`25p`/`50p`/`60p`), live subtitles, audio track switching, stream quality badges, and TV-remote controls.
- **Mirror your screen:** iPhone, iPad, and Mac screen mirroring with H.264/HEVC hardware decoding, 4K HEVC support, optional HDR passthrough, and GLES Contrast-Adaptive Sharpening (CAS).
- **Play music:** AAC and ALAC audio, artwork-tinted lounge mode (including fullscreen), metadata, and media-session controls.
- **Fit your 4K TV:** D-pad navigation, live display/HDR/network capability bar, Stats HUD, OLED pixel shift, Picture-in-Picture, and persistent light/dark themes.
- **Stay available:** optional PIN protection, boot startup, automatic mDNS discovery recovery on network changes, and background receiver operation.

### Latest update: 2.1.0

4K TV overhaul adding auto HDMI/seamless frame-rate matching, GLES CAS mirroring sharpness, 4K HEVC resolution handling, fast-start Media3 buffering, live subtitle rendering and audio/subtitle track selection, a live Stats HUD for AirPlay video and mirroring, reactive ViewModel updates with non-blocking log persistence, automatic mDNS discovery refresh, fullscreen music lounge, and OLED pixel shift. See the [release notes](https://github.com/ebreen/shield-airplay/releases/tag/v2.1.0-shield) for details.

## Install

1. Download `Shield-AirPlay-2.1.0-shield.apk` from Releases and sideload it with a file manager, or use ADB:

   ```bash
   adb install -r Shield-AirPlay-2.1.0-shield.apk
   ```

2. Open **Shield AirPlay**. Allow **Display over other apps** if you want incoming casts to open automatically.
3. Keep the sender and Shield on the same LAN. Use the sender app's **AirPlay** button for video/audio, or **Control Center → Screen Mirroring → Shield AirPlay** for mirroring.

The package is `no.gior.shieldairplay`. Updates signed with the same release key preserve app data. Tailscale can carry ADB installation traffic, but it does not provide ordinary AirPlay multicast discovery.

## Limits

DRM-protected video, including protected Apple TV content, and AirPlay 2 multi-room audio are not supported. Network and sender compatibility can vary.

UxPlay includes a reverse-engineered FairPlay compatibility component whose upstream project describes its legal status as unclear. Review the laws that apply where you use or distribute it.

## Build and contribute

```bash
git clone --recurse-submodules https://github.com/ebreen/shield-airplay.git
cd shield-airplay
```

- **[Build guide](SHIELD_BUILD.md):** pinned toolchain, signing, and separate build/validation commands.
- **[Development guide](AGENTS.md):** architecture, privacy rules, lifecycle behaviour, and device acceptance.
- **[CI status](https://github.com/ebreen/shield-airplay/actions/workflows/ci.yml):** automation results, separate from release and manual-device verification.

Keep APKs, build caches, signing keys, local configuration, and device captures out of Git. Distributable binaries belong in Releases. Native builds apply the tracked UxPlay patch stack inside its submodule; preserve unrelated edits when cleaning that generated state.

## Licence and credits

Licensed under [GPLv3](LICENSE). Corresponding source and upstream attribution must remain available when distributing modified builds.

Based on [jqssun/android-airplay-server](https://github.com/jqssun/android-airplay-server), with work from [UxPlay](https://github.com/FDH2/UxPlay), [FFmpeg](https://ffmpeg.org), [libplist](https://github.com/libimobiledevice/libplist), and [Next Player](https://github.com/anilbeesetti/nextplayer).

Not affiliated with Apple Inc. Product names and trademarks belong to their respective owners.
