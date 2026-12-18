"""Original block-scale TfL-inspired geometry. No transferred mesh is reused.

Run after generate_device_textures.py. Minecraft model elements are also the
source of the server's outline/collision shapes (DeviceModelGeometry).
Writes every implemented adapter in ci/targets.json.
"""

import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = MODELS = None  # set for each adapter by main()
PREFIX = "uk-ticketing-mod:block/"


def box(name, low, high, texture="steel", **face_overrides):
    faces = {face: {"texture": "#" + texture, "uv": [0, 0, 16, 16]}
             for face in ("up", "down", "north", "south", "east", "west")}
    for face, value in face_overrides.items():
        faces[face] = {"texture": "#" + value, "uv": [0, 0, 16, 16]}
    return {"name": name, "from": low, "to": high, "faces": faces}


def plane(name, low, high, face, texture, rotation=None):
    value = {"name": name, "from": low, "to": high,
             "faces": {face: {"texture": "#" + texture, "uv": [0, 0, 16, 16]}}}
    if rotation:
        value["rotation"] = rotation
    return value


def model(name, elements, textures):
    value = {"parent": "minecraft:block/block",
             "credit": "Original UKTM block-scale geometry, Implementation Secretary (2026)",
             "textures": {"particle": PREFIX + "metal", **textures}, "elements": elements}
    (MODELS / (name + ".json")).write_text(json.dumps(value, indent=2) + "\n", encoding="ascii")


def cabinets():
    parts = []
    for side, x in (("left", 0), ("right", 13)):
        parts += [box(side + " plinth", [x, 0, -4], [x+3, 2.5, 20], "dark"),
                  box(side + " cabinet", [x, 2.5, -4], [x+3, 12, 20]),
                  box(side + " body top", [x+0.1, 12, -3.5], [x+2.9, 12.4, 19.5])]
    # NORTH is travel direction: the approach nose is at the south end.
    rotation = {"origin": [1.5, 15, 15], "axis": "x", "angle": 22.5}
    head = box("approach head", [0, 14, 11], [3, 16, 19.8])
    head["rotation"] = rotation
    approach = [box("approach nose", [0, 12, 11], [3, 14, 20]), head]
    sine, cosine = math.sin(math.radians(22.5)), math.cos(math.radians(22.5))
    for z in range(11, 19):
        top = 15 - cosine - (z - (15-sine)) * sine/cosine
        if top > 14:
            approach.append(box("approach head fill " + str(z), [0, 14, z], [3, top, z+1]))
    reader = box("approach reader", [0.12, 16, 14.1], [2.88, 16.25, 16.86], "dark", up="target")
    reader["rotation"] = rotation
    display = box("approach LCD", [0.4, 16, 11.8], [2.6, 16.3, 13.2], "dark", up="lcd")
    display["rotation"] = rotation
    approach += [reader, display,
                 plane("approach status lamp", [0.2, 16.29, 14.2], [0.6, 16.29, 14.6], "up", "lamp", rotation)]
    # The reader is on the passenger's right, with its lane to the left.
    # Translate the assembly, not its UVs: notices and card artwork stay readable.
    for element in approach:
        element["from"][0] += 13
        element["to"][0] += 13
    rotation["origin"][0] += 13
    parts += approach
    for element in approach:
        other = json.loads(json.dumps(element))
        other["name"] = other["name"].replace("approach", "reverse")
        low, high = other["from"], other["to"]
        other["from"] = [16-high[0], low[1], 16-high[2]]
        other["to"] = [16-low[0], high[1], 16-low[2]]
        if "rotation" in other:
            origin = other["rotation"]["origin"]
            other["rotation"]["origin"] = [16-origin[0], origin[1], 16-origin[2]]
            other["rotation"]["angle"] *= -1
        other["faces"] = {{"north":"south", "south":"north", "east":"west", "west":"east"}.get(k,k):v
                          for k,v in other["faces"].items()}
        for face in other["faces"].values():
            face["rotation"] = 180
        parts.append(other)
    for side, x, z, face in (("approach", 13.4, 20.01, "south"),
                              ("reverse", 0.4, -4.01, "north")):
        parts += [plane(side + " blue notice", [x, 8, z], [x+2.2, 10, z], face, "notice")]
    parts += [plane("approach penalty notice", [0.4, 5, 20.01], [2.6, 8, 20.01], "south", "approach_penalty"),
              plane("reverse penalty notice", [13.4, 5, -4.01], [15.6, 8, -4.01], "north", "reverse_penalty")]
    parts += [plane("approach direction disc", [13.05, 3.5, 20.03], [15.95, 6.4, 20.03], "south", "direction"),
              plane("reverse direction disc", [0.05, 3.5, -4.03], [2.95, 6.4, -4.03], "north", "reverse_direction")]
    return parts


def paddles(opened):
    parts = []
    if opened:
        bounds = [(2.7, 8, 3, 13), (13, 3, 13.3, 8)]
    else:
        bounds = [(3, 7.85, 8, 8.15), (8, 7.85, 13, 8.15)]
    for side, (x1, z1, x2, z2) in zip(("left", "right"), bounds):
        parts.append(box(side + " paddle", [x1, 2, z1], [x2, 21, z2], "glass"))
        # Narrowing tiers make a rounded block-scale cap, without symbols.
        if opened:
            parts += [box(side + " paddle cap", [x1, 21, z1+0.4], [x2, 22, z2-0.4], "glass"),
                      box(side + " paddle crown", [x1, 22, z1+1], [x2, 22.5, z2-1], "glass")]
        else:
            parts += [box(side + " paddle cap", [x1+0.4, 21, z1], [x2-0.4, 22, z2], "glass"),
                      box(side + " paddle crown", [x1+1, 22, z1], [x2-1, 22.5, z2], "glass")]
    return parts


