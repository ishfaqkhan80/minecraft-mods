# Tidsstopp: Kronos-uret

**Wow-øyeblikket:** Verden mister fargen og lyden, regndråper, piler og monstre blir hengende i luften mens du går rundt og slår, og så treffer alt i ett eneste smell.

**Særpreg:** stillhet og kontrast. Lite bevegelse, nesten ingen farger, og ett voldsomt øyeblikk til slutt.

## Tidslinje (20 tick = 1 sekund)

| Tick | Fase | Hva som skjer |
|---|---|---|
| 0–2 | Varsel | Uret slår ett dypt slag. Hvitt glimt, og `minecraft:invert` på skjermen i 2 tick |
| 0–10 | Bølgen | En kule av gullstøv vokser fra spilleren ut til 64 blokker. Alt den passerer, fryser |
| 10 | Stillhet | Klienten fryser: støvkulen, regn, røyk og flammer blir hengende. All verdenslyd stopper |
| 10–170 | Frosset | Spilleren beveger seg fritt. Uret tikker, og hvert slag spares opp |
| 110–170 | Nedtelling | Tikkingen går dobbelt så fort, de siste 20 tick fire ganger så fort. Fargene siver tilbake |
| 170–176 | Innpust | Klienten tiner, støvkulen faller sammen mot midten. Monstrene står fortsatt stille |
| 176 | **Høydepunkt** | All oppspart skade lander i samme tick. Trykkbølge, tordenskrall og skjermristing |
| 176–200 | Avslutning | Monstre kastes bakover, frosne piler flyr videre, siste støv daler. Alt er ryddet |

Bevegelse: bølgens radius er `64 * easeOutCubic(t/10)`. Fargene går ut med `easeOutQuad` og inn igjen med `easeInQuad`. Innpusten bruker `easeInCubic`, så den ender brått.

## Slik fryser vi (viktigste tekniske valg)
Vanlig `/tick freeze` brukes **ikke**: den stopper hele serveren, alle dimensjoner og `GameTestTicker`, slik at tester aldri blir ferdige. I stedet:

1. **Server, sone på 64 blokker:** `TickRateManager.isEntityFrozen` svarer også ja for vesener inne i sonen. Metoden brukes av `ServerLevel.tick`. Spillere og kjøretøy med spiller i er fortsatt unntatt.
2. **Blokker i sonen:** `Level.shouldTickBlocksAt(BlockPos)` svarer nei (ovner, trakter). `ServerLevel.tickBlock` og `tickFluid` utsetter ticket til like etter at tiden starter.
3. **Klient:** send `ClientboundTickingStatePacket(tickrate, true)` bare til spillerne i sonen. Da stopper partikler, vær og vesener uten egen klientkode. Ved slutt sendes `ClientboundTickingStatePacket.from(server.tickRateManager())`, som også respekterer en `/tick freeze` som allerede var på.
4. **Klokken:** serveren sender `ClientboundSetTimePacket` hvert 20. tick, og regn og skyer ville hoppet. Klienten må ignorere spilltiden mens den er frosset.
5. Nedtellingen går i `END_SERVER_TICK`, som aldri fryser.

## Oppspart skade
- Et frosset monster teller ikke ned `damageCooldownTime`, så vanlige slag nummer to og utover blir slukt. Derfor fanger `ServerLivingEntityEvents.ALLOW_DAMAGE` hvert slag, lagrer mål, kilde og mengde, og svarer nei.
- `Player.attack` tror da at slaget bommet: ingen kritisk-effekt, slitasje eller fortryllelse. Modden gir derfor egen respons per slag og sliter våpenet med 1.
- Ved tick 176: sett `damageCooldownTime = 0`, summer skaden per mål og kall `hurtServer` én gang med spilleren som kilde. Kjør så `EnchantmentHelper.doPostAttackEffects` én gang. Et flagg hindrer at utløsningen fanges på nytt.
- Farten ved frysing huskes og settes tilbake. Så legges tilbakeslaget til: summen av slagretningene, høyst 1,8 blokker per tick, pluss 0,35 opp. Dytting under frysing teller ikke.
- Piler spilleren skyter, flyttes 1,5 blokker frem og henger der. I 40 tick etter utløsningen nullstiller de målets `damageCooldownTime` når de treffer, så alle teller.
- Sand, ambolter og TNT plassert mens tiden står, blir hengende og faller når den starter. Dette er en ønsket lekemulighet.

## Lyd i lag
- **Start:** `block.bell.use` (tone 0,5), `block.respawn_anchor.deplete` (0,6), `block.beacon.deactivate` (0,8).
- **Underveis:** vekselvis `block.note_block.hat` med tone 1,2 og 0,9 hvert 20. tick, og `entity.warden.heartbeat` svakt under. Annen verdenslyd pauses på klienten.
- **Hvert slag:** `block.amethyst_block.chime`, fra tone 0,6 og opp ett trinn per slag til 2,0, pluss dempet `entity.player.attack.crit`.
- **Utløsning:** `block.beacon.activate` (2,0) på tick 170. På 176 `item.mace.smash_ground_heavy`, `item.trident.thunder` og `block.glass.break`. Lydene spilles én gang samlet, ikke per mål.

