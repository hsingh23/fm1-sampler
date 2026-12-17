// SPDX-License-Identifier: Apache-2.0
// The FM-1's 128 factory voices (presets 001..128), as shipped in M-VAVE's V15 bank (firmware/sdk/firmware/FM-1_015.fwsc). The official
// V16 update carries no bank and keeps these. Regenerate: node firmware/tools/list-factory-voices.mjs firmware/sdk/firmware/FM-1_015.fwsc
// A preset saved over a factory slot on the FM-1 keeps its number but not this name.
#pragma once
inline const char* const kFm1Voice[128] = {
    "PIANO 1", "ORGAN 1", "SYN LEAD 1", "SYN PAD 1", "PIANO 2", "ORGAN 2", "SYN LEAD 2", "SYN PAD 2",
    "PIANO3", "ORGAN 3", "SYN LEAD 3", "SYN PAD 3", "PIANO 4", "ORGAN 4", "SYN LEAD 4", "SYN PAD 4",
    "PIANO 5", "ORGAN 5", "SYN LEAD 5", "SYN PAD 5", "PIANO 6", "ORGAN 6", "SYN LEAD 6", "SYN PAD 6",
    "PIANO 7", "ORGAN 7", "SYN LEAD 7", "SYN PAD 7", "PIANO 8", "ORGAN 8", "SYN LEAD 8", "SYN PAD 8",
    "GUITAR 1", "DS GUITAR1", "BASS 1", "SYN BASS1", "GUITAR 2", "DS GUITAR2", "BASS 2", "SYN BASS2",
    "GUITAR 3", "DS GUITAR3", "BASS 3", "SYN BASS3", "GUITAR 4", "DS GUITAR4", "BASS 4", "SYN BASS4",
    "GUITAR 5", "DS GUITAR5", "BASS 5", "SYN BASS5", "GUITAR 6", "DS GUITAR6", "BASS 6", "SYN BASS6",
    "GUITAR 7", "DS GUITAR7", "BASS 7", "SYN BASS7", "GUITAR 8", "DS GUITAR8", "BASS 8", "SYN BASS8",
    "BRASS 1", "WOODWIND 1", "STRING 1", "VOICE 1", "BRASS 2", "WOODWIND 2", "STRING 2", "VOICE 2",
    "BRASS 3", "WOODWIND 3", "STRING 3", "VOICE 3", "BRASS 4", "WOODWIND 4", "STRING 4", "VOICE 4",
    "BRASS 5", "WOODWIND 5", "STRING 5", "VOICE 5", "BRASS 6", "WOODWIND 6", "STRING 6", "VOICE 6",
    "BRASS 7", "WOODWIND 7", "STRING 7", "VOICE 7", "BRASS 8", "WOODWIND 8", "STRING 8", "VOICE 8",
    "BOWOAN", "BDWHOCARES", "BLOCK", "WAVES", "FROGBELL", "ELECT.GONG", "TORIMTORA2", "MONO M",
    "TIBET", "LOG DRUM", "COWBELL", "MONO Z", "FINGERCYM", "TIMPANI", "TAMBOURINE", "DESCENT",
    "CLANG BELL", "STEEL DRUM", "CONGA", "SAW EM UP", "BI   BEN", "KALIMBA", "GAMALONG", "SAW EM UP2",
    "TUB BELLS", "BRUSHES", "TOM TOMS", "SAW EM UP3", "ECHO", "TIMBALI", "PERCUSSION", "WHAT IF"
};
