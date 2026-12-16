#!/usr/bin/env python3
import os
import sys

from PIL import Image, ImageChops, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)

ANDROID_SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
LOGO_SIZE = 512
LOGO_RADIUS = 113


def rounded(im, radius):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, im.size[0] - 1, im.size[1] - 1], radius=radius, fill=255)
    out = im.copy()
    out.putalpha(ImageChops.multiply(out.getchannel("A"), mask))
    return out


def main():
    src_path = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "assets", "logo_source.png")
    src = Image.open(src_path).convert("RGBA")
    src.putalpha(src.getchannel("A").point(lambda v: 255 if v > 0 else 0))

    logo = rounded(src.resize((LOGO_SIZE, LOGO_SIZE), Image.NEAREST), LOGO_RADIUS)
    logo.save(os.path.join(ROOT, "assets", "logo.png"))

    for dpi, s in ANDROID_SIZES.items():
        d = os.path.join(ROOT, "app", "src", "main", "res", f"mipmap-{dpi}")
        os.makedirs(d, exist_ok=True)
        logo.resize((s, s), Image.NEAREST).save(os.path.join(d, "ic_launcher.png"))

    print("generated: assets/logo.png, android mipmap x5")


if __name__ == "__main__":
    main()