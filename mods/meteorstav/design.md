# Meteorstaven

**Wow-øyeblikket:** Hele himmelen blir blodrød, en brennende steinklode vokser over deg, og nedslaget kaster bakken i været og etterlater et rykende krater der diamantene spretter ut.

**Særpreg:** tung, truende og loddrett. Én langsom oppbygning og ett enormt smell. (Tors hammer er rask og rytmisk, Bifrost er lett og leken.)

## Tidslinje (20 ticks = 1 sekund)
| Tick | Fase | Hva som skjer |
|---|---|---|
| 0 | Varsel | Staven flammer opp. En glødende ring, radius 6, brenner seg inn i målet |
| 0–25 | Varsel | Himmel, tåke, skyer og sollys går mot rødt. Hjerteslag som kommer tettere |
| 16 | Varsel | En stjerne tennes på himmelen. Det er meteoren |
| 20–64 | Fall | Meteoren faller 92 blokker på skrå, med ild- og røykhale. Ringen krymper mot midten, bakken dirrer |
| **64** | **Høydepunkt** | Hvitt glimt i 2 ticks, verden lyser oransje, trykkbølge, maksimal risting |
| 64–69 | Høydepunkt | Krateret åpnes innenfra og ut. 220 blokkbiter slynges opp i en krans |
| 64–110 | Avslutning | Bitene faller og krymper bort. Glør og aske daler, røyksøylen stiger |
| 84 | Avslutning | Kjernen sprekker. Løse diamanter hopper opp i en liten fontene |
| 80–140 | Avslutning | Himmelen går mykt tilbake til normalt. Siste røyk er borte ved tick 200 |

Fra klikk til smell går det 3,2 sekunder.

## Bevegelse
- **Himmel:** inn over 25 ticks med easeInOutSine, ut over 60 ticks med easeOutSine.
- **Meteor:** starter 45 blokker til siden og 80 opp. Posisjon = `lerp(start, mål, u^2.2)`, der `u = (t−20)/44`. Den ser nesten stille ut først og ender på over 4 blokker per tick. Roterer 6 → 18° per tick.
- **Utslynging:** kastebane fra formel, `p = p0 + v·t − 0,04·t²`. Fart 0,5–1,3 blokker per tick, vinkel 45–80° utover. Biter krymper til null de siste 8 ticks med easeInQuad.
- **Trykkbølge:** ring på bakken, radius 2 → 18 på 12 ticks med easeOutCubic.
- **Diamanter:** hopper rolig opp, om lag 1,5 blokker, og lander i krateret.

## Lyd (volum / tonehøyde)
| Når | Lag |
|---|---|
| 0 | `item.firecharge.use` 1,0 / 0,6 + `entity.ender_dragon.growl` 0,5 / 0,5 |
| 5, 17, 27, 35, 42, 48, 53, 57, 60 | `entity.warden.heartbeat` 1,0 / 0,8 → 1,2 |
| 20–64 | `item.elytra.flying` i løkke, følger meteoren, volum 0 → 1, tonehøyde 0,5 → 0,8 |
| 64 | `entity.generic.explode` 4,0 / 0,5 + `entity.lightning_bolt.thunder` 3,0 / 0,5 + `item.mace.smash_ground_heavy` 2,0 / 0,5 |
| 70–110 | `block.lava.extinguish` 0,6 / 0,7 og `block.lava.pop` 0,8, spredt i krateret, høyst 8 |
| 84 | `block.amethyst_block.chime` 1,0 / 1,2 + `entity.player.levelup` 0,4 / 1,5 |

