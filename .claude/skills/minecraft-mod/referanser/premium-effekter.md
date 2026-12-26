# Premium-effekter

## Oppbygning

| Del | Lengde | Innhold |
|---|---|---|
| Varsel | 0,5–1 s | Noe stilner, lyser eller dirrer. Spilleren skjønner at noe kommer |
| Oppbygning | 2–5 s | Fart, lyd og lys øker hele veien |
| Høydepunkt | 0,2–0,5 s | Alt på én gang: lyd, risting, lys, trykkbølge |
| Avslutning | 1–3 s | Biter faller, røyk letter, himmelen går tilbake. Ingenting bare forsvinner |

## Bevegelse

- Regn ut posisjonen fra alder og seed. Ikke legg sammen fart fra bilde til bilde.
- Myk start og stopp: `p * p * (3 - 2 * p)`. Rask inn: `p * p`. Rask ut: `1 - (1 - p) * (1 - p)`.
- Start alltid nøyaktig der blokken sto, med vanlig størrelse og uten rotasjon. Ellers hopper den.
- La blokkene løsne til ulik tid. Hundre blokker i takt ser billig ut.
- Krymp til null de siste 10–16 stegene i stedet for å fjerne brått.

## Myk på alle skjermer

Spillet går 20 steg i sekundet, men skjermen viser 60–240 bilder. Alt som bare flytter seg per steg, hakker.

- Regn alltid ut posisjon, rotasjon, størrelse og farge fra `tid` (med desimaler), aldri fra `alder`.
- Ting som styres av spillverdenen, tegnes mellom forrige og nåværende posisjon. Bruk `mykPos(tid)` eller samme metode.
- Overganger mellom faser skal starte der forrige fase sluttet: samme sted, fart, størrelse og farge.
- Legg banen i en ren funksjon, `(i, tid) -> sted`, uten Minecraft-klasser som krever skjerm. Da kan den testes.
- Har du mye å gjøre på ett steg, fordel det. Ett steg på 50 ms merkes som et hakk, selv om snittet er lavt.

## Lys og farger

- `glød`, `ring` og `stråle` legger lys oppå bildet. **De kan ikke bli mørke, og et skjær foran noe svart gjør det grått.** Svarte ting tegnes med `kule`, med lyset rundt kanten.
- To eller tre farger per mod. Hvitest i kjernen, og fargen utover med alfa 0 i ytterkanten.
- `Show.himmel` gir enorm effekt for nesten ingen kostnad.
- Høyst ett glimt per effekt. Demp store hvite flater når `options.hideLightningFlash()` er på.

## Lyd

- Tre lag samtidig ved høydepunktet: en dyp (tone 0,5), en skarp og en med etterklang.
- Stigende tone gjennom oppbygningen bygger spenning.
- Lyder finnes i `.tools/mc-src/net/minecraft/sounds/SoundEvents.java`.

## Tak

| Hva | Per effekt |
|---|---|
| Blokker som tegnes samtidig | 400. Målt uten problemer i `svart_hull` |
| Nye partikler per steg | 20. Høyst 200 på ett steg ved høydepunktet |
| Kall til `former` | Noen titalls. Slå sammen flater i ett kall |
| Vesener som påvirkes | 80, satt av `Kraft` |

I `tegn`: ikke lag nye objekter per blokk, ikke les verdenen, og bruk om igjen `Quaternionf`.

## Ser billig ut, unngå
- `FLASH`-partikkelen tegner en kantete rute som kuttes av bakken.
- `END_ROD` og store hvite partikler henger igjen, og dekker skjermen når de starter nær kameraet. Start dem minst 3 blokker unna.
- Store gjennomsiktige kuler ser ut som såpebobler. Bruk en liten lysende kjerne, stråler og flate ringer langs bakken.
- Lyn uten greiner og hvit kjerne. Lyn må også leve i minst 6–9 steg for å bli sett.
- Additiv glød (`lightning()`) blir hvit mot lys himmel. Bruk `RenderTypes.debugQuads()` til farger som skal synes om dagen. Se `Streker` i `mods/slottsbombe` og `BifrostVisning` i `mods/bifrost`.
