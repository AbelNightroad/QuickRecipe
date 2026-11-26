# Architecture

Cooking Recipes Manager for Android. Manual add + website import, 2-column
grid sorted by Name/Cuisine, two themes (Nord, Catppuccin) switchable in
Settings, dark/light toggle on main, and JSON backup export/import. TDD.

## Stack

- **Kotlin 2.2** + **Jetpack Compose** (Material3, Compose BOM 2025.10).
- **Room 2.8** persistence; **KSP** for Room codegen.
- **DataStore (Preferences)** for theme/mode settings.
- **jsoup** + **kotlinx-serialization** for website import and backup JSON.
- **Coil 3** for image loading (network + local cache); **compose-icons Octicons** (`br.com.devsrsouza.compose.icons.android:octicons`) for app icons.
- Tests: **JUnit4**, **Robolectric** (Room/DAO), **turbine**, **kotlinx-coroutines-test**.

## Directory layout

```
app/src/main/java/com/github/abelnightroad/
  MainActivity.kt                 # sets Compose content to QuickCookingApp
  QuickCookingApplication.kt      # provides repository/prefs/importer singletons
  domain/                        # Recipe (value type + validation); cuisine is a list of free-text tags (comma-separated in the editor, Title-Cased + de-duplicated)
  data/
    db/                        # RecipeEntity, RecipeDao, RecipeMappers, SortKey, AppDatabase
    import/                    # RecipeImporter (iface), JsonLdRecipeImporter, ImportException
    image/                     # CoverImageStore (local cover files), FakeCoverImageStore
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
    main/                       # MainScreen, MainViewModel
    discover/                   # DiscoverScreen (placeholder empty state)
    settings/                  # SettingsScreen, SettingsViewModel
    recipe/                    # RecipeScreen, RecipeEditViewModel, RecipeEditState
```

## Key types

- `Recipe` (`domain`) — `id, title, ingredients, steps, cuisine: List<String>, sourceUrl, imageUrl, localCoverPath, createdAt, updatedAt`; `validate()` rejects blank title/ingredients/steps. `imageUrl` is a remote URL; `localCoverPath` is the absolute path of the downloaded copy (null until fetched) so display prefers the local file over the network.
- `Cuisine` — free-text `String` field on `Recipe` (no enum). Display/sort values are normalized to Title Case via `String.toTitleCase()` (e.g. `"chinese"` → `"Chinese"`); importers and the edit form apply it on entry.
- `Theme` (`theme/Theme.kt`) — sealed interface with `light`/`dark` `ColorScheme`; `availableThemes` + `themeByName`. Add a theme = new file implementing `Theme`.
- `RecipeRepository` — `recipes(sortKey)`, `getById`, `insert`, `update`, `delete`, `exportBackup`, `importBackup` (all `Result`-based).
- `UserPreferencesRepository` — `userPreferences: Flow<UserPreferences>`; `setTheme`, `setDarkMode`.
- `CoverImageStore` (`data/image`) — `save(url): String?` (download to `filesDir/covers/<sha1>.<ext>`, 10s/10MB limits, best-effort), `delete(path)`, `clear()`; `FileCoverImageStore` + `FakeCoverImageStore`.

## Control / data flow

- **Main grid**: `MainViewModel.recipes` = `repository.recipes(sortKey).stateIn(...)`. `MainScreen` renders a 2-column `LazyVerticalGrid`; sort chips switch `SortKey`; dark toggle calls `prefs.setDarkMode`.
- **Add/details/edit**: `RecipeScreen` + `RecipeEditViewModel`. `open(recipe)` shows a recipe read-only (details) when `recipe != null`, or a blank form for new. A bar-edit button (`startEditing`) switches to editable. Manual fields or `importFromUrl()` (injected `fetchHtml` + `JsonLdRecipeImporter`) fill the form; `save()` inserts (new) or updates (edit) and stores the remote `imageUrl` verbatim. `save()` exposes an `isSaving` flag so the Save button disables and shows "Saving…". On process death the `Screen.Recipe` Saver persists the recipe id and `RecipeEditViewModel.open` reloads it.
- **Web import**: `RecipeImporter.parse(html, url)` is routed by `RoutingRecipeImporter` — Instagram URLs go to `InstagramRecipeImporter` (caption split into ingredients/steps), everything else to `JsonLdRecipeImporter` (schema.org `Recipe` from `<script type=application/ld+json>`, incl. `@graph`). A recipe needs a name and at least one of ingredients/steps; missing both throws `ImportException`. Instagram parsing is wrapped so login-walled/JS-rendered pages surface a clear `ImportException` rather than a raw error. `fetchHtml` uses `HttpURLConnection` with a 15s connect/read timeout.
- **Backup**: `BackupSerializer` <-> JSON (with a `version` field; importing a newer version throws a clear error). `RoomRecipeRepository.exportBackup()` reads all rows; `importBackup()` validates every recipe, then atomically replaces the collection inside a Room transaction (`withTransaction { deleteAll(); insertAll }`) so an interrupted import cannot wipe data. Export writes to `cacheDir` and prunes all but the 4 newest backups.
- **Offline covers**: `RecipeEditViewModel.save()` downloads `imageUrl` via `CoverImageStore` before insert/update (inside `isSaving`); unchanged covers are reused, changed/removed ones delete the stale file, download failure falls back to the remote URL. `coverModel(localCoverPath, imageUrl)` (`ui/CoverModel.kt`) prefers an existing local file — used by `RecipeCoverCard` and recipe details. Deleting a recipe deletes its file (`MainViewModel.delete`); a backup import replaces the collection, so `SettingsViewModel` calls `clear()` and re-downloads every restored cover.
- **Theme/mode**: `UserPreferencesRepository` -> `AppTheme` recomposes `MaterialTheme` colors.

