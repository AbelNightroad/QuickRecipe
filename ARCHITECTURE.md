# Architecture

Cooking Recipes Manager for Android. Manual add + website import, 2-column
grid sorted by Name/Cuisine, three themes (Nord, Catppuccin, Everforest)
switchable in Settings, dark/light toggle on main, and JSON backup
export/import. TDD.

## Stack

- **Kotlin 2.2** + **Jetpack Compose** (Material3, Compose BOM 2025.10).
- **Room 2.8** persistence; **KSP** for Room codegen.
- **DataStore (Preferences)** for theme/mode settings.
- **jsoup** + **kotlinx-serialization** for website import, Discover listing scrapes and backup JSON.
- **Coil 3** for image loading (network + local cache); **compose-icons Octicons** (`br.com.devsrsouza.compose.icons.android:octicons`) for the remaining UI icons (FAB +, delete/bookmark/image). The nav bar, theme toggle, edit, import and share (paper plane) icons are local vector drawables (see UI conventions).
- Tests: **JUnit4**, **Robolectric** (Room/DAO), **turbine**, **kotlinx-coroutines-test**.

## Directory layout

```
app/src/main/java/com/github/abelnightroad/
  MainActivity.kt                 # sets Compose content to QuickCookingApp
  QuickCookingApplication.kt      # provides repository/prefs/importer singletons
  domain/                        # Recipe (value type + validation, incl. yields/prepTime/cookTime strings); cuisine is a list of free-text tags (comma-separated in the editor, Title-Cased + de-duplicated)
  data/
    db/                        # RecipeEntity, RecipeDao, RecipeMappers, SortKey, AppDatabase
    discover/                  # DiscoverSource (iface), HtmlListingSource + 5 scrapers, TheFeedFeedSource (JSON API)
    import/                    # RecipeImporter (iface), JsonLdRecipeImporter, ImportException
    image/                     # CoverImageStore (local cover files), FakeCoverImageStore
    net/                       # fetchHtml (shared HTTP GET, 15s timeout), downloadFile (URL → file)
    update/                    # UpdateChecker + UpdateCheckResult (GitHub releases)
    repository/                # RecipeRepository (iface), RoomRecipeRepository, FakeRecipeRepository
    settings/                 # UserPreferences, UserPreferencesRepository, FakeUserPreferencesRepository
    backup/                   # BackupSerializer (JSON <-> List<Recipe>)
  theme/                        # Theme (sealed iface), NordTheme, CatppuccinTheme (one file each)
  ui/
    theme/AppTheme.kt        # resolveColorScheme + AppTheme composable
    QuickCookingApp.kt        # state-based nav (sealed Screen), wires ViewModels
    Screen.kt                 # Screen sealed interface + ScreenSaver
    BottomNavBar.kt           # icon-only bottom bar (Home/Discover/Settings)
    QuickCookingViewModelFactory.kt
    main/                       # MainScreen, MainViewModel, ShareIntents (ACTION_SEND intake)
    discover/                   # DiscoverScreen (grid/states/save) + DiscoverViewModel
    settings/                  # SettingsScreen, SettingsViewModel
    recipe/                    # RecipeScreen, RecipeEditViewModel, RecipeEditState
    update/                    # UpdateViewModel, UpdateDialog (app-level prompt)
```

## Key types

