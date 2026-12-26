"""Lager en ny mod fra malen. Bruk: ny-mod.py <id> <KlasseNavn>. Filer som finnes fra før, røres ikke."""
import json, os, re, sys

if len(sys.argv) != 3 or not re.fullmatch(r"[a-z][a-z0-9_]*", sys.argv[1]) or not re.fullmatch(r"[A-Z][A-Za-z0-9]*", sys.argv[2]):
    sys.exit("Bruk: ny-mod.py <id med små bokstaver> <KlasseNavn>")
id_, klasse = sys.argv[1:]
her = os.path.dirname(os.path.abspath(__file__))
mal = os.path.join(her, "..", "mal")
ut = os.path.join(her, "..", "..", "..", "..", "mods", id_)


def bytt(s):
    return s.replace("@ID@", id_).replace("@KLASSE@", klasse)


for mappe, _, filer in os.walk(mal):
    for navn in filer:
        kilde = os.path.join(mappe, navn)
        rel = bytt(os.path.relpath(kilde, mal))
        mål = os.path.join(ut, rel)
        if os.path.exists(mål):
            print("beholdt ", rel)
            continue
        os.makedirs(os.path.dirname(mål), exist_ok=True)
        with open(kilde, encoding="utf-8") as f:
            innhold = bytt(f.read())
        with open(mål, "w", encoding="utf-8", newline="\n") as f:
            f.write(innhold)
        print("laget   ", rel)

# En oppskrift laget av en designer mangler ofte koblingen til koden.
sti = os.path.join(ut, "oppskrift.json")
with open(sti, encoding="utf-8") as f:
    o = json.load(f)
if "kode" not in o or "klientkode" not in o:
    o.setdefault("kode", f"{id_}.{klasse}")
    o.setdefault("klientkode", f"{id_}.klient.{klasse}Klient")
    with open(sti, "w", encoding="utf-8", newline="\n") as f:
        json.dump(o, f, ensure_ascii=False, indent=2)
        f.write("\n")
    print("koblet   oppskrift.json til koden")
