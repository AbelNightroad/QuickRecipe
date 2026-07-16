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
  domain/                        # Recipe (value type + validation); cuisine is free text
  data/
    db/                        # RecipeEntity, RecipeDao, RecipeMappers, SortKey, AppDatabase
    import/                    # RecipeImporter (iface), JsonLdRecipeImporter, ImportException
    repository/                # RecipeRepository (iface), RoomRecipeRepository, FakeRecipeRepository
    settings/                 # UserPreferences, UserPreferencesRepository, FakeUserPreferencesRepository
    backup/                   # BackupSerializer (JSON <-> List<Recipe>)
  theme/                        # Theme (sealed iface), NordTheme, CatppuccinTheme (one file each)
  ui/
    theme/AppTheme.kt        # resolveColorScheme + AppTheme composable
    QuickCookingApp.kt        # state-based nav (sealed Screen), wires ViewModels
    QuickCookingViewModelFactory.kt
    main/                       # MainScreen, MainViewModel
    settings/                  # SettingsScreen, SettingsViewModel
    recipe/                    # RecipeScreen, RecipeEditViewModel, RecipeEditState
```

## Key types

- `Recipe` (`domain`) — `id, title, ingredients, steps, cuisine, sourceUrl, imageUrl, createdAt, updatedAt`; `validate()` rejects blank title/ingredients/steps. `imageUrl` is a remote URL that is downloaded to the app cache dir on save.
- `Cuisine` — free-text `String` field on `Recipe` (no enum; imported free text preserved as-is).
- `Theme` (`theme/Theme.kt`) — sealed interface with `light`/`dark` `ColorScheme`; `availableThemes` + `themeByName`. Add a theme = new file implementing `Theme`.
- `RecipeRepository` — `recipes(sortKey)`, `getById`, `insert`, `update`, `delete`, `exportBackup`, `importBackup` (all `Result`-based).
- `UserPreferencesRepository` — `userPreferences: Flow<UserPreferences>`; `setTheme`, `setDarkMode`.

## Control / data flow

- **Main grid**: `MainViewModel.recipes` = `repository.recipes(sortKey).stateIn(...)`. `MainScreen` renders a 2-column `LazyVerticalGrid`; sort chips switch `SortKey`; dark toggle calls `prefs.setDarkMode`.
- **Add/details/edit**: `RecipeScreen` + `RecipeEditViewModel`. `open(recipe)` shows a recipe read-only (details) when `recipe != null`, or a blank form for new. A bar-edit button (`startEditing`) switches to editable. Manual fields or `importFromUrl()` (injected `fetchHtml` + `JsonLdRecipeImporter`) fill the form; `save()` inserts (new) or updates (edit) and caches the image locally.
- **Web import**: `RecipeImporter.parse(html, url)` is routed by `RoutingRecipeImporter` — Instagram URLs go to `InstagramRecipeImporter` (caption split into ingredients/steps), everything else to `JsonLdRecipeImporter` (schema.org `Recipe` from `<script type=application/ld+json>`, incl. `@graph`). Missing data throws `ImportException`, surfaced as an error in `RecipeScreen`.
- **Backup**: `BackupSerializer` <-> JSON; `RoomRecipeRepository.exportBackup()` reads all rows; `importBackup()` replaces the collection (`deleteAll` + insert).
- **Theme/mode**: `UserPreferencesRepository` -> `AppTheme` recomposes `MaterialTheme` colors.

## Navigation

No Navigation component. `QuickCookingApp` holds a `Screen` (`Main`/`Settings`/`Recipe`) in `rememberSaveable` with a `Saver`; `BackHandler` returns to `Main`. ViewModels are supplied via `QuickCookingViewModelFactory` bound to `QuickCookingApplication`.

## Testing notes

- Unit tests cover domain, `BackupSerializer`, `JsonLdRecipeImporter`, and the three ViewModels (using `FakeRecipeRepository`/`FakeUserPreferencesRepository`).
- DAO/repository tests use **Robolectric** + in-memory Room.
- **Environment gotcha**: the toolchain runs on **JDK 26**. Robolectric's bundled ASM rejects class version 70, so the Robolectric-backed tests (`RecipeDaoTest`, `RoomRecipeRepositoryTest`) fail to *instrument* here. They compile and pass under a JDK <= 21. All non-Robolectric unit tests pass on JDK 26.
- Kotlin bytecode is pinned to JVM 17 (`app/build.gradle.kts`) for Robolectric compatibility.
- The Kotlin serialization **compiler plugin** is applied (not just the runtime lib) so `@Serializable` backup DTOs get serializers.

## Entry points

- `MainActivity` -> `QuickCookingApp` (Main grid).
- Settings (top bar) -> `SettingsScreen` (theme dropdown, backup Export/Import side-by-side, About card). Dark mode is toggled from the Main grid, not Settings.
- FAB -> `RecipeScreen` (blank add form; re-opening always starts blank). Tapping a card -> read-only details with an edit button.
## Commit conventions

- Commit after **every** discrete change — each feature, fix, chore, or refactor gets its own commit.
- Never add `Co-Authored-By` trailer lines (e.g. `Co-Authored-By: Claude ...`) to commit messages. Commit as the human author only.

## UI conventions

- **Cuisine chips**: each cuisine string maps deterministically to an accent color via `ui/CuisineColors.kt` (`cuisineColor`), used on list cards and recipe details.
- **App icon**: adaptive `ic_launcher` foreground/background; foreground art is `cookbook_app.png` rasterized per density under `res/mipmap-*`.
- **Icons**: Octicons (`compose.icons.Octicons`, e.g. `Octicons.Gear16`, `Octicons.Plus16`, `Octicons.Share16`, `Octicons.Trash16`, `Octicons.Pencil16`, `Octicons.Image16`) is used app-wide. Material icons are reserved for standard system affordances (back, check/save).
- **Main grid**: `FloatingActionButton` (+) adds a recipe; grid has bottom padding so the FAB never overlaps cards. Recipe cards show an optional image cover (160.dp, same size as details); long-press opens a context `DropdownMenu` anchored at the touch point with **Share** (plain-text `Intent`) and **Delete** (confirm dialog).
- **Recipe details**: App Bar shows the title; no duplicate title below the cover image. In edit mode, tapping the cover image (or a "Set cover image" button when none) opens a dialog to enter an image URL.
- **Settings**: backup = Export (writes JSON to `cacheDir`, shared via `FileProvider`) + Import from a picked JSON file, shown as two side-by-side buttons (no paste-JSON field). Sections (Appearance, Backup, About) are `Card`s.
- **Share**: `Recipe.toShareText()` builds a plain-text summary (title, cuisine, source, ingredients, numbered steps).
