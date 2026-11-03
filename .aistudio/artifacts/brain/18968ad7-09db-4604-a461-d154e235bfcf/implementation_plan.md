# ArchiefHub Production-Ready Audit & Refactoring Plan

A comprehensive architectural audit, refactoring, and production-hardening roadmap for **ArchiefHub**, bringing every screen, data pipeline, AI assistant/summarizer flow, and security boundary to gold master production readiness.

## User Review & Critical Decisions

> [!IMPORTANT]
> The following architectural parameters have been established based on your clarifications:
> - **Audit Scope**: Comprehensive full-code audit covering all screens, data integrity, edge cases, and runtime performance.
> - **AI Summarizer & Assistant Fallback**: Hybrid resilience architecture combining live generative models with instant, structured, deterministic archival fallback responses to guarantee 100% uptime even offline or during API degradation.
> - **Forum Security Policy**: Gated participation requiring Google Sign-In and code-of-conduct acceptance before creating topics or replies, while allowing guest read access.

---

## 1. Overview & Core Concept

**ArchiefHub** is a premier mobile platform for Dutch and international archivists, records managers, and cultural heritage curators. The goal of this audit is to elevate the codebase from prototype to an enterprise-grade, resilient Android application ready for Google Play distribution and daily institutional use.

### Key Value Delivered
1. **Flawless Information Hierarchy**: Clear categorization across Archival News, Thematic Dossiers, Federated Source Catalogs, Vacancies, Calendar Events, and Community Forums.
2. **Deterministic Resiliency**: Zero unhandled exceptions or empty blank screens. Robust skeleton loaders, shimmer states, and offline persistence via local Room database caching.
3. **Rigorous Ethical & AVG (GDPR) Compliance**: Strict moderation queues, verified archival professional metadata, provenance disclaimers, and transparent AI sourcing.

---

## 2. User Experience & Visual Design

### Visual Identity & Theme
- **Color Tokens**:
  - Dominant: `ArchiveNavy` (`#1A2E3B`) for stable institutional identity.
  - Accent: `HeritageGold` (`#C49A45`) and `HeritageGoldDark` (`#997328`) for badges and verified indicators.
  - Surfaces: M3 dynamic palette supporting full light and dark themes with elevation tonal separation.
- **Typography**: M3 typography hierarchy combining classical serif headlines (`FontFamily.Serif`) for editorial depth with clear, high-legibility sans-serif body text with generous 1.5em line heights.
- **Edge-to-Edge & Responsive**: Fully edge-to-edge with `enableEdgeToEdge()`, handling top status bars and bottom navigation bars via `WindowInsets.navigationBarsPadding()` and `WindowInsets.safeDrawing`.

### Key User Flows & Touchpoints
1. **News & Scientific Articles**:
   - Filter chips for category selection (`Wetgeving & Beleid`, `AI & OCR/HTR`, `Digitaal Bewaren`, `Metadata & Linked Data`, `Duurzaamheid`).
   - Rich article viewer with read times, verified dates, and an integrated **AI Content Summarizer** providing structured key takeaways and ISO/OAIS standard citations.
2. **Events & Seminars**:
   - Month-by-month navigation with collapsible calendar grid (`Maandoverzicht` / `Inklappen`).
   - Filter by format (`Congres`, `Seminar`, `Webinar`, `Cursus`, `Bijeenkomst`).
   - One-tap Android system calendar integration (`CalendarContract.Events.CONTENT_URI`).
3. **Community Forum**:
   - Channel switcher: Netherlands (`KVAN & KIA`), International (`ICA`), and Standards (`Digitaal Bewaren & Standaarden`).
   - Posting gated by Google Sign-In and code-of-conduct acceptance dialogs.
   - Reporting, blocking, and administrative moderation actions with immediate optimistic UI updates.
4. **AI Archival Assistant**:
   - Streamlined conversational interface with suggested queries, authoritative citations, copy/clear tools, and instant fallback guarantees.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Hybrid AI & Assistant Pipeline**
  - *Chosen Approach*: Implement a dual-layer assistant/summarizer: Attempt cloud Gemini API via Firebase AI Logic where network and credentials permit; on network failure, timeout, or missing key, immediately serve validated, domain-accurate archival responses with standard citations (OAIS ISO 14721, Archiefwet, Transkribus/Loghi, RiC).
  - *Why*: Eliminates user frustration caused by loading spinners or network timeouts during field research.
