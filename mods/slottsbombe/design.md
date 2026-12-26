# Slottsbomben
**Wow-øyeblikket:** Bomben smeller, en gyllen tegning av et slott lyser opp i lufta, og tusenvis av blokker flyr inn og klikker på plass til du står foran din egen borgport.

**Egenart:** gull og stein. Klokker og steinklikk er signaturlyden. Bevegelsen *samler seg og låses*. Dette er den eneste av de tre som skaper noe.

## Tidslinje
20 tikk er ett sekund. `T` er tikk etter treff. `B` er byggetiden: 90 (S), 120 (M) eller 140 (L).

| T | Fase | Det som skjer |
|---|---|---|
| 0–20 | **Varsel** | Bomben spretter, svever 12 blokker opp og snurrer. Gyllen strektegning vokser fra porten og bakover (easeOutCubic). Slottets navn og nummer vises. |
| 8–35 | Rydding | Gress, trær og småhauger fjernes seksjon for seksjon, like foran grunnmuren. Vesener dyttes mykt ut. |
| 20 til 38+B | **Bygging** | Blokker strømmer fra bomben og bakken. Rekkefølge: grunnmur, murer, tårn i spiral, hovedtårn, tak. |
| 38+B | **Høydepunkt** | Siste takstein lander (senest T = 178). Bølge av gull ned langs murene, klokkeslag, horn og fyrverkeri fra tårnene. |
| 38+B til 78+B | **Avslutning** | Lyktene tennes én og én fra porten og innover. Flaggene kommer sist, gittert heises, og strektegningen blekner. |

## Bevegelse
- Hver synlig blokk flyr i 22 tikk: bue på 4–9 blokkers høyde med easeInOutCubic og en halv omdreining. De siste 4 tikkene er et klikk: blokken går 0,15 blokker for langt og fjærer tilbake (easeOutBack).
- Startene fordeles jevnt over `B − 4` tikk, sortert etter byggerekkefølge. Bare blokker som er synlige ovenfra eller fra en av de fire sidene, flyr. Resten settes rett inn sammen med naboene.

## Slottsgeneratoren
Ren funksjon: `seed` inn, liste av (posisjon, blokk, fase) ut. Den leser aldri verdenen. Hver del har egen tilfeldig strøm, `bland(seed, delnummer)`, så en endring i én del ikke flytter de andre. `z` peker innover fra porten.

| Mål | S (25 %) | M (45 %) | L (30 %) |
|---|---|---|---|
| Fotavtrykk × største høyde | 25 × 25 × 26 | 33 × 33 × 32 | 41 × 41 × 41 |
| Murhøyde | 5–6 | 6–8 | 7–9 |
| Tårnradius | 3 | 3–4 | 4 |
| Hovedtårn, utvendig og etasjer | 9 × 9, 2 | 11 × 11, 3 | 15 × 15, 4 |
| Bygg i borggården | 1 | 2 | 3 |
| Målt i prototype: blokker totalt | 2 800–4 500 | 4 100–7 300 | 6 500–9 400 |
| Målt i prototype: flygende totalt | inntil 1 970 | inntil 3 190 | inntil 4 390 |

1. **Hjørnetårn (4):** runde, firkantede eller åttekantede, likt for hele slottet. Fremre tårn er 4–6 høyere enn muren, bakre 6–9. Hult skall, gulv i murhøyde og øverst, `ladder` innvendig, åpning på 1 × 2 til vektergangen, skyteskår hver 5. blokk.
2. **Tårntak:** spir (50 %, høyde 2 · radius + 3), lavt telttak (25 %) eller brystvern (25 %). Taket stikker 1 blokk utenfor og har flagg på toppen.
3. **Murer:** 1 blokk tykk yttermur, 2 blokker bred vektergang innenfor og brystvern med tann i annenhver blokk. Muren går mellom tårnene.
4. **Port:** alltid mot kasteren. Åpning 3 bred og 4 høy, hevet gitter av `iron_bars`, to porttårn på 5 × 5 som er 3 høyere enn muren, og flagg på begge sider.
5. **Hovedtårn:** forskjøvet bakover, etasjehøyde 5, vinduer hver 4. blokk, `ladder` i bakre hjørne. Taket er pyramide, saltak eller brystvern med fire småtårn.
6. **Interiør nedenfra:** tronsal med teppe i flaggfargen (`red_carpet`), trone av `quartz_stairs` og faner (`red_wall_banner`); bibliotek med `bookshelf` (høyst 12), `chiseled_bookshelf` og `lectern`; soverom med seng (`red_bed`) og tom `chest`; vaktrom med `bell` og `target`. S har de to første og setter sengen i biblioteket.
7. **Borggård:** sti av `dirt_path` til hovedtårnet, brønn av `water_cauldron` og 1–3 av stall (`hay_block`), smie (`furnace`, `grindstone`) og verksted (`stonecutter`, `cartography_table`). **Lys:** høyst 60, minst ett per rom og ett per 8 blokker mur.

| Palett | Vegg | Kant | Tak | Flagg | Lys |
|---|---|---|---|---|---|
| Kongeborgen | `stone_bricks` | `polished_andesite` | `deepslate_tiles` | `red_banner` | `lantern` |
| Vinterborgen | `quartz_bricks` | `packed_ice` | `light_blue_concrete` | `light_blue_banner` | `sea_lantern` |
| Ørkenborgen | `smooth_sandstone` | `cut_sandstone` | `orange_terracotta` | `orange_banner` | `lantern` |
| Drageborgen | `deepslate_bricks` | `polished_blackstone_bricks` | `red_nether_bricks` | `red_banner` | `soul_lantern` |
| Havborgen | `prismarine_bricks` | `dark_prismarine` | `waxed_oxidized_cut_copper` | `cyan_banner` | `sea_lantern` |
| Kirsebærborgen | `calcite` | `cherry_log` | `pink_concrete` | `pink_banner` | `lantern` |
| Solborgen | `sulfur_bricks` | `polished_sulfur` | `cinnabar_bricks` | `yellow_banner` | `lantern` |
| Romborgen | `end_stone_bricks` | `purpur_pillar` | `purpur_block` | `magenta_banner` | `end_rod` |

