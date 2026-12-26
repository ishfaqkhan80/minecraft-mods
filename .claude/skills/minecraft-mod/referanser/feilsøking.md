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
| Bare den ene modden skal bygges | Skriptene bruker `-Pbare=<id>`, så uferdige mods ikke stopper deg |
| `.tools/mc-src` mangler | Kjør `skript/gradle.sh :core:genSources`, og pakk ut `*-sources.jar` fra `.gradle/loom-cache/minecraftMaven` dit. Mappen skal aldri deles |
| `.tools/jdk` mangler | Last ned Java 25 fra adoptium.net og pakk ut dit, eller sett `MODS_JAVA_HOME` |
