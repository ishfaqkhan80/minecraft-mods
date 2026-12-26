# Skyggehæren: Skyggeklingen

**Wow-øyeblikket:** Hæren din synker ned i bakken, farer bortover som lysende striper, reiser seg i ring rundt fienden og hugger til samtidig.

**Særpreg:** flytende og lydløs, som blekk med blått lys i. Skyggene glir, og de går aldri inn og ut av syne uten en pytt.

## Tidslinje A: et monster reiser seg (starter når det dør)

| Tick | Fase | Hva som skjer |
|---|---|---|
| 0–14 | Varsel | Monsteret faller som vanlig. En mørk pytt brer seg under det, og sjelen strømmer mot klingen |
| 14–30 | Reisning | Skyggen stiger opp av pytten i monsterets egen form, dryppende av blekk |
| 30 | Høydepunkt | Øynene tennes, konturen blusser, og en lysring går 3 blokker ut |
| 30–40 | Avslutning | Pytten trekker seg inn under føttene. Skyggen slutter seg til deg |

## Tidslinje B: høyreklikk, hæren angriper

| Tick | Fase | Hva som skjer |
|---|---|---|
| 0–8 | Varsel | Horn. Klingen blusser, og alle skyggene synker i hver sin pytt |
| 8–20 | Striper | Lysende striper raser langs bakken i buer mot målet |
| 20–25 | Ring | Skyggene skyter opp i ring rundt målet med våpnene hevet |
| 26 | **Høydepunkt** | Alle hugger samtidig. Hvitblått kors, trykkbølge og risting |
| 26–46 | Avslutning | Skyggene slåss videre. Pyttene tørker inn |

**Tidslinje C, høyreklikk uten skygger:** Tre svake vakter reiser seg rundt deg med forløpet i A, med 4 tick mellom hver. De varer i 20 sekunder, og alt er oppe innen tick 40. Dermed er det alltid et wow-øyeblikk første gang klingen brukes.

## Bevegelse
- Pytt: skala 0 til 1 med `easeOutQuad`, inn igjen med `easeInQuad`.
- Reisning: fra full høyde under bakken til 0 med `easeOutBack` (overskudd 1,2), og 12 graders vridning som retter seg ut.
- Striper: `easeInOutCubic` langs en bue med høyst 3 blokkers utslag. De følger bakkehøyden.
- Hugg: `easeInExpo` frem på 3 tick, og `easeOutQuad` tilbake på 8. I ro svever skyggene 0,05 blokker opp og ned med sinus, forskjøvet per skygge.

## Lyd i lag
- **Reisning:** `block.sculk.spread` og `particle.soul_escape` ved start, `block.sculk_catalyst.bloom` på tick 14, `block.respawn_anchor.charge` (tone 1,6) når øynene tennes.
- **Angrep:** `item.goat_horn.sound.6` med lav styrke, `entity.illusioner.mirror_move` når de synker, `item.trident.riptide_2` for stripene. Ved hugget `entity.player.attack.sweep`, `item.trident.hit` og `entity.warden.attack_impact` (tone 1,3), én gang samlet.
- **Bort:** `entity.vex.death` (tone 0,6) og `block.sculk.charge`, svakt.

## Partikler og farger
- Pytt: `minecraft:squid_ink` og `minecraft:sculk_soul`. Lysringen er `minecraft:shriek`.
- Sjelestrøm: `minecraft:trail` fra monsteret til klingen, farge `#2ee6ff`, 14 tick.
- Striper: `minecraft:dust_color_transition` fra `#2ee6ff` til `#0b2632`, og `minecraft:soul_fire_flame`.
- Hugg: én `minecraft:sweep_attack` per skygge, `minecraft:glow_squid_ink`, og én `minecraft:flash` i `#2ee6ff`.
- Palett: petroleumsnatt `#0b2632`, dyp blå `#15465a`, isblå glød `#2ee6ff`, hvit kjerne `#dcfbff`. Ikke lilla, for den tilhører svart hull.

## Skyggene
- **Én egen vesentype** for alle skygger, ikke kopier av monstrene. Klienten tegner modellen til det opprinnelige monsteret, tonet mørk, med full lysstyrke og isblå kontur (`EntityRenderState.outlineColor`).
  Slik unngår vi at skygger brenner i sol, eksploderer, teleporterer, deler seg, plukker opp ting eller gir bytte og erfaring. Også monstre med `Brain` virker likt.
  Kategorien er `MISC`, og de er ikke `Enemy`: de forsvinner ikke i fredelig modus, og jerngolemer lar dem være.
