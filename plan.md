# Plan: ti kule Minecraft-mods

**Status:** De seks første modsene er ferdige: Svart hull-granaten, Tors hammer, Meteorstaven, Bifrost, Tornado og Slottsbomben. De er testet hver for seg og sammen. **Jedi-hansken, Tidsstopp, Skyggehæren og Titanen er satt på vent** og skal ikke startes før det er bestemt. Designet deres er ferdig.
**Sist oppdatert:** 26. desember 2026

## Mål

1. Lage ti mods til Minecraft Java Edition som imponerer i løpet av de første sekundene.
2. Lage én gjenbrukbar Claude-skill først, slik at alle ti bygges på samme måte.
3. Gjøre det lett å lage mod nummer 11, 12 og 13 fra en kort idé.

## De ti ideene

| Nr. | Navn | Hva som skjer |
|---|---|---|
| 1 | **Svart hull-granat** | Kast den. Trær, kuer og jordblokker rives løs og virvler inn i et svart hull, som så spytter ut alt i en eksplosjon. |
| 2 | **Tors hammer** | Kast den. Lynet slår fra fiende til fiende før hammeren flyr tilbake til hånden. |
| 3 | **Meteorstaven** | Pek på et sted. Himmelen blir rød, en meteor slår ned, og i krateret ligger det diamanter. |
| 4 | **Titanen våkner** | En åsside reiser seg som en kjempe, bygd av blokkene på stedet: sand i ørkenen, is i snøen. |
| 5 | **Tidsstopp** | Alt fryser unntatt deg. Når tiden starter igjen, treffer alle slagene dine samtidig. |
| 6 | **Skyggehæren** | Monstre du beseirer, reiser seg som glødende skygger og kjemper for deg. |
| 7 | **Tornado på flaske** | Slipp løs en tornado som løfter hus og kuer. Du kan ri på den. |
| 8 | **Slottsbomben** | Kast den, og et slott flyr sammen blokk for blokk. Hvert seed-tall gir et nytt slott. |
| 9 | **Jedi-hansken** | Løft blokker og monstre med tankekraft, og sleng dem av gårde. |
| 10 | **Bifrost** | Skyt ut en lysende regnbuebro og løp over den. Den løser seg opp bak deg. |

## Slik henger det sammen

```text
idé  →  skill  →  oppskrift (seed-fil)  →  byggeklosser  →  ferdig mod-fil (.jar)
```

- **Skillen** er arbeidsbeskrivelsen Claude følger hver gang.
- **Oppskriften** er en kort tekstfil som beskriver én mod.
- **Byggeklossene** er felles kode som alle modsene bruker.
- **Mod-filen** er det som legges i Minecraft.

### Byggeklossene

| Kloss | Hva den gjør |
|---|---|
| **Gjenstand** | Tingen du holder i hånden: utseende, oppskrift, nedkjøling |
| **Kast** | Ting som flyr, treffer og eventuelt kommer tilbake |
| **Flygende blokker** | Blokker som virvler, svever, slynges ut eller bygger seg sammen |
| **Terreng** | Fjerner og setter ut blokker trygt, og husker hvordan det var |
| **Kraftfelt** | Drar, dytter og løfter dyr, monstre og spillere |
| **Show** | Partikler, lyd, lys, skjermristing og himmelfarge |
| **Vesener** | Hjelpere og sjefsmonstre med egen oppførsel |
| **Tid** | Fryser verden og sparer opp skade til senere |
| **Formgenerator** | Lager slott og andre former fra et seed-tall |

### Hvilke mods bruker hva

| Mod | Gjenstand | Kast | Flygende blokker | Terreng | Kraftfelt | Show | Vesener | Tid | Form |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| 1 Svart hull | ● | ● | ● | ● | ● | ● | | | |
| 2 Tors hammer | ● | ● | | | | ● | | | |
| 3 Meteorstaven | ● | | ● | ● | ● | ● | | | |
| 4 Titanen | ● | | ● | ● | | ● | ● | | ● |
| 5 Tidsstopp | ● | | | | | ● | | ● | |
| 6 Skyggehæren | ● | | | | | ● | ● | | |
| 7 Tornado | ● | ● | ● | ● | ● | ● | | | |
| 8 Slottsbomben | ● | ● | ● | ● | | ● | | | ● |
| 9 Jedi-hansken | ● | | ● | ● | ● | ● | | | |
| 10 Bifrost | ● | | | ● | | ● | | | |

