"""Reproducible generic UKTM pixel assets for the Nautilus Card presentation.

Editable drawing commands, not sampled or transferred images. No operator logo,
contactless emblem, Minecraft texture or external font is an input. The spiral
and card mark are drawn here. Functional yellow/pink/green reader cues remain.
Run with Python3 and Pillow; outputs all implemented adapters in ci/targets.json.
"""
import json
import math
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
INK, STEEL, LIGHT = '#18343b', '#78938e', '#d8e7dd'
TEAL, SAND, WHITE = '#147d79', '#f5d9a3', '#ffffff'
YELLOW, PINK, TRAM_GREEN = '#ffcd00', '#ec008c', '#5fb526'


def canvas(size, colour):
    return Image.new('RGBA', (size, size), colour)


def spiral(draw, box, colour, width=1):
    x0, y0, x1, y1 = box
    cx, cy = (x0+x1)/2, (y0+y1)/2
    radius = min(x1-x0, y1-y0)/2
    points = []
    for n in range(100):
        t = n/99
        a = -math.pi/2 + t*math.pi*3.5
        r = radius*(1-t)*0.92 + radius*0.08
        points.append((round(cx+math.cos(a)*r), round(cy+math.sin(a)*r)))
    draw.line(points, fill=colour, width=width)


def target(size, colour=YELLOW):
    im = canvas(size, INK)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((1, 1, size-2, size-2), radius=max(2,size//5), fill=colour)
    # A plain card inside four corner marks; no operator or radio-wave emblem.
    lo, hi = size//4, size*3//4
    d.rectangle((lo, size*3//8, hi, size*5//8), fill=INK)
    d.line((lo+2, size*7//16, hi-2, size*7//16), fill=WHITE, width=max(1,size//16))
    for x, sign in [(size//7,1),(size-size//7-1,-1)]:
        d.line((x, size//4, x, size*3//4), fill=INK, width=max(1,size//20))
        d.line((x, size//4, x+sign*size//10, size//4), fill=INK)
        d.line((x, size*3//4, x+sign*size//10, size*3//4), fill=INK)
    return im


def lane(allowed):
    im=canvas(32, INK);d=ImageDraw.Draw(im)
    d.rounded_rectangle((1,1,30,30),radius=4,outline=LIGHT,width=2)
    if allowed:
        d.polygon([(16,5),(27,16),(21,16),(21,27),(11,27),(11,16),(5,16)],fill='#79d28d')
    else:
        d.ellipse((5,5,26,26),fill='#df625a');d.rectangle((8,14,23,17),fill=WHITE)
    return im


def reader(colour=YELLOW,tram=False):
    im=canvas(64,STEEL);d=ImageDraw.Draw(im)
    d.rectangle((0,0,63,63),outline=INK,width=2)
    d.rectangle((4,12,25,28),fill=INK)
    d.rectangle((6,15,23,25),fill='#c1d6a9')
    im.alpha_composite(target(30,colour),(31,8))
    # Deliberately plain panel pattern rather than an operator livery.
    for y in (46,51,56):d.line((6,y,56,y),fill=LIGHT)
    if tram:d.rectangle((3,38,60,40),fill=TRAM_GREEN)
    return im


def render():
    out={}
    metal=canvas(64,STEEL);d=ImageDraw.Draw(metal)
    for x in range(64):
        v=118+(x*11+7)%9;d.line((x,0,x,63),fill=(v,v+17,v+12))
    d.rectangle((0,0,63,63),outline=LIGHT);out['block/metal.png']=metal
    glass=canvas(32,'#afd3c3');d=ImageDraw.Draw(glass)
    d.rectangle((0,0,31,31),outline=TEAL,width=2)
    for n in (0,8,16):d.line((n,31,31,n),fill='#d8eee0')
    out['block/uk_barrier_glass.png']=glass
    out['block/reader_target.png']=target(32)
    notice=canvas(16,SAND);d=ImageDraw.Draw(notice);spiral(d,(3,3,12,12),INK)
    out['block/device_notice.png']=notice
    out['block/gate_direction.png']=lane(True);out['block/gate_no_entry.png']=lane(False)
    dark=canvas(16,INK);ImageDraw.Draw(dark).rectangle((1,1,14,14),outline='#28474c')
    out['block/device_dark.png']=dark
    lcd=canvas(32,INK);d=ImageDraw.Draw(lcd);d.rectangle((3,4,28,27),fill='#c1d6a9')
    out['block/device_lcd.png']=lcd
    out['block/ticket_processor.png']=reader()
    out['block/ticket_processor_pink.png']=reader(PINK)
    out['block/ticket_processor_tram.png']=reader(tram=True)
    casing=canvas(64,STEEL);d=ImageDraw.Draw(casing)
    d.rectangle((0,0,63,63),outline=INK,width=2)
    for y in range(45,58,3):d.line((38,y,55,y),fill=INK)
    d.line((4,4,59,4),fill=LIGHT);out['block/ticket_machine_casing.png']=casing
    pom=canvas(64,LIGHT);d=ImageDraw.Draw(pom)
    d.rectangle((0,0,63,63),outline=INK,width=2)
    d.rectangle((3,3,60,14),fill='#323e48') # plain, unbranded header
    d.rectangle((6,19,39,44),fill=INK);d.rectangle((8,21,37,41),fill='#c1d6a9')
    for y in (25,31,37):d.line((11,y,26,y),fill=INK,width=2);d.rectangle((30,y,34,y+2),fill=TEAL)
    pom.alpha_composite(target(16),(43,23))
    for y in (44,51):d.rectangle((44,y,57,y+3),fill=INK)
    out['block/tfl_ticket_machine_block.png']=pom # compatibility resource path, not public branding
    card=canvas(32,(0,0,0,0));d=ImageDraw.Draw(card)
    d.rounded_rectangle((0,6,31,25),radius=3,fill=SAND,outline=INK)
    d.rectangle((2,20,29,23),fill=TEAL)
    spiral(d,(3,8,16,19),INK)
    # Original N mark; no borrowed shell sprite or host font.
    d.line((21,17,21,10,27,17,27,10),fill=TEAL,width=2)
    out['item/oyster_card.png']=card # compatibility item/resource id is unchanged
    assert len(out)==14
    return out


def main():
    images=render()
    targets=json.loads((ROOT/'ci/targets.json').read_text())['implemented']
    for target in targets:
        folder=ROOT/'mod'/target['project']/'src/main/resources/assets/uk-ticketing-mod/textures'
        for name,im in images.items():
            destination=folder/name;destination.parent.mkdir(parents=True,exist_ok=True)
            im.save(destination,optimize=False)
    print(f'Generated {len(images)} original pixel assets for {len(targets)} adapters')


if __name__=='__main__':main()
