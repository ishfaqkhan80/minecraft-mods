# Feilsøking

| Problem | Årsak og løsning |
|---|---|
| `Unsupported predicate` ved oppstart | 26.4 godtar ikke egne regler i `.requires(...)` på kommandoer. Sjekk rettigheten når kommandoen kjøres |
| Krasj når en kommando med argument lastes | Bruk `IntegerArgument`, `StringArgument` og så videre fra Minecraft, ikke typene fra Brigadier |
| `cannot find symbol: Mth.clamp` | Bruk `Math.clamp` |
| `method type in record ... cannot be applied` | En egen metode heter det samme som `type()` i meldingen. Gi den et annet navn |
| `ItemStack` feiler ved oppstart | Den kan ikke lages før en verden er lastet. Vent, eller bruk `ItemStackTemplate` |
| Spillere merker ikke dyttet | Bruk `Kraft.sett`. Vanlig `push` sendes ikke til spilleren |
| Effekten forsvinner når du snur deg | Ikke tegn fra et vesen. Bruk `KlientEffekt` |
| Svart ser lilla eller grått ut | Det ligger noe glødende foran. Se `premium-effekter.md` |
| Lyn setter fyr på ting og bråker i hele verdenen | Ikke bruk vesenet `LightningBolt`. Tegn med `Tegner.lyn` |
| Gjentatte slag på et monster virker ikke | Monstre er usårbare et øyeblikk etter et slag. Samle skaden og gi den på én gang |
| Dyr og monstre står stille i en test | Området er ikke våknet. Bruk `sone.nårKlar` |
| Spilleren kan ikke sette seg på et eget sete | Typen kan ikke ha `.noSave()`. Overstyr `shouldBeSaved`, `saveAsPassenger` og `hasExactlyOnePlayerPassenger`. Se `Rideplass` i `mods/tornado` |
| Spilleren spretter mye lavere enn regnet ut | `slow_falling` demper bare fallet. Fart 2,0 oppover gir omtrent 18 blokker, og 1,1 gir 6 |
| Flater blir mørke fra baksiden | `entityTranslucentEmissive` lyser bare fra forsiden. Vend flaten mot kameraet |
| `cannot find symbol: getSoundType` | Bruk `state.getSounds(level)` |
| Testserveren starter ikke etter at en test er lagt til | Metodenavn på tester kan ikke ha æ, ø eller å. Navnet blir en id |
| Målingen er mye høyere enn ventet | Tester i samme mod deler tid. Start dem forskjøvet, og logg en måling før effekten også |
| Overlappende glød skjærer hull i hverandre | Bruk en myk tekstur med `RenderTypes.beaconBeam(tekstur, true)`. `lightning()` skriver dybde |
| En test er rød av og til, uten at noe er endret | Den bruker `test.runAfterDelay`. Bytt til `Testsone.etter`, se `testing.md` |
| Bare den ene modden skal bygges | Skriptene bruker `-Pbare=<id>`, så uferdige mods ikke stopper deg |
| `.tools/mc-src` mangler | Kjør `skript/gradle.sh :core:genSources`, og pakk ut `*-sources.jar` fra `.gradle/loom-cache/minecraftMaven` dit. Mappen skal aldri deles |
| `.tools/jdk` mangler | Last ned Java 25 fra adoptium.net og pakk ut dit, eller sett `MODS_JAVA_HOME` |
| Spilleren blir kastet ut av verdenen ved høyreklikk | En feil i `use` kobler spilleren fra, også i egen verden. Test bruk fra stige, i døråpning, under lavt tak og ved verdensgrensen |
| Spilleren dør etter «lagre og avslutt» | En effekt som holder spilleren oppe, er borte når verdenen åpnes. Gi `slow_falling` ved utlogging og i `avslutt()` |
| Spilleren kastes tilbake når den går på noe eget | Klient og server må være enige om gulvet. Se `Bro` i `mods/bifrost` |
| Egne blokker som skal forsvinne, dukker opp igjen etter angring | La blokken implementere `Midlertidig` |
| «Effekten startet ikke» i en test som ellers er grønn | En verden tar bare 12 effekter samtidig. Gi noen av testene eget testmiljø, se `vern.json` i `mods/tornado` |
| Blokker henger igjen i lufta etter angring når flere effekter har truffet samme sted | Alle endringer må gå gjennom `Terreng.nyEndring`. Den holder orden på lagene. Et direkte `setBlock` gjør det ikke |
| En ytelsestest er rød av og til, med ett langt steg | Se om `hakkvakt` tok bilde av steget. Gjorde den ikke det, sto hele programmet stille, og det var maskinen. Mål på nytt før testen feiler: treg kode er treg hver gang |
| Bildet står stille i omtrent 500 ms, og `pausevakt` viser `vkWaitSemaphores` | Spillet venter på skjermkortet. Det er målt også uten noen av modsene, så let ikke etter feilen i effektene |
| Et enkelt steg er tregt, men ingen effekt logger tid | Se på tallet for minnerydding i `samspill`-loggen. Store lister i selve testen kan også gi hakk |
