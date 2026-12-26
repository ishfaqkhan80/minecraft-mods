# Titanen våkner: Titanhjertet

**Wow-øyeblikket:** En hånd av jord og stein bryter opp av åssiden, smeller i bakken og drar en 13 blokker høy kjempe opp etter seg.

**Særpreg:** tyngde. Alt går langsomt, stanser brått og får bakken til å svare.

## Tidslinje, trinn 1: reiser seg og går

| Tick | Fase | Hva som skjer |
|---|---|---|
| 0–40 | Varsel | Hjertet synker i bakken. Tre hjerteslag (0, 16, 32), grønne sprekker løper mot åsen, støv drysser |
| 40–52 | Hånden | 40 blokker river seg løs og skyter opp som en arm |
| 58 | Første smell | Hånden slår i bakken. Støvring og kraftig risting |
| 58–100 | Kroppen | Blokker flyr inn nedenfra: bein, kropp, den andre armen, hode. Kjempen skyver seg opp |
| 100–112 | Stillhet | Den står bøyd. Bare grus som drysser. Så tennes øynene |
| 116 | **Høydepunkt** | Brølet. Den retter seg opp, armene ut, trykkbølge og støvsky |
| 116–150 | Ro | Støvet legger seg, navn og livslinje vises |
| 150– | Går | Ett tungt skritt hvert 20. tick, 2,4 blokker per sekund |

**Avslutning (død eller søvn), 80 tick:** kjempen fryser i 15 tick, lyset i sprekkene øker, og et siste hjerteslag lyder. Så løsner blokkene fra hodet og ned, flyr hjem i buer og bygger åsen opp igjen.

## Trinn 2: kamp
- 200 liv, og 100 ekstra per spiller utover den første innen 48 blokker, høyst 500. `GREEN` livslinje med `NOTCHED_10`.
- **Tramp:** foten løftes i 20 tick, så går en ring 12 blokker ut med 0,6 blokker per tick. Hopp over den. 8 i skade og et løft på 0,9.
- **Steinkast:** river 12 blokker ut av egen skulder (24 tick varsel), og kaster i bue i 30 tick. 10 i skade innen 3 blokker, markert på bakken. Blokkene flyr tilbake.
- **Armsveip:** 180 grader med 24 tick varsel. 6 i skade og kast bakover.
- **Svakt punkt:** etter hvert tredje angrep kneler den i 60 tick, og brystet åpner seg. Treff i hjertet gir tredobbel skade, andre treff 35 %.
- **Under halvt liv:** sprekkene lyser sterkere, og varslene blir 25 % kortere.
- Belønning der den falt: 2 diamanter, 4 gullbarrer og 80 erfaring, mindre enn hjertet koster. Sovner den i stedet, ligger hjertet igjen på åsen.

## Bevegelse
- Hånd: `easeOutBack` opp, `easeInQuart` ned. Blokker til kroppen: 12 tick hver, `easeInOutCubic` i spiral, med 6 nye per tick, så den siste lander på tick 100.
- Skritt: beinet svinger 25 grader med `easeInOutSine`, og foten settes ned med `easeInQuad`. Kroppen synker 0,3 blokker ved hvert nedslag.
- Brøl: hodet bakover på 8 tick med `easeOutCubic`, så 2 graders skjelving i 20 tick.
- Hjemreise: 20 til 40 tick per blokk med `easeInQuad`. Den siste blokken lander alene, 6 tick etter de andre.
- **Kroppen** har 220 plasser: bein 2 × 24, kropp 72, armer 2 × 28, hode 32, skuldre 12. Et skall, ikke massivt, i full blokkstørrelse.
- Blokkene hentes fra stedet, så sand gir sandkjempe og is gir iskjempe. De vanligste brukes på kroppen, de lyseste på hode og hender. Øyne og sprekker tegnes i `#8dff3a`.
- Stedets preg: `minecraft:falling_dust` av egne blokker. Is og snø får i tillegg `minecraft:snowflake` og frostpust, Nether `minecraft:ash`.

## Lyd i lag
- **Varsel:** `entity.warden.heartbeat` (tone 0,5), `block.deepslate.break` og `block.gravel.break` som drypp.
- **Reisning:** `item.mace.smash_ground_heavy` når hånden slår ned, `entity.warden.emerge` under oppstigningen, og bruddlyden til blokkene som flyr, høyst 3 per tick.
- **Brøl:** `entity.ravager.roar` (tone 0,5), `entity.ender_dragon.growl` (0,6) og `entity.warden.roar` (0,7) lagt oppå hverandre.
- **Skritt:** `entity.iron_golem.step` (tone 0,5) og `entity.generic.big_fall` (0,6). **Kast:** `entity.breeze.shoot` (0,5) og `entity.generic.explode` (0,8).
- **Død:** `entity.iron_golem.death` (0,5), `block.beacon.deactivate`, og `block.amethyst_block.chime` når siste blokk lander.

