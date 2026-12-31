# Session status: steam bath controller

Everything needed to pick the project up again. Last updated 2026-12-31.

A Raspberry Pi with a touchscreen drives, over I2C, an Arduino Mini that controls the cabin
lights (RGB LED strip) and the starry sky (high-visibility LED).

| Part | Where |
|---|---|
| Pi application (Java) | this repository, branch `upgrade-java25-pi4j4`, based on `develop`, not merged |
| Mini firmware (C++) | `../lights`, `github.com/oslucchi/lights`, branch `fix-command-buffer`, based on `develop` |
| Boards (KiCad) | `../PCB`, `github.com/oslucchi/PCB` (private) |
| Older work (2019) | GitHub `steambath_pcb` (Eagle boards), `steamGen` (first firmware for the steam generator) |
| Pi | `nebbiolo`, 192.168.200.105, user `osvaldo` |

In both repositories `master` is older than `develop`: do not start from it.

## Where we are

| Item | State |
|---|---|
| Java 25, Pi4J 4.0.2 | done, deployed to the Pi |
| Command bytes identical to the previous version, except the timer fix | covered by tests |
| Mini losing sync | fixed in the firmware, tested in a simulation on the PC; **Mini flashed on 2026-12-31**, answers the Pi |
| Buttons show the real state | the real Mini answers the status request (2026-12-31); restart of the Mini with a light on still to try |
| Main screen, lights on/off | work on the real hardware (2026-12-30, old Mini firmware) |
| Keypad with Del, number validation, dimming | tested on a virtual display, not on the touchscreen |
| Static address | active (Wi-Fi only) |
| Start at boot | works |
| Exchange with the real Mini | works; address 08 answers |
| Settings after a power cut | fixed after a real failure; not retested with a real power cut |
| Screen rotation | done on the Pi (the screen is mounted vertically) |
| Power supply | **too weak**: the Pi reports low voltage and slows down |
| Music on the main screen | deployed; 49 files copied on 2026-12-31, **not heard yet** |
| House light (bright white) | deployed on 2026-12-31, tested on the PC with the real firmware code, **not seen on the real lamps yet** |
| Steam generator | **not started**, see below |

## Resume here

### 1. Finish the hardware setup
1. **Power.** `vcgencmd get_throttled` must answer `0x0` (it was `0x50005`). Use a 5V supply of at least
   2.5A with a short cable, and preferably power the display separately.
2. **Rotation: done.** If it is ever upside down, on the Pi as root:
   `/home/osvaldo/steambath-setup/rotate-screen.sh left` (or `right`). It turns picture and touch together.
3. **Touchscreen.** Try the keypad, saving the settings, and the dimming after 5 minutes.
4. Shut down with `sudo poweroff` before unplugging.

### 2. Flash the Mini: done on 2026-12-31
The lights Mini runs firmware `da28140`. **It is an 8 MHz board**, not 16 MHz as believed: `flash.sh` now
builds for 8 MHz by default. The start-up message, read at 19200 baud, confirms the speed.

An 8 MHz Pro Mini is normally the 3.3V version, while the MAX485 modules and `../PCB/rs485-carrier` use 5V.
**To check:** what is printed on it, and which voltage powers it on which pin.

To flash again, with the Mini disconnected from the Pi and from its own supply:

    cd ../lights
    ./flash.sh /dev/ttyUSB0      # without a port it only builds; BOARD=... for a 16 MHz one

**Still to do with the Pi:** restart the application (with the old firmware it had stopped asking for the
status), then switch a light on and restart the Mini: within 30 seconds the button goes off. Then set a
timer to 10 seconds and time it.

#### What was fixed
- **Loss of sync (firmware).** The first byte of a command was read without the buffer wrap-around.
  When a command ended exactly at the end of the buffer, the Mini read all the following ones out of
  step, rejected them and in the end overwrote its own memory. Simulated with on/off cycles in Auto
  mode, the old `develop` failed at command 74 and never recovered. The fixed one handled 8000
  commands, and recovered after random garbage. Messages with a wrong length are now rejected.
  An interrupted message has the same effect on the old firmware. It happened on the real hardware on
  2026-12-30: "cabin lights off" failed with an I2C error close to a voltage drop, and the lights could
  not be switched off any more. The fixed firmware survives it in the simulation.
- **Lost commands (Java).** A command that fails or is rejected is now sent up to 3 times.
- **Timers (Java, `Parameters.setTimers()`).** The value was not halved before being split over two
  bytes, so 10 seconds were read as 20 and 5 minutes as 9. The protocol did not change.

### 3. Steam generator: the next part of the project
Osvaldo will explain the requirements. What exists today:
- The settings screen stores humidity, temperature and timer. Nothing is sent to any device.
- Both sides define, but do not implement, unit ids 3 steam power, 4 water in, 5 water out,
  6 humidity sensor. The Java side also defines a second device, address 7, for water and fans.

