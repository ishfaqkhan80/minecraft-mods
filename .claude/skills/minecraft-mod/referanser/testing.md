# Testing

## To slags tester

| Type | Klasse | Viser |
|---|---|---|
| Spilltest | `<Klasse>Test` med `@GameTest` | At reglene stemmer: blokker, skade, opprydding og tid |
| Bildetest | `<Klasse>Bilder` (`FabricClientGameTest`) | At det ser bra ut. Kjører det ekte spillet i et vindu |

## Spilltester

- Standard er 20 steg og 8×8 blokker. Sett `@GameTest(maxTicks = 300)` for lange effekter.
- Store effekter trenger `Testsone.lag(test, nr, halv, dybde)`. **Nr må være ulikt for hver test**, ellers ødelegger de for hverandre.
- Start effekten inne i `sone.nårKlar(test, () -> ...)`. Et nytt område trenger tid på å våkne, og før det står alle vesener stille. Bruk `maxTicks = 2000`.
- `Testsone.etter(test, steg, () -> ...)` sjekker underveis. **Aldri `test.runAfterDelay`** (heller ikke `runAtTickTime` og `onEachTick`): Et steg som planlegger nye steg, kan da bli kjørt to ganger eller hoppet over. Det gir røde tester helt tilfeldig. Avslutt med `test.succeed()`.
- Bruk husker, ikke zombier. Zombier brenner i dagslys. `mob.removeFreeWill()` holder dem i ro.
- `ItemStack.use` lager et nytt svar. Sjekk med `instanceof InteractionResult.Success`, ikke `==`.
- Skriv alltid det du fikk i feilmeldingen: `"Uventet antall: " + n`.
- Angre med `effekt.endring().settTilbake()`. `Terreng.angre()` er felles for alle testene som kjører.

Test minst: at varselet er ufarlig, at høydepunktet gjør det det skal, at kister og bunnfjell står, at effekten blir ferdig, at angring gir samme terreng, og ytelsen.

## Ytelse

Start tre effekter samtidig, vent til toppen er over, og krev at `Ytelse.siste(server, 100).p95Ms() < 25`. Gi testen eget miljø, `@GameTest(environment = "<id>_test:ytelse")`, så den kjører alene (malen gjør det alt). Vent 110 steg etter oppsettet før effekten starter.

Mål også i tett skog, ikke bare på flat stein. Et enkelt langt steg kan være opprydding i minnet, så krev p95, og logg det lengste steget.

Gress, jord og løv endrer seg av seg selv under testen. Bruk `coarse_dirt` og stein når terrenget skal sammenlignes etterpå.

## Myk bevegelse

Skjermbilder viser ikke hakking. Test banen direkte: gå gjennom `tid` i steg på 0,25 fra start til slutt, og krev at ingen blokk eller figur hopper lenger enn den raskeste farten den skal ha. Sjekk særlig faseskiftene, og at første posisjon er nøyaktig der blokken sto.

## Bildetester

- Bygg en scene som viser effekten: noen trær (`place feature minecraft:oak`), noen dyr eller monstre, og et godt utsyn.
- Bruk gjenstanden på ekte: `k.getInput().pressKey(o -> o.keyUse)`.
- Bevegelsestaster må holdes: `k.getInput().holdKeyFor(o -> o.keyJump, 3)`. `pressKey` slippes før spillet leser den.
- Flytter effekten spilleren, så mål kameraets fart steg for steg i det ekte spillet. Se `mykKamera` i `mods/tornado`. Falske spillere i spilltester beveger seg ikke.
- Skjul prat, hånd og knapperad med `gamerule send_command_feedback false` og `gamemode spectator` på oversiktsbilder.
- Snu kameraet med `k.getInput().lookAt(yaw, pitch)`.
- Ta 5–8 bilder: før, varsel, oppbygning, høydepunkt, avslutning og etterpå.
- Hver kjøring sletter de forrige bildene. Oversikten ligger i `build/<id>.png`, `build/<id>_2.png` og så videre.
- Selve spillet bruker 1–2 minutter på å starte. Bruk `sjekk.sh` og `test.sh` til alt som ikke handler om utseende.

## Alle modsene sammen

`skript/samspill.sh <id>...` prøver de **ferdige filene i `dist/`** i samme spill. Kjør `lever.sh` med de samme id-ene først. Testen ser etter:
- at alle modsene starter effekten sin når de brukes samtidig
- feil i loggen (kjernen stopper en effekt som feiler, så ellers merkes det ikke)
- p95 under 25 ms med alle i gang, og bilder per sekund i det ekte spillet
- at angring setter hele terrenget tilbake
- at menyen åpner seg, gir alle gjenstandene og kan angre, og at tekstene får plass

`MED=sodium,lithium samspill.sh <id>...` tar med Sodium og Lithium, slik modpakken leveres. Kjør begge deler før levering.

**Slik leser du tallene:** Runde 1 er treg fordi spillet laster inn koden. Runde 2 skal være under 50 ms, og runde 3 under 25 ms (p95). `drar ut: [...]` viser hva serveren holdt på med da et steg tok over 40 ms, og `bildet står stille i [...]` det samme for skjermen. Står det `GameTest`, `saveScreenshot` eller `Semaphore` der, er det testen selv og ikke modsene.

**Ikke legg hundrevis av `Testsone.etter` i kø når du måler fart.** Hver av dem lager en feilmelding hvert steg til den er ferdig, og det tar mange ms. Bruk én teller på `ServerTickEvents.END_SERVER_TICK`.

## Vente på testene

Bare én bygging går om gangen, så køen kan bli lang når flere jobber. Start `test.sh` og `bilder.sh` i bakgrunnen, og gjør noe annet imens. `test.sh` kompilerer alt selv. **Ikke endre koden mens en kjøring står i kø**, for da tester den den nye koden.
