# Tornado på flaske
**Wow-øyeblikket:** Taket løfter seg av huset, kuene seiler forbi rautende, og så hopper du inn og styrer hele tornadoen fra toppen.

**Egenart:** kald, hvit og turkis. Vind er signaturlyden. Bevegelsen *roterer oppover og vandrer*. Den skal aldri ligne det svarte hullet, som er lilla og trekker innover.

## Tidslinje
20 tikk er ett sekund. `T` er tikk etter at vinden fra flasken treffer bakken. Kastet tar opptil 15 tikk.

| T | Fase | Det som skjer |
|---|---|---|
| kast | Korken | Korken spretter av. En liten virvel skytes ut i blikkretningen, høyst 16 blokker. Når den treffer, får spilleren `glass_bottle`. |
| 0–30 | **Varsel** | En støvring på 9 blokker trekker seg sammen. Lyset dempes 30 %. Gress og støv løftes, og dyr blir urolige. |
| 10–50 | Fødsel | Trakten vokser fra bakken til 28 blokker (easeOutCubic) mens bredden henger 8 tikk etter. |
| 30–210 | Løft | Blokker rives løs ovenfra og ned, så taket går først. Dyr og monstre løftes inn i banen. |
| 50 | **Høydepunkt 1** | Full størrelse: trykkbølge, lyn inne i trakten og første takflak i lufta. |
| 50–340 | Vandring | Tornadoen går langs en myk, seedstyrt bue. Når noen rir, styrer rytteren. |
| 340–350 | Innpust | Trakten smalner til 70 % (easeInBack), og lyden dras ned. |
| 350 | **Høydepunkt 2** | Utblåsning: alt slynges ut i en ring samtidig med en kraftig trykkbølge. |
| 350–400 | **Avslutning** | Trakten løses opp nedenfra. Blokkene lander, støvet legger seg, og lyset kommer tilbake over 20 tikk. |

Med rytter kan vandringen vare til T = 600. Innpusten kommer da når rytteren går av, senest ved T = 600.

## Bevegelse
- **Trakten:** radius `r(h) = 1,2 + 6,3 · (h/28)^1,6`. Midtlinjen svaier som en slange, 0 ved bakken og opptil 2,5 blokker øverst.
- **Blokker:** glir inn i banen med easeInQuad over 14 tikk, og stiger deretter i spiral. Indre bane tar 24 tikk per runde, ytre 44. Hver blokk vipper om sin egen akse.
- **Dyr:** går i bane mellom 6 og 20 blokkers høyde med fart mot et punkt som flytter seg. De teleporteres aldri.
- **Landing:** ballistisk bue på 24–40 tikk til et punkt 6–22 blokker unna. Blokken spretter én gang med 0,3 blokkers høyde før den blir ekte.

## Styring
- **Høyreklikk:** åpne flasken og kast virvelen.
- **Gå inn i trakten:** du suges opp og blir rytter. Det trengs ingen tast, så alle oppdager det.
- **W/A/S/D:** styr dit du ser, opptil 0,35 blokker per tikk med myk akselerasjon.
- **Hopp:** skytes 18 blokker opp og daler ned med `slow_falling`.
- **Snik:** gå av og dal rolig ned.

Rytteren sitter midt i toppen, 22 blokker oppe. Kameraet roterer ikke med trakten, men gynger 0,3 blokker. Traktveggen nærmere enn 4 blokker tones til 15 %, slik at utsikten er fri.

## Lyd og partikler
| Lag | Lyd | Partikler |
|---|---|---|
| Åpning | `item.bottle.empty`, `entity.wind_charge.throw` | `small_gust`, `poof` |
| Varsel | `entity.breeze.inhale` (tonehøyde 0,5) | `dust_plume`, `falling_dust` av bakkeblokken |
| Sløyfe | `item.elytra.flying` (0,6) og `entity.breeze.whirl` (0,5) | `cloud`, `white_smoke`, `campfire_signal_smoke` ved foten |
| Riving | blokkens egen knuselyd, høyst 3 per tikk | `block` av samme blokk |
| Høydepunkt 1 | `entity.lightning_bolt.thunder` (0,7), `entity.breeze.wind_burst` | `gust_emitter_large`, `electric_spark` |
| Dyr | dyrets egen lyd hvert 30.–60. tikk | ingen |
| Utblåsning | `entity.wind_charge.wind_burst` (0,5), `item.mace.smash_ground_heavy` | `gust_emitter_large`, `gust`, `block` |
| Slutt | `entity.breeze.slide` (0,6) | `dust_plume` |

