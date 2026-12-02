# QuickCooking

A Jetpack Compose Android app for managing cooking recipes: add them manually,
import them from websites, or discover new ones — everything, including cover
images, stays available offline after saving.

## Features

- **Home** — 2-column recipe grid sorted by name or cuisine; tap for details,
  long-press to share or delete. The + button opens a menu: **Manual** entry
  (title, ingredients, steps, notes, yields/prep/cook times, cuisine), or
  **Import** by pasting a recipe URL into a dialog — parsed, cover downloaded
  and saved straight to your collection.
- **Discover** — first-page recipe listings from six culinary sites (Recipe Tin
  Eats, Serious Eats, Aaron and Claire, America's Test Kitchen, Pinch of Yum,
  The Feed Feed); one tap fetches
  the full page, parses the recipe (schema.org JSON-LD) and saves it — cover
  image included — into your collection. The grid mixes and shuffles all sites
  together; a failing site never blanks the others, and pull-to-refresh reloads.
- **Import** — paste a recipe URL (FAB → **Import**; Instagram captions or any
  JSON-LD recipe page). Notes are picked up too: from the `recipeNotes` JSON-LD
  property, or from a "Notes"/"Tips" heading in the article body. Broken float
  fractions from sites (`0.66666668653488`) are repaired to `2/3` at import.
  Instagram reels import
  their caption's recipe sections and get a cover frame (og:image, with the embed
  frame as fallback).
- **Offline covers** — every cover is downloaded at save time and read from
  local storage afterwards, so browsing needs no network (airplane-mode safe).
- **Themes** — Nord, Catppuccin and Everforest, with a light/dark toggle,
  persisted via DataStore.
- **Backups** — JSON export/import; covers are re-downloaded after an import.
- **Share to app** — send any text containing a recipe link to QuickCooking from
  the Android share sheet; the app opens the import dialog prefilled and starts
  the import right away (a text with no link shows a snackbar instead).
- **Auto-update** — checks the project's GitHub releases at most once every
  15 days (plus a manual **Check for updates** button in Settings → About) and
  offers to download and install the newer APK.

## Build & test

Requires a JDK (bytecode is pinned to JVM 17 for Robolectric compatibility).
There is no `gradlew` script — invoke the wrapper jar directly:

```sh
make build      # release APK -> app/build/outputs/apk/release/QuickCook-<sha>.apk
make test       # full unit suite (Robolectric-backed tests need JDK <= 21)
make test-fast  # non-Robolectric subset — green on any modern JDK
make install    # debug build to a connected device
```

## Documentation

- [`ARCHITECTURE.md`](ARCHITECTURE.md) — modules, data/control flow, testing
  notes, UI and commit conventions.
- [`PLAN.md`](PLAN.md) — the tracked implementation plan (bottom nav, offline
  covers, uniform cards, Discover) with completion checkboxes.

## Credits

App icons (Home, Discover, Settings, light/dark toggle, edit and import) are from
[Flaticon](https://www.flaticon.com/) and used under the Flaticon Free License
(attribution required) — see the certificate in [`svg/license.pdf`](svg/license.pdf)
and the per-icon author links in [`svg/credits`](svg/credits):

- Home — [Dave Gandy](https://www.flaticon.com/free-icons/home)
- Discover — [kerismaker](https://www.flaticon.com/free-icons/discover)
- Settings (gears) — [sonnycandra](https://www.flaticon.com/free-icons/gears)
- Light toggle (sunny) — [Erix](https://www.flaticon.com/free-icons/sunny)
- Dark toggle (crescent) — [Icongeek26](https://www.flaticon.com/free-icons/crescent)
- Edit — [Arkinasi](https://www.flaticon.com/free-icons/edit-text)
- Import — [Afian Rochmah Afif](https://www.flaticon.com/free-icons/import)
- Share (paper plane) — [Yudhi Restu](https://www.flaticon.com/free-icons/paper-plane)