## Navigation

- **Navigation**: No Navigation component. `QuickCookingApp` holds a `Screen`
  (`Main`/`Discover`/`Settings`/`Recipe`, in `ui/Screen.kt`) in `rememberSaveable` with a
  `Saver`; an icon-only bottom bar (`ui/BottomNavBar.kt`, Home/Discover/Settings) is passed
  as a slot into each top-level screen's Scaffold; `BackHandler` returns to `Main`.
  `Recipe` is full-screen (no bottom bar). ViewModels are supplied via
  `QuickCookingViewModelFactory` bound to `QuickCookingApplication`.
- **Persistence / migrations**: Room `version = 3` (`localCoverPath` added by `AppDatabase.MIGRATION_2_3`, a manual `ALTER TABLE` — `exportSchema = false` means no schema JSONs, so AutoMigration is unavailable, and there is no migration code for 1 -> 2). Schema uses `@TypeConverters(StringListConverter::class)` to store `ingredients`/`steps` as JSON arrays (no `\n` delimiter, so multi-line entries round-trip safely). There is **no** `fallbackToDestructiveMigration()` — any schema bump must add a real `Migration` or the app will fail to open rather than silently wipe data.
- **UI strings**: all user-facing strings live in `res/values/strings.xml` and are referenced via `stringResource` (no hardcoded literals in composables).

## Testing notes

- Unit tests cover domain, `BackupSerializer`, `JsonLdRecipeImporter`, and the ViewModels (using `FakeRecipeRepository`/`FakeUserPreferencesRepository`/`FakeCoverImageStore`). `FileCoverImageStoreTest` runs on plain JVM (temp dir + fake downloader).
- DAO/repository/migration tests use **Robolectric** + in-memory Room (`Migration2To3Test` builds a v2 table and asserts the `ALTER TABLE` result).
- **Environment gotcha**: the toolchain runs on **JDK 26**. Robolectric's bundled ASM rejects class version 70, so the Robolectric-backed tests (`RecipeDaoTest`, `RoomRecipeRepositoryTest`) fail to *instrument* here. They compile and pass under a JDK <= 21. All non-Robolectric unit tests pass on JDK 26.
- Kotlin bytecode is pinned to JVM 17 (`app/build.gradle.kts`) for Robolectric compatibility.
- The Kotlin serialization **compiler plugin** is applied (not just the runtime lib) so `@Serializable` backup DTOs get serializers.

## Entry points

- `MainActivity` -> `QuickCookingApp` (Main grid).
- Bottom bar: Home (grid) / Discover (placeholder empty state until sources are configured) /
  Settings (theme dropdown, backup Export/Import side-by-side, About card). Dark mode is
  toggled from the Main grid top bar, not Settings. The top bar no longer hosts a settings icon.
- FAB -> `RecipeScreen` (blank add form; re-opening always starts blank). Tapping a card -> read-only details with an edit button.
## Commit conventions

- Commit after **every** discrete change — each feature, fix, chore, or refactor gets its own commit.
- Never add `Co-Authored-By` trailer lines (e.g. `Co-Authored-By: Claude ...`) to commit messages. Commit as the human author only.

## UI conventions

- **Cuisine chips**: `cuisine` is `List<String>` (tag-style, e.g. ["Chinese", "Breakfast"]). Each tag maps deterministically to an accent color via `ui/CuisineColors.kt` (`cuisineColor`), rendered as one chip per tag on list cards and recipe details.
- **App icon**: adaptive `ic_launcher` foreground/background; foreground art is `cookbook_app.png` rasterized per density under `res/mipmap-*`.
- **Icons**: Octicons (`compose.icons.Octicons`, e.g. `Octicons.Gear16`, `Octicons.Plus16`, `Octicons.Share16`, `Octicons.Trash16`, `Octicons.Pencil16`, `Octicons.Image16`) is used app-wide. Material icons are reserved for standard system affordances (back, check/save).
- **Main grid**: `FloatingActionButton` (+) adds a recipe; grid has bottom padding so the FAB never overlaps cards. Cards are the shared `ui/RecipeCoverCard` (Home + Discover): fixed 160.dp cover (placeholder when no image), title ≤ 2 lines with ellipsis, cuisine tags on one scrollable row; long-press opens a context `DropdownMenu` anchored at the touch point with **Share** (plain-text `Intent`) and **Delete** (confirm dialog).
- **Recipe details**: App Bar shows the title; no duplicate title below the cover image. In edit mode, tapping the cover image (or a "Set cover image" button when none) opens a dialog to enter an image URL.
- **Settings**: backup = Export (writes JSON to `cacheDir`, shared via `FileProvider`) + Import from a picked JSON file, shown as two side-by-side buttons (no paste-JSON field). Sections (Appearance, Backup, About) are `Card`s.
- **Share**: `Recipe.toShareText()` builds a plain-text summary (title, cuisine, source, ingredients, numbered steps).