#### New hardware planned (Osvaldo, 2026-12-30)
- Steam generator, 4 relays: water inlet valve, water outlet valve, heater, steam valve.
- Decalcification: a flow counter for the litres of water that entered, 2 relays for the valves
  (feed and outlet), 1 relay for the pump.
- Inside the room: a 2-row display, a humidity/temperature sensor, 3 buttons.

**Decided: RS-485 for all the Minis**, including the lights, because they are all more than 1 m from the Pi.
- One Mini per job: lights (existing), steam and decalcification, room panel.
- Pi: USB to RS-485 converter. Each Mini: 5V MAX485 module, RO to RX (0), DI to TX (1), DE+RE to pin 4.
  Unplug the module to flash the Mini.
- One Cat5e cable from box to box, not a star: A/B on one pair, GND on another, 12V for the electronics on
  a third. 120 ohm between A and B only at the two ends of the cable; remove it from the modules in between.
- The light commands stay the same, wrapped in a message with address and error checking. Until the parts
  arrive the lights Mini stays on I2C: flash it as planned above.

- Converter for the Pi: Waveshare USB TO RS485 (C), isolated, FT232RNL. It has 120 ohm on board: keep the
  Pi at one end of the cable. MAX485 modules: DollaTek, 5 pieces; R7 is the 120 ohm resistor.
- Cable: 4 wires are enough, A/B twisted, 12V and GND. The Cat6 FTP already in the house will do.
- Board joining Mini, MAX485 module and LM2596 converter: `../PCB/rs485-carrier-1side`, single-sided for UV
  etching at home, checked in KiCad, not built. `../PCB/rs485-carrier` is the earlier two-sided version.
- Power: one 12V supply of 10 A or more for everything except the heater; each box makes its own 5V.
- RS-485 comes later, together with the new devices. Until then the lights stay on I2C.

Proposed, not decided: the Pi sends targets, the Mini runs the steam sequence and switches everything off if
the Pi goes silent. Heater thermostat, low-water protection and pressure valve must work without the Mini.

Open questions: heater power and phases, existing water level sensor and safety devices, valve types,
distances and order of the boxes along the cable.

### 4. Install the music
On the Pi, once: `sudo apt install mpv` (`setup-pi.sh` now includes it). Then `deploy/deploy.sh`, and copy
the music, one subfolder per choice:

    rsync -rtv "Native flute" osvaldo@192.168.200.105:music/

The amplifier is on the headphone jack. Check with `alsamixer -c 0` that its level is up.

### 5. Merge
Once the hardware works, merge `upgrade-java25-pi4j4` into `develop`.

## I2C protocol

The protocol stays as it is for now, so that the Mini and the Pi keep talking. A rewrite would
change both sides together. The Java side was checked against the firmware sources (`develop`).

- Bus 1, device address 8. Unit 1 = RGB strip, unit 2 = starry sky.
- The first byte sent is the length, which counts itself: `length, unit, command, parameters...`
  (in the Java code `command[0]` is the address and is not sent as data).

| Command | Parameters |
|---|---|
| 1 status | none. Answer: `8, 00, R, G, B, on, mode (0 manual, 1 auto), fading (0 no, 1 in, 2 out)`. The old firmware answers only `5, 00, R, G, B` |
| 2 manual | R G B |
| 3 auto | max RGB, min RGB, speed RGB, start RGB, 3 timers |
| 4 brightness | R G B |
| 5 on/off | 1 or 0 |
| 6 speed | R G B |
| 7 reset timers | none |
| 8 set timers | 3 timers |
| 9 fade | on/off, direction (1 in, 2 out), time in auto, time in manual, lower RGB |

- Answer: byte 0 = length, byte 1 = status: `00` ok, `FE` not ready, `FF` rejected.
  Java reads up to 10 times, 50 ms apart, and sends a failed or rejected command up to 3 times.
- A timer is 2 bytes: 2 bits of unit (0 seconds, 1 minutes, 2 hours, 3 days), 7 bits of value,
  7 bits of the next smaller unit. When the unit is seconds these are hundredths
  ("Mils" on the screen: 10 = 100 ms).

### Pi4J 4.0.2 pitfalls
Use `I2CImplementation.DIRECT`.
- `FILE` opens the device read-only, so every write fails, and it ignores offset and length.
- `SMBUS` would change the framing seen by the Mini.

## Code layout