Svart hull bruker seks av de ni klossene. Lager vi den først, er det meste av grunnlaget for 3, 7 og 9 på plass.

### Eksempel på oppskrift

Formatet er et utkast og kan endre seg når vi bygger den første modden.

```json
{
  "id": "svart_hull",
  "navn": "Svart hull-granat",
  "seed": 48213,
  "gjenstand": { "type": "kastbar", "nedkjøling_sek": 8 },
  "flyt": [
    { "når": "treffer", "gjør": "kraftfelt", "retning": "inn", "radius": 12, "varighet_sek": 6 },
    { "når": "treffer", "gjør": "riv_løs_blokker", "maks": 400, "bane": "spiral" },
    { "når": "ferdig", "gjør": "slyng_ut", "styrke": 2.0 },
    { "når": "ferdig", "gjør": "show", "effekt": "kjempeeksplosjon" }
  ]
}
```

Seed-tallet styrer variasjonen, for eksempel farger, størrelse og slottets form. Samme tall gir alltid samme resultat.

**Begrensning:** En idé som bare kombinerer klosser vi har, trenger kun en ny oppskrift. En idé som krever noe helt nytt, trenger også en ny kloss med ny kode. Klossen kan deretter gjenbrukes.

## Skillen: `minecraft-mod`

Plassering: `.claude/skills/minecraft-mod/`

**Brukes når** noen skriver for eksempel «lag en mod der kyrne tar hevn» eller «bygg nr. 7 fra planen».

**Skillen skal lede Claude gjennom disse stegene:**

1. Gjør ideen om til én setning: hva gjør spilleren, og hva er wow-øyeblikket?
2. Velg byggeklosser. Lag en ny kloss bare når ingen av dem passer.
3. Kopier malen, og skriv oppskriften i `mods/<navn>/oppskrift.json`.
4. Bygg mod-filen.
5. Test automatisk i spillet, og se på skjermbilder av effekten.
6. Legg ferdig fil i `dist/` sammen med en kort bruksanvisning på norsk.

**Prinsipp:** Alt som kan gjenbrukes, ligger i skillen eller i `core/`. I mappen til en mod ligger bare det som er unikt for den.

**Innhold:**

| Del | Innhold |
|---|---|
| `SKILL.md` | Stegene over, faste regler og sjekkliste. Holdes kort, og peker videre til resten |
| `referanser/byggeklosser.md` | Alle klossene, med innstillinger og eksempler |
| `referanser/oppskrift-format.md` | Alle feltene i oppskriften |
| `referanser/premium-effekter.md` | Oppskrifter på varsel, høydepunkt, avslutning, lyd og skjermristing |
| `referanser/ytelse.md` | Tak, måling og raske løsninger |
| `referanser/testing.md` | Hvordan tester skrives og kjøres, med skjermbilder |
| `referanser/feilsøking.md` | Feil vi har møtt, og hvordan de ble løst |
| `mal/` | En komplett startmod med oppskrift, kode og tester, klar til å kopieres |
| `skript/` | Ny mod, test én mod, test alle sammen, lever ferdig fil |

**Regler for gjenbruk**

- Løser vi noe i én mod som en annen kan ha nytte av, flyttes det til `core/` eller skillen.
- Det samme steget skal ikke forklares på nytt for hver mod. Kan det gjøres av et skript, lager vi skriptet.
- Etter hver mod oppdateres skillen med det vi lærte.
- Skillen er god nok når en ny agent kan lage en mod fra én setning, uten annen hjelp.

## Mappestruktur

```text
game-addon/
├── plan.md
├── .claude/skills/minecraft-mod/   skillen
├── core/                           byggeklossene (felles kode)
├── mods/<navn>/                    oppskrift, egen kode og tester for én mod
├── dist/                           ferdige filer til spillet
└── .tools/                         Java 25 (allerede lastet ned)
```

## Rekkefølge

Hver fase skal være ferdig og testet før neste starter.

### Fase 0: Grunnmur og skill

- [x] Sett opp prosjektet for riktig Minecraft-versjon
- [x] Lag første versjon av skillen og oppskriftsformatet
- [x] Få en tom mod til å bygge og starte i spillet

