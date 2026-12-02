# PLAN — Bottom Nav, Offline Covers, Discover

Research-based implementation plan. Check boxes as tasks complete: `[ ]` pending, `[x]` done.
Order matters: A → D → B → C (Discover reuses the cover store from B and the shared card from D); E is a later post-v1.1 adjustment.

## Research findings (2026-05-13)

- Navigation = `Screen` sealed interface + `ScreenSaver` in `ui/QuickCookingApp.kt`; each screen
  owns its own `Scaffold`. Bottom bar must be passed into each top-level screen's Scaffold.
- Settings entry = Gear `IconButton` in `MainScreen.kt` top bar (lines 92–94) → moves to bottom bar.
- Covers: `Recipe.imageUrl` is remote-only; `AsyncImage` in `MainScreen` / `RecipeScreen`.
  Coil 3 disk cache is eviction-prone → **not** sufficient for the "no network after save" guarantee.
- `AppDatabase.kt`: `version = 2`, `exportSchema = false`, **no migration code anywhere** and no
  `app/schemas/*.json` → AutoMigration is impossible; schema bump needs a manual `Migration`.
  (ARCHITECTURE.md's "AutoMigration(1 -> 2)" claim is stale — fix in task A5/docs.)
- Discover "save" can reuse `RecipeImporter.parse(html, url)` (`RoutingRecipeImporter` → JSON-LD).
- `Recipe.validate()` requires ≥1 ingredient → saving a discovery must fetch the full page,
  not just store title+image.
- ViewModel wiring = `QuickCookingViewModelFactory` `when` — add `DiscoverViewModel` there.
- All user-facing strings live in `res/values/strings.xml`.
- Home card (`MainScreen.RecipeCard`): cover = `160.dp` height × full cell width; title is
  single-line default; cuisine chips stack **vertically** (one per line, `padding(top = 4.dp)`).
  Discover cards must match → extract a shared card composable (section D).

## Decisions (flag in review if wrong)

- Bottom bar shows on Home / Discover / Settings only; Recipe details/edit stays full-screen.
- Settings top-bar **back arrow is removed** (tabs replace it); `BackHandler` still returns to Home.
- Bottom bar is **icons only** (contentDescription for a11y, no labels).
- Discover with no configured sources shows an empty-state message (sources plugged in later).
- Backup JSON does **not** include `localCoverPath` (device-specific); import re-downloads covers.
- Cover download failures are non-fatal: save proceeds with remote URL fallback.
- Cards are uniform across Home and Discover via one shared `ui/RecipeCoverCard.kt`:
  fixed cover (`fillMaxWidth().height(160.dp)`, `ContentScale.Crop` — identical in both
  2-column grids), title `maxLines = 2` + `TextOverflow.Ellipsis`, cuisine tags in a
  **single `Row`** (horizontal scroll) = 1 line max.

---

## A. Bottom NavBar (3 icons: Home, Discover, Settings)

- [x] A1. New `ui/BottomNavBar.kt`: `QuickCookingBottomBar(current: Screen, onSelect: (Screen) -> Unit)`
      using Material3 `NavigationBar` + 3 `NavigationBarItem`s, icons only.
      Octicons: `Home16`, `Globe16` (no `Compass16` in lib 1.0.0), `Gear16`.
      Content descriptions from `strings.xml` (`nav_home`, `nav_discover`, `settings`).
- [x] A2. `Screen.kt` (moved out of `QuickCookingApp.kt`): `Screen.Discover` added to sealed
      interface + `ScreenSaver` (`"discover"`); `BackHandler` unchanged (any tab → Home).
- [x] A3. `bottomBar` slot passed into `MainScreen` / `SettingsScreen` / `DiscoverScreen` Scaffolds;
      Gear `IconButton` removed from `MainScreen` top bar; Settings back arrow removed.
      Grid padding unchanged — Scaffold already insets content above the bottom bar.
- [x] A4. Placeholder `DiscoverScreen` (empty state: "No sources configured yet.") so the tab
      is navigable end-to-end. DiscoverViewModel + factory registration **deferred to C2**
      (no empty stub class — YAGNI).
- [x] A5. Update `ARCHITECTURE.md`: bottom-bar nav model, `Screen.Discover`,
      correct the stale AutoMigration claim (no migration code exists; exportSchema=false).
- [x] A6. Tests: `ScreenSaverTest` round-trip for all screens + unknown-value fallback.
      Strings verified via compile (`R.string.nav_*` references).
- [x] A7. Commit(s): nav shell, ARCHITECTURE docs, test — one per discrete change.

## D. Uniform card UI (Home + Discover) — run before B5 and C3

- [x] D1. Extract `ui/RecipeCoverCard.kt` from `MainScreen.RecipeCard`:
      cover `fillMaxWidth().height(160.dp)` + `ContentScale.Crop` on a `surfaceVariant`
      placeholder box when no image (keeps grid uniform); title
      `maxLines = 2, overflow = TextOverflow.Ellipsis`; cuisine tags as one `Row`
      with `horizontalScroll(rememberScrollState())` (1 line, chip colors from
      `cuisineColor` unchanged). Params: `recipe`, `onClick`, `onLongClick`
      (menu stays in `MainScreen` — card only exposes gestures/callbacks).
- [x] D2. Migrate `MainScreen` grid to `RecipeCoverCard` (long-press menu, share,
      delete behavior preserved; visual parity except the new title/tags rules).
- [x] D3. Automated part done: `make test-fast` green. Visual uniformity check
      folded into the Definition-of-done manual smoke (needs a device).
- [x] D4. Docs: ARCHITECTURE.md UI conventions (shared card) + commit(s).

## B. Offline cover images (no network after save)

- [x] B1. New `data/image/CoverImageStore.kt`:
      `interface CoverImageStore { suspend fun save(url: String): String?; fun delete(path: String?) }`
      (+ `clear()` for import orphan cleanup). Impl `FileCoverImageStore(filesDir/covers/, downloader)` —
      SHA-1(url) filename, 10s timeout, 10MB cap `HttpURLConnection`, `Dispatchers.IO`,
      best-effort `null` on failure. Downloader injectable for tests. `FakeCoverImageStore` in main.
- [x] B2. Room: `localCoverPath: String? = null` on `RecipeEntity`, `Recipe` (domain),
      `RecipeMappers`. `AppDatabase` → `version = 3` with **manual** `MIGRATION_2_3`
      = `ALTER TABLE recipes ADD COLUMN localCoverPath TEXT` (supporting-API override; no fallback).
- [x] B3. `BackupSerializer` already excludes the field (explicit DTO mapping — verified, no change);
      `SettingsViewModel.importBackup` clears covers and re-downloads all restored recipes.
- [x] B4. `RecipeEditViewModel.save()`: downloads the cover before insert/update (inside `isSaving`),
      stores the path on the recipe, reuses an unchanged cover, deletes the stale file on
      URL change/removal, cleans up on failed save. Failure → remote fallback.
- [x] B5. `coverModel(localCoverPath, imageUrl)` (`ui/CoverModel.kt`, prefers an existing local
      file) used in `RecipeCoverCard` and `RecipeScreen`.
- [x] B6. `MainViewModel.delete` deletes the cover file after a successful repo delete.
- [x] B7. Tests: `FileCoverImageStoreTest` (7 cases, plain JVM), `Migration2To3Test` (Robolectric,
      JDK ≤ 21), `RecipeEditViewModelTest` (reuse/stale/failure cases), `MainViewModelTest`,
      `SettingsViewModelTest`, all updated — `make test-fast` green.
- [x] B8. Commit(s): store, schema, save-path, display, delete, import, migration test, docs.

## C. Discover screen (cards: cover + name + save)

- [x] C1. `data/discover/DiscoverSources.kt`:
      `interface DiscoverSource { val name: String; suspend fun fetch(): List<DiscoveredRecipe> }`
      `data class DiscoveredRecipe(title, imageUrl, sourceUrl)`. Merging of sources lives in
      `DiscoverViewModel.fetchAll()` (parallel `async`, no separate `CompositeDiscoverSource` —
      one owner for failure isolation). Registered in
      `QuickCookingApplication.discoverSources` with the **4 chosen sites** (first page only):
      Recipe Tin Eats, Serious Eats, Aaron and Claire, America's Test Kitchen —
      jsoup selectors verified against saved live HTML (`HtmlListingSource.parse`);
      adding another site = subclass + add to this list.
- [x] C2. `DiscoverViewModel` (registered in `QuickCookingViewModelFactory` — replaces the
      deferred A4 stub): state `(loading, items, error, saveError, savingUrls, savedSourceUrls,
      sourcesConfigured)`; `refresh()`; `save(discovered)` = fetch `sourceUrl` HTML (injected
      `fetchHtml`) → `importer.parse` → card-image fallback → `CoverImageStore.save` →
      `repository.insert`. Duplicate guard: `savedSourceUrls` derived from
      `repository.recipes()` flow (no extra DAO query — plan's `existsBySourceUrl` not needed).
- [x] C3. `DiscoverScreen`: 2-column `LazyVerticalGrid` (matches Home) using the shared
      `RecipeCoverCard` from D (uniform cover size, 2-line ellipsized name, 1-line tags)
      plus a save overlay (`Octicons.Bookmark16`, spinner while saving);
      states: loading spinner, empty ("No sources configured yet"), "No recipes found",
      error + retry. Save failure → `Snackbar` (`ImportException`/IO message).
      No bottom bar changes (from A3); no FAB on this tab.
- [x] C4. Strings: `discover_empty`, `discover_no_recipes`, `discover_save`, `discover_saved`,
      `discover_load_failed` + `retry` in `strings.xml` (top bar reuses `nav_discover` —
      no separate `discover_title`).
- [x] C5. Tests: `DiscoverViewModelTest` (7 cases: multi-source load, empty sources,
      all-fail error, partial-fail isolation, save+cover, save failure, duplicate save)
      + `DiscoverSourcesTest` (5 cases: 4 site fixtures, `fetch()` base-URI + dedupe) —
      replaces the planned `CompositeDiscoverSourceTest` (class doesn't exist, see C1).
      Both included in `make test-fast` (Makefile filter extended).
- [x] C6. Update `ARCHITECTURE.md` (directory layout, key types, control/data flow,
      entry points, testing notes).
- [x] C7. Commit(s) per change: `refactor(net)`, `feat(discover)` scrapers,
      `feat(discover)` UI/VM, `test:` Makefile filter.

## E. Post-v1.1 UI adjustments (shorter nav bar, FAB menu) — v1.2

- [x] E1. Bottom bar height: content 80dp → 64dp via
      `NavigationBar(modifier = Modifier.navigationBarsPadding().height(64.dp), windowInsets = WindowInsets(0.dp))`
      — insets stay outside the fixed height, so 3-button nav never clips.
- [x] E2. FAB → 2-option `DropdownMenu`: **Manual** (`Pencil16` → existing blank
      New Recipe screen) and **Import** (`Link16` → modal dialog).
- [x] E3. Import dialog: URL field (`KeyboardType.Uri`), confirm disabled while
      blank / already imported / running; `MainViewModel.importFromUrl` with sealed
      `ImportState` (Idle/Running/Failed/Done) = fetch → `RoutingRecipeImporter` →
      cover download → insert; error inline, dialog closes on success.
- [x] E4. Removed the editor's inline import: source-URL field + button,
      `importFromUrl`/`onSourceUrlChange`/`importing` state and its deps
      (`importer`, `fetchHtml`) from `RecipeEditViewModel`; dead strings
      `source_url_label` + `enter_url_to_import` dropped (source still shows in
      read-only details and round-trips on save).
- [x] E5. Tests: `MainViewModelTest` +3 (import success/failure/consume),
      `RecipeEditViewModelTest` updated (constructor, removed import test) —
      `make test-fast` green; `make build` release APK OK.
- [x] E6. Version 1.2 (code 3) + docs (ARCHITECTURE/README/PLAN) updated.

---

## F. Import sanitation + SVG icon swap — v1.3

Research (2026-05-30 — real fetch of recipetineats.com `kale-pesto-pasta`/
`mulled-wine` + inspection of the new `svg/` drop):

- **Entities**: Yoast's JSON-LD double-encodes text — the recipe `description`
  contains literal `&quot;grassiness&quot;`, `&#39;`, `&amp;` inside the JSON string
  values; `json.parseToJsonElement` keeps them verbatim, so they land in the saved
  recipe. They occur in `description`/instructions/ingredient text (10 hits on one
  page: `&#39;`, `&quot;`).
- **`(, ` artifact**: real ingredient lines from that page —
  `kale leaves (, torn by hand, about 4 stems (curly kale or Cavolo nero) - Note 1)`,
  `1 garlic clove (, minced using garlic press)`, `Parmesan (, for serving)` — a
  stray comma right after `(` in site-authored notes.
- **Steps spacing**: the details view (`RecipeScreen.kt:138-142`) renders each step
  as `Text("N. step")` inside `Section`'s plain `Column(Modifier.padding(top =
  8.dp))` — no vertical arrangement, so steps read as a wall of text. Putting blank
  lines into `stepsText` would *not* work: the renderer does
  `lines().filter { it.isNotBlank() }`. Spacing must be on the composables.
- **SVGs**: `svg/` now holds 7 uniform icons (`001-moon` … `007-import`) +
  `license.pdf`. Every file: 512×512 viewBox, one
  `<g transform="translate(0,512) scale(0.1,-0.1)">`, `fill="#000000"`,
  `stroke="none"`, **no `<style>`/CSS** → a single conversion recipe works for all
  (the old CSS/transform hand-fixing from the previous plan is obsolete).
- **License**: `svg/license.pdf` is Flaticon's *Free License (with attribution)*
  certificate (Freepik Company, S.L.) — requires "designed by {Author's Name} from
  Flaticon" in a visible spot; for apps, "if it's not possible, the attribution must
  be placed in the credits or acknowledgements section". The certificate itself is
  generic and prints no author name.

- [x] F1. **Entity sanitation** in `JsonLdRecipeImporter`: decode every extracted
      string at the single `asText()` choke point with jsoup
      `Parser.unescapeEntities(text, inAttribute = true)` — covers name,
      ingredients, steps, cuisine and every route through `RoutingRecipeImporter`.
      `InstagramRecipeImporter` untouched (plain-text caption, out of scope).
- [x] F2. **`(, ` sanitation**: in the same spot, replace the literal `(, ` with
      `( ` (removes the stray comma, per spec; the following space is kept — flag if
      you'd rather collapse to `(` too). One shared `sanitize()` doing
      entity-decode + comma-fix, applied to all extracted strings.
- [x] F3. **Tests** (`JsonLdRecipeImporterTest`): (a) entities in name/ingredient/
      step — `&quot;grassiness&quot;`, `Tom &amp; Jerry`, `Nigella&#8217;s` → decoded;
      (b) the real `(, ` ingredient lines above → comma removed; `make test-fast` green.
- [x] F4. **Steps spacing**: wrap the numbered step `Text`s in the read-only Steps
      section (`RecipeScreen.kt:138-142`) in
      `Column(verticalArrangement = Arrangement.spacedBy(4.dp))` (tune to taste) so
      every step gets a visible gap — the "line break at the end of each step".
      Ingredients/notes lists and the editor's `\n` format stay unchanged.
- [x] F5. **SVG → vector drawables**: convert all 7 to
      `res/drawable/ic_{moon,sun,discover,home,settings,pencil,import}.xml` with
      `npx svg2vectordrawable`; if it doesn't bake the group transform, keep it as
      an Android `<group android:translateY="512" android:scaleX="0.1"
      android:scaleY="-0.1" android:pivotX="0" android:pivotY="0">` (Android applies
      scale-about-pivot then translate — same order as the SVG). Square 512 viewBox
      → no aspect distortion.
- [x] F6. **Icon swap, sizes untouched**:
      - `BottomNavBar.kt`: `Octicons.Home16/Globe16/Gear16` →
        `painterResource(R.drawable.ic_home/ic_discover/ic_settings)`, `size(24.dp)` kept;
      - `MainScreen.kt` toggle: `Octicons.Moon16/Sun16` → `ic_moon/ic_sun`,
        `size(22.dp)` kept;
      - **edit icon**: both `Octicons.Pencil16` sites → `ic_pencil` —
        `RecipeScreen.kt:72` (bar edit, 22.dp) and `MainScreen.kt:95` (FAB **Manual**
        leading icon, 18.dp); swapping only one would leave a mismatched pencil;
      - **import icon**: FAB menu **Import** leading icon
        (`MainScreen.kt:103`, `Octicons.Link16`, 18.dp) → `ic_import`
        (from `svg/007-import.svg`).
      - Default `Icon` tint (contentColor) is preserved — black-fill vectors tint
        exactly like the Octicons. All remaining Octicons (FAB +, Link, Share,
        Trash, Book, Bookmark, Image) stay as-is.
- [x] F7. **Credits**: add a **Credits** section to `README.md`: icons from
      Flaticon under the Flaticon Free License (with attribution), full certificate
      at `svg/license.pdf` — plus the author name(s) from your Flaticon download page
      if you have them (certificate has none). The `credits` file moved to
      `svg/credits` with per-icon Flaticon author links.
- [x] F8. Verification: `make test-fast` + `make build` release APK.
- [x] F9. Version bump 1.2 → **1.3** (code 3 → 4) + docs (ARCHITECTURE import
      sanitation + drawable icons, README credits, this section) + commit docs.

## G. Auto-update from GitHub releases — v1.4

Research (2026-05-30):

- **Current version** is available twice without BuildConfig: `R.string.app_version`
  (resValue `appVersionName` = "1.3") and `PackageInfo.longVersionCode` (4) via
  `PackageManager` — both usable for comparison.
- **GitHub API**: `GET https://api.github.com/repos/{owner}/{repo}/releases/latest`
  (no auth; 60 req/h per IP — fine for one call per app start). Relevant fields:
  `tag_name` (e.g. `v1.4`), `assets[].browser_download_url` (the APK link),
  `body` (release notes). Parse with kotlinx-serialization (already a dependency,
  `ignoreUnknownKeys` pattern exists in `BackupSerializer`).
- **Install**: download APK → `cacheDir/updates/*.apk` → `Intent.ACTION_VIEW` with
  `FileProvider` URI + `type = "application/vnd.android.package-archive"` +
  `FLAG_GRANT_READ_URI_PERMISSION`; the system then shows the unknown-sources
  consent. Requires `android.permission.REQUEST_INSTALL_PACKAGES` (not yet in the
  manifest).
- **Gap found**: the existing `FileProvider` declaration has **no
  `res/xml/file_paths.xml`** meta-data — `getUriForFile` would throw without it, so
  the update work must add paths config (`<cache-path name="updates"
  path="updates/"/>`, and `<cache-path name="backups" path="backups/"/>` for the
  existing export flow — verify export on device too).
- **Network**: follow `fetchHtml` style (HttpURLConnection, explicit timeouts,
  background `viewModelScope`); update check failure must be **silent** (log only) —
  never block or nag on network errors.

- [x] G1. **Repo/release/trigger decided** — `AbelNightroad/QuickRecipe`, tags
      `v1.4` + APK asset, startup check throttled to once per 15 days + manual
      check button in About (see Open items for the resolution).
- [x] G2. **`data/update/UpdateChecker.kt`**: `check(currentVersionName): UpdateCheckResult`
      — fetches `https://api.github.com/repos/AbelNightroad/QuickRecipe/releases/latest`,
      parses `tag_name` + first `*.apk` asset URL,
      strips an optional leading `v`, compares version components
      (`1.3` < `1.4` < `1.10` — numeric per segment, not string compare). Sealed
      result: `UpToDate` / `UpdateAvailable(version, apkUrl, notes)` / `Failed`
      (network/HTTP/parse — silent). Injectable `fetch: (String) -> String` for
      tests, same pattern as `HtmlListingSource`/`MainViewModel`.
- [x] G3. **`UpdateViewModel`** + factory wiring: holds sealed UI state
      (`Idle`/`Checking`/`Available(...)`/`Downloading`/`Dismissed`, plus a
      transient `UpToDate` for the manual-check toast);
      `checkForUpdates(force: Boolean)` — startup path passes `force = false` and
      runs only when the persisted `lastUpdateCheck` date (DataStore, via
      `UserPreferencesRepository`) is ≥ 15 days old; the About button passes
      `force = true`. `downloadAndInstall()` streams the APK to
      `cacheDir/updates/quickcook-<version>.apk` then fires the install intent
      (context injected or passed in), `dismiss()` just closes the dialog.
- [x] G4. **Manifest + FileProvider**: add `REQUEST_INSTALL_PACKAGES` permission;
      add `res/xml/file_paths.xml` + `<meta-data android:name="android.support.FILE_PROVIDER_PATHS"
      android:resource="@xml/file_paths"/>` on the provider (cache paths for
      updates + backups — backups now write to `cacheDir/backups/`, which also
      fixes the previously broken export share).
- [x] G5. **Modal dialog UI** at `QuickCookingApp` level (above whatever screen is
      open): `AlertDialog` — title "Update available", text = latest version +
      optional release notes, **Yes** → `downloadAndInstall()` (dialog switches to a
      downloading state), **No** → `dismiss()` only (state → `Dismissed`, no
      re-prompt this process). Strings in `strings.xml`.
- [x] G5b. **Manual check button** in the Settings About card, just **before** the
      version line: triggers `checkForUpdates(force = true)`; while checking show
      progress, and if no update exists show a transient "You're up to date" Toast.
      Manual check ignores the 15-day throttle but updates `lastUpdateCheck`.
- [x] G6. **Tests**: `UpdateCheckerTest` (tag parsing, `v` prefix, numeric segment
      compare incl. `1.10` > `1.9`, missing-APK-asset, HTTP failure → `Failed`) with
      fixture JSON; `UpdateViewModelTest` (check → available → dismiss / download
      states). `make test-fast` green.
- [x] G7. Verification: `make test-fast` + `make build` release APK.
- [x] G8. Version bump 1.3 → **1.4** (code 4 → 5) + docs (ARCHITECTURE new
      section, README feature bullet, this section) + commit docs.

## H. Details polish + Everforest theme — v1.5 (next free version at implementation time)

Research (2026-05-30):

- **Ingredient→Steps gap**: `RecipeScreen` details is one `Column(spacedBy(12.dp))`;
  the Ingredients and Steps `Section`s are direct siblings, so the gap between the
  last bullet and the "Steps" header is just 12dp. `Section` (line 232) = title →
  divider → `padding(top = 8.dp)` → content; it takes no modifier today.
- **Everforest**: palettes pulled from the linked terminalcolors pages (SVG swatches):
  - Dark: bg `#2d353b`, surface `#343f44`, fg `#d3c6aa`, dim `#859289`, red
    `#e67e80`, green `#a7c080`, yellow `#dbbc7f`, blue `#7fbbb3`, magenta `#d699b6`,
    aqua `#83c092`.
  - Light: bg `#fdf6e3`, surface `#f4f0d9`, fg `#5c6a72`, dim `#939f91`, red
    `#f85552`, green `#35a77c`, yellow `#dfa000`, blue `#3a94c5`, magenta `#df69ba`.
  - Integration is trivial by design: `Theme.kt` says "adding a theme means
    implementing this interface in its own file" — new `theme/Everforest.kt`
    (`object EverforestTheme : Theme`) + append to `availableThemes`; the Settings
    dropdown lists them automatically.
- **Clickable source**: details renders a plain `Text(source_label, sourceUrl)`
  (line 129). Foundation supports `LinkAnnotation.Url` via `buildAnnotatedString {
  withLink(...) }` (compose-foundation 1.7+; project is on Compose BOM with
  material3 1.4, so available) — or a plain `Modifier.clickable` +
  `ACTION_VIEW` intent as fallback.
- **Tags**: cuisine chips in details are emitted **directly into the outer Column**
  (lines 117-127) → each chip stacks on its own line. Cards already use one
  scrollable row; details should match: wrap in
  `Row(Modifier.horizontalScroll(rememberScrollState()))`.
- **Notes**: the domain already has `Recipe.notes` (details `Section`, editor field,
  DB column, backup field, share text — all wired). The gap is **import only**:
  - schema.org defines `recipeNotes`, but **zero hits** in the fetched RecipeTin
    Eats pages and **absent** from Serious Eats' JSON-LD (verified: Recipe node keys
    have no `recipeNotes`).
  - Serious Eats puts notes in the article body as
    `<h2 …><span …> Notes </span></h2>` followed by `<p>` blocks until the next
    heading (verified: the example recipe's note = the jaggery paragraph).
  - `JsonLdRecipeImporter` already parses with Jsoup, so the HTML fallback is a
    small `doc` query, not a new dependency.

- [x] H1. **Bigger gap before Steps**: give `Section` an optional `modifier`
      (default `Modifier`) and apply `padding(top = 12.dp)` to the Steps (and Notes)
      sections so last-ingredient → "Steps" header reads ~24dp instead of 12dp.
      Ingredients/cover/chips spacing unchanged.
- [x] H2. **Everforest theme**: `theme/Everforest.kt` implementing `Theme` with the
      palettes above (`darkColorScheme`/`lightColorScheme`, same field mapping as
      `Catppuccin.kt`); register in `availableThemes`. Verify contrast in both
      modes (primary = blue, secondary = aqua/green, error = red, outline = dim).
- [x] H3. **Clickable Source**: details source line becomes a link —
      `withLink(LinkAnnotation.Url(url))` styled `bodySmall` + underline; tapping
      opens the browser (`LocalUriHandler.openUri`, no new permission). Label keeps
      `R.string.source_label`.
- [x] H4. **Scrollable tags row**: wrap the details cuisine chips in
      `Row(Modifier.horizontalScroll(rememberScrollState()))` (matches the card
      behavior).
- [x] H5. **Notes on import** (`JsonLdRecipeImporter`): populate `Recipe.notes` from
      (a) `recipeNotes` JSON-LD property when present, else (b) Jsoup fallback —
      first heading (`h1`-`h4`) whose text is "Notes"/"Note" (case-insensitive),
      concatenating the `<p>` texts until the next heading. Sanitized like the other
      fields (same `sanitize()` choke point). Instagram importer untouched.
- [x] H6. **Tests**: importer notes cases (JSON-LD `recipeNotes` present; SE-style
      HTML `<h2>Notes</h2>` fixture; no notes → `""`); `make test-fast` green.
- [x] H7. Verification: `make test-fast` + `make build` release APK.
- [x] H8. Version bump (next free version — **1.4/code 5 if G hasn't shipped**,
      otherwise 1.5/code 6) + docs (ARCHITECTURE theme/details/import notes, README
      Everforest bullet, this section) + commit docs. Commits stay local.

## I. Instagram import fixes + quick UI fixes — v1.6

Research (2026-05-31):

- **Fetch access**: a direct reel-page fetch from this machine returns the login wall
  (525KB, no caption/og tags), but two endpoints are open and were used to capture the
  4 test captions: the `r.jina.ai` proxy (full page + caption) and Instagram's
  **`/embed/`** endpoint (`https://www.instagram.com/reel/{id}/embed/` — contains
  `<img class="EmbeddedMediaImage">` = the video's cover frame; the `efg` param reads
  `video_default_cover_frame`). On-device fetches evidently get the real page (the
  parser extracts captions today), so `og:image` (also a video cover frame — verified
  in the proxied render) should be present in the HTML the app already downloads.
- **Parser root cause** (`InstagramRecipeImporter.splitRecipe`, lines 101–116): when
  the first header sits at `h0 > 0`, everything before it becomes ingredients and
  everything after becomes steps (only pure keyword headers are dropped). Real captions
  are `title / description / Ingredients: / ings / Method: / steps / promo+hashtags`,
  so the description lands in Ingredients and the real ingredients *and* steps all land
  in Steps — exactly the reported bug. Traced against the 4 test reels:
  - `DV9VnnCCeoh`, `DbunpNgRofC`, `DVHIBxlDATS` → mis-split as above (DVHI has **no**
    method header at all — its steps are plain prose paragraphs).
  - `DSzUZE2jZdz` → worse: first header `Ingredients- SERVES 8 GREEDY PEOPLE` at index
    0 with `For the Meatballs:` at 1 → `subList(1, 1)` is empty → `ImportException`
    "No recipe found" (import fails outright).
  - Bonus: `DV9VnnCCeoh`'s title line ends with `:` → `splitTitle` treats it as a
    header → title degrades to "Brandon Poggioli's reel".
- **Cover**: `InstagramRecipeImporter` never sets `imageUrl` — that alone explains
  "reels import without any image". `og:image` on a reel page *is* a video cover frame;
  downloading the whole video + `MediaMetadataRetriever` was **rejected** (full video
  download, signed URLs expire, `android.media` untestable on the JVM, and it yields
  the same frame Instagram already publishes). `/embed/` `EmbeddedMediaImage` is the
  verified fallback source.
- **Toggle icon**: `MainScreen.kt:77` shows the moon while dark mode is ON. The content
  descriptions are already action-worded (`dark_mode_on` = "Light mode"), so only the
  icon mapping needs flipping.
- **Share**: `Recipe.toShareText()` (Recipe.kt:37–52) emits title/cuisine/source/
  ingredients/steps/notes; user confirmed → **name + source only**.

Decisions (flag in review if wrong):

- Description block → `Recipe.notes` (it's wired everywhere already), not dropped.
- Lines *starting with* a header keyword are dropped from the ingredient region
  (kills `Ingredients- SERVES 8 GREEDY PEOPLE`; accepted cost: an inline
  `Marinade: …` inside that region would lose its text — inline headers as the *first*
  header still work via the legacy path).
- Generic section labels (`For the Meatballs:`, `sauce mix:`) are kept as ingredient
  lines with the trailing colon stripped.
- Junk filter (steps + description): lines starting with `#` or `follow @`, and
  punctuation-only lines. A trailing promo sentence without those markers (e.g.
  "There's no better way to celebrate the holiday!") stays as the last step — accepted.

- [x] I1. **Share text** (`Recipe.toShareText()`): emit only `title` + a
      `Source: <url>` line when `sourceUrl` is non-blank; drop cuisine, ingredients,
      steps, notes. `EXTRA_SUBJECT` in `MainScreen` unchanged.
- [x] I2. **Toggle icon flip** (`MainScreen.kt:77`): `if (prefs.isDarkMode)
      R.drawable.ic_sun else R.drawable.ic_moon` — icon = the mode you switch *to*,
      matching the action-worded content descriptions. 22dp untouched.
- [x] I3. **splitTitle**: skip the first line as "no title" only when it matches a
      **known header keyword** (not merely ends with `:`); strip a trailing `:` from a
      kept title. Fixes `DV9VnnCCeoh` ("…Recipe👇:" becomes the title).
- [x] I4. **splitRecipe rewrite** — classify headers as ING
      (ingredients/filling/marinade/for cooking/for serving/topping(s)), STEP
      (method/steps/instructions/directions) or generic (ends `:`); keep the current
      algorithm as the legacy path when no keyword header exists:
      - **STEP header present**: description = lines before the first header, minus
        header lines → `Recipe.notes`; ingredients = first ING header → STEP header
        (drop lines starting with a keyword header; keep generic labels, colon
        stripped); steps = after STEP header via existing `addStepLine`.
        No ING/generic header before the STEP header → pre-block = ingredients
        (covers the existing `Method:`-only tests).
      - **No STEP header, ING present**: pre-block majority-ingredient
        (`isIngredientLine` ≥ 50%) → legacy split (pre = ingredients, post = steps —
        existing Salmon test); pre empty → legacy `h0 == 0` (first section =
        ingredients, rest = steps — existing dumpling test); pre majority-description
        (`DVHIBxlDATS`) → pre → notes, split the remainder at the first *step-like*
        line (starts `N.`/`N)` or length ≥ 50 ending `.`) — before = ingredients,
        from = steps.
      - **Junk filter** applied to steps + description: drop `#…`, `follow @…`
        (case-insensitive) and punctuation-only lines.
- [x] I5. **Reel cover**: (a) importer extracts `meta[property=og:image]` →
      `Recipe.imageUrl`; (b) `MainViewModel.importFromUrl`: when `imageUrl == null`
      and `isInstagramUrl(url)`, fetch `<url minus query>/embed/` and take the
      `img.EmbeddedMediaImage` src (new top-level `extractEmbedCover(html)` beside
      `isInstagramUrl`) → `coverStore.save`. Both best-effort (`runCatching` → null) —
      a cover failure never fails the import; embed path sets only `localCoverPath`
      (signed CDN URLs expire → no remote fallback stored).
- [x] I6. **Tests**: `InstagramRecipeImporterTest` +4 fixtures from the real captions
      (trimmed lists, real structure): DV9 (desc→notes, `Ingredients`→ings,
      `Instructions`→steps, junk filtered, title kept), DSz (sectioned ingredients,
      `Method 🧡` steps, no exception), Dbun (`Sukiyaki broth` label, 5 steps, no
      hashtags), DVHI (desc→notes, `sauce mix` label, prose steps, no method header)
      + og:image case; all 7 existing importer tests stay green; `RecipeTest` +2 for
      `toShareText`; `extractEmbedCover` unit case; `MainViewModelTest` embed-fallback
      case (fake `fetchHtml` returns embed HTML).
- [x] I7. Verification: `make test-fast` + `make build` release APK.
- [x] I8. Version bump to **1.6/code 7** (G=1.4, H=1.5, I=1.6 per the versioning
      decision) + docs (ARCHITECTURE Instagram import/cover flow, README, this
      section) + commits — local only, one per discrete change (I1, I2, I3+I4, I5,
      release + docs).

## J. Source sanitation, icon swap, Discover refresh + new fields/sources — v1.7

Research (2026-12-01):

- Instagram source URLs are stored **verbatim** from the import dialog:
  `InstagramRecipeImporter.parse(html, sourceUrl)` writes `sourceUrl = sourceUrl`
  (line 47); `isInstagramUrl` lives at `InstagramRecipeImporter.kt:278`. Reel links
  pasted from the app carry tracking trash
  (`…/reel/{ID}/?igsh=…&utm_source=…`) which pollutes the Source field, share text
  and the duplicate-check key. DB is `RecipeEntity` at schema **version 3** with the
  hand-written `MIGRATION_x_y` pattern in `AppDatabase.kt`.
- Share in the Home long-press menu renders `Octicons.Share16` at **18dp**
  (`MainScreen.kt:145`); the user supplied `svg/008-send.svg` (uncommitted) and
  updated `svg/credits` with the paper-plane author line — same conversion pipeline
  as F5 (`npx svg2vectordrawable` → `res/drawable/ic_*.xml`).
- "Check for updates" is a full-width, centered `TextButton` **above** the version
  line in the Settings About card (`SettingsScreen.kt`).
- Discover: initial load runs in `DiscoverViewModel.init` → `fetchAll()` (parallel
  `async`, concatenated **source-by-source**); the screen has no pull-to-refresh
  today (only a full-screen spinner while `loading` + a Retry `Button` on error).
  Compose BOM `2025.10.00` → Material3 includes
  `androidx.compose.material3.pulltorefresh.PullToRefreshBox`.
- Recipe domain/entity/backup all default optional fields (`notes: String = ""`),
  so new optional columns follow the `localCoverPath` precedent
  (`ALTER TABLE … ADD COLUMN` migration 3 → 4).

- [x] J1. **Sanitize Instagram source URLs**:
      a) `normalizeInstagramUrl(url): String` top-level beside `isInstagramUrl`
         (same file): keep only `https://www.instagram.com/reel/{ID}/` — accept
         `http(s)://(www.|m.|mobile.)instagram.com` (and `instagr.am`), keep the
         first path segment pair for `/reel/`, `/p/`, `/tv/` (everything else →
         input unchanged), drop query/fragment/trailing params.
      b) `InstagramRecipeImporter.parse` stores `normalizeInstagramUrl(sourceUrl)`
         as `Recipe.sourceUrl` (new imports canonical). The `/embed/` cover fetch in
         `MainViewModel` is unaffected (it strips its own query already).
      c) **DB migration 3 → 4** (`MIGRATION_3_4`, co-owns J5's columns): strip
         `?…`/`#…` from instagram rows in SQL (`instr`) so existing rows lose the
         tracking trash. Host variants of old rows (`http`, `m.`, no-www) are
         canonicalized on read in `RecipeMappers.toDomain()` via (a), so the
         displayed/shared `sourceUrl` is always canonical even before a re-save.
      d) Duplicate-import key (`savedSourceUrls`) therefore matches canonical URLs
         — note in docs.
      Tests: `normalizeInstagramUrl` table (reel with trash, http, no-www, `p/`,
      `tv/`, non-IG passthrough, embed URL) + importer stores canonical + mapper
      canonicalizes old rows.
- [x] J2. **Share icon swap**: convert `svg/008-send.svg` → `res/drawable/ic_send.xml`
      (`npx svg2vectordrawable`, F5 pipeline), replace `Octicons.Share16` with
      `Icon(R.drawable.ic_send, …, Modifier.size(18.dp))` in the share
      `DropdownMenuItem` (`MainScreen.kt:145`) — **18dp unchanged**; drop the
      now-unused Octicons import. Commit the user-supplied `svg/008-send.svg` +
      updated `svg/credits`; add the paper-plane line to README **Credits**
      (matching `svg/credits`).
- [x] J3. **Inline "Check for updates"**: About card renders one `Row` — version
      text (`weight(1f)`, start) + the check-for-updates control aligned
      bottom-end (same line, bottom-right). Keep it a plain `TextButton` (link-like
      text, **no** filled/tonal button styling — the About card is text-only);
      keep the `Checking` spinner state and `UpToDate` toast behavior.
- [x] J4. **Pull-to-refresh on Discover**: wrap the `LazyVerticalGrid` in
      `material3.pulltorefresh.PullToRefreshBox` (`isRefreshing = state.loading`,
      `onRefresh = viewModel::refresh`); first load keeps the existing full-screen
      spinner, subsequent pulls refresh in place. Error state keeps Retry.
- [x] J5. **New optional recipe fields**: `yields: String = ""` (e.g. "4 servings"),
      `prepTime: String = ""`, `cookTime: String = ""` — threaded through:
      `Recipe` → `RecipeEntity` (+ `MIGRATION_3_4` three `ADD COLUMN … TEXT NOT NULL
      DEFAULT ''`; shared with J1c) → `RecipeMappers` → `BackupSerializer` (defaults
      `""`, `ignoreUnknownKeys` already on → old backups load) →
      `RecipeEditState` + edit form (3 optional `OutlinedTextField`s after cuisine)
      → read-only details line ("Prep 15 min · Cook 30 min · Serves 4", skipped when
      all blank) → `JsonLdRecipeImporter` maps `recipeYield`, `prepTime`,
      `cookTime` (ISO-8601 `PT1H30M` → "1 h 30 min"; `recipeYield` scalar or
      array). Instagram importer untouched. New strings `yields_label`,
      `prep_time_label`, `cook_time_label`.
      Tests: JSON-LD mapping (yield + durations), backup round-trip with/without
      fields, entity/mapper round-trip, edit-state save mapping.
- [x] J6. **Two new Discover sources**: `PinchOfYumSource`
      (`https://pinchofyum.com/blog`, `HtmlListingSource` — `article.post` cards,
      title `h2 a`, image `img.wp-post-image`) and `TheFeedFeedSource`. **TheCozyCook
      dropped**: Cloudflare "Just a moment" 403 on every path/UA (user decision).
      TheFeedFeed's listing HTML is client-rendered (0 cards in the raw response),
      so it implements `DiscoverSource` directly over the site's public JSON API
      (`https://api.thefeedfeed.com/api/pages/recipe-feeds/posts` → `data[]` with
      `title`, `image.url`, `urls.main` → `https://thefeedfeed.com/{urls.main}`,
      deduped by `sourceUrl`); its article JSON-LD uses `ingredients` instead of
      `recipeIngredient`, so `JsonLdRecipeImporter` accepts both. Verify selectors
      against fetched live HTML during implementation (C1 procedure), register both
      in `QuickCookingApplication.discoverSources` (order: existing 4 then the new
      2). `DiscoverSourcesTest` +3 fixture cases.
- [x] J7. **Mixed Discover listing**: `DiscoverViewModel.fetchAll()` shuffles the
      concatenated result (`.shuffled()`) so sources interleave; failure isolation
      unchanged (per-source `runCatching`). Tests: order no longer asserted
      source-by-source — assert size/set (existing tests updated), new case that
      items from ≥2 sources are not grouped contiguously is flaky → instead seed
      nothing, just assert completeness; keep deterministic via injected
      `random: Random` default `Random.Default` if a strict test is wanted.
- [x] J8. **Tips → Notes fallback**: `JsonLdRecipeImporter.extractNotes` accepts
      headings whose text is "Notes"/"Note" **or** "Tips"/"Tip"
      (case-insensitive, same `h1`-`h4` + `<p>`-until-next-heading rules); first
      matching heading in document order wins (a real "Notes" section normally
      precedes "Tips", so it keeps priority naturally). `recipeNotes` JSON-LD
      property still wins over both. Reuse of the `notes` field — no schema change.
      Instagram importer untouched (captions have no such headings).
      Tests: tips-only fixture → notes populated; Notes+Tips both present →
      Notes content; recipeNotes + Tips heading → recipeNotes.
- [x] J9. Verification: `make test-fast` + `make build` release APK.
- [x] J10. Version bump 1.6 → **1.7** (code 7 → 8) + docs (ARCHITECTURE: import
      URL canonicalization + migration 4, new fields flow, new sources, shuffle,
      pull-to-refresh, tips fallback; README: sources/fields bullets + Credits
      paper-plane line) + PLAN checkboxes — commits local, one per discrete change
      (J1, J2, J3, J4, J5, J6, J7, J8, release, docs).

## K. Share-to-app intake + ingredient fraction fix — version TBD (plan only)

Research (2026-12-02):

- `MainActivity` exposes only `MAIN`/`LAUNCHER` — no `ACTION_SEND` handling
  anywhere; imports run exclusively from the Home FAB dialog via
  `MainViewModel.importFromUrl` (its `ImportState` drives the dialog UI: spinner,
  inline error, close-on-done) with the duplicate-source guard applied in the
  dialog before confirming.
- **No numeric parsing or arithmetic exists in app source** (grepped:
  `toDouble`/`toFloat`/`BigDecimal`/division on ingredient strings — nothing).
  Ingredients are stored and rendered verbatim. The reported
  `0.66666668653488` is the float32 expansion of 2/3, so it arrives **already
  mangled inside the source data** (site-generated JSON-LD `recipeIngredient`
  string), not computed by the app — the fix belongs at import sanitation, not in
  the UI.

- [x] K1. **Receive shared text** (`ACTION_SEND`, `text/plain` only):
      a) Manifest: intent filter on `.MainActivity` — action `android.intent.action.SEND`,
         `android:mimeType="text/plain"`, category `DEFAULT`. App appears in the
         Android share sheet for text; other mime types never match.
      b) `android:launchMode="singleTask"` + `onNewIntent()` (plus cold-start
         `intent` in `onCreate`) so sharing into an already-running app reuses the
         instance; read `Intent.EXTRA_TEXT` as `String?`, ignore anything else.
      c) `extractUrlFromSharedText(text): String?` (top-level, testable): first
         `https?://` match with trailing `.,;:!?)\]"'` stripped; `null` if none.
         No URL → Snackbar `shared_no_url` ("No link found in the shared text").
      d) Route the extracted URL into the **existing import flow**: set it as the
         pending URL so the Home import dialog opens prefilled and starts
         immediately — reuses `ImportState` (spinner / error / close-on-done) and
         the duplicate-source guard, no second import pipeline.
      e) Tests: extraction table (bare URL, URL mid-sentence with trailing
         punctuation, multiple URLs → first, no URL, `http` vs `https`, `null`
         extra) + ViewModel: shared text → dialog pending → import
         success/failure/duplicate. `make test-fast` green.
