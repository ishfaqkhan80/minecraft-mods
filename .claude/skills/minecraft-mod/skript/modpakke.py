"""Lager dist/Epic-Mods-<versjon>.mrpack av modsene i dist/, med Fabric og modsene i gradle.properties.
Pakken åpnes i Modrinth App og Prism Launcher, og installer.ps1 leser den samme filen.
Bruk: modpakke.py   (kjør lever.sh og samspill.sh først)"""
import glob, io, json, os, re, sys, urllib.parse, urllib.request, zipfile

rot = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", ".."))
os.chdir(rot)
with open("gradle.properties", encoding="utf-8") as f:
    v = dict(re.findall(r"^\s*([\w.]+)\s*=\s*(.+?)\s*$", f.read(), re.M))
mc = v["minecraft_version"]

# Mods fra andre. Navnet på Modrinth, og versjonsnummeret der.
ANDRE = {"fabric-api": v["fabric_api_version"], "sodium": v["sodium_version"], "lithium": v["lithium_version"]}

våre = sorted(glob.glob("dist/*.jar"))
if not våre:
    sys.exit("Ingen ferdige mods i dist/. Kjør lever.sh først.")
ider = [re.sub(r"-\d.*$", "", os.path.basename(j)) for j in våre]
if len(set(ider)) != len(ider):
    sys.exit("Flere versjoner av samme mod i dist/. Fjern den gamle.")
kjerner = set()
for jar in våre:
    with zipfile.ZipFile(jar) as z:
        kjerner |= {z.read(n) for n in z.namelist() if n.startswith("META-INF/jars/modkjerne-")}
if len(kjerner) != 1:
    sys.exit("Modsene har ulike kjerner. Kjør lever.sh med alle samtidig.")

filer = []
for navn, versjon in ANDRE.items():
    url = f"https://api.modrinth.com/v2/project/{navn}/version/{urllib.parse.quote(versjon)}"
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "epic-mods-pack"}), timeout=30) as svar:
        utgave = json.load(svar)
    if mc not in utgave["game_versions"] or "fabric" not in utgave["loaders"]:
        sys.exit(f"{navn} {versjon} støtter ikke Minecraft {mc} med Fabric.")
    fil = next(x for x in utgave["files"] if x["primary"])
    filer.append({
        "path": "mods/" + fil["filename"],
        "hashes": {"sha1": fil["hashes"]["sha1"], "sha512": fil["hashes"]["sha512"]},
        "env": {"client": "required", "server": "required" if navn != "sodium" else "unsupported"},
        "downloads": [fil["url"]],
        "fileSize": fil["size"],
    })

indeks = {
    "formatVersion": 1,
    "game": "minecraft",
    "versionId": v["pack_version"],
    "name": "Epic Mods",
    "summary": "Black holes, meteors, tornadoes, flying castles, rainbow bridges and Thor's hammer.",
    "files": filer,
    "dependencies": {"minecraft": mc, "fabric-loader": v["loader_version"]},
}
minne = io.BytesIO()
with zipfile.ZipFile(minne, "w", zipfile.ZIP_DEFLATED) as z:
    def legg(sti, data):
        # Fast tidspunkt, så samme innhold gir samme fil.
        info = zipfile.ZipInfo(sti, (2026, 1, 1, 0, 0, 0))
        info.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(info, data)
    legg("modrinth.index.json", json.dumps(indeks, indent=2).encode())
    for jar in våre:
        with open(jar, "rb") as f:
            legg("overrides/mods/" + os.path.basename(jar), f.read())

for gammel in glob.glob("dist/*.mrpack"):
    os.remove(gammel)
ut = f"dist/Epic-Mods-{v['pack_version']}.mrpack"
with open(ut, "wb") as f:
    f.write(minne.getvalue())
print(f"{ut}: {len(våre)} egne mods, {len(filer)} fra Modrinth, {len(minne.getvalue()) // 1024} kB")
