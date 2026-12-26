# Tors hammer

**Wow-øyeblikket:** Hammeren smeller inn i første fiende, lynet spretter videre fra monster til monster i en stigende tromming, og så smekker hammeren tilbake i hånden med et tordenskrall.

**Særpreg:** rask, skarp og vannrett. Hvitt og isblått, korte lyder i fast rytme. (Meteorstaven er langsom og loddrett, Bifrost er myk og musikalsk.)

## Tidslinje (20 ticks = 1 sekund)
| Tick | Fase | Hva som skjer |
|---|---|---|
| 0–3 | Varsel | 24 gnister suges inn mot hammeren, og den skjelver i hånden |
| 4 | Kast | Hammeren skytes ut fra hånden med en liten trykkring |
| 4–20 | Flukt | Opptil 40 blokker. Roterer 40° per tick om sin egen tverrakse, med lysende hale |
| T | Treff | Hammeren «henger» i fienden i 3 ticks (hit-stop). Hvitt glimt, ring langs bakken |
| T+3 | Kjede | Et nytt lynhopp hver 3. tick, inntil 8 hopp. Hammeren svever over første fiende og spinner stadig raskere |
| K = siste hopp + 4 | Høydepunkt | Ett stort lyn fra himmelen ned i hammeren. Alle truffne lyser opp samtidig og løftes en halv blokk |
| K+4 → R | Retur | Hammeren flyr i en bue til hånden på 10–20 ticks |
| R | Fangst | Smell, ring ut fra spilleren, gnister i 10 ticks. Så er alt borte |

Hele turen tar 2–4 sekunder. T er når hammeren treffer, uansett avstand.

## Bevegelse
- **Ut:** rett linje. Avstand = `40 · easeOutQuad(t/16)`, så den er raskest idet den forlater hånden.
- **Sveving:** opp 1,2 blokker med easeOutBack (6 ticks). Spinn 40 → 90° per tick med easeInQuad.
- **Retur:** kvadratisk Bézier med easeInCubic. Kontrollpunktet ligger 3 blokker til siden og 2 opp. Endepunktet er spillerens hånd *nå*, så den treffer også når spilleren løper.
- **Lynbue:** 7 ledd med sideavvik opptil 0,5 blokk, størst på midten. Ny form hver 2. tick, lever 6 ticks, bredden går 0,16 → 0 med easeInQuad. Hvit kjerne og bred, svak blå glød.

## Lyd (volum / tonehøyde)
| Når | Lag |
|---|---|
| Varsel | `item.trident.riptide_1` 0,4 / 1,6 |
| Kast | `item.trident.throw` 1,0 / 0,7 + `entity.breeze.shoot` 0,6 / 0,8 |
| Flukt | `entity.breeze.whirl` 0,4 / 1,3 hver 8. tick, følger hammeren |
| Treff | `item.mace.smash_ground_heavy` 1,2 / 0,9 + `item.trident.thunder` 0,8 / 1,2 |
| Hopp n (1–8) | `entity.lightning_bolt.impact` 0,5 / 0,9 + 0,1·n, så hvert hopp er en tone høyere |
| Høydepunkt | `entity.lightning_bolt.thunder` 2,0 / 0,9 + `block.bell.resonate` 0,6 / 0,6 |
| Retur og fangst | `item.trident.return` 1,0 / 1,0, så `block.anvil.land` 0,35 / 1,7 + `item.mace.smash_air` 0,8 / 1,1 |