## Partikler, farger og skjerm
- `minecraft:dust_pillar` og `minecraft:block_crumble` med stedets blokk, `minecraft:campfire_cosy_smoke` som støvsky, `minecraft:explosion_emitter` ved hånden, `minecraft:gust_emitter_large` ved brølet, `minecraft:happy_villager` i sprekkene.
- Vanlige partikler vises bare innen 32 blokker. Støvskyen og trykkbølgene er av typen som vises lenger unna.
- Palett: stein `#5d676c`, dyp stein `#3a4146`, mose `#3f7a2a`, livsgrønn `#8dff3a`, kjerne `#efffc9`.
- Risting: 0,1 stigende i varselet, 0,8 ved hånden, 1,0 ved brølet, 0,2 per skritt. Avtar til null 48 blokker unna. Himmelen blir litt mørkere fra tick 0 til 116.
- **Skånsom modus:** ingen risting, himmelen er uendret, sprekkene pulserer ikke, og støvskyen halveres. Varslene for angrep er alltid like tydelige.

## Styring
Høyreklikk mot en ås innen 24 blokker. Stedet velges som høyeste punkt innen 10 blokker fra siktet. På flat mark reiser den seg rett opp av bakken. Klienten svarer alltid `FAIL` i `use`, og serveren svarer `SUCCESS_SERVER` når det lykkes. Ellers starter klienten nedkjølingen på egen hånd.

## Harde tak
- 1 titan per dimensjon. 220 blokker, høyst 20 fjernet per tick og høyst 3 dypt. 12 blokker i kast.
- 1200 levende partikler ved brølet, ellers 300. Høyst 5 minutter våken.

## Trygghet i terrenget
- Bare naturblokker tas: `#minecraft:base_stone_overworld`, `#minecraft:substrate_overworld`, `#minecraft:sand`, `#minecraft:snow`, `#minecraft:ice`, `#minecraft:terracotta`, `#minecraft:base_stone_nether`, `minecraft:gravel`, `minecraft:sandstone`, `minecraft:red_sandstone` og `minecraft:end_stone`. Bare hele blokker uten innhold, og aldri `minecraft:suspicious_sand`, `minecraft:powder_snow` eller `minecraft:frosted_ice`.
- Aldri innen 2 blokker fra noe annet enn natur, innen 1 blokk fra væske, eller innen 4 blokker fra en spiller. Gress og snølag oppå huskes og settes tilbake.
- Alt skrives i Terreng-klossens journal **før** noe fjernes. Kjempen selv ødelegger ingenting. Den går over hindre på inntil 3 blokker og holder seg innen 64 blokker fra hjemmet.
- Er `mob_griefing` av, bygges kjempen av kopier og åsen står urørt.
- Kanten av gropen får ingen naboppdatering før åsen er tilbake, så sand og grus ikke raser. Raser det likevel, skrives naturlig sand og grus i gropen over.
- Har noen bygget i gropen, settes ikke blokken tilbake der, men slippes som gjenstand.

## Kanttilfeller
- **For få blokker (under 60):** dump lyd og beskjed. Svar `FAIL`, så verken hjerte eller nedkjøling brukes. Med 60 til 219 blir kjempen mindre.
- **Eieren dør:** seiersbrøl, og den legger seg etter 10 sekunder. **Ingen spillere innen 64 blokker i 10 sekunder:** den går til ro.
- **Brukt to ganger:** avvises med `FAIL` så lenge en titan er våken, uansett nedkjøling.
- **Verden lagres midt i:** titanen har `noSave`. Ved `SERVER_STOPPING` settes åsen tilbake straks. Etter krasj gjør journalen det ved neste oppstart, og hjertet gis tilbake.
- **Fredelig modus:** den går ved siden av deg, slåss ikke, og sovner etter 60 sekunder.
- **Flerspiller:** alle ser og slåss mot samme titan, og alle innen 48 blokker får erfaring.
- **Tidsstopp:** tidslinjen telles i titanens egne tick, så den fryser midt i skrittet.

## Seed
Styrer hodeform (horn, krone eller pukkel), hvilken arm som er størst, skulderhøyde, plassering av sprekker og angrepsrekkefølge. Liv og skade er alltid like.

## Tester
- Trinn 1: riktig blokktype i ørken, snø og på fjell. Kister, bygninger, vann og grunnfjell er urørt.
- Åsen er identisk etter død, søvn, stans av serveren og gjenoppretting fra journalen.
- Under 60 blokker gir `FAIL`, og hjertet er i behold. `mob_griefing` av gir ingen endring i terrenget.
- Trinn 2: ringen treffer ikke en spiller i luften, hjertetreff gir tredobbel skade, og belønningen kommer én gang.
- Skjermbilder på tick 52, 116 og midt i et skritt. Tidsbruk på tick 58–100 og ved brølet.

## Byggeklosser
Gjenstand, Flygende blokker, Terreng, Show, Vesener og Formgenerator. **Uvanlig:** Kraftfelt til tramp og sveip (ikke krysset av i planen), journal som overlever omstart, treffpunkt på kroppen (hjertet er en kule med radius 1,5 som siktelinjen må krysse), og et skjelett av blokker som klienten tegner som ett vesen. 220 displayvesener kan bli en reserve, men gir langt flere pakker. Styringen er enkel rett-frem-gange, ikke spillets stifinner.
