---
name: minecraft-mod
description: Lager flashy, raske og testede Fabric-mods for Minecraft Java i dette prosjektet. Bruk når noen vil lage, endre, teste eller levere en mod, for eksempel «lag en mod der kyrne tar hevn», «bygg nr. 7 fra planen», «tornadoen hakker» eller «lever modsene». Dekker oppskrift, felles byggeklosser, effekter, tester, skjermbilder og ferdig fil.
---

# Lag en Minecraft-mod

Målet er et wow-øyeblikk innen ti sekunder, uten at spillet hakker. En mod består av `oppskrift.json` (hva den er) og litt kode (hva som er unikt). Alt annet finnes i `core/`.

## Faste regler

1. **Endre bare `mods/<id>/`.** `core/`, `gradle/` og andre mods er felles. Mangler noe der, løs det i egen mod og meld fra i sluttrapporten.
2. **Kjør aldri `./gradlew` direkte.** Bruk skriptene under. De setter Java riktig og stiller byggingene i kø.
3. **Slå opp, ikke gjett.** Minecraft 26.4 har nye navn på mye. Fasiten ligger i `.tools/mc-src/net/minecraft/`. Mangler mappen, se `referanser/feilsøking.md`.
4. **All terrengendring går gjennom `Terreng`.** Da er kister trygge, og alt kan angres.
5. **Spillverdenen bestemmer, skjermen tegner.** Send én startmelding med `Show.start`. Ikke lag ett vesen per blokk, og ikke send meldinger hvert steg.
6. **Ingenting er ferdig før testene er grønne og du har sett på skjermbildene.** Si fra om det du ikke har testet.
7. **Ingenting personlig** i filene: ingen navn, familieord, e-post eller lokale mappestier. Ikke bruk `git commit` eller `git push`.

## Slik gjør du det

1. **Idé.** Skriv én setning: hva gjør spilleren, og hva er wow-øyeblikket? Finnes `mods/<id>/design.md`, er den fasiten for utseende, lyd og tak.
2. **Start fra malen.** `bash .claude/skills/minecraft-mod/skript/ny-mod.sh <id> <KlasseNavn>` lager mappe, kode og tester. Filer som finnes, røres ikke.
3. **Oppskrift.** Fyll ut `oppskrift.json`. Feltene står i `referanser/oppskrift-format.md`.
4. **Spillverdenen.** Skriv effekten med klossene i `referanser/byggeklosser.md`.
5. **Test tidlig.** Skriv testene mens du lager oppførselen, og kjør dem etter hver endring som betyr noe. Se `referanser/testing.md`.
6. **Skjermen.** Skriv visningen etter `referanser/premium-effekter.md`.
7. **Se på bildene** med Read. Er det tydelig hva som skjer? Ser det imponerende ut? Rett og ta nye bilder til svaret er ja.
8. **Lever** når alt i sjekklisten stemmer: `lever.sh` med alle modsene, `samspill.sh`, og til slutt `modpakke.sh`. Modden dukker opp i menyen (tasten M) av seg selv.

`mods/svart_hull` er en ferdig mod å lære av.

## Skript

Kjør fra prosjektmappen, med `bash .claude/skills/minecraft-mod/skript/` foran.

| Skript | Hva det gjør |
|---|---|
| `ny-mod.sh <id> <Klasse>` | Lager en ny mod som bygger og består testene med en gang |
| `sjekk.sh <id>` | Kompilerer alt. Raskest, bruk den oftest |
| `test.sh <id>` | Kjører testene i den ekte spillmotoren, uten vindu |
| `bilder.sh <id>` | Starter spillet, tar skjermbilder og lager `build/<id>.png` |
| `lever.sh <id>...` | Bygger ferdige filer til `dist/` |
| `samspill.sh <id>...` | Prøver de ferdige filene i `dist/` sammen, og lager `build/samspill.png` |
| `modpakke.sh` | Lager `dist/Epic-Mods-<versjon>.mrpack` av modsene i `dist/`. `installer.ps1` leser den samme filen |

## Sjekkliste

- [ ] Varsel, høydepunkt og avslutning, med myke bevegelser
- [ ] Bevegelsen er regnet ut fra `tid`, og en test viser at ingenting hopper, heller ikke ved faseskifter
- [ ] Lyd i minst tre lag, og skjermristing som passer til størrelsen
- [ ] Virker når effekten brukes to ganger, når spilleren dør, og når det ikke er noe mål
- [ ] Kister og bunnfjell står, og `endring.settTilbake()` gir samme terreng
- [ ] Ytelsestest med flere effekter samtidig: p95 under 25 ms
- [ ] `test.sh` er grønn, og du har sett på `build/<id>.png`
- [ ] Alt spilleren ser, er på engelsk: navn, beskrivelse, meldinger

## Når noe tok tid

Fant du en felle som andre vil gå i, meld den i sluttrapporten med årsak og løsning. Den som eier skillen, legger den i `referanser/feilsøking.md` eller lager et skript.
