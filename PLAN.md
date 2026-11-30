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
- [ ] G2. **`data/update/UpdateChecker.kt`**: `check(currentVersionName): UpdateCheckResult`
      — fetches `https://api.github.com/repos/AbelNightroad/QuickRecipe/releases/latest`,
      parses `tag_name` + first `*.apk` asset URL,
      strips an optional leading `v`, compares version components
      (`1.3` < `1.4` < `1.10` — numeric per segment, not string compare). Sealed
      result: `UpToDate` / `UpdateAvailable(version, apkUrl, notes)` / `Failed`
      (network/HTTP/parse — silent). Injectable `fetch: (String) -> String` for
      tests, same pattern as `HtmlListingSource`/`MainViewModel`.
- [ ] G3. **`UpdateViewModel`** + factory wiring: holds sealed UI state
      (`Idle`/`Checking`/`Available(...)`/`Downloading`/`Dismissed`);
      `checkForUpdates(force: Boolean)` — startup path passes `force = false` and
      runs only when the persisted `lastUpdateCheck` date (DataStore, via
      `UserPreferencesRepository`) is ≥ 15 days old; the About button passes
      `force = true`. `downloadAndInstall()` streams the APK to
      `cacheDir/updates/quickcook-<version>.apk` then fires the install intent
      (context injected or passed in), `dismiss()` just closes the dialog.
- [ ] G4. **Manifest + FileProvider**: add `REQUEST_INSTALL_PACKAGES` permission;
      add `res/xml/file_paths.xml` + `<meta-data android:name="android.support.FILE_PROVIDER_PATHS"
      android:resource="@xml/file_paths"/>` on the provider (cache paths for
      updates + backups).
- [ ] G5. **Modal dialog UI** at `QuickCookingApp` level (above whatever screen is
      open): `AlertDialog` — title "Update available", text = latest version +
      optional release notes, **Yes** → `downloadAndInstall()` (dialog switches to a
      downloading state), **No** → `dismiss()` only (state → `Dismissed`, no
      re-prompt this process). Strings in `strings.xml`.
- [ ] G5b. **Manual check button** in the Settings About card, just **before** the
      version line: triggers `checkForUpdates(force = true)`; while checking show
      progress, and if no update exists show a transient "You're up to date" Toast.
      Manual check ignores the 15-day throttle but updates `lastUpdateCheck`.
- [ ] G6. **Tests**: `UpdateCheckerTest` (tag parsing, `v` prefix, numeric segment
      compare incl. `1.10` > `1.9`, missing-APK-asset, HTTP failure → `Failed`) with
      fixture JSON; `UpdateViewModelTest` (check → available → dismiss / download
      states). `make test-fast` green.
- [ ] G7. Verification: `make test-fast` + `make build` release APK.
- [ ] G8. Version bump 1.3 → **1.4** (code 4 → 5) + docs (ARCHITECTURE new
      section, README feature bullet, this section) + commit docs.

## Definition of done

- [x] All checkboxes above checked; `./gradlew test` green on JDK ≤ 21 (non-Robolectric subset on JDK 26: `make test-fast`, 78 tests green) and `make build` produces a release APK.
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
