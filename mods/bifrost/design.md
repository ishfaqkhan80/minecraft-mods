# Bifrost

**Wow-øyeblikket:** En regnbue skyter ut fra føttene dine og blir til en bro i løse lufta. Du løper ut på den, hvert steg lyser og spiller en tone, og bak deg går broen opp i stjernestøv.

**Særpreg:** lett, fargerik og styrt av spilleren. Broen er et instrument du løper på. (Tors hammer er et slag, Meteorstaven er en katastrofe.)

## Tidslinje (20 ticks = 1 sekund)
| Tick | Fase | Hva som skjer |
|---|---|---|
| 0–2 | Varsel | Sju fargestriper samler seg i en stjerne foran føttene |
| 3 | Start | Stjernen skyter av gårde. De første 6 radene er klare med én gang, så du kan løpe straks |
| 3–33 | Høydepunkt | Broen rulles ut bak stjernen, opptil 56 rader. Hver rad folder seg ut fra midten |
| 33 | Høydepunkt | Stjernen lander: regnbuering og klang i enden |
| 33–300 | Løpeturen | Radene lyser opp under føttene, og en bølge av lys brer seg framover |
| fra 60 | Oppløsning | Kanten følger 8 rader bak den bakerste spilleren. Har ingen gått på den ennå, venter den til tick 300. Går alle av, løses den opp fra starten |
| 300–370 | Avslutning | Broen løses opp uansett. Hver rad blinker mykt i 10 ticks før den går |

## Bevegelse
- **Bane:** kurven følger blikkets retning. Ser du på en blokk innen 56 blokker, lander broen der. Ellers går den rett fram og høyst 16° opp eller ned. Myk start og slutt (smoothstep), pluss en bue på inntil 4 blokker. Buen krympes til stigningen er høyst 0,45 blokk per blokk overalt. Da blir trinnene høyst en halv blokk, og du slipper å hoppe. Ligger målet brattere, går broen så langt den kan i den retningen.
- **Utrulling:** stjernens posisjon = `lengde · easeOutCubic((t−3)/30)`.
- **Hver rad:** bredden går 0 → 3 blokker over 6 ticks med easeOutBack, og raden synker 0,6 blokk ned på plass.
- **Fotavtrykk:** raden lyser hvitere i 8 ticks med easeOutQuad, og en krusning går 5 rader framover.
- **Oppløsning:** striper glir fra hverandre og stiger 1,5 blokker mens de toner ut, 12 ticks med easeInQuad. Kanten akselererer mykt til høyst 1 rad per tick.

## Lyd (volum / tonehøyde)
| Når | Lag |
|---|---|
| Varsel | `block.beacon.power_select` 0,6 / 1,6 |
| Utrulling | `entity.firework_rocket.launch` 0,8 / 1,2 + `block.amethyst_block.resonate` 0,8 / 0,8 → 1,4, følger stjernen |
| Landing | `block.beacon.activate` 0,8 / 1,4 + `entity.firework_rocket.twinkle` 0,7 / 1,2 |
| Hver 2. rad du passerer | `block.note_block.chime` 0,5 + `block.amethyst_block.chime` 0,3. Tonene stiger i pentaton skala: halvtoner 0, 2, 4, 7, 9, 12, 14, 16, 19, 21, tonehøyde = `2^((s−12)/12)` |
| Under løpet | `block.beacon.ambient` 0,25 / 1,5 nær broen |
| Oppløsning | `block.amethyst_block.chime` 0,25 / 0,6 hver 4. rad |
| Broen er borte | `block.beacon.deactivate` 0,4 / 1,5 |

## Partikler, lys og risting
- Stjernen: 3 `end_rod` + 7 `dust` (én per farge) per tick. Fotavtrykk: 4 `dust` i radens farger. Oppløsning: 3 `glow` + 4 `dust` per rad. Landing: 28 `trail` i sju farger, utover i ring.
- **Palett:** `#ff3b4e`, `#ff9628`, `#ffe53b`, `#3fe070`, `#38a5ff`, `#5b6bff`, `#a55bff`, med hvit kant `#ffffff`.
- **Broen** tegnes som ett sammenhengende, selvlysende bånd med sju striper på langs, fra begge sider. Fargen er 75 % dekkende og ligger under en svak glød, så den synes mot lys himmel. Et lysskjær vandrer langs båndet hvert 2. sekund.
- **Lys:** bare tegnet. Broblokkene avgir ikke lys, for det ville gitt tusenvis av lysoppdateringer.
- **Risting:** bare et lite dytt på 0,1 i 4 ticks når stjernen skytes ut. Synsfeltet åpner seg mykt av farten.
- **Skånsom modus:** ingen risting, vandrende lysskjær eller blink. Rader som snart forsvinner, blir gradvis blekere i stedet. Halvparten av partiklene. Slås også på av «Hide Sky Flashes» og av «Distortion Effects» på 0.

