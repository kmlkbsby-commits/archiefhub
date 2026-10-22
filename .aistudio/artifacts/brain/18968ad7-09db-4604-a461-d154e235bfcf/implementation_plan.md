# Implementatieplan: Muisklik-en-Sleep Scrollen in de Gehele Applicatie

## 1. Probleemanalyse & Hoofdoorzaak (Root Cause)
De gebruiker heeft aangegeven dat pagina\'s niet omhoog of omlaag bewogen kunnen worden door op het scherm te klikken en met de muis te slepen (*"Ekrana tiklayip fare ile yukari-asagi surukleyerek"*).

**Technische Oorzaak in Jetpack Compose:**
In Android Jetpack Compose Foundation (`Scrollable.kt` en `LazyColumn`) is de standaard `canDrag`-filter geconfigureerd om uitsluitend `PointerType.Touch` en `PointerType.Stylus` toe te staan:
```kotlin
fun defaultCanDrag(pointerType: PointerType): Boolean =
    pointerType == PointerType.Touch || pointerType == PointerType.Stylus
```
Omdat de AI Studio streaming emulator in een desktop-webbrowser draait, stuurt de muisinteractie `PointerType.Mouse`-gebeurtenissen. Compose negeert muis-slepen standaard voor `LazyColumn` en `verticalScroll` (Compose verwacht op desktop uitsluitend een muiswiel of een fysieke scrollbalk). Hierdoor blijft het scherm stilstaand wanneer een gebruiker met de muis klikt en sleept.

---

## 2. Voorgestelde Oplossing

### A. Universele `mouseDragScroll` Modifier
We creëren een herbruikbare, performante Compose-modifier in `com/example/ui/components/CommonComponents.kt`:
```kotlin
fun Modifier.mouseDragScroll(
    scrollableState: ScrollableState,
    coroutineScope: CoroutineScope
): Modifier
```
**Werking:**
1. Luistert naar pointer-gebeurtenissen in `PointerEventPass.Initial` (vóórdat kind-componenten zoals `clickable` op nieuwskaarten de gebeurtenis consumeren).
2. Houdt de initiële klikpositie en de verticale verplaatsing bij.
3. Als de beweging kleiner is dan de systeem `touchSlop`, blijft `clickable` behouden zodat klikken op artikelen, knoppen en menu\'s normaal werkt.
4. Zodra de verticale beweging de `touchSlop` overschrijdt, markeert het systeem dit als een actieve sleepbeweging (`isDragging`), consumeert het de pointer-verplaatsing (zodat de kaart niet per ongeluk wordt geopend) en scrolt het de `ScrollableState` (`LazyListState` of `ScrollState`) direct met `scrollBy(-dragDelta)`.

### B. Toepassing op Alle Hoofdschermen
We koppelen `mouseDragScroll` aan de scroll states van alle primaire weergaven:
1. **Voorpagina (`HomeScreen.kt`)**:
   - `lazyListState = rememberLazyListState()`
   - `LazyColumn(state = lazyListState, modifier = Modifier.fillMaxSize().mouseDragScroll(lazyListState, coroutineScope))`
2. **Agenda (`AgendaScreen.kt`)**:
   - `lazyListState = rememberLazyListState()`
   - `LazyColumn(state = lazyListState, modifier = Modifier.fillMaxSize().mouseDragScroll(lazyListState, coroutineScope))`
3. **Ontdekken (`DiscoveryScreen.kt`)**:
   - Gekoppeld aan de `LazyColumn`s van alle 3 tabbladen: *Vaknieuws*, *Themadossiers*, en *Archiefbronnen*.
4. **Vakforum / Community (`CommunityScreen.kt`)**:
   - Gekoppeld aan de onderwerpenlijst (`activeChannelTopics`) en het gespreksdetail.
5. **Profiel & Instellingen (`ProfileScreen.kt`)**:
   - Gekoppeld aan de hoofdlijst met instellingen, account en leeslijst.
6. **Archief-Assistent (`AssistantScreen.kt`)**:
   - Gekoppeld aan de chatberichtenlijst.

### C. Toepassing op Modale Vensters (`DetailModals.kt` & Dialogen)
- `NewsDetailDialog` en `DossierDetailDialog`: koppelen van `mouseDragScroll(scrollState, coroutineScope)` aan de scrollbare `Column`.
- `EventProgramModal` en `TopicDetailModal`: koppelen aan de interne scroll containers.

---

## 3. Verificatie & Kwaliteitscontrole
1. **Verificatie van interacties**:
   - Controleren dat klikken op een kaart (`CleanNewsCard`, agenda-item, thema van de dag) de detailweergave opent zonder vertraging.
   - Controleren dat klikken én slepen met de muis de pagina direct en vloeiend omhoog en omlaag scrolt.
2. **Compilatiecontrole**:
   - Uitvoeren van `compile_applet` om een foutloze build te garanderen.
3. **Geautomatiseerde tests**:
   - Uitvoeren van `gradle :app:testDebugUnitTest` om te verzekeren dat alle 33 tests slagen.
