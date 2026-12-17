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

## 2026-12-16: sampler on/off, page scrub, background service (v0.40-tape)

- **Sampler on/off** lives in `SamplerApp` (`setExtSampler`), drawn as a fifth transport icon, saved in `<data dir>/keys_sampler`
  like the theme. It only gates the other keyboards (`extNote`); pass-through to the FM-1 and recorded loops are untouched. Turning
  it off releases the notes it started (`extHeld_`), and a release for a note that never sounded is ignored. Rejected: a setting in
  the project sheet (two taps away while playing); muting the FM-1's keys only (the owner wants one switch for the layer).
- **Page scrub**: the tape loop had no input; a drag there steps pages every 44 deck units on the dominant axis, re-anchoring after
  each step, so one long swipe walks through several pages. The transport taps are registered later and win where they overlap.
- **LinkService**: a plain foreground service (no type, targetSdk 31) that only keeps the process alive; `Backend` already outlives
  the activity. QUIT stops the backend and kills the process. Tradeoff: an ongoing notification while Tape runs.

## 2026-12-16: FM-1 page, channels and voices (v0.42-tape)

- V16 takes Program Change on a channel as "preset 001-128" for the Voice(s) on it (M-VAVE's FM-1 MIDI sheet; the sheet predates
  V16, confirmed by ear only). So the app picks voices by channel: the Xkey's pass-through is re-channelled to XKEY CH and the voice
  knobs queue a Program Change (`SamplerApp::linkOut_`, polled by the Java ticker, sent with `Keyboards.sendBle`).
- FM-1 CH AUTO = the channel of the last note on from the Bluetooth FM-1 (`extSeen`), so the app needs no knowledge of the FM-1's
  Voice setup. Default XKEY CH 3: V16's FX channel defaults to 2 and reads CC1 there as an effect parameter.
- Voice knobs start at "-": the FM-1 cannot be asked which preset a Voice plays, so the app only sends what you pick.
- P_LINK is a SamplerApp page so it gets the same knob / touch machinery; it is first in the deck order. The old editor's tab grid
  shows the 10 sampler pages only. Settings live in `<data dir>/fm1_link`.
- Page swipe moved to the top right on request; touch-down / up on the notches row is a tap (no separate notch tap targets, which
  would swallow swipes that start on them).

## 2026-12-16: three FM-1 parts, named voices, FM LOOP notes (v0.43-tape)

- **Parts.** XKEY, FM-1 keys and FM LOOP each have a channel, a voice (Program Change) and a volume (CC11, which V16 applies to the
  Voices on that channel; CC7 is master). The loop gets its own channel so changing its voice does not change live playing.
- **Send on rest.** `choice()` applies on every touch event; link messages wait in `linkPending_` (latest value per kind and channel)
  and go out 150 ms after the last change. `linkResync()` resends everything set here on each Bluetooth connect, since the FM-1
  forgets nothing but the app cannot read its state.
- **Voice names.** The V16 package carries no sound bank (entries: flash, loader, config only), so the update kept the V15 factory
  bank on the device; the names are that bank's DX7 names (`engine/app/Fm1Voices.h`, generated). A preset the owner saves over a slot
  keeps its number only.
- **FM LOOP NOTES = live re-voicing, not audio re-render.** The FM-1's audio cannot reach the phone over Bluetooth (MIDI only) and the
  USB port holds the Xkey, so "re-record in the new preset" is done by replaying the recorded notes to the FM-1 every pass. Rendering
  the FM-1 into the loop as audio would need its USB audio (V16 has USB recording) through a hub: a follow-up.
- **Timing.** Notes are stamped with the Session's tape position at arrival (`status().pos`, published per audio block), not tick
  time. The 30 Hz tick schedules the next ~120 ms (at most a quarter loop) with delays; a Java `DelayQueue` thread sends each on time.
  A jump of the tape (seek, scrub, /2, a late tick) sends note-offs and restarts from the playhead. Loop speed ≠ 1 is not followed
  (events are placed on the transport position).
- **Recording edges.** Notes held when a take or overdub ends get their release there; a free take drops events past the loop end.
  With the sampler off, an armed take is started by `Session::triggerTake()`, since the take otherwise waits for a sampler note.