- `Recipe` (`domain`) — `id, title, ingredients, steps, cuisine: List<String>, sourceUrl, imageUrl, localCoverPath, yields, prepTime, cookTime, createdAt, updatedAt`; `validate()` rejects blank title/ingredients/steps. `imageUrl` is a remote URL; `localCoverPath` is the absolute path of the downloaded copy (null until fetched) so display prefers the local file over the network. The three meta fields are free-form strings ("" = hidden) fed by `recipeYield`/ISO-8601 durations on import.
- `Cuisine` — free-text `String` field on `Recipe` (no enum). Display/sort values are normalized to Title Case via `String.toTitleCase()` (e.g. `"chinese"` → `"Chinese"`); importers and the edit form apply it on entry.
- `Theme` (`theme/Theme.kt`) — sealed interface with `light`/`dark` `ColorScheme`; `availableThemes` (Nord, Catppuccin, Everforest) + `themeByName`. Add a theme = new file implementing `Theme` (see `Everforest.kt` for the field mapping).
- `RecipeRepository` — `recipes(sortKey)`, `getById`, `insert`, `update`, `delete`, `exportBackup`, `importBackup` (all `Result`-based).
- `UserPreferencesRepository` — `userPreferences: Flow<UserPreferences>`; `setTheme`, `setDarkMode`, `recordUpdateCheck` (persisted `lastUpdateCheck` epoch-ms, DataStore).
- `UpdateChecker` (`data/update`) — `check(currentVersionName): UpdateCheckResult` (sealed: `UpToDate` / `UpdateAvailable(version, apkUrl, notes)` / `Failed`); fetches the public `AbelNightroad/QuickRecipe` `releases/latest` JSON (GitHub returns 404 for private repos — the repo must stay public), picks the first `*.apk` asset, strips an optional `v` prefix and compares version segments numerically (`1.4` < `1.10`). Injectable `fetch` lambda for tests; every error maps to `Failed` so callers stay silent.
- `UpdateViewModel` (`ui/update`) — sealed `UpdateState` (`Idle`/`Checking`/`Available`/`Downloading`/`Dismissed`/transient `UpToDate`); `checkForUpdates(force)` throttles the startup path to once per 15 days (`lastUpdateCheck` in DataStore), `downloadAndInstall()` streams the APK to `cacheDir/updates/quickcook-<version>.apk` and fires the `ACTION_VIEW` install intent via `FileProvider`, `dismiss()`/`clearUpToDate()` reset the state.
- `CoverImageStore` (`data/image`) — `save(url): String?` (download to `filesDir/covers/<sha1>.<ext>`, 10s/10MB limits, best-effort), `delete(path)`, `clear()`; `FileCoverImageStore` + `FakeCoverImageStore`.
- `DiscoverSource` (`data/discover`) — `name` + `suspend fetch(): List<DiscoveredRecipe>` (`DiscoveredRecipe(title, imageUrl, sourceUrl)`). `HtmlListingSource` fetches one listing page via `fetchHtml` and delegates markup to subclass `parse(doc): List<DiscoveredRecipe>` (returns `abstract`, so tests construct subclasses over fixture HTML); results are de-duplicated by `sourceUrl`. Implementations: `RecipeTinEatsSource`, `SeriousEatsSource`, `AaronAndClaireSource`, `AmericasTestKitchenSource`, `PinchOfYumSource` (HTML), plus `TheFeedFeedSource`, which implements `DiscoverSource` directly and reads the site's public JSON API (`api.thefeedfeed.com/api/pages/recipe-feeds/posts`) because its listing HTML is client-rendered. Adding a site = new subclass registered in `QuickCookingApplication.discoverSources`. `DiscoverViewModel.fetchAll()` loads all sources in parallel, drops failures (unless every source fails) and `.shuffled(random)`es the merged list so sources interleave.

## Control / data flow

