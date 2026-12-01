"""Reproduce the historical synthetic cues (Python soundfile 0.13.1).

Pulse counts implement the proposed Firmware art 5(6); pitch/duration are explicit
presentation choices, not a recording or claimed exact TfL sound reproduction.
An explicit output directory is required; never overwrite authentic recordings.
"""

import hashlib
import argparse
import json
import math
from pathlib import Path
import struct
import tempfile

import soundfile as sf

ROOT = Path(__file__).resolve().parents[1]
SOUNDS = None
RATE = 44100
CUES = {"validator_success": (1, 900, 0.12, 0.08),
        "validator_fail": (2, 440, 0.11, 0.08),
        "validator_emergency_fare": (3, 650, 0.09, 0.06)}


def samples(count, frequency, duration, gap):
    result = [0] * int(RATE*0.03)
    for index in range(count):
        length = int(RATE*duration)
        for n in range(length):
            fade = min(1.0, n/(RATE*0.005), (length-1-n)/(RATE*0.005))
            result.append(round(0.4*32767*fade*math.sin(2*math.pi*frequency*n/RATE)))
        if index < count-1:
            result.extend([0]*int(RATE*gap))
    return result + [0]*int(RATE*0.03)


def stable_ogg(raw, name):
    data = bytearray(raw)
    offset = 0
    serial = hashlib.sha256(name.encode("ascii")).digest()[:4]
    while offset < len(data):
        assert data[offset:offset+4] == b"OggS" and data[offset+4] == 0
        segments = data[offset+26]
        size = 27+segments+sum(data[offset+27:offset+27+segments])
        assert offset+size <= len(data)
        data[offset+14:offset+18] = serial
        data[offset+22:offset+26] = bytes(4)
        crc = 0
        for byte in data[offset:offset+size]:
            crc ^= byte << 24
            for _ in range(8):
                crc = ((crc << 1) ^ (0x04c11db7 if crc & 0x80000000 else 0)) & 0xffffffff
        data[offset+22:offset+26] = struct.pack("<I", crc)
        offset += size
    return bytes(data)


def generate():
    with tempfile.TemporaryDirectory(prefix="uktm-validator-audio-") as directory:
        scratch = Path(directory)
        for name, spec in CUES.items():
            pcm = samples(*spec)
            output = scratch / (name+".ogg")
            with sf.SoundFile(output, "w", samplerate=RATE, channels=1, format="OGG", subtype="VORBIS") as file:
                file.buffer_write(struct.pack("<"+"h"*len(pcm), *pcm), dtype="int16")
            destination = SOUNDS / (name+".ogg")
            encoded = stable_ogg(output.read_bytes(), name)
            if destination.exists() and destination.read_bytes() != encoded:
                raise ValueError(f"refusing to overwrite non-matching audio: {destination}")
            destination.write_bytes(encoded)


def verify():
    report = {"method": "Decode shipped Ogg Vorbis and count separated 5ms RMS groups above 0.03; not live client/audio evidence",
              "soundfile": sf.__version__, "libsndfile": sf.__libsndfile_version__, "cues": {}}
    for name, spec in CUES.items():
        path = SOUNDS / (name+".ogg")
        data, rate = sf.read(path)
        assert rate == RATE and data.ndim == 1 and len(data) > 0
        active = False
        tones = 0
        for start in range(0, len(data), RATE//200):
            window = data[start:start+RATE//200]
            loud = math.sqrt(sum(float(v)**2 for v in window)/len(window)) > 0.03
            if loud and not active:
                tones += 1
            active = loud
        assert tones == spec[0], (name, tones, spec[0])
        report["cues"][name] = {"sha256": hashlib.sha256(path.read_bytes()).hexdigest(),
                                "tones": tones, "sample_rate": rate, "channels": 1,
                                "frames": len(data), "seconds": round(len(data)/rate, 6)}
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--output-dir", type=Path, required=True)
    parser.add_argument("--verify-only", action="store_true")
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    SOUNDS = args.output_dir
    SOUNDS.mkdir(parents=True, exist_ok=True)
    if not args.verify_only:
        generate()
    report = verify()
    encoded = json.dumps(report, indent=2)+"\n"
    if args.report:
        args.report.write_text(encoded, encoding="ascii")
    print(encoded)
