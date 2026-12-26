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
- `test.runAfterDelay(steg, () -> ...)` sjekker underveis. Avslutt med `test.succeed()`.
- Skriv alltid det du fikk i feilmeldingen: `"Uventet antall: " + n`.
- Angre med `effekt.endring().settTilbake()`. `Terreng.angre()` er felles for alle testene som kjører.

Test minst: at varselet er ufarlig, at høydepunktet gjør det det skal, at kister og bunnfjell står, at effekten blir ferdig, at angring gir samme terreng, og ytelsen.

## Ytelse

Start tre effekter samtidig, vent til toppen er over, og krev at `Ytelse.siste(server, 100).p95Ms() < 25`. Vent 110 steg etter oppsettet først, så det ikke blir med i målingen. Maks kan være høy på grunn av andre tester. p95 er tallet som teller.

## Myk bevegelse

Skjermbilder viser ikke hakking. Test banen direkte: gå gjennom `tid` i steg på 0,25 fra start til slutt, og krev at ingen blokk eller figur hopper lenger enn den raskeste farten den skal ha. Sjekk særlig faseskiftene, og at første posisjon er nøyaktig der blokken sto.

## Bildetester

- Bygg en scene som viser effekten: noen trær (`place feature minecraft:oak`), noen dyr eller monstre, og et godt utsyn.
- Bruk gjenstanden på ekte: `k.getInput().pressKey(o -> o.keyUse)`.
- Ta 5–8 bilder: før, varsel, oppbygning, høydepunkt, avslutning og etterpå.
- Hver kjøring sletter de forrige bildene. Oversikten ligger i `build/<id>.png`.
- Selve spillet bruker 1–2 minutter på å starte. Bruk `sjekk.sh` og `test.sh` til alt som ikke handler om utseende.
