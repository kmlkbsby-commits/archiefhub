# ArchiefHub (Android)

**Slogan:** *De wereld verandert, de archieven veranderen mee.*  
**Belofte:** Nieuws, kennis, activiteiten, archiefbronnen en contact met vakgenoten samen op één rustige en betrouwbare plek.

---

## 1. Productoverzicht & Architectuur

ArchiefHub is een hoogwaardige Android-applicatie voor archivarissen, informatiebeheerders, erfgoedonderzoekers en vakgenoten. Nederland is het primaire startland, met configureerbare ondersteuning voor internationale expansie (België, Duitsland, UK, Internationaal).

### Belangrijkste Functies (MVP)
1. **Voorpagina (Home):**
   - Redactionele "Selectie van de dag" (maximaal 3 Nederlandse en 3 internationale artikelen, gecontroleerd door een redacteur met expliciete bron- en rechtenverantwoording).
   - "Thema van de dag" (uitgebreid dossier zoals AI & Archieven, Digitaal Bewaren, OAIS).
   - Directe zoektoegang en offline statusbanner.
2. **Ontdekken & Zoeken (Discovery):**
   - Meervoudige tabbladen: Vaknieuws, Themadossiers en Archiefbronnen.
   - Catalogusconnector voor archiefinstellingen (Nationaal Archief, Open Archieven, Europeana) met verplichte **Persistent Identifier (PID)** vermelding en rechtenstatus (CC0, Public Domain Mark, etc.).
   - Zoek- en categoriefilters (Wetgeving, AI & HTR, Digitaal Bewaren, Linked Data).
3. **Vakagenda & Bijeenkomsten:**
   - Lijst- en maandweergave voor seminars, congressen, masterclasses en webinars.
   - Filterbaar op evenementtype.
   - **Zero-permission kalenderintegratie**: Voegt activiteiten toe aan de apparaatagenda via de native `Intent.ACTION_INSERT` API.
4. **Gemedereerd Vakforum (Community):**
   - Landelijke (Nederland) en internationale kanalen.
   - Verplichte acceptatie van de **ArchiefHub Gedragscode** vóór het plaatsen van inhoud.
   - Ingebouwde Google Play-compliant moderatietools: **"Rapporteer bericht"** (met redenkeuze) en **"Blokkeer auteur"** (verbergt content van geblokkeerde gebruikers direct).
5. **Archief-Assistent (AI Assistant):**
   - Vraagbaak voor archiefwetenschap, het OAIS-referentiemodel (ISO 14721), ISAD(G) / Records in Contexts (RiC), HTR-technologieën (Transkribus, Loghi) en de Archiefwet/Woo.
   - Dwingt bij ieder antwoord **klikbare citaties** af naar officiële normen en beleidsdocumenten.
   - Duidelijke onzekerheidswaarschuwing: geen hallucinatie van verzonnen bronnen of wetten.
   - Mogelijkheid om feedback te geven (nuttig / onjuist) en gesprekshistorie direct te wissen.
6. **Profiel, Offline Leeslijst & Privacy (AVG):**
   - **Room Database Leeslijst**: Bewaarde artikelen, dossiers en activiteiten blijven 100% offline leesbaar zonder internetverbinding.
   - Optionele Google Sign-In (gastmodus werkt volledig zonder account).
   - AVG/GDPR tools: **Gegevensexport** en **Account- & dataverwijdering**.
   - Keuze voor land, taal (Nederlands / English), thema (Systeem / Licht / Donker) en **rustige uren**.

---

## 2. Technische Stack

- **Taal:** 100% Kotlin
- **UI Toolkit:** Jetpack Compose met Material Design 3 (M3)
- **Architectuur:** Clean Architecture & MVVM (UI → ViewModel → Repository → Data Sources)
- **Lokale Database:** Room (`SavedItemDao`, `ModerationDao`, `ArchiefDatabase`)
- **Instellingen & Voorkeuren:** Jetpack DataStore Preferences
- **Asynchroon:** Kotlin Coroutines & StateFlow
- **Semantiek & Testbaarheid:** Uitgebreide `testTag` declaraties en TalkBack-toegankelijkheid

---

## 3. Demo- versus Productieomgeving

| Component | Huidige MVP Demo-implementatie | Productiekoppeling |
|---|---|---|
| **Vaknieuws & Agenda** | Gecontroleerde redactionele feeds met actuele data uit KVAN, Nationaal Archief, DPC en Europeana | RSS/Atom feeds & headless CMS (bijv. Strapi / Directus) met redactionele workflow (concept → controle → publicatie) |
| **Catalogusaansluitingen** | Determinische archiefrecords met echte URL's en CC-licenties | OAI-PMH harvest endpoints, Europeana REST API v2 en Open Archieven API |
| **AI Archief-Assistent** | Grounded archival repository met citaties conform ISO 14721 & Archiefwet | Beveiligde server-side gateway naar Gemini API via backend proxy (geen API-sleutels in de client) |
| **Authenticatie** | Geïsoleerde auth abstraction (gastmodus standaard; demo Google Sign-In) | Android Credential Manager met backend OAuth2 tokens |
| **Moderatie** | Lokale meld- en blokkeerdatabase via Room | Server-side moderatiewachtrij en moderator dashboard |

---

## 4. Privacy, AVG & Google Play Beleid

- **Dataminimalisatie:** Er worden geen analytische advertentietrackers of cookies meegeleverd. Gastgebruik vereist geen e-mailadres of persoonsgegevens.
- **Geen Scraping:** Volledige auteursrechtelijk beschermde teksten worden niet gekopieerd. Berichten tonen enkel korte redactionele samenvattingen met directe doorverwijzing naar de bronhouder.
- **Pre-Launch Checklist:**
  - [x] Ingebouwde meld- en blokkeerfuncties conform Play Store UGC-beleid.
  - [x] AI-disclaimer en citatieverantwoording conform Play Store AI-beleid.
  - [x] AVG artikel 17 (recht op vergetelheid / data wissen) en artikel 20 (gegevensoverdraagbaarheid) geïmplementeerd.
  - [x] Touch targets minimaal 48dp en contrastverhouding geoptimaliseerd.

---

## 5. Build en Test Instructies

```bash
# Compilatie controleren
compile_applet

# Unit tests uitvoeren
gradle :app:testDebugUnitTest
```
