# Jedi-hansken
**Wow-øyeblikket:** Du strekker ut hånden, bakken sprekker, og steinblokker og skrekkslagne monstre svever rundt siktet ditt til du slipper og fyrer av alt som en salve.

**Egenart:** elektrisk cyan. En dyp summing er signaturlyden. Bevegelsen *svever og slynges rett fram*. Alt følger blikket ditt akkurat nå, i motsetning til tornadoen og slottet, som går av seg selv.

## Styring
| Handling | Resultat |
|---|---|
| Se på noe med hansken i hånden | Målet får en tynn cyan kant. Siktehjelp på 6 grader, rekkevidde 24 blokker. Vesener går foran blokker. |
| Hold høyreklikk | Løft målet. Hold lenger for å løfte mer. |
| Slipp | Sleng alt dit du ser. |
| Snik og slipp | Sett alt rolig ned igjen. Blokker går tilbake til plassen sin. |
| Kort trykk, eller ingen mål | **Kraftdytt:** en kjegle på 8 blokker og 60 grader dytter alt bakover. Hansken gjør derfor alltid noe. |

Spilleren går i normal fart mens hansken brukes (`use_effects` med fart 1,0). Armene strekkes fram med bruksanimasjonen for bue.

## Tidslinje
20 tikk er ett sekund. `T` er tikk siden høyreklikk. `S` er tikk siden slipp.

| Tid | Fase | Det som skjer |
|---|---|---|
| T 0–6 | **Varsel** | Tynne lystråder går fra målet til hånden. Målet skjelver 0,05 blokker. Slippes det her, blir det kraftdytt. |
| T 6 | Nivå 1 | Målet rykkes løs og svever. 1 vesen eller 1 blokk. |
| T 25 | Nivå 2 | Dunk i bakken. Opptil 12 blokker og 3 vesener til en ring rundt siktet. |
| T 55 | Nivå 3, **høydepunkt 1** | Bakken slår sprekker av lys. Opptil 48 blokker og 8 vesener i tre kryssede ringer. |
| T 55–200 | Holde | Ringene snurrer og følger blikket. Fra T = 160 pulserer lyset stadig raskere. |
| T 200 | Tomt for kraft | Alt settes rolig ned, som ved snik og slipp. |
| S 0–4 | Spenn | Alt trekkes 1 blokk mot spilleren (easeInBack). |
| S 4–20 | **Høydepunkt 2** | Hovedmålet skytes først, deretter 3 blokker per tikk som en salve. |
| ved treff | Smell | Trykkbølge per treff, stor ved det første. Blokker spretter én gang og blir liggende. |
| S 20–40 | **Avslutning** | Gnister rundt hånden dør ut, og summingen synker. Hansken er klar etter 2 sekunder. |

## Bevegelse
- **Løft:** 1,2 blokker opp på 8 tikk med easeOutBack, og så inn til holdepunktet med easeInOutCubic på 12 tikk.
- **Holdepunkt:** 6 blokker foran øyet, 8 på nivå 3. Det trekkes nærmere hvis en vegg er i veien.
- **Følge blikket:** kritisk dempet fjær med 3 tikk etterslep. Tunge ting henger mer etter enn lette.
- **Ringer:** radius 1,8, 2,8 og 3,8 med 40, 56 og 72 tikk per runde. Hver blokk gynger 0,15 og dreier sakte.
- **Kast:** 2,4 blokker per tikk, nesten rett bane, svak kurve inn mot siktepunktet.

Holdepunktet regnes ut fra spillerens øye og blikk på begge sider. Den som holder, ser derfor ingen forsinkelse, og det trengs ingen melding per tikk.

## Lyd og partikler
| Lag | Lyd | Partikler |
|---|---|---|
| Grep | `block.amethyst_block.resonate`, `block.respawn_anchor.charge` | `trail` til hånden (`#28d7ff`, 8 tikk), `electric_spark` |
| Riving | blokkens egen knuselyd | `dust_pillar` og `block` av samme blokk |
| Holde, sløyfe | `block.beacon.ambient` (1,6), `entity.warden.heartbeat` hvert 20. tikk | `dust` (`#28d7ff`), høyst 6 per tikk |
| Nivå 2 og 3 | `block.beacon.power_select` (1,0 og 1,4), `block.end_portal_frame.fill` | `electric_spark`, `flash` (`#a8f4ff`) |
| Kast | `item.trident.riptide_3`, på nivå 3 også `entity.warden.sonic_boom` (1,7) | `sonic_boom` på nivå 3, `end_rod` som hale |
| Treff | `item.mace.smash_ground`, først `item.mace.smash_ground_heavy` | `block`, `explosion` ved første treff |
| Kraftdytt | `entity.illusioner.cast_spell`, `item.trident.throw` | `electric_spark` i kjegle |
| Tomt eller umulig | `block.beacon.deactivate` (1,8) | `smoke` |