- [x] K2. **Fraction ingredient sanitation**:
      a) Research first: get the failing recipe URL from the user (or reproduce
         against the sites' live JSON-LD) and save it as a test fixture — confirms
         the value arrives in `recipeIngredient` (expected; no app-side math
         exists) and pins the exact artifact. **Done with a synthetic fixture**
         (the user never provided the URL): `0.66666668653488` is the float32
         expansion of 2/3 and is reproduced verbatim in the tests.
      b) `normalizeIngredientFractions(line: String)` used by `JsonLdRecipeImporter`
         per ingredient line (same choke-point idea as `sanitize()`; Instagram
         captions are literal text → untouched): rewrite any token matching
         `\d+\.\d{5,}` that lies within `1e-4` of a common fraction
         (denominators 2/3/4/6/8, or an integer) as `n/d` —
         `0.66666668653488 cup` → `2/3 cup`, `2.00000019` → `2`.
         Genuine decimals (`1.5`, `1.25`) and short decimals untouched.
      c) Tests: table above (float→fraction, integer cleanup, `1.5` unchanged,
         mid-line token, no-match passthrough) + fixture-based import case from
         (a).
- [x] K3. Verification: `make test-fast` + `make build` release APK.
- [x] K4. Version + docs + commits: version decided with the user at
      implementation time (bundle with J → still 1.7/code 8, otherwise 1.8/code 9);
      ARCHITECTURE (share intake path, fraction sanitation), README (share-to-app
      bullet) — local commits, one per discrete change (K1, K2, release, docs).