- **Main grid**: `MainViewModel.recipes` = `repository.recipes(sortKey).stateIn(...)`. `MainScreen` renders a 2-column `LazyVerticalGrid`; sort chips switch `SortKey`; dark toggle calls `prefs.setDarkMode`. The FAB opens a 2-item menu: **Manual** (blank recipe form) and **Import** (modal URL dialog, see below).
- **FAB import**: `MainViewModel.importFromUrl(url)` runs fetch → `RoutingRecipeImporter.parse` → `CoverImageStore.save` → `repository.insert` and exposes a sealed `ImportState` (`Idle`/`Running`/`Failed(message)`/`Done`). The dialog (`MainScreen`) disables the confirm button for blank/already-imported URLs (duplicate check against the loaded `recipes`), shows a spinner while `Running`, inline errors on `Failed`, and closes itself on `Done`. A cover download failure falls back to the remote URL, as everywhere else (except the Instagram embed-frame path, which stores only the local file). On an imageless Instagram reel the dialog also fetches `<url>/embed/` for the video cover frame before saving.
- **Add/details/edit**: `RecipeScreen` + `RecipeEditViewModel`. `open(recipe)` shows a recipe read-only (details) when `recipe != null`, or a blank form for new. A bar-edit button (`startEditing`) switches to editable. Manual fields fill the form (URL import lives on the Home FAB, not here — the editor only carries `sourceUrl` through from an imported recipe); `save()` inserts (new) or updates (edit) and stores the remote `imageUrl` verbatim. `save()` exposes an `isSaving` flag so the Save button disables and shows "Saving…". On process death the `Screen.Recipe` Saver persists the recipe id and `RecipeEditViewModel.open` reloads it.
- **Web import**: triggered from the Home FAB → Import dialog (`MainViewModel`). `RecipeImporter.parse(html, url)` is routed by `RoutingRecipeImporter` — Instagram URLs go to `InstagramRecipeImporter` (caption split by keyword section headers: first header line → title, description block → `Recipe.notes`, ingredient headers → ingredients, method headers → steps, with hashtag/`follow @`/punctuation-only junk filtered; captions without keyword headers fall back to the legacy split), everything else to `JsonLdRecipeImporter` (schema.org `Recipe` from `<script type=application/ld+json>`, incl. `@graph`; `ingredients` is accepted as a fallback for `recipeIngredient` — TheFeedFeed uses it). Every extracted string passes a `sanitize()` choke point (`JsonLdRecipeImporter.asText()`): jsoup `Parser.unescapeEntities` decodes HTML entities Yoast leaves in JSON-LD values (`&quot;`, `&#39;`, `&amp;` …) and the literal `(, ` artifact in site-authored notes becomes `( `. Ingredient lines additionally pass `normalizeIngredientFractions()`: float32 artifacts shipped by sites (`0.66666668653488`) are rewritten to `2/3`/`1 2/3`/integers when within `1e-4` of a common fraction, while genuine decimals (`1.5`) pass through — there is no math anywhere else in the app. A recipe needs a name and at least one of ingredients/steps; missing both throws `ImportException`. Notes come from the JSON-LD `recipeNotes` property when present, otherwise from an article-body `h1`-`h4` heading whose text is "Notes"/"Note"/"Tips"/"Tip" and the `<p>` blocks up to the next heading (Serious Eats style). Instagram URLs are canonicalized by `normalizeInstagramUrl()` (host/`p|reel|tv` path/tracking-query cleanup) on parse, on `RecipeMappers.toDomain()` read and in the dialog's duplicate check, so old rows share one key. Instagram parsing is wrapped so login-walled/JS-rendered pages surface a clear `ImportException` rather than a raw error. `fetchHtml` (`data/net/fetchHtml.kt`, shared with Discover) uses `HttpURLConnection` with a 15s connect/read timeout and is injected as a `suspend (String) -> String` lambda so tests stub it. Reel covers: the importer takes `meta[property=og:image]` as `imageUrl`; when an Instagram import has no image, `MainViewModel` fetches `<url>/embed/` and `extractEmbedCover` pulls `img.EmbeddedMediaImage` (the video frame) → `coverStore.save` — both best-effort (`runCatching`, a cover failure never fails the import), and the embed result stores only `localCoverPath` (signed CDN URLs expire).
- **Backup**: `BackupSerializer` <-> JSON (with a `version` field; importing a newer version throws a clear error). `RoomRecipeRepository.exportBackup()` reads all rows; `importBackup()` validates every recipe, then atomically replaces the collection inside a Room transaction (`withTransaction { deleteAll(); insertAll }`) so an interrupted import cannot wipe data. Export writes to `cacheDir/backups/` (a `FileProvider` cache-path) and prunes all but the 4 newest backups.
- **Offline covers**: `RecipeEditViewModel.save()` downloads `imageUrl` via `CoverImageStore` before insert/update (inside `isSaving`); unchanged covers are reused, changed/removed ones delete the stale file, download failure falls back to the remote URL. `coverModel(localCoverPath, imageUrl)` (`ui/CoverModel.kt`) prefers an existing local file — used by `RecipeCoverCard` and recipe details. Deleting a recipe deletes its file (`MainViewModel.delete`); a backup import replaces the collection, so `SettingsViewModel` calls `clear()` and re-downloads every restored cover.
- **Discover**: `DiscoverViewModel` fetches all registered sources in parallel (`coroutineScope` + `async`) — a failing site is skipped and only an all-sources failure surfaces `error` (retry button). `state` combines `_state` with `repository.recipes()` to derive `savedSourceUrls`, so already-saved cards disable their save button without an extra DAO query. `save(item)` fetches the card's `sourceUrl` (full page — `Recipe.validate()` needs ingredients), runs `RecipeImporter.parse`, falls back to the card image when the JSON-LD has none, downloads it via `CoverImageStore`, then inserts; failures set `saveError` (Snackbar) and always clear `savingUrls`.
- **Auto-update**: `QuickCookingApp` creates one `UpdateViewModel` and runs `checkForUpdates(force = false)` on startup (no-op until `lastUpdateCheck` is ≥ 15 days old); `UpdateDialog` renders above whatever screen is open — `Available` shows a Yes/No `AlertDialog` (release notes included), Yes switches to the `Downloading` state, No just dismisses for the rest of the process. The Settings About card's **Check for updates** button runs `checkForUpdates(force = true)` (ignores the throttle, still records `lastUpdateCheck`), shows a spinner while `Checking` and toasts "You're up to date" on the transient `UpToDate` state. Check failures are silent (`Failed` → back to `Idle`). Install needs `REQUEST_INSTALL_PACKAGES` + the `res/xml/file_paths.xml` provider config (also used by the backup export share).
- **Theme/mode**: `UserPreferencesRepository` -> `AppTheme` recomposes `MaterialTheme` colors.