## Partikler, lys og risting
- **Hale:** meteorkroppen og en kjegle av glød tegnes av klienten, så den synes på lang avstand. I tillegg 6 `flame`, 3 `large_smoke` og 2 `lava` per tick. Bare disse bruker unntaket fra 32-blokkersgrensen.
- **Nedslag:** 1 `explosion_emitter`, 1 `flash` (#ffe2b0), 60 `block_crumble` av bakken på stedet, 40 `lava`, 12 `campfire_cosy_smoke`. **Etterpå:** 4 `ash` + 2 `small_flame` per tick. Over diamantene: 2 `end_rod` hver 5. tick i 5 sekunder.
- **Palett:** himmel `#8a0f0a`, tåke `#4a0806`, sollys `#ff6a3c`, flamme `#ff7a18`, kjerne `#fff6c8`, stein `#2b1a1e`, diamant `#5ff0e6`.
- **Risting:** dirring 0,05 → 0,25 under fallet, 1,0 ved nedslag, ned til 0 på 24 ticks med easeOutCubic. Null 64 blokker unna.
- **Skånsom modus:** ingen `flash` eller hvitt glimt, himmelen blir dempet rød (40 %), risting × «Distortion Effects» (av = 0), 80 biter i stedet for 220. Slås også på av «Hide Sky Flashes».
- **Reserve:** kan ikke himmelfargen endres, brukes en gjennomsiktig rød kuppel rundt kameraet og mer `ash`.

## Styring, skade og belønning
- **Høyreklikk** på et sted 10–64 blokker unna. Nærmere enn 10 flyttes målet ut til 10. Mens staven holdes, vises en svak ring der meteoren vil treffe. Nedkjøling 30 sekunder.
- **Skade:** 30 i midten, lineært ned til 4 ved 9 blokker, og et dytt utover. Bruker samme filter som Tors hammer: spillere, temmede dyr og landsbyboere blir bare dyttet, uten fallskade fra dyttet.
- **Diamanter:** 2 løse, pluss 0–2 `diamond_ore` i den sprukne kjernen. Alltid minst 2, i snitt 3. Fortune på malmen gir litt ekstra, som vanlig.
- **Ikke en uendelig diamantkilde:** staven har **16 bruk**, vist som slitasjelinje. Den kan ikke repareres eller fortrylles, og brenner opp etter siste. Det gir rundt 48 diamanter for 9 diamanter og én netherittbarre. I Creative slites den ikke.

## Harde tak
| Hva | Tak |
|---|---|
| Fjernede blokker | 450 (skål: radius 6, dybde 4, pluss trær rett over) |
| Utsatte blokker | 40: `blackstone`, `basalt`, `obsidian` og inntil 2 `diamond_ore` |
| Tegnede blokker samtidig | 110 i meteoren, deretter 220 biter (aldri begge) |
| Entiteter | 2 løse diamanter, 4 ved nedslag i vann. Bitene er bare tegnet |
| Levende partikler | 1800 |
| Meteorer | 1 per spiller, 2 per dimensjon |
| Terrengarbeid | høyst 5 ms per tick, én chunk-seksjon om gangen |

## Terrengtrygghet
- Aldri: blokker med innhold, `bedrock`, `#features_cannot_replace`, `#wither_immune`, `#doors`, `#beds`, eller noe med hardhet over 5 (som `obsidian`).
- Blokker med væske, og blokker som grenser til væske, blir stående, så krateret ikke oversvømmes.
- Ingen ild og ingen `magma_block` legges igjen, for de ville skadet den som henter diamantene. Gløden er bare tegnet.
- Ødelagte blokker gir ikke drops. Angre-kommandoen setter terrenget tilbake og fjerner malm som ikke er hentet. Løse diamanter og brukt slitasje røres ikke, så ingenting dupliseres.

## Grensetilfeller
- **Ikke noe mål, eller tak over målet (hule, Nether):** ringen blir grå og slukner med `block.fire.extinguish`. Ingen nedkjøling, ingen slitasje. Da må bruken ikke returnere `Success`, for nedkjølingen følger automatisk med det.
- **Vann:** høy vannsøyle med `splash` og `cloud`, ingen kraterblokker. Alle 2–4 diamanter kommer løst og flyter opp.
- **Spilleren dør eller logger ut:** meteoren tilhører verdenen og fullføres. Lastes området ut før nedslaget, avbrytes den uten endringer. Stenges verdenen under kraterarbeidet, fullføres resten i samme tick.
- **Brukt to ganger:** sperret av nedkjøling og tak. Er dimensjonen full, sier staven fra uten å slites.
- **Flerspiller:** alle innen 128 blokker får rød himmel, styrken avtar fra 64. To meteorer gir den sterkeste rødfargen, ikke summen.

## Hva seed styrer
Retningen meteoren kommer fra (8 mulige, den med fri bane velges), klodens form, sprekkmønster, kraterets ujevne kant (± 1 blokk), 0–2 malm og bitenes baner. Skade og tak endres aldri.

## Tester
1. Høyst 450 blokker borte. Kiste, seng, dør, bunnfjell og vann midt i krateret står urørt.
2. 2 løse diamanter og 0–2 malm hver gang over 50 seeds. Staven er borte etter nøyaktig 16 bruk.
3. Angre gir samme terreng tilbake, blokk for blokk, og ingen ekstra diamanter.
4. Kasteren på 10 blokkers avstand mister ikke liv. Zombie i midten dør, landsbyboer og ulv overlever.
5. Himmelfargen er helt normal etter tick 140, også etter død, utlogging og dimensjonsbytte midt i.
6. Skjermbilder: rød himmel, meteor halvveis, nedslag, krater, skånsom modus. Verste tick med 2 meteorer samtidig.

## Byggeklosser
**Gjenstand, Flygende blokker, Terreng, Kraftfelt** og **Show**. Utenom det vanlige:

- **Himmelfarge** med myk inn- og uttoning, og egen farge på himmel, tåke, skyer og sollys. Må slås av trygt ved verdensbytte.
- **Strengere terrengvern** enn standard: taggene, hardhetsgrensen og blokker som grenser til væske, se over.
- **Sikte** med maks avstand, forhåndsvist ring og sjekk av fri himmel.
- **Antall bruk:** oppskriften har ikke noe felt for slitasje. Modden kan sette 16 bruk på egenskapene den får når gjenstanden lages.
- **Bevegelig lyd i løkke** som følger en tegnet ting, og bakkering som følger terrenget.
