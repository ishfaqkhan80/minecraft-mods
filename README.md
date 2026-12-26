# ⚡ Kule Minecraft-mods

**Ti mods som får verden til å eksplodere, fryse, fly og reise seg.**
For Minecraft Java Edition 26.4.1 med Fabric.

| | Mod | Hva den gjør |
|:-:|---|---|
| 🕳️ | **Svart hull-granat** | Sluker trær, kuer og bakke, og spytter alt ut i en eksplosjon |
| 🔨 | **Tors hammer** | Lynet hopper fra fiende til fiende før hammeren flyr tilbake |
| ☄️ | **Meteorstaven** | Himmelen blir rød, og en meteor slår ned med diamanter i krateret |
| 🗿 | **Titanen våkner** *(kommer senere)* | En åsside reiser seg som en kjempe |
| ⏱️ | **Tidsstopp** *(kommer senere)* | Alt fryser unntatt deg |
| 👥 | **Skyggehæren** *(kommer senere)* | Beseirede monstre reiser seg og kjemper for deg |
| 🌪️ | **Tornado på flaske** | Slipp den løs, og ri på den |
| 🏰 | **Slottsbomben** | Et slott flyr sammen blokk for blokk |
| 🖐️ | **Jedi-hansken** *(kommer senere)* | Løft og kast ting med tankekraft |
| 🌈 | **Bifrost** | Skyt ut en regnbuebro og løp over den |

> **Status:** Seks mods er klare og ligger i mappen `dist/`. De fire merket *(kommer senere)* er ikke laget ennå.

## 🚀 Installer

**Du trenger:** Windows og Minecraft Java Edition, startet minst én gang.

1. Lukk Minecraft og Minecraft-launcheren.
2. Last ned dette repoet: `git clone`, eller **Code → Download ZIP** og pakk ut.
3. Åpne PowerShell i mappen og kjør:

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\installer.ps1
   ```

4. Åpne launcheren, velg profilen **fabric-loader-26.4.1** og trykk **Play**.

Skriptet installerer Fabric, Fabric API og alle modsene i `dist/`. Det kan kjøres flere ganger. Verdenene dine blir ikke rørt, og gamle versjoner av modsene flyttes til `mods-gammelt` i stedet for å slettes.

**Prøv modsene i en ny verden først.** Flere av dem ødelegger terrenget med vilje. Skriv `/kulemods angre` i chatten for å sette tilbake den siste ødeleggelsen. Den husker de 20 siste, til du lukker verdenen.

## 🔄 Oppdater

Lukk Minecraft, hent siste versjon med `git pull` (eller last ned ZIP på nytt), og kjør skriptet igjen.

## 🤖 For Claude Code

Når noen ber deg installere modsene:

1. Sjekk at `dist/` inneholder minst én `.jar`. Hvis ikke, si at ingen mods er klare ennå, og stopp.
2. Be brukeren lukke Minecraft og launcheren. Ikke avslutt programmene selv, for da kan ulagret spill gå tapt.
3. Kjør `installer.ps1` fra rotmappen, med kommandoen over. Ligger Minecraft et annet sted enn `%APPDATA%\.minecraft`, legg til `-MinecraftMappe "<mappe>"`.
4. Suksess er avslutningskode `0` og en linje som begynner med `FERDIG:`. Ved feil forklarer linjen som begynner med `FEIL:` hva som må gjøres.
5. Kontroller at `mods`-mappen i Minecraft inneholder filene fra `dist/` og én `fabric-api-*.jar`.
6. Fortell brukeren hvilken profil som skal velges, og hvilke mods som ble installert.

Ikke slett andre mods, verdener eller innstillinger. Skriptet lister opp andre mods det finner. Støtter de ikke riktig Minecraft-versjon, kan de hindre spillet i å starte. Spør brukeren før du flytter dem.

## 🛠️ Hvis noe ikke virker

| Problem | Løsning |
|---|---|
| «Fant ikke Minecraft Java Edition» | Start spillet én gang fra launcheren, lukk det og prøv igjen |
| «Minecraft eller launcheren ser ut til å være åpen» | Lukk begge. Andre Java-programmer kan også utløse meldingen, så lukk dem også |
| Fabric-profilen vises ikke | Start launcheren på nytt og se under **Installations**, med **Modded** slått på |
| Spillet stopper ved oppstart | Les feilmeldingen fra Fabric. Oftest er det en annen mod som ikke støtter versjonen |
| Finner ikke gjenstandene | Søk etter navnet i Creative-menyen |

Feillogger ligger i `%APPDATA%\.minecraft\logs\latest.log`.

## 👩‍💻 For utviklere

Planen og oppbygningen står i [plan.md](plan.md). Versjonsnumrene er samlet i [gradle.properties](gradle.properties).