Gulv er `spruce_planks`, vinduer `glass_pane`. Slottet har aldri malmblokker, ambolter eller andre blokker av jern, gull eller diamant, utenom gitteret og brønnen. **Seed:** gi bomben et nytt navn i en ambolt. Et tall brukes direkte, og tekst gjøres om med Javas `String.hashCode`. Uten navn trekkes et tall fra 1 til 999999 av `seed` i oppskriften og spilltiden. Tallet vises alltid, så favorittslottet kan bygges igjen.

## Styring, lyd og bilde
Høyreklikk kaster. Slottet legges **bak** treffpunktet, så spilleren blir stående utenfor porten. Retningen rundes til nærmeste himmelretning.

| Lag | Lyd | Partikler |
|---|---|---|
| Kast og sprett | `entity.tnt.primed`, `block.anvil.land` (0,7) | `flame`, `smoke` |
| Tegning | `block.beacon.activate`, `block.enchantment_table.use` | `end_rod`, `enchant` |
| Bygging | blokkens egen plasseringslyd, høyst 4 per tikk, stigende tonehøyde | `dust_plume`, `block` ved landing |
| Ferdig tårn | `block.note_block.bell`, fire toner oppover | `wax_on`, `flash` (`#ffc83d`) |
| Høydepunkt | `block.bell.use`, `item.goat_horn.sound.0`, `entity.firework_rocket.large_blast` | `firework`, `totem_of_undying` |
| Avslutning | `block.copper_bulb.turn_on` per lykt, `entity.firework_rocket.twinkle` | `end_rod` |

**Farger:** gull `#ffc83d`, varm hvit `#fff7d0`, stein `#c9c9cf`, krutt `#14161c`. **Rist:** 0,5 i 6 tikk ved treff, 0,1 under bygging, 0,9 i 10 tikk på høydepunktet. **Dempet:** ingen rist eller blink, ett rolig fyrverkeri, blokkene glir uten rotasjon.

## Faste tak
| Ting | Normal | Spar |
|---|---|---|
| Blokker i slottet | 10 000 | 10 000 |
| Blokker i lufta samtidig | 750 | 200 |
| Rydding og grunnmur | 2 500 og 1 500. Trengs det mer, regnes det som «ingen plass» | samme |
| Levende partikler | 1 000 | 300 |
| Vesener | lager ingen, flytter høyst 40. Er det flere, regnes det som «ingen plass» | samme |
| Byggeplasser | 1 per spiller, 2 per verden | samme |

Serveren setter opptil 70 og rydder opptil 100 blokker per tikk, samlet per seksjon på 16 × 16 × 16, og stopper ved 5 ms. Klienten holder blokken synlig til den ekte er kommet. Lykter tennes høyst 3 per tikk. Er taket i lufta nådd, settes blokken rett inn, både i Normal og Spar.

## Plass, trygghet og kanttilfeller
- Gulvet legges i medianhøyden av tomten. Høydeforskjellen kan være høyst 6. Lavere terreng får grunnmur av veggblokken, høyst 6 dyp.
- Bare naturlig terreng ryddes: jord, sand, stein, snø, planter og trær. Naturlig er en fast liste med blokker. Finnes noe annet, en blokk med innhold, væske eller bunnfjell i tomten, brukes den ikke.
- **Ingen plass:** prøv opptil 8 blokker til hver side, deretter samme seed i mindre størrelse. Går ingenting, blinker tegningen rødt der det er trangt (`block.beacon.deactivate`, `entity.villager.no`), og bomben kommer tilbake uten nedkjøling. Alt kontrolleres før første blokk røres: innlastet område, byggehøyde og byggetillatelse.
- Vesener og spillere i tomten flyttes til borggården hvis de ikke rekker ut. Ingen blokk settes inni noen.
- **Bomben treffer et vesen:** den spretter av uten skade og går av på bakken under. **Lander den ikke** innen 100 tikk, eller når den tomrommet eller uinnlastet område, kommer den tilbake uten nedkjøling.
- **Kasteren dør eller logger ut:** slottet bygges ferdig. **Stopp eller lagring:** resten settes inn straks.
- **Brukt igjen under bygging:** bomben beholdes. **Flerspiller:** alle i nærheten ser samme slott. Angring fjerner slottet og setter terrenget tilbake, men rører aldri en kiste som har fått innhold.

## Tester
- Samme seed gir samme liste, og 1 000 seed holder alle tak. Minst 8 av seed 1–20 er tydelig ulike på bilde.
- Man kan gå fra porten til tronen, opp hovedtårnet og ut på muren. Alle rom har lys. Kiste i tomten, bratt fjell, vann og byggegrense gir avslag uten at én blokk er endret.
- Navnene «42» og «Narnia» gir samme slott hver gang. Angring gjenoppretter terrenget helt. Skjermbilder ved T = 15, 60, 120, høydepunkt og ferdig, for alle åtte paletter. Tikktid måles for L.

## Byggeklosser
Gjenstand, Kast, Flygende blokker, Terreng, Show og Formgenerator. **Utenom det vanlige:** (1) flygende blokker som *ender* som ekte blokker, satt inn i bunker, (2) lysende strektegning av store former, (3) lesing av gjenstandens navn, (4) klarering av en hel tomt før start, (5) fyrverkeri som bare tegnes.
