#!/usr/bin/env python3
"""Gera o ícone do Mini Chrome (quadrado escuro arredondado + logo estilo Chrome) e os mipmaps."""
from PIL import Image, ImageDraw
import os

S = 2048  # desenha grande e reduz para suavizar
BG = (27, 28, 30, 255)
RED = (234, 67, 53, 255)
YELLOW = (251, 188, 5, 255)
GREEN = (52, 168, 83, 255)
BLUE = (66, 133, 244, 255)
WHITE = (255, 255, 255, 255)

def chrome_logo(size, cx, cy, r):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    box = [cx - r, cy - r, cx + r, cy + r]
    d.pieslice(box, 210, 330, fill=RED)
    d.pieslice(box, 330, 450, fill=GREEN)
    d.pieslice(box, 90, 210, fill=YELLOW)
    rw = r * 0.47
    d.ellipse([cx - rw, cy - rw, cx + rw, cy + rw], fill=WHITE)
    rb = r * 0.37
    d.ellipse([cx - rb, cy - rb, cx + rb, cy + rb], fill=BLUE)
    # recorta em círculo
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse(box, fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(im, (0, 0), mask)
    return out

def master():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    radius = int(S * 0.22)
    # fundo escuro arredondado com borda sutil
    d.rounded_rectangle([0, 0, S - 1, S - 1], radius=radius, fill=BG, outline=(68, 71, 77, 255), width=int(S * 0.012))
    # brilho suave no topo
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([S * 0.1, -S * 0.35, S * 0.9, S * 0.55], fill=(255, 255, 255, 14))
    im.alpha_composite(glow)
    logo = chrome_logo(S, S / 2, S / 2, S * 0.33)
    im.alpha_composite(logo)
    return im

def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    m = master()
    m.resize((512, 512), Image.LANCZOS).save(os.path.join(root, "icon-master.png"))
    sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for d, px in sizes.items():
        folder = os.path.join(root, "res", "mipmap-" + d)
        os.makedirs(folder, exist_ok=True)
        m.resize((px, px), Image.LANCZOS).save(os.path.join(folder, "ic_launcher.png"))
    print("ícones gerados")

if __name__ == "__main__":
    main()
