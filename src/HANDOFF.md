# Handoff: steam bath controller

Swing touchscreen application on a Raspberry Pi. It drives, over I2C, an Arduino Mini that
controls the cabin lights (RGB LED strip) and the starry sky (high-visibility LED).

State as of 2026-12-30, branch `upgrade-java25-pi4j4` (based on `develop`, not merged).
`master` is much older than `develop` and has a different, unused I2C design: do not start from it.

## Status

| Item | State |
|---|---|
| Java 25, Pi4J 4.0.2 | done, deployed to the Pi |
| Command bytes identical to the previous version | covered by tests |
| UI, keypad, dimming | tested on a virtual display, not on the touchscreen |
| Static address | active, 192.168.200.105 (Wi-Fi only) |
| Start at boot | service enabled, **never tested** |
| Exchange with the real Mini | **never tested**, no Mini was attached |

With no Mini attached, the Pi issued I2C messages with the right address, length and bytes,
and they ended in an I/O error.

### Next: test with the hardware
1. The application starts by itself at power on (`systemctl status steambath`, `journalctl -u steambath`).
2. The picture is the right way up and touches land in the right place.
   Rotation: `ROTATE=` in `/etc/default/steambath`.
3. `/usr/sbin/i2cdetect -y 1` shows address 08, and the lights respond.

## Layout

- `src/main/java/Steambath.java`: entry point
- `src/main/java/it/lsoft/steambath/`
  - `SteamBathManager`: main screen; `SteambathConfiguration`: settings screen
  - `I2CComm`: builds the commands, handles status and retries
  - `I2CTransport`: raw bytes; `Pi4jTransport` (real), `SimulatedTransport` (PC)
  - `Commons/Parameters`: settings; `Commons/ScreenDimmer`; `Commons/VirtualKeyboard`: numeric keypad;
    `Commons/Fonts`: registers the bundled Arsenal font (SIL OFL)
- `src/test/`: tests, and the reference I2C frames recorded from the old code
- `deploy/`: scripts and service for the Pi

## I2C protocol: do not change it for now

The Mini already runs its own firmware, whose source is not in this repository. The protocol is
known only from the Java side. It has oddities and may be rewritten later, together with the firmware.

- Bus 1, one device at address 8. Unit 1 = RGB strip, unit 2 = starry sky.
- The first byte sent is the length, which counts itself: `length, unit, command, parameters...`
  (in the code, `command[0]` is the address and is not sent as data).
- Commands: 2 manual, 3 auto, 4 brightness, 5 on/off, 6 speed, 7 reset timers, 8 set timers, 9 fade.
  1 (get actual) is defined but not implemented.
- Answer: byte 0 = length, byte 1 = status: `00` ok, `FE` not ready (10 reads at most, 50 ms apart),
  `FF` rejected. The old code also used `FF` as an acknowledgement elsewhere, so its meaning is uncertain;
  as before, it is not treated as a failure.
- The timer encoding in `Parameters.setTimers()` looks wrong (the high bits are masked but not shifted).
  Left as is, because the Mini may depend on it.

### Pi4J 4.0.2 pitfalls
Use `I2CImplementation.DIRECT`.
- `FILE` opens the device read-only, so every write fails, and it ignores offset and length.
- `SMBUS` would change the framing seen by the Mini.

## Build, run, deploy

Needs JDK 25 or later. On the development PC it is in `~/.jdks/temurin-25`.

    export JAVA_HOME=~/.jdks/temurin-25
    mvn clean package        # build and test
    deploy/deploy.sh         # build, test, copy to osvaldo@nebbiolo.local, restart the app if running

Run without the Mini; commands go to `log/SteamBathManager.log` under the current directory:

    java -Dsteambath.simulate=true -jar target/steamBathJava-0.0.1-SNAPSHOT.jar

Run on the Pi with the window on the PC:

    ssh -Y osvaldo@nebbiolo.local 'cd /opt/steambath && java -Dsteambath.simulate=true -jar steamBathJava.jar'

The window has no border: tap "Edwin Jarvis, here to serve you" to quit.

## The Pi

Raspberry Pi 3 Model B+, hostname `nebbiolo`, Raspberry Pi OS Lite 64-bit (Debian 13). `sudo` asks for a password.

- `deploy/setup-pi.sh` (already run): Java, X server, openbox, I2C, service. Safe to run again.
- `deploy/set-static-ip.sh` (already run): fixed address, back to DHCP if the router is unreachable.
- `steambath.service` starts X on tty7 and runs `/opt/steambath/session.sh`, which restarts the
  application after a crash or a deploy. Quitting from the screen is meant to end the session.
- Application and logs: `/opt/steambath`. Settings: `~/.steambath/config.txt`, created at first start
  from the defaults in the jar and not touched by deploys.
- `deploy.sh` does not update `/etc/systemd/system/steambath.service`: run `setup-pi.sh` again for that.

## Dimming

`[screen]` in the settings file: `dimAfterSecs` (300, 0 = never), `dotDiameterMm` (8), `diagonalInches` (7).
The size of the dot assumes 600x1024 pixels. The touch that wakes the screen is swallowed until it is released.
The backlight stays on.

## Known limitations

- Humidity, temperature and steam timer are only stored: nothing is sent to any device. "Music" is only a title.
- I2C runs on the UI thread: a Mini that is never ready blocks the screen for about half a second per command.
- Numeric fields are not validated: empty text, or timer values above 127, raise an exception and Save does nothing.
- The keypad has no delete key. Tapping a field selects its content, so typing replaces it.
- The fade command uses the cabin lights' fade timers for the starry sky too.

`Arduino/forno` and `PCB`, next to this repository, were not used for this work; `forno` is unrelated.