**Ferdig når** skillen kan lage en enkel testmod fra en oppskrift.

### Fase 1: Svart hull-granat (nr. 1)

- [x] Lag de seks første klossene
- [x] Bygg og test modden
- [ ] Prøv den i et vanlig spill, og noter hva som er kult og kjedelig
- [ ] Oppdater skillen med det vi lærte

**Ferdig når** den er prøvd i et vanlig spill.

### Fase 2: Meteorstaven (nr. 3)

Dette er prøven på om skillen fungerer. Meteoren skal bruke klossene fra fase 1 og trenge lite ny kode. Hvis den likevel krever mye, forbedrer vi klossene før vi går videre.

### Fase 3 til 5: Resten

| Fase | Mods | Hva som er nytt |
|---|---|---|
| **3: Raske gevinster** | 10 Bifrost, 2 Tors hammer, 7 Tornado, 9 Jedi-hansken | Bro som løser seg opp, kast som kommer tilbake, ri på tornado, sikte og løfte |
| **4: Nye systemer** | 8 Slottsbomben, 5 Tidsstopp, 6 Skyggehæren | Formgenerator, Tid og Vesener |
| **5: Finalen** | 4 Titanen våkner | Kombinerer Vesener, Formgenerator og Flygende blokker. Vanskeligst, derfor sist. |

Rekkefølgen kan byttes om i fase 3 og 4.

## Når er en mod ferdig?

- [ ] Wow-øyeblikket kommer innen ti sekunder etter at gjenstanden er brukt
- [ ] Den bygger uten feil, og de automatiske testene er grønne
- [ ] Skjermbilder fra spillet viser at effekten ser bra ut
- [ ] Spillet hakker ikke merkbart når effekten er på sitt største
- [ ] Den fungerer sammen med de andre modsene
- [ ] Det finnes en kort bruksanvisning på norsk

## Premium og hyperrask

Begge deler er krav. Når de kolliderer, gjør vi effekten smartere før vi gjør den mindre.

**Premium betyr at hver mod har**

- **En oppbygning:** et varsel, et høydepunkt og en avslutning. Ingenting bare dukker opp eller forsvinner.
- **Myke bevegelser:** blokker og vesener akselererer og bremser, og hakker ikke fra punkt til punkt.
- **Lyd i flere lag:** egen lyd for start, underveis og høydepunkt.
- **Tyngde:** skjermristing, lys og trykkbølge som passer til størrelsen på effekten.
- **Eget utseende:** eget bilde av gjenstanden og en fast fargepalett per mod.
- **Gode detaljer:** tydelig nedkjøling, riktig navn på norsk og engelsk, og ingen rester igjen i verdenen etterpå.
- **Skånsom modus:** skjermristing og blink kan dempes.

**Hyperrask betyr at**

- spillet bare regner ut det som trengs, og rydder opp straks effekten er over
- hver effekt har et fast tak på blokker, partikler og vesener
- store terrengendringer fordeles over flere steg i stedet for å skje på én gang
- en mod som ikke er i bruk, koster så godt som ingenting
- tidsbruken måles i testene, også når flere effekter kjører samtidig

## Kvalitet: testing og god praksis

Kravene gjelder alle mods og alle agenter, og blir en del av skillen.

**Testing underveis**

- Hver byggekloss får egne tester før en mod tar den i bruk.
- Hver mod får tester for det den skal gjøre, og for det den ikke skal gjøre, som å ødelegge kister.
- Testene kjøres etter hver endring som betyr noe, ikke bare til slutt.
- Når vi finner en feil, skriver vi først en test som viser feilen. Så retter vi den.
- Effektene kontrolleres med skjermbilder fra spillet.
- Tidsbruken måles mens effekten er på sitt største. Grensen settes i fase 1, når vi har ekte målinger.
- Til slutt testes alle ti modsene sammen.

**God praksis**

- Felles kode ligger ett sted, i `core/`. Mods kopierer den ikke.
- Når de andre agentene starter, er `core/` låst. Mangler det noe, meldes det fra, og endringen gjøres ett sted.
- Hver agent endrer bare filer i mappen til sin egen mod.
- Koden er enkel og lesbar, uten funksjoner vi ikke trenger.
- En annen agent enn den som skrev koden, ser gjennom den før modden er ferdig.
- En mod er ikke ferdig før testene faktisk er kjørt og grønne. Det som ikke er testet, skal stå skrevet.