## Navigation

- **Navigation**: No Navigation component. `QuickCookingApp` holds a `Screen`
  (`Main`/`Discover`/`Settings`/`Recipe`, in `ui/Screen.kt`) in `rememberSaveable` with a
  `Saver`; an icon-only bottom bar (`ui/BottomNavBar.kt`, Home/Discover/Settings) is passed
  as a slot into each top-level screen's Scaffold. Its content is trimmed to 64dp instead of
  the default 80dp: `Modifier.navigationBarsPadding().height(64.dp)` outside, with
  `windowInsets = WindowInsets(0.dp)` inside, so system insets remain outside the fixed
  height (3-button nav never clips). `BackHandler` returns to `Main`.
  `Recipe` is full-screen (no bottom bar). ViewModels are supplied via
  `QuickCookingViewModelFactory` bound to `QuickCookingApplication`.
- **Persistence / migrations**: Room `version = 4` (`localCoverPath` added by `AppDatabase.MIGRATION_2_3`, `yields`/`prepTime`/`cookTime` + instagram URL cleanup by `MIGRATION_3_4`, both manual `ALTER TABLE`s — `exportSchema = false` means no schema JSONs, so AutoMigration is unavailable, and there is no migration code for 1 -> 2). Schema uses `@TypeConverters(StringListConverter::class)` to store `ingredients`/`steps` as JSON arrays (no `\n` delimiter, so multi-line entries round-trip safely). There is **no** `fallbackToDestructiveMigration()` — any schema bump must add a real `Migration` or the app will fail to open rather than silently wipe data.
- **UI strings**: all user-facing strings live in `res/values/strings.xml` and are referenced via `stringResource` (no hardcoded literals in composables).

## Testing notes

- Unit tests cover domain, `BackupSerializer`, importers (incl. `JsonLdRecipeImporterTest` for entity/comma sanitation and notes extraction, `InstagramRecipeImporterTest` with 4 real-reel caption fixtures), the Discover site parsers (`DiscoverSourcesTest`, fixture HTML per selector + `fetch()` base-URI/dedupe), auto-update (`UpdateCheckerTest` release JSON fixtures, `UpdateViewModelTest` throttle/download states), and the ViewModels (using `FakeRecipeRepository`/`FakeUserPreferencesRepository`/`FakeCoverImageStore`) — including `MainViewModelTest` for the FAB import (`ImportState` success / failure / reset, embed-cover fallback). `FileCoverImageStoreTest` runs on plain JVM (temp dir + fake downloader).
- DAO/repository/migration tests use **Robolectric** + in-memory Room (`Migration2To3Test` builds a v2 table and asserts the `ALTER TABLE` result; `Migration3To4Test` checks the new columns and the instagram URL strip).
- **Environment gotcha**: the toolchain runs on **JDK 27**. Robolectric's bundled ASM rejects the newest class versions, so the Robolectric-backed tests (`RecipeDaoTest`, `RoomRecipeRepositoryTest`) fail to *instrument* here. They compile and pass under a JDK <= 21. All non-Robolectric unit tests pass on JDK 27.
- Kotlin bytecode is pinned to JVM 17 (`app/build.gradle.kts`) for Robolectric compatibility.
- The Kotlin serialization **compiler plugin** is applied (not just the runtime lib) so `@Serializable` backup DTOs get serializers.

## Entry points

- `MainActivity` -> `QuickCookingApp` (Main grid). Besides `MAIN`/`LAUNCHER` it
  accepts `ACTION_SEND` (`text/plain`, `launchMode="singleTask"`): `onCreate`
  (fresh starts only — rotations re-deliver the launch intent) and `onNewIntent`
  turn `EXTRA_TEXT` into a `SharedText` (`ui/main/ShareIntents.kt`, which also
  holds `extractUrlFromSharedText` — first `https?://` token, trailing
  punctuation stripped) and hand it to `QuickCookingApp`, which jumps to the Home
  screen and calls `MainViewModel.onSharedText`. The resulting one-shot
  `ShareEvent` (`NoUrl` → `shared_no_url` snackbar, `OpenImport` → import dialog
  prefilled with the URL) reuses the existing `ImportState` pipeline; the
  duplicate-source guard still applies, so an already-saved URL only opens the
  dialog with the "already imported" message.