- **Decision 2: Strict Access Control for Community Authorship**
  - *Chosen Approach*: Guests can browse all forum discussions freely. Creating a topic or posting a reply opens the Google Authentication dialog and requires explicit consent to the ArchiefHub Code of Conduct.
  - *Why*: Prevents spam and compliance violations (AVG/GDPR) while keeping the knowledge base open to all researchers.
- **Decision 3: Universal Keyboard & Accessibility Navigation**
  - *Chosen Approach*: Uniform application of `searchKeyboardNavigation` and `adaptiveScroll` across every search bar and LazyColumn.
  - *Why*: Solves cursor entrapment on hardware/emulator keyboards and meets strict accessibility guidelines.

---

## 4. Technical Architecture & Data Strategy

### System Architecture Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                       ArchiefHub UI                         │
│  ┌───────────────┬───────────────┬───────────────────────┐  │
│  │  Voorpagina   │   Ontdekken   │    Vakagenda          │  │
│  │  (Editorial)  │  (4 Tabs+PID) │    (Calendar/Sync)    │  │
│  ├───────────────┼───────────────┼───────────────────────┤  │
│  │  Vakforum     │  AI Assistent │    Profiel & Beheer   │  │
│  │  (Auth Gated) │  (Hybrid AI)  │    (AVG/Moderatie)    │  │
│  └───────────────┴───────────────┴───────────────────────┘  │
└──────────────────────────────┬──────────────────────────────┘
                               │ StateFlow / Coroutines
┌──────────────────────────────▼──────────────────────────────┐
│                    ArchiefViewModel                         │
│   • UI State & Filter Orchestration                         │
│   • Search & Pagination Management                          │
│   • Offline Save / Bookmark Tracking                        │
│   • Admin & Moderation Logic                                │
└──────────────────────────────┬──────────────────────────────┘
                               │
┌──────────────────────────────▼──────────────────────────────┐
│                   ArchiefRepository                         │
│  ┌───────────────────────────────┬───────────────────────┐  │
│  │  Room Database (SQLite Caching)│  Firebase AI Logic    │  │
│  │  • Saved Items (Offline)      │  • Hybrid Fallback    │  │
│  │  • Content Reports & Blocks   │  • Structured Outputs │  │
│  ├───────────────────────────────┴───────────────────────┤  │
│  │  Archival Domain Services (Curated Knowledge Layer)   │  │
│  │  • Dutch Institutions & RHC Directory                 │  │
│  │  • Vacancies & Internships Board                      │  │
│  │  • Federated PID Resolvers & Grounding Citations      │  │
│  └───────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### Refactoring & Audit Execution Steps
1. **Audit Step 1 - Data Layer & Model Integrity (`com.example.data.*`)**:
   - Verify all models (`NewsItem`, `DossierItem`, `EventItem`, `ArchiveRecord`, `VacancyItem`, `ArchivalUser`) for complete null safety and default fallbacks.
   - Verify Room database entities, type converters, and migration safety.
2. **Audit Step 2 - ViewModel & Business Logic (`ArchiefViewModel.kt`)**:
   - Ensure all coroutine jobs are safely bound to `viewModelScope`.
   - Prevent any memory leaks from uncollected flows or dangling listeners.
   - Implement the hybrid fallback engine for AI summarization and assistant chats.
3. **Audit Step 3 - Screen & Component Refactoring (`com.example.ui.*`)**:
   - **`HomeScreen.kt`**: Verify editorial layouts, dynamic badge colors, and search intent routing.
   - **`DiscoveryScreen.kt`**: Polish the 4 scrollable tabs (`Vaknieuws`, `Themadossiers`, `Archiefbronnen`, `Vacatures`), verify PID external links, and check Erfgoedgids banner integration.
   - **`AgendaScreen.kt`**: Verify timeline strips, `Maandoverzicht` expand/collapse mechanics, and calendar insert intents.
   - **`CommunityScreen.kt`**: Verify Google Sign-In gating, rules acceptance, like/bookmark toggles, and detail replies modal.
   - **`AssistantScreen.kt`**: Polish bubble rendering, suggestion chip triggers, and citation linking.
   - **`ProfileScreen.kt` & `AdminComponents.kt`**: Ensure clean AVG data export, quiet hours switch, and administrative user/reports queue resolution.
4. **Audit Step 4 - Verification & Automated Tests**:
   - Run compilation check via `compile_applet`.
   - Execute test suite (`gradle :app:testDebugUnitTest`) to verify all domain invariants pass with zero warnings.