## Trygghet i spillet

Flere av modsene ødelegger terreng. Disse reglene bygges inn i Terreng-klossen:

- Kister og andre blokker med innhold blir aldri revet løs.
- Bunnfjell (bedrock) blir aldri fjernet.
- Hver effekt har et tak på hvor mange blokker den kan flytte.
- Siste ødeleggelse kan angres med en kommando.

Nye mods prøves alltid i en egen testverden først.

## Teknisk grunnlag

| Del | Valg |
|---|---|
| Spill | Minecraft Java Edition 26.4.1 |
| Mod-laster | Fabric Loader 0.20.1 |
| Fellesbibliotek | Fabric API 0.170.1+26.4.1 |
| Bygging | Gradle 9.9.4, Fabric Loom 1.20.2 og Java 25 |
| Testing | Fabrics automatiske tester, både uten skjerm og i spillvinduet med skjermbilder |

Hver mod blir én `.jar`-fil med byggeklossene inkludert, slik at man fritt kan velge hvilke man vil ha.

### Slik installeres modsene

Enklest er å kjøre `installer.ps1`, se [README.md](README.md). Manuelt gjøres det slik:

1. Installer Fabric for riktig Minecraft-versjon (én gang).
2. Legg Fabric API i `mods`-mappen (én gang).
3. Legg mod-filen fra `dist/` i samme mappe.
4. Velg Fabric-profilen i Minecraft-launcheren og start spillet.

## Risikoer

| Risiko | Hva vi gjør |
|---|---|
| Mods virker bare med versjonen de er laget for | Versjonsnumrene samles i én fil (`gradle.properties`) |
| Mange flygende blokker kan gjøre spillet tregt | Tak på antall blokker, og test av ytelsen i fase 1 |
| Rød himmel og skjermristing krever kode på skjermsiden av spillet | Prøve dette tidlig, med partikler og lyd som reserve |
| Tidsstopp må spare opp skade på monstre som er frosset | Lage en liten prøve før vi bygger hele modden |
| Titanen kan bli for stor å lage på én gang | Først en kjempe som reiser seg og går, deretter kamp |

## Avklart 26. desember 2026

- **Minecraft-versjon:** nyeste, 26.4.1.
- **Mod-laster:** Fabric.
- **Brukervilkår (EULA):** godtatt for testing. Minecraft trenger ikke være installert, for byggeverktøyet henter testfilene selv.

## Idébank til senere

Fra den første runden med forslag:

- **Gjenferdet ditt:** møt et opptak av deg selv fra dagen før
- **Tidsspolen:** spol området 30 sekunder tilbake
- **Sjefen som studerer deg:** et monster som lærer kampstilen din
- **Verden husker:** naturen reagerer på hvordan du behandler den
- **Det levende huset:** mat huset med blokker, så bygger det nye rom
- **Bevegelsesmagi:** kast trylleformler med hopp og dukk
- **Lærlingen:** et kjæledyr som lærer av å se på deg
- **Drømmeverdenen:** drømmer laget av det du gjorde den dagen
- **Landsbydetektiven:** løs en ny sak i landsbyen hver gang
- **Levende blokker:** blokker som sprer seg etter regler du bestemmer

## Etter de seks første modsene

- [x] **Meny i spillet.** Tasten M åpner en skjerm med alle installerte mods: bilde, navn, forklaring, crafting, knapp for å hente gjenstanden (i Creative eller som operatør), angring, og innstillinger for risting og glimt. Ligger i kjernen, så nye mods dukker opp av seg selv.
- [x] **Engelsk overalt.** Alt spilleren ser, er på engelsk uansett språk i spillet. README, installereren, oppskriftsformatet og malen følger etter. Interne navn, kode og denne planen er fortsatt på norsk.
- [x] **Modpakke.** `modpakke.sh` lager `dist/Epic-Mods-<versjon>.mrpack` med modsene, Fabric, Fabric API, Sodium og Lithium. Effektene er prøvd sammen med Sodium og Lithium.
- [ ] Prøv installasjonen og modsene i et vanlig spill, også med flere spillere.