- `src/main/java/Steambath.java`: entry point
- `src/main/java/it/lsoft/steambath/`
  - `SteamBathManager`: main screen; `SteambathConfiguration`: settings screen
  - `I2CComm`: builds the commands, handles status and retries
  - `MiniLink`: runs all I2C in one background thread and asks for the status (`LightStatus`)
  - `music/`: `MusicPanel` (controls), `MusicPlayer` (drives mpv), `MusicSource` (folders and stations)
  - `I2CTransport`: raw bytes; `Pi4jTransport` (real), `SimulatedTransport` (PC)
  - `Commons/`: `Parameters` (settings), `ScreenDimmer`, `VirtualKeyboard` (keypad),
    `NumericField` (validation), `SlideSwitch` (house light), `Fonts` (bundled Arsenal font, SIL OFL)
- `src/test/`: tests, and the reference I2C frames recorded from the old code
- `deploy/`: scripts and service for the Pi

## Build, run, deploy

Needs JDK 25 or later. On the development PC it is in `~/.jdks/temurin-25`.

    export JAVA_HOME=~/.jdks/temurin-25
    mvn clean package        # build and test
    deploy/deploy.sh         # build, test, copy to the Pi, restart the app if running

Run without the Mini; commands go to `log/SteamBathManager.log` under the current directory:

    java -Dsteambath.simulate=true -jar target/steamBathJava-0.0.1-SNAPSHOT.jar

Run on the Pi with the window on the PC:

    ssh -Y osvaldo@192.168.200.105 'cd /opt/steambath && java -Dsteambath.simulate=true -jar steamBathJava.jar'

The window has no border: tap "Edwin Jarvis, here to serve you" to quit.

## The Pi

Raspberry Pi 3 Model B+, Raspberry Pi OS Lite 64-bit (Debian 13). `sudo` asks for a password.

- `deploy/setup-pi.sh` (already run): Java, X server, openbox, I2C, service. Safe to run again.
- `deploy/set-static-ip.sh` (already run): fixed address, back to DHCP if the router is unreachable.
  Reserve the address on the router too (MAC b8:27:eb:9e:8c:6a).
- `steambath.service` starts X on tty7 and runs `/opt/steambath/session.sh`, which restarts the
  application after a crash or a deploy. Quitting from the screen is meant to end the session.
- Application and logs: `/opt/steambath`. Settings: `~/.steambath/config.txt`, created at first start
  from the defaults in the jar and not touched by deploys. Missing or invalid values are replaced by the
  defaults; a file with invalid values is also kept as `config.txt.damaged`.
- `deploy.sh` does not update `/etc/systemd/system/steambath.service`: run `setup-pi.sh` again for that.

## Behaviour to know about

- **Settings pages:** two, with "Next page" / "Previous page" at the bottom. Save stores both pages, Cancel
  drops the changes of both. The second one has the house light white, the dark screen, and how often the
  lights are checked; these apply at once. Music folder and radio stations are shown there but can be
  changed only in the file (the on-screen keypad has numbers only).
- **Dimming:** `[screen]` in the settings file: `dimAfterSecs` (300, 0 = never), `dotDiameterMm` (8),
  `diagonalInches` (7). The dot size assumes 600x1024 pixels. The touch that wakes the screen is
  swallowed. The mouse arrow is hidden while black. The backlight stays on.
- **Numbers:** fields take digits only. Out-of-range values become the nearest allowed one, and an empty
  field gets its previous value back. Colours 0-255, timers 0-127, fade 0-600 s (auto) and 30-7679 s (manual).
- **Buttons follow the Mini:** a tap locks the controls until the Mini confirms; if it does not, the button
  stays as it was and a red message appears. The real state is also read at startup, after a failure, after
  switching Fade, and every `statusSecs` (30, section `[mini]` of the settings file). With the old
  firmware only the confirmation works: every extra message brings its loss of sync closer, so the
  application asks once and stops.
- **While Fade is on** the light buttons are locked and Auto/Manual is not updated: the Mini alternates
  the two by itself. Switching Fade off leaves both lights in Auto.
- **House light:** slide or tap. It lights the RGB strip in white (`[houseLight]` red, green, blue in the
  settings file, 255 each: lower one if the white looks tinted), stopping Fade if needed. Switching it off
  brings the cabin lights back if they were on. Tapping Cabin lights replaces it with the colours.
- **Music:** the master copy is on the PC in `/archive/Music`, one folder per choice. After adding files there:
  `rsync -rt --modify-window=1 /archive/Music/ osvaldo@192.168.200.105:music/`
- **Music** plays until it is stopped. Each subfolder of `~/music` is a choice, played in random order; new
  ones appear without a restart. Stations are in `[radio]` of the settings file, `name = address`. If a
  station fails, the first folder plays instead. Settings: `[music]` (`folder`, `volume`, `choice`).
  mpv is a separate process, started at the first use. To test with another player command:
  `-Dsteambath.mpv="/path/mpv --ao=null"`.
- `../Arduino/forno` is unrelated.
