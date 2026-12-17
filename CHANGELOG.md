# Changelog

## 0.43-tape (2026-12-16, not yet on the phone)
- Three FM-1 pages first: **XKEY** (channel, default CH 2; voice; volume), **FM-1** (the FM-1 keys' channel or AUTO; voice; volume;
  master), **FM LOOP** (mode AUDIO / NOTES; channel, default CH 3; voice; volume).
- Voices are named: "015 SYN LEAD 4" (the 128 factory voices, read from M-VAVE's V15 bank; V16 keeps that bank).
- Volume knobs send CC11 on the part's channel (V16: per channel), MASTER CC7. Voice and volume are sent when the knob rests (not per
  touch event) and sent again whenever the FM-1 reconnects over Bluetooth.
- FM LOOP mode NOTES: while a loop records, the notes that reach the FM-1 (Xkey and the FM-1's own keys) are kept with their tape
  position and replayed to the FM-1 on the loop channel every pass (scheduled ~120 ms ahead, sent on time). Turning LOOP VOICE
  re-voices the recording. The notes follow loop x2 / ÷2 and clear with the loop. With the sampler off a key still starts an armed take.
- Logs (logcat tag fm1sampler): the channel the FM-1's keys send on, every voice / volume message sent to it.
- `firmware/tools/list-factory-voices.mjs`: print the factory voice names of a firmware package.

## 0.42-tape (2026-12-16)
- New first page **FM-1** (stock firmware over Bluetooth): XKEY CH (the channel the Xkey's pass-through plays the FM-1 on, default 3),
  XKEY VOICE and FM-1 VOICE (send a Program Change, preset 001-128, on that channel), FM-1 CH (AUTO = the channel the FM-1's own
  keys send on). Saved across restarts. Set one FM-1 Voice per channel on the FM-1 (PRESETS > Voice > K1 channel, K4 on).
- The page swipe moved to the top right (page picture, page name, notches) and is faster: one page per ~16 units. A tap on a notch
  still goes to that page. The tape loop no longer takes swipes.

## 0.40-tape (2026-12-16)
- Sampler on/off for the other keyboards: the keyboard icon in the deck's transport row. Off (dimmed, orange slash) = the Xkey and
  the FM-1's keys only play the FM-1; notes that sound are released. Remembered across restarts. Loops keep playing.
- Swipe over the tape loop to scrub through the pages (SAMPLE, FX, ENV, LFO, ...): every ~44 units right / down is the next page.
- Keeps running in the background: a foreground service ("Tape is running" notification with Quit) holds the Xkey → FM-1 link,
  Bluetooth and the sampler when the app is left or swiped away.

## 0.39-tape (2026-12-16)
- The app is called Tape, with its own icon: the deck's tape loop (big and small wheel, orange splice) as an adaptive icon, with a
  monochrome layer for themed icons.

## 0.38-xkey (2026-12-16)
- USB MIDI keyboards (e.g. CME Xkey 37) play the selected track, with velocity.
- The app connects to the FM-1 over Bluetooth MIDI itself (asks for the Nearby devices permission) and passes the keyboard's notes,
  CC and pitch bend through to it, so the FM-1's own synth (stock V16 firmware) plays along. Notes from the FM-1's keys play the
  sampler too.
- Rescans for the FM-1 while the app is open and reconnects after it drops.
- Native libraries are 16 KB page aligned (oboe 1.9.3, flexible page sizes, uncompressed libs): no more "isn't 16 KB compatible" dialog on launch.
- targetSdk 31. Debug builds are signed with a different key than the v0.37 release: uninstall v0.37 first.
- Build: Gradle 8.9 wrapper added; build with JDK 17 (`JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew assembleDebug`).
- `tools/midi_probe.py`: list a MIDI device's ports from a Mac, ping it with the FM1-DAW PING and print what it sends.
