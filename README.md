# What to Wear

[![Tests](https://github.com/Thomas-Richardson/what-to-wear/actions/workflows/tests.yml/badge.svg)](https://github.com/Thomas-Richardson/what-to-wear/actions/workflows/tests.yml)

What to Wear is an Android app that tells you what to wear today from the weather, and learns from what you actually wore and how it felt. Richie built it for his own Pixel 8a, with Claude Code writing the code, as practice at building an app with AI. It keeps its logs in a note in his Obsidian vault, so he can read them on his Mac and point Claude at them.

The reasons behind each design choice are in [docs/why.md](docs/why.md).

## What the app does

The **Today** tab finds where you are (through Google's location service, which uses Wi-Fi, phone masts and GPS, or Android's own sources on phones without it), gets the hour-by-hour forecast and suggests an outfit for the rest of the day (until 10pm) or the next 3 hours. It dresses you for the "feels like" temperature, which allows for wind and humidity, and leans towards the coldest part of the time you're out. It adds a rain jacket or umbrella when rain is likely, sunglasses when it's sunny, and gloves and a scarf when it's cold. Under the suggestion it says why, for example "Last time it felt like 11°C (Sat 31 Oct in San Francisco) you wore this and it felt just right." Swipe the outfit sideways to see up to four more that would also suit the day: other outfits that felt just right in weather like this, then other combinations about as warm as you like. Each card says why it's there, the diamonds underneath show which card you're on, and **Log what I wore** starts from the card showing. If it can't find you, it says which step failed (no permission, location switched off, or no reading) and offers the fix, or you can pick a place.

If the weather service doesn't answer, the app tries twice more by itself, a second and then three seconds later. If it still gets nothing, the Today tab shows the last forecast it saved for that place, as long as it still covers today, with a line saying it's an older forecast and from when. Without a saved forecast, the message says what actually went wrong: the phone is offline, the service isn't answering, or the service turned the request down.

The **Log** tab records what you wore and how it felt. "When" defaults to **Now**, which uses the weather for the last hour and this one. You can also pick today, yesterday or any day up to three months back, and a part of the day (morning, afternoon, evening or all day). You tick your clothes, which are pre-filled if you tapped "Log what I wore" on the Today tab, and rate how it felt on a 1 to 5 scale: 1 way too cold, 2 too cold, 3 just right, 4 too warm, 5 too hot. Each group of clothes has an **Add your own** button for anything that isn't listed. Instead of ticking, you can **fill in with AI**: take or choose a photo of what you're wearing, or describe it in your own words ("tweed jacket, chinos, my pea coat"). OpenAI's gpt-6.1-terra ticks the matching clothes, says if it's unsure of anything, and offers a "＋ Add" button for clothes that aren't on the list. You check the ticks and save as usual. When you describe the outfit, your own words go in the note's "What I wore" column and the app's reading in "Counted as". The quick-log window from the widget has the same buttons. The app looks up the weather for that time and place itself.

The **home-screen widget** shows today's suggestion, or what you logged if you've already logged today, with five buttons for the 1 to 5 scale. Tapping a number opens a small window over the home screen with that score picked and the clothes already ticked. Tap **Save** and the log goes into your note without the app opening. Tapping the suggestion opens the app. To add the widget, hold your finger on an empty part of the home screen, tap **Widgets**, find What to Wear and tap **Add**.

The **reminder** is a notification at 5pm on days you haven't logged yet: "How does your outfit feel?" Tapping it opens the same window. Android asks once for permission to show notifications, and the reminder can be switched off on the History tab.

The **History** tab lists every log, newest first, then the rows from before the app existed. It shows what the app has learnt (the outfit it would pick on a dry day at 5°C, 12°C and 20°C), your own clothes, and which note the logs live in.

## Where the data lives

The logs live in one place only: the note "How do I feel at different temperatures" in Richie's Main Obsidian vault. Obsidian Sync keeps the note on both his phone and his Mac. The app reads the whole table, adds one line when you save a log and removes one line when you delete one. Everything else in the note stays exactly as it was. If the note can't be read, for example because it was renamed or moved, the app says so and refuses to save anywhere else until you connect it again. If the table looks damaged (two heading rows, or the same column twice), the app says so and won't change the note until it's fixed. That happened once, on 1 November 2026, when the phone and the Mac changed the note at nearly the same moment and Obsidian Sync kept both versions of the table.

Richie's own four columns come first, as they always have. The app's six columns follow them.

| Column | Who fills it | What it holds |
| --- | --- | --- |
| Temperature | Richie or the app | The real air temperature, in whole degrees |
| wind? | Richie or the app | Y or N |
| What I wore | Richie or the app | His own words, or the app's names for the clothes |
| How I felt | Richie or the app | His own words, or the app's label plus any note |
| Score | The app (or the note-temperature skill) | 1 to 5, as above |
| Counted as | The app (or the skill) | The app's names for the clothes, when "What I wore" uses other words. Clothes in "(+ …)" weren't written down and are assumed. |
| Feels like °C | The app | The feels-like temperature the app dresses for. If blank, the app works it out from Temperature and wind. |
| Date | The app (or the skill) | YYYY-MM-DD, then a time (14:35) or a part of the day |
| Place | The app | Where the log was made |
| Weather | The app | Words such as "Clear", "Rain" or "Partly cloudy, rain likely" |

A row teaches the app only if it has a Score and clothes the app recognises. The History tab says how many rows it can't use yet. The rows written before the app existed have no date, so each counts as half a log and never fades. Newer logs count for more the more recent they are.

Until the note is connected, the app keeps logs in its own private file. Connecting the note moves those logs into it and retires the file, so only one copy is ever in use. Your own clothes are kept in a small private file on the phone, not in the note.

## How it learns

The learning is deliberately simple, so every suggestion can be explained. The code is in `app/src/main/java/com/richie/whattowear/model/Recommender.kt`.

1. **Reusing a day that felt right.** If a dated log within 2°C of today's feels-like temperature (and the same rain or no rain) felt just right, the app suggests that outfit again and names the day.
2. **How warm you like to be.** Every item has a rough warmth score: a T-shirt is 1, a gilet 1.5, a blazer 2 and a warm coat 4. The app fits a straight line of "warmth you were comfortable in" against feels-like temperature. A score of 3 says that warmth suited that temperature. A 2 says you wanted a bit more (about 1 point) and a 1 a lot more (about 2.5). A 4 and a 5 work the same way in the other direction. The line starts from a generic guess that counts as three made-up logs, so a handful of real logs only nudge it.
3. **When you'll wear things.** Shorts are only suggested from a feels-like 19°C, a warm coat at 10°C and below, a puffer at 7°C and below, and hats, scarves and gloves at 6°C and below, until a "just right" log shows otherwise. Hats, scarves and gloves go on whenever it's cold enough for them, even if the outfit is warm enough without them.
4. **What you wear.** Items that appear in your logs are preferred, and items that never appear are almost never suggested. Rain gear costs extra on dry days unless you often wear it anyway.

For each suggestion the app tries every sensible combination (one top, an optional layer, an optional jacket, bottoms, optional leggings, the cold-weather extras and an umbrella if needed) and picks the one closest to the warmth you want.

The other cards on the Today tab (`Recommender.suggestions`) come from the same pieces. First come outfits from dated logs within 2°C (same rain or not) that felt just right, newest first. Then come rows from before the app, closest temperature first. Last come the next-best combinations from the search above. Each card must differ from the ones before it in at least one of top, layer, jacket, bottoms or leggings, and the made-up ones first try to differ in two. A made-up card must be about as warm as the best one (within 0.6 warmth points of what you like, or as close as the best gets on a bitter day) and must not bring in clothes you've never logged. An outfit from a past day is skipped if you wore it again later in similar weather and it didn't feel just right. There are at most five cards.

Richie's note records the real temperature, but the app works in feels-like. `analysis/calibrate_note_temperatures.py` measures the gap from a year of Manchester weather: feels-like is about 2°C below the real temperature on a calm 10°C day and about 4°C below on a windy one. The graphs it draws are in `analysis/`.

## Installing and updating on the phone

The app isn't on the Play Store. Each version is published on this repository's [Releases page](https://github.com/Thomas-Richardson/what-to-wear/releases) as `what-to-wear-<version>.apk`, and Richie also keeps a copy called `What to Wear.apk` in his Google Drive.

1. On the phone, open the file and tap **Install**.
2. The first time, Android blocks installs from that app (Drive or Chrome). Tap **Settings**, turn on **Allow from this source**, go back and tap **Install**.
3. If Google Play Protect warns about an unknown app, tap **More details**, then **Install anyway**.
4. Open the app, allow location **while using the app**, and tap **Connect my note**. Pick "How do I feel at different temperatures" from the vault folder.
5. To use **fill in with AI**, paste an OpenAI key on the History tab (see Privacy below).

From version 0.11, updating is a button: **History › Updates › Check for updates**, then **Install version …** if there's a newer one. The first time, Android asks you to let What to Wear install apps: turn on **Allow from this source**, come back and tap Install again. Android then asks you to confirm the update. It may skip that question for later updates, because the app installed the current version itself; Android decides.

Updating keeps your logs and your own clothes. Updates only install over the existing app if they're built on the same computer as the first install, because Android checks that each update is signed with the same key. The key is `~/.android/debug.keystore` on Richie's Mac. Uninstalling the app doesn't touch the note, but it deletes your own clothes and the app's connection to the note.

## Building and testing

The app is written in Kotlin with Jetpack Compose (Android's current way of building screens). It needs Java 17 and the Android SDK. On Richie's Mac these came from Homebrew: `brew install openjdk@17` and `brew install --cask android-commandlinetools`.

```bash
cd ~/Documents/"What to wear app" && ./build-and-install.sh
```

That builds `What to Wear.apk` in the project folder, and installs it if a phone is plugged in with USB debugging on. To run the tests:

```bash
cd ~/Documents/"What to wear app" && ./gradlew testDebugUnitTest
```

There are 113 tests, in `app/src/test`, and none of them goes online:

| Kind | Files | What they check |
| --- | --- | --- |
| Outfit logic | `RecommenderTest`, `OutfitRulesTest`, `QuickLogTest`, `CustomClothingTest` | Learning from logs, plus rules that must hold for every card in any weather from -8°C to 32°C: one top and one pair of bottoms, never two jackets, rain gear exactly when it rains, colder never means less warmth, every card a different outfit and never more than five |
| Your note | `NoteTableTest`, `NoteDetailsTest`, `RealNoteTest` | Adding or removing a log changes exactly one line, odd table shapes are read safely, a table doubled by Obsidian Sync or a garbled heading is caught, a row with more cells than headings is left out, and logs move into the note unchanged |
| Updates | `UpdateCheckTest` | Reading GitHub's "latest release" reply (a real one, saved), only ever downloading from this repository, and comparing version numbers as numbers |
| Weather outages | `WeatherOutageTest` | Trying again when the service stalls (but not when it turns a request down), using the saved forecast only for the same place while it covers today, and messages that say what really went wrong |
| Weather | `WeatherParsingTest`, `NowTest`, `FeelingTest` | Real replies from the weather service, saved in `app/src/test/resources` (Manchester over the weekend the clocks went back), checked against figures worked out separately |
| Screens and widget | `ScreensTest`, `WidgetTest` | Tapping the 1 to 5 buttons, swiping between outfit cards and logging the one showing, the Log tab's Now choice, adding your own clothes, the quick-log window, the reminder switch and its 5pm timing, and what the widget shows |

The screen tests run on Robolectric, a tool that imitates an Android phone inside an ordinary test, so they need no emulator. `RealNoteTest` reads Richie's actual note from `~/Documents/Main` and skips itself on any other computer, so the repository never needs a copy of his data. GitHub runs every test whenever code is pushed (the badge at the top shows the latest result). The first run on a new computer downloads Robolectric's files, which takes a few minutes.

For trying the app without a phone there is an emulator (a pretend phone on the Mac) called `Pixel8a_test`, set up as a Pixel 8a. Start it with `/opt/homebrew/share/android-commandlinetools/emulator/emulator -avd Pixel8a_test`. The emulator has no Wi-Fi location, so give it one with `adb emu geo fix -122.4194 37.7749` while the app is looking.

| Where | What it does |
| --- | --- |
| `model/Recommender.kt` | Works out what to wear and learns from the logs |
| `model/NoteTable.kt` | Reads and edits the table in the note, one line at a time |
| `model/Clothing.kt` | The clothes, their warmth scores and your own clothes |
| `model/Weather.kt` | Hour-by-hour weather and the summary the app dresses for |
| `model/LogRow.kt` | Turns a new log into a row for the note |
| `data/NoteStore.kt` | Opens the note on the phone through Android's file picker |
| `data/WeatherClient.kt` | Gets forecasts and place names from Open-Meteo, trying up to three times |
| `model/WeatherTrouble.kt` | When to try again, and what to tell you when the weather service misbehaves |
| `model/SavedForecast.kt`, `data/ForecastStore.kt` | The last forecast, kept for when the weather service is down |
| `ui/` | The Today, Log and History tabs, and the quick-log window |
| `ui/OutfitCards.kt` | The outfit cards you swipe through on the Today tab |
| `ui/Theme.kt` | Richie's branding: colours, the Jost font, corner shapes, the gold divider and the 1 to 5 colours |
| `update/` | The update button: checks GitHub, downloads the new version and hands it to Android's installer |
| `QuickLogActivity.kt` | Opens the quick-log window over the home screen, from the widget or the reminder |
| `widget/` | The home-screen widget, the job that refreshes its suggestion every two hours, and its redraw after an update |
| `reminder/Reminders.kt` | The 5pm reminder |
| `data/Logs.kt` | Loads the logs the same way for the app, the widget and the reminder |
| `model/OutfitReader.kt` | The instructions sent to the AI, and checking its answer |
| `data/AiClient.kt` | Sends a photo or description to OpenAI, and shrinks photos first |
| `ui/AiFill.kt` | The photo and describe buttons on the Log tab and in the quick-log window |
| `analysis/` | The calibration script and its graphs |

## Look

The app uses Richie's own branding: minimal 1920s–30s Art Deco in navy, burgundy, forest green, ivory and gold, set in [Jost](https://fonts.google.com/specimen/Jost), a free font modelled on Futura. It follows the phone's light or dark mode. The 1 to 5 buttons run cold to hot: navy, slate, forest green, gold, burgundy. Everything is defined in `ui/Theme.kt`, and the widget uses the same colours.

## Privacy

There are no accounts and no server of its own. The weather comes from [Open-Meteo](https://open-meteo.com), which needs no key, and gets your rough location (or a place you searched for). The app asks for approximate location only.

When you use **fill in with AI**, the photo (shrunk to 1024 pixels on its longest side) or your description goes to OpenAI, along with the list of clothes. That happens only when you tap a button. The app deletes the photo straight after sending it and keeps only the ticks. OpenAI's own data policies apply to what it receives.

The OpenAI key is one Richie pastes on the History tab. It's kept only in the app's private storage on the phone, so it's never in this repository or in the app file, and the app file can be published. A key made just for this app, with a spending limit, is safest. Without a key, the AI buttons say to add one.

**Check for updates** asks GitHub's public API for this repository's newest release, only when tapped, and downloads only files attached to this repository's releases. Android also checks that any update is signed with the same key as the installed app.

## Status

Version 0.13, November 2026. Richie's measure of success: it feels effortless to remember to log, and he has logged 20 to 30 entries. Ideas not yet built are listed at the end of [docs/why.md](docs/why.md).

## Licence and credits

MIT licence (see `LICENSE`). Weather data by [Open-Meteo.com](https://open-meteo.com), under the CC BY 4.0 licence. The Jost font is by the Jost Project Authors, under the SIL Open Font License 1.1 (`third_party/Jost-OFL.txt`). The code was written by Claude Code (Anthropic) under Richie's direction.
