"""Setter alle skjermbilder i en mappe sammen til ett bilde. Bruk: oversikt.py <mappe> <ut.png> [filter]"""
import glob, os, sys
from PIL import Image

filer = [f for f in sorted(glob.glob(os.path.join(sys.argv[1], "*.png"))) if len(sys.argv) < 4 or sys.argv[3] in f]
bilder = [Image.open(f).convert("RGB") for f in filer]
if not bilder:
    sys.exit("Fant ingen bilder i " + sys.argv[1])
b = 800
h = b * bilder[0].height // bilder[0].width
ut = Image.new("RGB", (b * 2, h * ((len(bilder) + 1) // 2)))
for i, bilde in enumerate(bilder):
    ut.paste(bilde.resize((b, h)), (i % 2 * b, i // 2 * h))
ut.save(sys.argv[2])
print(len(bilder), "bilder:", *[os.path.basename(f) for f in filer], sep="\n  ")