## Definition of done

- [x] All checkboxes above checked; `make test-fast` green on JDK 27 (149 tests; the Robolectric subset needs JDK ≤ 21) and `make build` produces a release APK.
- [ ] Manual smoke: tab switch incl. process-death restore; airplane mode shows saved covers
      from Home; Discover empty state; save flow with a real site once sources are configured.
- [ ] Cards uniform across Home/Discover: equal cover size, name ≤ 2 lines with ellipsis,
      tags on a single line (code-level: both grids render the same `RecipeCoverCard`;
      visual check folded into the manual smoke above — needs a device).
- [x] ARCHITECTURE.md matches reality; PLAN.md reflects final state; no `Co-Authored-By` trailers.

## Open items (blocked on user input)

- [x] ~~**Auto-update coordinates (G1)**~~ — **resolved (user, 2026-05-30)**:
  1. Repo: `AbelNightroad/QuickRecipe` (remote `quick_cooking` already configured).
  2. Release tags `v1.4` style, APK shipped in the release `assets`.
  3. Trigger: startup check **at most once every 15 days** (persist last-check date)
     + a manual "Check for updates" button in the Settings **About** card, placed
     just before the version line. Manual check always runs, regardless of the
     15-day throttle.

- [x] ~~**Flaticon author name(s)** for the Credits section (F7)~~ — **resolved**:
      per-icon author links now live in `svg/credits` (moved there by the user) and
      are listed in README Credits; certificate in `svg/license.pdf`.

- [x] ~~**Culinary sites for Discover**~~ — **chosen (user, 2026-05-13)**: scrape the **first
      page only** (newest recipes) of:
      1. Recipe Tin Eats — https://www.recipetineats.com/recipes/
      2. Serious Eats — https://www.seriouseats.com/all-recipes-5117985
      3. Aaron and Claire — https://aaronandclaire.com/category/recipes/
      4. America's Test Kitchen — https://www.americastestkitchen.com/recipes/all?s=everest_search_popularity_desc
      → moved into C1 as concrete `DiscoverSource` implementations (verify selectors by
      fetching each page during implementation; drop/fallback any site that is JS-only).