## Styring og regler
- **Høyreklikk:** bro dit du ser. Virker også i fritt fall: de første radene legger seg under føttene og fanger deg uten fallskade.
- **Nedkjøling 6 sekunder.** Du kan skyte en ny bro fra enden av den gamle, og løpe over himmelen så lenge du treffer rytmen.
- **Fart:** `speed` II så lenge du står på broen. Gjelder alle spillere.
- **Bifrost-vernet:** mister du broen under deg eller løper utfor, får du `slow_falling` i 5 sekunder, én gang per bro.

## Harde tak
| Hva | Tak |
|---|---|
| Lengde / bredde | 56 rader / 3 blokker |
| Broblokker | 260 per bro, 2 broer per spiller, 8 på serveren |
| Entiteter | 0 |
| Tegnede flater | 56 rader × 7 striper × 2 sider = 784, pluss glød, i ett kall per bro |
| Levende partikler | 600 per bro |
| Blokkendringer | høyst 40 per tick. Fjernes i grupper på 4 rader |
| Lyder fra fotsteg | høyst 1 hver 3. tick per spiller |

## Terrengtrygghet
- Broen settes **bare i luft**. Planter, vann, snø og alt annet får stå, og ingenting ødelegges.
- Broblokken er modens egen: usynlig, med kollisjon i åtte høyder, uten drops, uten lys. Stempler kan ikke flytte den, og monstre dukker ikke opp på den.
- **Rydder seg selv:** hver blokk har en planlagt tick som fjerner den senest etter 440 ticks. Den lagres sammen med chunken, så en krasj etterlater ingenting når området lastes igjen. Avinstalleres modden, blir blokkene til luft.
- Bare modens egen blokk fjernes. Har noen byttet den ut, blir den nye stående.

## Grensetilfeller
- **Vegg i veien:** broen stopper der midten er sperret to rader på rad, og lander pent mot veggen. Under 4 mulige rader: et lite gnistpuff, ingen nedkjøling. Da må bruken ikke returnere `Success`, for nedkjølingen følger automatisk med det.
- **Verdens topp eller bunn:** kurven flates ut 2 blokker innenfor grensen.
- **Flere på broen:** kanten venter på den bakerste, men aldri lenger enn til tick 300. Alle får Bifrost-vernet.
- **Eieren dør, logger ut eller bytter dimensjon:** broen løses opp fra starten i vanlig fart, så andre rekker over.
- **Tredje bro:** den eldste løses opp straks, med vern for dem som står på den.
- **Verdenen lukkes:** broene fjernes før lagring, så ingen usynlige blokker blir igjen.
- **Uferdig område:** broen stopper ved kanten av lastede chunks og laster ikke nye.
- **Kommer til underveis:** spillere som kommer innen 96 blokker, får startmeldingen på nytt, ellers ville broen vært usynlig for dem.

## Hva seed styrer
Hvilken farge som ligger ytterst, buens høyde (2–4), en svak sidesving (høyst 1,5 blokk når målet er fritt), grunntonen (0 til +3 halvtoner, så alt holder seg innenfor 0,5–2,0) og stjernestøvets baner. Lengde, bredde og varighet endres aldri.

## Tester
1. En spiller som går rett fram i 8 retninger og ved −16°, 0° og +16°, kommer over uten å hoppe eller falle gjennom.
2. Etter 440 ticks er alle blokker nøyaktig som før, også rundt planter, vann og en kiste i banen.
3. Lagre og last verdenen midt i broen: ingen broblokk ligger igjen. Samme test med simulert krasj.
4. Løper utfor og står stille til broen forsvinner: ingen fallskade i noen av tilfellene.
5. To spillere: kanten venter på den bakerste, og begge er trygge ved tick 370.
6. Skjermbilder: utrulling, midt på broen, oppløsning, mot lys himmel, om natten, skånsom modus. Tidsbruk med 8 broer.

## Byggeklosser
**Gjenstand, Terreng** og **Show**. Utenom det vanlige:

- **Midlertidig, selvryddende blokk** med åtte høyder. Broen skal ikke havne i angre-loggen. Trenger egen registrering, og kan leve i denne modden.
- **Tegnet bånd langs en kurve** med striper, inntoning og uttoning per rad. Samme grunnkode som lynbuen i Tors hammer.
- **Spillerens plass langs kurven** (rad-nummer), som styrer både toner, lys og oppløsning.
- **Kurven må regnes helt likt** på server og klient, ellers stemmer ikke føttene med båndet.
