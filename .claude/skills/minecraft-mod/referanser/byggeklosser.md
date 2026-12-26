# Byggeklosser i core/

Les klassen før du bruker den. De er korte. 20 steg er ett sekund.

## Spillverdenen (`modkjerne`)

| Klasse | Bruk den til |
|---|---|
| `Utvidelse` | Inngangen til modden. `lagGjenstand` må finnes. `registrer` er for egne vesener, blokker og hendelser |
| `Effekt` | Noe som varer i noen sekunder: `start`, `tikk`, `avslutt`. `avslutt` kalles alltid, så rydd opp der |
| `Effekter` | `start(level, effekt)` svarer false når det er fullt. `aktive(level, Type.class)` finner de som kjører |
| `Terreng` | `velgKule`, `erTrygg` (lar kister, dører, senger, vann og det som støtter dem stå), `kanFlyttes`, `kanFylles`, og `nyEndring` med `fjern`, `plasser`, `bytt`, `fullfør` og `settTilbake` |
| `Kraft` | `sug` (hvert steg), `slyng` (én gang), `sett` for egen fart. Virker også på spillere |
| `Vern` | Før all skade. `erMål(vesen, spiller)` freder også navngitte og rolige nøytrale monstre. `erFiende` er enhver `Enemy` uten eier |
| `Svar` | Hva `use` svarer når serveren kan avvise bruken |
| `Kastbar` | Gjenstand som kastes og gjør noe ved treff. Forsvinner ved første treff |
| `Show` | `start`, `flytt`, `stopp`, `skjelv`, `himmel`, `glimt`, `lyd` |
| `Frys` | Spør om tiden er stoppet et sted. `Effekt.sted()` gjør at effekter fryser av seg selv |
| `Ytelse` | `siste(server, 100)` gir snitt, p95 og maks |

## Skjermen (`modkjerne.klient`)

| Klasse | Bruk den til |
|---|---|
| `KlientEffekter` | `registrer(id, Visning::new)` kobler navnet i `Show.start` til visningen |
| `KlientEffekt` | `start` regner ut alt som er fast, `tikk` lager partikler, `tegn` tegner. Feltene `pos`, `seed`, `data`, `blokker`, `tilfeldig`, `lys` er klare |
| `Tegner` | `blokk`, `kule`, `glød`, `ring`, `stråle`, `lyn`, `omriss`, `gjenstand`, og `former` for egen geometri |
| `Folgelyd` | Lyd i løkke som følger noe. Kall `slutt()` når effekten er over |

## Mønstre

**Terreng fordelt over flere steg:** ta tiden med `System.nanoTime()`, og stopp løkken når `Terreng.Endring.tidenErUte(startet)`. Fortsett på neste steg. Kall `fullfør()` én gang, i `avslutt()`. Den lar sand rase, fakler løsne og gjerder rette seg, og husker alt til angringen. Vet effekten selv hvilke steder som trenger det, bruk `ordne(pos)`. Kall aldri `updateNeighbourShapes` selv, for da kan det ikke angres.

**Blokker som løsner akkurat når de begynner å fly:** legg tidslinjen i en egen klasse som både effekten og visningen bruker, slik `svart_hull.Tid` gjør. Send blokkene i `Show.start` i den rekkefølgen de løsner.

**Effekt som flytter seg:** kall `Show.flytt` hvert 5. steg, og bruk `mykPos(tid)` når du tegner.

**Bruk som kan bli avvist:** nedkjølingen starter når `use` lykkes, også på skjermsiden. Returner `Svar.VENT` på skjermsiden. Fra spillverdenen: `SUCCESS_SERVER` når bruken ble godtatt, ellers `Svar.nei(spiller, stabel)`. Bruk aldri `FAIL` på skjermsiden: Da brukes tingen i den andre hånden i samme klikk.
