"""Setter skjermbildene i en mappe sammen til ark med 8 bilder. Bruk: oversikt.py <mappe> <ut.png> [filter]

Første ark heter ut.png, de neste ut_2.png, ut_3.png og så videre."""
import glob, os, sys
from PIL import Image

PER_ARK, BREDDE = 8, 800
filer = [f for f in sorted(glob.glob(os.path.join(sys.argv[1], "*.png"))) if len(sys.argv) < 4 or sys.argv[3] in f]
if not filer:
    sys.exit("Fant ingen bilder i " + sys.argv[1])
rot, endelse = os.path.splitext(sys.argv[2])
for gammel in glob.glob(glob.escape(rot) + "_[0-9]*" + endelse):
    os.remove(gammel)
for ark, start in enumerate(range(0, len(filer), PER_ARK), 1):
    bilder = [Image.open(f).convert("RGB") for f in filer[start:start + PER_ARK]]
    h = BREDDE * bilder[0].height // bilder[0].width
    ut = Image.new("RGB", (BREDDE * 2, h * ((len(bilder) + 1) // 2)))
    for i, bilde in enumerate(bilder):
        ut.paste(bilde.resize((BREDDE, h)), (i % 2 * BREDDE, i // 2 * h))
    sti = rot + (f"_{ark}" if ark > 1 else "") + endelse
    ut.save(sti)
    print(sti, *[os.path.basename(f) for f in filer[start:start + PER_ARK]], sep="\n  ")
