# Decisions

## 2026-12-16: USB keyboards and the FM-1 over Bluetooth (v0.38-xkey)

**Context.** The FM-1 runs the official M-VAVE V16 firmware, not this repo's firmware. V16 does not answer the FM1-DAW protocol
(a PING SysEx sent from a Mac got no PONG; it only sends its own status SysEx every ~5 s), so the FM-1 cannot be the app's control
surface or screen. The phone has one USB-C port, taken by a CME Xkey 37.

**Decision.**
- `Keyboards.java` opens every USB MIDI device that is not the FM-1. Their notes reach the engine through a new
  `Native.extNote` → `SamplerApp::extNote(note, vel, down)`: the note as sent, with its velocity, on the selected track. No octave
  shift or chords (the keyboard has its own octave buttons), KIT pads stay note − 60.
- The same class scans BLE for the MIDI service (`03B80E5A-…`), opens a device whose name contains FM-1 / M-VAVE with
  `MidiManager.openBluetoothDevice` (no separate pairing app), rescans every ~30 s while the app runs, and reconnects when it drops.
- Pass-through: every channel message from a USB keyboard (notes, CC, pitch bend, program change, channel pressure) is sent to the
  Bluetooth FM-1, so its own synth layers with the sampler. Poly aftertouch is dropped (would flood BLE MIDI). Notes from the
  Bluetooth FM-1 (its keys) play the sampler too and are never sent back (no echo loop).
- The control-surface link in `Backend` only takes a USB device (`TYPE_USB`) named FM-1, so a Bluetooth FM-1 never gets the 30 Hz
  SysEx screen stream (BLE MIDI cannot carry it).
- targetSdk 30 → 31 so Bluetooth uses `BLUETOOTH_SCAN` (neverForLocation) + `BLUETOOTH_CONNECT` instead of a location permission.

**Tradeoffs.** With the FM-1 on Bluetooth the phone's audio goes to the phone (speaker / headphones), not to the FM-1's jack.
Bluetooth MIDI adds latency to the FM-1's layer. Each USB source has its own running-status parser: the FM-1 parser in
native-lib is shared state and its channel-1 CCs mean encoders / master volume, so external keyboards never go through `midiIn`.

**Rejected.** Feeding the Xkey into `Native.midiIn` (shared parser state, CC 7/16..22 would move encoders and volume, velocity
dropped). Requiring a separate "MIDI BLE Connect" app (an extra step every session). Flashing this repo's firmware (the owner wants
the official V16 synth engine playing).