**Palett:** `#e9fbff` skum, `#bfe6ee` damp, `#6fa3b5` skygge, `#1f3a4a` kjerne. 35 % av fargen hentes fra kartfargen til bakken, så den blir gul i ørkenen, hvit i snøen og rød i Nether.

**Rist og lys:** svak rist på 0,15 innen 24 blokker, 0,8 i 8 tikk ved T = 50 og 1,0 i 12 tikk ved T = 350. Indre lyn er korte lysglimt i trakten, høyst ett per 40 tikk, og ikke ekte lyn.

**Dempede effekter:** ingen rist, blink eller gynging. Lyset dempes 10 %, partiklene halveres, og trakten snurrer med 60 % fart.

## Faste tak
| Ting | Normal | Spar |
|---|---|---|
| Blokker totalt | 600, derav høyst 120 naturlig bakke | 250 |
| Blokker som løsner | 20 per 5 tikk | 10 per 5 tikk |
| Levende partikler | 1 200 | 400 |
| Vesener | 24, derav 1 rytter og 7 andre spillere | 12 |
| Tornadoer | 1 per spiller, 3 per verden | samme |

Trakten er tre gjennomsiktige skall, høyst 1 500 firkanter til sammen. Kandidater søkes hvert 10. tikk i radius 7. Serveren tegner ingenting.

## Trygghet og kanttilfeller
- Tar aldri blokker med innhold, blokker i `c:relocation_not_supported`, væsker, uknuselige blokker eller obsidian. Dører og senger tas hele eller ikke i det hele tatt.
- Naturlig bakke tas bare ett lag dypt, så tornadoen lager ingen krater. Høyere blokker går alltid først.
- Ingen blokk forsvinner eller dobles. Finner den ikke ledig plass på tre forsøk, blir den en gjenstand (høyst 40 samlede bunker). Alt kan angres som én hendelse.
- Dyr, landsbyboere og spillere får `slow_falling` i 8 sekunder. Monstre tar vanlig fallskade.
- Vesener i `c:bosses`, `warden`, bundne dyr og vesener som allerede rir, påvirkes ikke.
- **Bommer kastet på alt:** virvelen synker til bakken under seg. Finnes ingen bakke innen 32 blokker, kommer flasken tilbake uten nedkjøling.
- **Vann eller lava under:** tornadoen går over, tar ikke væsken og får dråper eller gnister i foten.
- **Rytteren dør eller logger ut:** rytteren settes av, og tornadoen går til innpust. **Kasteren** uten rideplass: tornadoen lever ut tiden sin som vanlig. Rideplassen lagres aldri i verdenen.
- **Brukt igjen:** den gamle blåser ut før den nye får vokse. Kommer verdenstaket i veien, beholdes flasken.
- **Flerspiller:** første som går inn, rir. Andre bæres rolig rundt og kan snike seg ut. Er PvP av, løftes bare de som går inn selv.
- **Lagring eller stopp midt i:** alle løse blokker landes straks før verdenen lagres.

## Seed
`seed` blandes med treffpunktet. Tallet styrer svai, dreieretning, bredde (±15 %), rute, lyntidspunkt og hver blokks bane og landing. Samme seed, punkt og terreng gir samme resultat, så lenge ingen rir.

## Tester
- Kiste, bunnfjell og væske står urørt. Antall blokker før er likt antall blokker og gjenstander etter.
- Et hus på 7 × 7 mister taket før veggene. En ku løftes og overlever landingen.
- Rytter kan styre, hoppe av, dø og logge ut uten at noe blir igjen.
- To like seed gir lik blokkliste. Taket på 600 holder i en tett landsby.
- Skjermbilder ved T = 25, 60, 200, 350 og fra ryttersetet. Tikktid måles med tre tornadoer.

## Byggeklosser
Gjenstand, Kast, Flygende blokker, Terreng, Kraftfelt og Show. **Utenom det vanlige:** (1) rideplass som ikke lagres, med styring fra spillerens taster, (2) gjennomsiktig rotasjonsflate som snurrer, der teksturen `breeze_wind` kan prøves, (3) senter som flytter seg: serveren sender posisjon hvert 5. tikk og klienten jevner ut, (4) lydsløyfe som følger et punkt.