## Partikler, lys og risting
- Hale: 4 `electric_spark` + 1 `end_rod` per tick. Hopp: 14 `electric_spark` + 4 `enchanted_hit`. Treff: 1 `flash` (#dff6ff), 1 `gust_emitter_small`, 20 `dust_pillar` av blokken under. Fangst: 16 `electric_spark` i ring.
- **Palett:** hvit `#f4f9ff`, isblå `#5fe3ff`, dyp blå `#2b6cff`, stål `#8593ad`, gull `#e0ac3a`.
- **Risting:** treff 0,35 i 6 ticks, høydepunkt 0,6 i 10 ticks, fangst 0,2 i 4 ticks. Avtar med easeOutQuad og er null 32 blokker unna.
- **Lys:** himmelglimt i 2 ticks på høydepunktet, via spillets egen himmelglimt-funksjon. Buene tegnes selvlysende. Ingen lysblokker settes ut.
- **Skånsom modus:** ingen himmelglimt eller `flash`, risting × «Distortion Effects» (av = 0), lynbuene beholder én form og toner rolig ut, halvparten av partiklene. Slås også på av spillets «Hide Sky Flashes».

## Styring og regler
- **Høyreklikk** kaster dit du ser. Nedkjøling 4 sekunder fra kastet, vist på ikonet. Vanlig nærkamp: ingen ekstra kraft.
- **Skade:** direkte treff 12, hopp 10, 9, 8 … (minst 5). Høydepunktet gir ingen skade, bare løft. Skaden tilskrives kasteren, så bytte og erfaring faller som normalt.
- **Hopp:** nærmeste nye mål innen 9 blokker med fri sikt. Samme fiende treffes aldri to ganger.
- **Gyldige mål:** monstre (`Enemy`), og alt som angriper kasteren akkurat nå. Nøytrale monstre bare når de er sinte. **Aldri** spillere, temmede dyr, landsbyboere, rolige dyr, rustningsstativ eller vesener med navnelapp. Hammeren flyr rett gjennom dem.
- **Ikke bruk `LightningBolt`-entiteten.** Den tenner ild rundt seg, forvandler vesener (ladde creepere), renser kobber og spiller torden over hele verden. Alt lyn tegnes på skjermsiden, og skaden gis separat.

## Harde tak
| Hva | Tak |
|---|---|
| Endrede blokker | 0 |
| Entiteter | 0 nye i verdenen. Hammeren er en tegnet effekt, serveren regner bare ut banen |
| Hopp / lynbuer samtidig | 8 / 4, pluss ett stort lyn på 14 ledd |
| Levende partikler | 700 per hammer |
| Hammere i lufta | 1 per spiller, 8 på serveren |
| Søk etter mål | ett per hopp, boks på 9 blokker, maks 32 kandidater |

## Terreng og grensetilfeller
- **Terreng:** ingenting ødelegges, ingen ild. Hammeren stopper mot faste blokker.
- **Hammeren kan ikke mistes:** gjenstanden forlater aldri inventaret. Det som flyr, er bare en effekt.
- **Ingen fiende:** treffer den en blokk, kommer ring, risting og ett lyn fra himmelen på stedet, og så retur. Treffer den bare luft, snur den etter 40 blokker med en gnistbue.
- **Under tak eller i Nether:** det store lynet starter ved taket, eller høyst 24 blokker opp.
- **Spilleren dør, logger ut eller bytter dimensjon:** effekten avbrytes og toner ut på 5 ticks. Ikke mer skade.
- **Bytter gjenstand underveis:** fangsten spilles ved hånden likevel.
- **Målet dør eller forsvinner:** kjeden går videre fra siste kjente posisjon.
- **Brukt to ganger:** sperret av nedkjølingen og taket på én per spiller, også med to hamre.
- **Flerspiller:** serveren velger mål og gir skade. Alle innen 64 blokker får én startmelding og én melding med listen over mål og ticks.

## Hva seed styrer
Lynets form, hvilken side returbuen svinger mot, blåtonen (± 12° fargevinkel) og rekkefølgen når to mål er like nære. Per kast blandes seed med kastnummeret. Skade, rekkevidde og tak endres aldri.

## Tester
1. 10 zombier på rekke: nøyaktig 1 + 8 blir truffet, hver bare én gang, med riktig skade.
2. Landsbyboer, temmet ulv, ku og en annen spiller midt i flokken er uskadd. Creeper blir ikke ladd.
3. Ingen blokk er endret og ingen ild finnes etterpå. Ingen entiteter ligger igjen.
4. Hammeren ligger i inventaret etter død med `keep_inventory`, utlogging, fullt inventar og dimensjonsbytte.
5. Kast i tomt rom, i vegg og på 1 blokks avstand gir alltid retur.
6. Skjermbilder: kjede med 8 mål, høydepunktet, fangsten og skånsom modus. Tidsbruk med 8 hamre samtidig.

## Byggeklosser
**Gjenstand** og **Show**. **Kast** passer ikke slik den er nå: den bruker en entitet som forsvinner ved første treff. Serveren regner derfor ut banen selv. Utenom det vanlige:

- **Kjedemål:** finn neste gyldige fiende, og felles filter for hvem som aldri skal skades. Meteorstaven trenger det samme filteret.
- **Lynbue:** tegnet, taggete bånd mellom to punkter.
- **Tegnet gjenstand i fart:** hammermodellen i valgfri posisjon og rotasjon uten entitet.
- **Tom hånd mens hammeren flyr:** krever en betinget gjenstandsmodell, som malen ikke lager i dag. Reserve: vis hammeren i hånden med nedkjøling.

## Endret under byggingen
- **Målene velges i det hammeren kastes**, ikke ved hvert hopp. Da holder det med én melding. Hammeren og lynet følger fiendene der de er, så det synes ikke.
- **Hammeren er en ekte 3D-modell** i hånden og i lufta. Et flatt bilde ville vist kanten til den som kaster. Bildet brukes i inventaret, og hånden er tom mens hammeren flyr.
- **Eget lys (`Lys`)** i stedet for `Tegner.lyn` og `Tegner.ring`: mykere kanter, greiner, og ingen hull der lys overlapper.
- **Buene lever i 9 ticks** og blir igjen som tynne tråder til det store lynet er over, så hele kjeden synes. Ingen gjennomsiktige kuler eller ringer mot kameraet, bare lyn og ringer langs bakken.
- **Himmelen mørkner** mens lynet hopper.
- **Korteste flukt regnes som 2 blokker**, så hammeren ikke hopper når kasteren står helt inntil en vegg.