## Partikler og farger
- Bølgen: `minecraft:dust` i gull og elfenben, `minecraft:end_rod` og én `minecraft:flash`. Alt må lages **før** tick 10, for nye partikler vises ikke mens klienten er frosset.
- Under frysing: slagmerker tegnes av klienten på sanntid, en tynn gullstrek per slag. Målet får hvit kontur med `setGlowingTag`; tidligere verdi huskes. Displayvesener kan ikke brukes, for de tegnes først etter sitt første tick.
- Utløsning: per mål `minecraft:crit`, `minecraft:enchanted_hit` og `minecraft:electric_spark`. `minecraft:explosion_emitter` på de 8 hardest rammede, og én `minecraft:gust_emitter_large` hos spilleren.
- Palett: gull `#d9a83a`, lyst gull `#ffe48a`, elfenben `#f7f4ea`, stålgrå `#7d8596`, rød viser `#e0344a`.
- Fargeløs verden: tre egne filer i `assets/tidsstopp/post_effect/` (metning 60, 30 og 10 %) som bruker spillets `minecraft:post/color_convolve`. Skyggeleggeren ganger metningen med 1,8, så matrisen må bruke k = metning / 1,8. Slås på med `ClientboundPostEffectsPacket` direkte. Ikke bruk `addPostEffect`, for den lagres med spilleren. Send spillerens egne effekter pluss vår, og avslutt med `ServerPlayer.sendPostEffects()`.

## Skjerm og skånsom modus
- Risting: 0,15 i 4 tick ved start. Ved 176 fra 0,3 til 0,9 etter antall slag (fullt ved 12), dempes med `easeOutExpo` på 14 tick.
- Skjermbilde: urskive nederst med rød viser som går mot null, og antall oppsparte slag. Reserve: handlingslinjen.
- **Skånsom modus:** ingen invertering eller glimt, ingen risting, metning stopper på 50 %, og fargene skifter over 20 tick.

## Styring
- **Høyreklikk:** stopp tiden. **Høyreklikk igjen** etter minst 20 tick: start den før tiden. Nedkjølingen er da i gang, så dette må gå via `UseItemCallback`, som kjøres før sjekken.
- Nedkjølingen på 40 sekunder starter ved bruk. Effekten varer 9 sekunder. Klienten svarer alltid `FAIL` i `use`, og serveren svarer `SUCCESS_SERVER` når det lykkes. Ellers starter klienten nedkjølingen på egen hånd.

## Harde tak
- 1 sone per dimensjon. 64 lagrede slag per mål, 60 mål og 200 piler. Slag over taket legges til det siste.
- 700 partikler i støvkulen, 600 ved utløsning. Ingen terrengendringer og ingen nye vesener.
- Uten aktiv sone er kostnaden én `null`-sjekk per vesen.

## Kanttilfeller
- **Ingen fiender:** effekten virker likevel, og ender med trykkbølge uten skade.
- **Eieren dør, logger ut, bytter dimensjon eller forlater sonen:** all skade utløses straks, og klientene tines.
- **Verden lagres:** `SERVER_STOPPING` utløser skaden og fjerner konturer først. Sonen lagres aldri, så en krasj kan ikke gi en frosset verden. Skaden går da tapt, og en kontur kan bli igjen.
- **To brukere:** en ny sone i samme dimensjon avvises uten nedkjøling. Bruk `FAIL`.
- **Flerspiller:** andre spillere i sonen fryses ikke. De ser samme effekt, og slagene deres spares opp på egne vegne. Skade på spillere går som normalt.
- **Andre mods:** titanen og skyggene fryser fordi de teller egne tick. Svart hull og andre effekter må spørre Tid-klossen om stedet er frosset.
- Det som kommer inn i sonen utenfra, fryser ved kanten. Spillere som kommer inn eller gjenoppstår i den, får fryse- og skjermpakkene på nytt.
- Vesener utenfor sonen ser også stille ut på skjermen, men lever videre på serveren. De glir på plass når klienten tiner.

## Seed
Styrer mønsteret i støvkulen (spiral, ringer eller romertall), rekkefølgen på klangene og vinkelen på slagmerkene. Varighet og skade er alltid like.

## Tester
- Ti like slag på ett frosset monster gir samme skade som summen, og ingenting før tick 176.
- Monster, pil, ovn, sand og vann står stille i sonen, men ikke utenfor. Spilleren kan gå og slå.
- Død, utlogging, dimensjonsbytte, tidlig stopp og stans av serveren gir alltid tining.
- Eksisterende `/tick freeze` er uendret etterpå. Kontur og skjermeffekt er borte.
- Skjermbilder på tick 9, 60 og 177. Tidsbruk med 200 monstre.

## Byggeklosser
Gjenstand, Show og Tid. **Uvanlig:** sonefrysing på server og klient, fem små mixins (vesen, blokkvesen, blokk, væske, klokke), skjermeffekter, pauset lyd og klienttegning som går på sanntid. Lag frysing og skadelager som prøve først.