**Palett:** `#28d7ff` kraft, `#a8f4ff` glød, `#0b7fb0` dybde, `#96603a` lær. **Lys:** hvert løftet objekt får en cyan kant, og sprekkene på nivå 3 er lysende streker på bakken.

**Rist:** 0,2 på nivå 2, 0,5 i 8 tikk på nivå 3, 0,7 i 6 tikk ved kast og 0,6 ved første treff. **Dempet:** ingen rist, glimt eller pulsering. Kantlyset er jevnt, og ringene snurrer med halv fart.

## Faste tak
| Ting | Normal | Spar |
|---|---|---|
| Løftede blokker | 48 | 16 |
| Løftede vesener | 8 | 4 |
| Levende partikler per spiller | 400 | 150 |
| Treff som gir trykkbølge | 6 per kast | 3 |
| Aktive hansker | 8 per verden | samme |

Skade: hovedmålet gir 10, hver blokk 3, høyst 24 per vesen og kast. Et kastet vesen tar selv høyst 12. Det søkes etter vesener hvert 5. tikk, og farten settes hvert tikk.

## Trygghet og kanttilfeller
- Løfter aldri blokker med innhold, blokker i `c:relocation_not_supported`, væsker, uknuselige blokker, obsidian eller halve dører og senger.
- Nivå 2 og 3 tar bare overflateblokker innen 5 blokker fra målet, høyst 2 dypt. Blokken under en spiller tas aldri.
- Kastede blokker blir ekte på nærmeste ledige plass, ellers en gjenstand. Ingenting dobles eller forsvinner. Hvert kast kan angres.
- Vesener i `c:bosses`, `warden` og vesener med rytter kan ikke løftes, men tar skade av kastede blokker. Tamme dyr og landsbyboere tar ingen skade når de løftes, og de slippes mykt.
- **Målet dør eller forsvinner:** plassen i ringen blir tom, resten svever videre.
- **Bytter gjenstand, dør, logger ut eller skifter dimensjon:** alt settes ned straks. Blokker går tilbake til plassen sin hvis den er ledig.
- **Lagring eller stopp:** samme. Vesenets tyngdekraft skrus aldri av, så ingen blir hengende i lufta etterpå.
- **Brukt igjen:** ny løfting avvises til salven er ferdig. Nedkjølingen vises på gjenstanden.
- **Flerspiller:** spillere løftes bare når PvP er på, høyst i 40 tikk. To hansker kan ikke gripe samme mål; den første vinner.

## Seed
`seed` blandes med tellenummeret for kastet. Tallet styrer ringenes helling og retning, rekkefølgen i salven, spredningen (høyst 1,5 blokker) og sprekkmønsteret. Grep, skade og tak er alltid like.

## Tester
- Løft og snik-slipp gir nøyaktig samme verden som før. Kast bevarer antall blokker.
- Kiste, bunnfjell og bosser kan ikke løftes. Et monster som kastes i en vegg, tar skade én gang.
- Nivåene kommer ved T = 6, 25 og 55. Taket på 48 og 8 holder i en full innhegning.
- Død, utlogging og gjenstandsbytte ved T = 100 etterlater ingenting i lufta.
- Skjermbilder ved T = 4, 20, 60 og S = 8 og ved treff. Tikktid måles med åtte hansker på nivå 3.

## Byggeklosser
Gjenstand, Flygende blokker, Terreng, Kraftfelt og Show. **Utenom det vanlige:** (1) gjenstand som holdes inne, med nivåer og slipp, (2) flygende blokker festet til en spillers blikk, som deretter kastes, (3) kraftfelt som fjærer ett vesen mot et punkt, (4) kantlys på mål og blokker, tegnet bare hos klienten.