- Liv: 50 % av originalen, mellom 10 og 40. Skade: 60 %, mellom 2 og 8. Vakter: 10 liv og 2 i skade. Samleangrepet gir dobbel skade én gang.
- Levetid 90 sekunder. De siste 5 blekner konturen, så synker skyggen i pytten sin.
- Oppførsel: følg eieren innen 6 blokker, angrip det eieren slår eller det som slår eieren. Mer enn 24 blokker unna: synk ned og stig opp ved eieren.
- Skader aldri spillere, kjæledyr, landsbyboere eller andre skygger.
- **Hvem reiser seg?** Vesener av typen `Enemy` som spilleren selv feller med klingen i hovedhånden. Hendelse: `ServerLivingEntityEvents.AFTER_DEATH`.
- Ikke enderdragen, wither, spillere, titanen eller slim i minste størrelse.
- Warden og ravager bruker 3 plasser. Drap gjort **av** skygger gir ikke nye skygger.

## Skjerm og skånsom modus
- Risting: 0,1 i 4 tick når øynene tennes, 0,45 i 8 tick ved hugget. Styrken avtar til null 24 blokker unna.
- En svak isblå ramme ligger rundt skjermen mens hæren angriper (tick 0–26).
- **Skånsom modus:** ingen risting, `minecraft:flash` eller ramme. Konturen blusser ikke, men tones inn over 10 tick.

## Styring
- **Slå:** vanlig sverd, samme skade og fart som diamantsverd (`Item.Properties.sword`). Nedkjøling hindrer ikke slag.
- **Høyreklikk:** angrip det du sikter på innen 32 blokker. Uten mål stiller hæren seg i ring rundt deg og løfter våpnene, og nedkjølingen spares. Klienten svarer alltid `FAIL` i `use`, og serveren svarer `SUCCESS_SERVER` når det lykkes. Ellers starter klienten nedkjølingen på egen hånd.
- **Snik + høyreklikk:** send hæren bort. Må gå via `UseItemCallback`, ellers stoppes det av nedkjølingen på 12 sekunder. Handlingslinjen viser «Skygger 5/8».

## Harde tak
- 8 plasser per spiller og 24 skygger per dimensjon. Er det fullt, synker den eldste før den nye reiser seg.
- Partikler: 60 per reisning, 400 per angrep, og 1 hvert 4. tick per skygge ellers.
- Ny sti beregnes høyst hvert 10. tick per skygge, fordelt på ulike tick. Skygger endrer aldri blokker, og åpner ikke dører.

## Trygghet og kanttilfeller
- Pytten legges på nærmeste faste flate innen 4 blokker. Finnes ingen (lava, tomrom), stiger skyggen opp ved eieren.
- Er det trangt rundt målet, brukes bare ledige plasser i ringen. Resten kommer opp bak eieren.
- **Målet dør før hugget:** skyggene stiger opp på stedet og leter etter neste fiende innen 12 blokker.
- **Eieren dør, logger ut eller bytter dimensjon:** skyggene synker i løpet av 10 tick.
- **Brukt to ganger:** nytt angrep avvises med `FAIL` til tick 46, selv i kreativ modus.
- **Verden lagres:** skyggetypen har `noSave`. Ingen skygger blir igjen etter omstart eller krasj.
- **Flerspiller:** hver spiller har sin hær. Den som gir det siste slaget, får skyggen.
- **Tidsstopp:** alle tider telles i skyggens egne tick, så de fryser og fortsetter riktig.

## Seed
Styrer hvilke tre vakter som kommer (`zombie`, `skeleton`, `spider`, `husk`, `stray`, `wither_skeleton`), formen på pyttene, buene på stripene og startvinkelen i ringen. Styrke og antall er alltid like.

## Tester
- Et monster felt med klingen gir én skygge med riktig form. Med annet våpen gir det ingen.
- Den niende skyggen fjerner den eldste. Skyggedrap gir ingen ny skygge, og skygger gir ikke bytte.
- Skygger skader ikke eier, ulv eller landsbyboer, og overlever dagslys.
- Hugget treffer på tick 26 fra alle samtidig. Første bruk uten skygger gir tre vakter.
- Ingen skygger etter utlogging og omstart. Skjermbilder på tick 30 (A) og 26 (B). Tidsbruk med 24 skygger.

## Byggeklosser
Gjenstand, Show og Vesener. **Uvanlig:** våpen som gjenstand, hendelse ved drap, og klienttegning av en annen vesentypes modell med egen toning (`LivingEntityRenderer.getModelTint` er beskyttet, så det trengs en liten mixin). Reserve: usynlig modell med bare isblå kontur.