- Bottom bar: Home (grid) / Discover (2-column listing scraped from the 6 registered
  sites, shuffled so sources interleave, per-card save-to-collection; spinner only on the
  first load, pull-to-refresh, empty, error+retry states and a failure Snackbar) /
  Settings (theme dropdown, backup Export/Import side-by-side, About card with the
  version and an inline **Check for updates** link/button). Dark
  mode is toggled from the Main grid top bar, not Settings. The top bar no longer hosts a
  settings icon.
- FAB -> menu with **Manual** (`RecipeScreen`, blank add form; re-opening always starts
  blank) and **Import** (modal URL dialog on Home — imports and saves directly, the recipe
  editor has no URL import anymore). Tapping a card -> read-only details with an edit button.
## Commit conventions

- Commit after **every** discrete change — each feature, fix, chore, or refactor gets its own commit.
- **Commits stay local**: never `git push` (or otherwise update the remote) unless the
  user explicitly asks for it in that moment; the remote (`quick_cooking` →
  `AbelNightroad/QuickRecipe`, branch `main`) only receives changes on request.
- Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts` with every feature/fix
  batch so the version tracks what shipped; `resValue` exposes it as `R.string.app_version`
  and the About card in Settings renders it through the `R.string.version` format string
  (no BuildConfig — the project has no Java sources and JDK 27's jlink breaks `javac`).
- Never add `Co-Authored-By` trailer lines (e.g. `Co-Authored-By: Claude ...`) to commit messages. Commit as the human author only.

## UI conventions

- **Cuisine chips**: `cuisine` is `List<String>` (tag-style, e.g. ["Chinese", "Breakfast"]). Each tag maps deterministically to an accent color via `ui/CuisineColors.kt` (`cuisineColor`), rendered as one chip per tag on list cards and recipe details.
- **App icon**: adaptive `ic_launcher` foreground/background; foreground art is `cookbook_app.png` rasterized per density under `res/mipmap-*`.
- **Icons**: the bottom bar (Home/Discover/Settings), light/dark toggle, edit (pencil) and FAB-menu import icons are **local vector drawables** (`res/drawable/ic_*.xml`) converted from the Flaticon set in `svg/` (Free License with attribution — certificate in `svg/license.pdf`, credited in README). They are drawn at their original sizes (24dp nav / 22dp toggle+edit / 18dp menu) and inherit the default `Icon` tint like the Octicons did. Octicons (`compose.icons.Octicons`, e.g. `Octicons.Plus16`, `Octicons.Share16`, `Octicons.Trash16`, `Octicons.Image16`, `Octicons.Book16`) remain for the other affordances. Material icons are reserved for standard system affordances (back, check/save).
- **Main grid**: the FAB (+) opens a 2-item `DropdownMenu` (**Manual** → new recipe form, **Import** → URL dialog); grid has bottom padding so the FAB never overlaps cards. Cards are the shared `ui/RecipeCoverCard` (Home + Discover): fixed 160.dp cover (placeholder when no image), title ≤ 2 lines with ellipsis, cuisine tags on one scrollable row; long-press opens a context `DropdownMenu` anchored at the touch point with **Share** (plain-text `Intent`) and **Delete** (confirm dialog).
- **Recipe details**: App Bar shows the title; no duplicate title below the cover image. Steps render as numbered items with `Arrangement.spacedBy(4.dp)` between them (blank lines inside `stepsText` are filtered, so spacing lives on the composables). The Steps and Notes `Section`s carry `Modifier.padding(top = 12.dp)` so the gap under Ingredients reads ~24dp; cuisine tags render in one `horizontalScroll` row; the source line is a `withLink(LinkAnnotation.Url)` link (underlined `bodySmall`) that opens in the browser. In edit mode, tapping the cover image (or a "Set cover image" button when none) opens a dialog to enter an image URL.
- **Settings**: backup = Export (writes JSON to `cacheDir`, shared via `FileProvider`) + Import from a picked JSON file, shown as two side-by-side buttons (no paste-JSON field). Sections (Appearance, Backup, About) are `Card`s.
- **Share**: `Recipe.toShareText()` emits only the recipe title and a `Source: <url>` line (omitted when `sourceUrl` is blank); `EXTRA_SUBJECT` carries the title.