def gates():
    textures = {"steel": PREFIX+"metal", "light": PREFIX+"metal",
                "dark": PREFIX+"device_dark", "glass": PREFIX+"uk_barrier_glass",
                "target": PREFIX+"reader_target", "notice": PREFIX+"device_notice",
                "direction": PREFIX+"gate_direction", "reverse_direction": PREFIX+"gate_no_entry",
                "approach_penalty": PREFIX+"device_notice", "reverse_penalty": PREFIX+"metal",
                "lcd": PREFIX+"device_lcd", "lamp": PREFIX+"device_dark"}
    for opened in (False, True):
        model("uk_barrier_open" if opened else "uk_barrier_closed",
              cabinets()+paddles(opened), textures)
        state = "open" if opened else "closed"
        value = {"parent": PREFIX+"uk_barrier_"+state, "textures": {
            "approach_penalty": PREFIX+"metal", "reverse_penalty": PREFIX+"device_notice"}}
        (MODELS / ("uk_exit_barrier_"+state+".json")).write_text(json.dumps(value, indent=2)+"\n", encoding="ascii")
    exit_states = ASSETS / "blockstates/exit_barrier.json"
    value = json.loads(exit_states.read_text())
    for variant in value["variants"].values():
        variant["model"] = variant["model"].replace("block/uk_barrier_", "block/uk_exit_barrier_")
    exit_states.write_text(json.dumps(value, indent=2)+"\n", encoding="ascii")
    # A final outer cabinet, not a third panel door or a validation device.
    model("uk_barrier_side_cover", [
        box("outer plinth", [5, 0, -4], [11, 1.5, 20], "dark"),
        box("outer cabinet", [5, 1.5, -4], [11, 12, 20]),
        box("outer top", [5, 12, -3.5], [11, 12.4, 19.5], "light"),
        box("outer raised end", [5, 12, 11], [11, 16, 20]),
    ], {key: textures[key] for key in ("steel", "light", "dark")})


def validator(compact=False):
    # Upright sloping FRONT, flush with a slim steel body, not a tilted table.
    dy = -10 if compact else 0
    rotation = {"origin": [8, 13+dy, 8.5], "axis": "x", "angle": -22.5}
    parts = ([box("small mount", [6.5, 0, 7], [9.5, 3.3, 9.5])] if compact else [
        box("column plinth", [4.6, 0, 5.3], [11.4, 0.7, 10.7], "dark"),
        box("slim column", [4.8, 0.7, 5.5], [11.2, 13.3, 10.5]),
        box("front band", [4.8, 3, 10.5], [11.2, 8, 10.52], "color"),
        box("left band", [4.78, 3, 5.5], [4.8, 8, 10.5], "color"),
        box("right band", [11.2, 3, 5.5], [11.22, 8, 10.5], "color"),
    ])
    head = box("sloping head", [4.8, 12.5+dy, 6], [11.2, 18+dy, 10.5])
    head["rotation"] = rotation
    face = plane("sloping reader face", [4.8, 13.5+dy, 10.52], [11.2, 17.5+dy, 10.52], "south", "overlay", rotation)
    face["faces"]["south"]["uv"] = [0, 0, 16, 10]
    parts += [head,
              face,
              plane("approach status lamp", [7.8, 16.7+dy, 10.56], [8.15, 17.05+dy, 10.56], "south", "lamp", rotation),
              box("blue front panel", [4.9, 10+dy, 10.5], [11.1, 12.3+dy, 10.54], "notice")]
    return parts


def readers():
    textures = {"steel": PREFIX+"metal", "dark": PREFIX+"device_dark",
                "color": PREFIX+"metal", "notice": PREFIX+"device_notice",
                "overlay": PREFIX+"ticket_processor", "lamp": PREFIX+"device_dark"}
    model("ticket_processor_top_base", validator(), textures)
    model("bus_reader_head", validator(True), textures)
    for name, color, overlay in (("ticket_processor_top_none", "yellow", "ticket_processor"),
                                  ("ticket_processor_pink_top_none", "pink", "ticket_processor_pink"),
                                  ("ticket_processor_tram_top_none", "lime", "ticket_processor_tram")):
        value = {"parent": PREFIX+"ticket_processor_top_base", "textures": {
            "color": "block/lime_concrete" if color == "lime" else PREFIX+"metal", "overlay": PREFIX+overlay}}
        (MODELS / (name+".json")).write_text(json.dumps(value, indent=2)+"\n", encoding="ascii")
    model("ticket_processor_bottom", [box("pole foot", [5, 0, 5], [11, 1, 11]),
                                     box("pole", [7, 1, 7], [9, 16, 9])], {"steel": PREFIX+"metal"})
    bus = ASSETS / "blockstates/bus_reader.json"
    value = json.loads(bus.read_text())
    for variant in value["variants"].values():
        variant["model"] = PREFIX+"bus_reader_head"
    bus.write_text(json.dumps(value, indent=2)+"\n", encoding="ascii")


def main():
    global ASSETS, MODELS
    targets = json.loads((ROOT / "ci/targets.json").read_text())["implemented"]
    for target in targets:
        ASSETS = ROOT / "mod" / target["project"] / "src/main/resources/assets/uk-ticketing-mod"
        MODELS = ASSETS / "models/block"
        gates()
        readers()
    print(f"Generated device models for {len(targets)} adapters")


if __name__ == "__main__":
    main()
