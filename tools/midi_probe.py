# /// script
# requires-python = ">=3.10"
# dependencies = ["mido", "python-rtmidi"]
# ///
"""Probe a MIDI device from the Mac: list ports, send the FM1-DAW PING SysEx, print everything that comes back.

uv run tools/midi_probe.py [name-substring] [seconds]
Press keys / buttons / turn encoders on the device while it listens to see what it sends.
"""
import sys, time
import mido

name = (sys.argv[1] if len(sys.argv) > 1 else "fm").lower()
secs = float(sys.argv[2]) if len(sys.argv) > 2 else 20
print("inputs :", mido.get_input_names())
print("outputs:", mido.get_output_names())
inp = next((n for n in mido.get_input_names() if name in n.lower()), None)
out = next((n for n in mido.get_output_names() if name in n.lower()), None)
if not inp:
    sys.exit(f"no input port matching {name!r}")
with mido.open_input(inp) as i:
    if out:
        with mido.open_output(out) as o:
            # F0 7D 'D' 'A' 'W' 01 05 id(n14) F7 = PING id 1 -> the repo firmware answers PONG (ev 40)
            o.send(mido.Message("sysex", data=[0x7D, ord("D"), ord("A"), ord("W"), 0x01, 0x05, 0x00, 0x01]))
            print(f"sent DAW PING to {out}")
    print(f"listening on {inp} for {secs:.0f}s ...")
    t0 = time.time()
    while time.time() - t0 < secs:
        for m in i.iter_pending():
            print(f"{time.time() - t0:6.2f}s  {m.hex() if m.type == 'sysex' else m}")
        time.sleep(0.005)
