# oppskrift.json

`gradle/mod.gradle` lager `fabric.mod.json`, bilde, modell, navn og crafting av denne filen. Ikke skriv dem selv.

| Felt | Forklaring |
|---|---|
| `id` | Lik mappenavnet. Små bokstaver og `_` |
| `navn`, `beskrivelse`, `versjon` | Vises i spillet og i menyen. **På engelsk.** Hold beskrivelsen under 100 tegn, ellers går den ned i crafting-ruten |
| `seed` | Tallet som styrer variasjonen. Samme tall gir samme resultat |
| `kode` | Klassen som implementerer `modkjerne.Utvidelse`, for eksempel `tornado.Tornado` |
| `klientkode` | Klassen som implementerer `ClientModInitializer`, for eksempel `tornado.klient.TornadoKlient` |
| `gjenstand.id` | Navnet i `/give @s <id>:<gjenstand.id>` |
| `gjenstand.navn` | Navnet på gjenstanden, på engelsk |
| `gjenstand.type` | Bare til opplysning. Koden bestemmer oppførselen |
| `gjenstand.nedkjøling_sek`, `stabel` | Settes automatisk på gjenstanden |
| `gjenstand.holdes` | `"verktøy"` gir skrått grep, som et sverd |
| `gjenstand.crafting` | `mønster`, `nøkkel` og `antall` |
| `gjenstand.farger`, `bilde` | 16 linjer med 16 tegn. Punktum er gjennomsiktig, andre tegn slås opp i `farger` |
| `innstillinger` | Egne tall. Les dem med `oppskrift.tall("radius", 8)` |
| `tekster` | Andre tekster, på engelsk: `{ "nøkkel": "English text" }` |

Mixins tas med automatisk hvis filen heter `src/main/resources/<id>.mixins.json` eller `src/client/resources/<id>.client.mixins.json`. Andre filer legges som vanlig i `src/main/resources/`.
