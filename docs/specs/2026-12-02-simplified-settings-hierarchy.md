# Simplified, layered settings for language learners

## Status

Approved for implementation. Owner request 2026-12-02: improve the interface, organize and
simplify settings so everything is as simple and purposeful as possible for learning a language
by watching YouTube. The owner chose app-wide scope, reorganizing with advanced items hidden, and
asked for the Study APK to be published after verification. No new approval round is needed.

## Context / problem

The single settings page (`ui/SubtitleSettingsDialog.kt`) is reached from the drawer, the subtitle
panel gear (tap and long press), the floating button, and the AI assistant panel. It puts three
cards and **eleven** expandable sections on one long scroll, mixing daily learning controls
(languages, reading, translation, word learning) with rarely touched configuration (TV layout,
panel fine-tuning, accounts, ads, updates, AI keys). A learner who only wants to change the
subtitle language or the translation engine has to scroll past technical groups to find them.

Nothing is broken; the problem is information hierarchy. The app's main player already shows only
the video and subtitles, so the clutter is concentrated in this one shared settings system.

## Goals

- A learner sees only the settings that matter for watching and understanding a video on first
  open; technical groups are one deliberate tap away.
- Every existing setting, preference key and behavior stays available — nothing is deleted.
- All entry points keep opening the same reorganized page, and page memory keeps working.

## Non-goals

- No changes to playback, caption discovery, translation engines, AI behavior or the single WebView.
- No changes to the main player, drawer items, onboarding or study screens; they are already focused.
- No deletion of owner-requested features or their specs; no test is skipped, disabled or loosened.
- No new preference for advanced visibility (it stays in the in-memory page place).
- No Gradle version constant, tag or workflow change.

## User-visible behavior

- **Before:** all eleven "More settings" section headers are visible at once, in a fixed order.
- **After:** the page keeps the Languages, Reading and Default view cards at the top. Under the
  existing "More settings" heading come the three learning sections a learner actually adjusts:
  Captions & translation, Word learning, Study tools. A new collapsed "Advanced settings" card
  holds the other eight sections: Layout & format, Colors & theme, Overlay & fullscreen,
  YouTube tabs, Ads & sponsors, App updates, Android TV (beta), AI assistant.
- **Advanced card.** Collapsed on a fresh open. Tapping it expands it; inside it, sections behave
  exactly as today (one open at a time). Collapsing it closes the inner section too. All section
  titles, summaries, icons and test tags stay the same.
- **Shortcuts.** A long press on the subtitle gear still opens Layout & format, and opening AI
  settings from the translation row still lands on the AI assistant section: both auto-expand the
  advanced card and scroll to the target.
- **Page memory.** Reopening Settings within three minutes restores the advanced card's expanded
  state along with the open section and scroll offset. After three minutes or an app restart the
  page starts with advanced collapsed.

## Technical constraints / invariants

- Keep the exactly-one-WebView and all caption/playback invariants
  ([tech-stack](../project/tech-stack.md#architecture-invariants)) untouched: this is a UI-only change.
- All eleven `MoreSettingsSection` keys, titles and summaries are kept. `SettingsSectionsTest`
  checks unique keys; `AiAssistantPromptTest` checks the assistant guide names every section title.
- English strings asserted by Compose tests stay byte-identical: "Dual-subtitle settings",
  "Default view", "Transcript panel", "Scroll-friendly overlay", "More settings",
  "Portrait panel position" and the pronunciation-volume labels.
- New strings go in `values/strings_settings.xml` and all eight translated folders
  (`AppLanguageTest`, lint `MissingTranslation`). Colors come from `MaterialTheme.colorScheme`.
- Keep the existing `SettingsPageMemory` mechanism and 3-minute freshness rule.

## Proposed approach / plan

1. `ui/SettingsPageMemory.kt`: add `advancedExpanded` to `SettingsPagePlace`; add a small
   `internal fun isAdvancedSection(section)` and make `placeOnOpen` force expansion when a shortcut
   jumps to an advanced section.
2. `ui/SubtitleSettingsDialog.kt`: keep the three top cards and "More settings" heading; render the
   three learning sections, then a new advanced card built on the existing `SettingsExpandableCard`
   containing the other eight sections. Add one `openSection` helper so section taps, the
   translation→AI link and jump shortcuts all expand advanced when needed. Save/restore the flag
   through `SettingsPageMemory`.
3. Add `settings_advanced_title` / `settings_advanced_summary` in nine languages.
4. Adapt (never loosen) the instrumented tests that open advanced sections by expanding the card
   first; add a shared test helper. Update `SettingsPageMemoryTest` for the new field and add small
   unit tests for advanced-section classification and jump behavior.

## Acceptance criteria

- [ ] Fresh Settings open shows the three top cards and three learning sections; advanced sections
      are absent until `settings_advanced` is tapped.
- [ ] Tapping `settings_advanced` reveals all eight advanced sections; each still opens/collapses
      as before and the test tags `settings_section_*` are unchanged.
- [ ] Jump shortcuts to Layout and to AI settings expand advanced and reach the target section.
- [ ] Reopening within three minutes restores advanced expanded state, open section and scroll.
- [ ] No setting, preference key or feature is removed; all existing unit and instrumented tests
      pass after the adaptation described in the plan.
- [ ] Required validation below has recorded evidence.

## Validation plan

| Category | Command/scenario and expected result | Environment / applicability |
| --- | --- | --- |
| Unit tests | `./gradlew testDebugUnitTest` incl. `SettingsSectionsTest`, `SettingsPageMemoryTest`, `AiAssistantPromptTest`, `AppLanguageTest` | Local JDK 17 |
| Android lint/build | `./gradlew formatCheck complexityCheck lintDebug assembleDebug assembleDebugAndroidTest` | Local JDK 17 |
| Managed-device/emulator | `SettingsPageMemoryUiTest`, `LearningPlayerUiTest`, `TranslationPositionAndThemeUiTest`, `AppNoticesUiTest`, `AppUpdateUiTest`, `AiAssistantPanelUiTest`, `StudyToolsUiTest`, `OnlineTranslationUiTest` pass | Managed API 36 AOSP x86_64 with swiftshader, `--no-parallel --max-workers=2` |
| Physical-device/manual | Not available to this agent; owner may check the reorganized page on a phone | Owner's phone, Study APK |
| Live YouTube | Not applicable — no caption/playback code changed | — |
| Documentation/process | `python3 -m unittest discover -s tools/tests -p 'test_*.py' -v` unchanged by this change | Local |

## Risks / edge cases

- Collapsing advanced while one of its sections is open must clear `openSection`, otherwise reopening
  advanced appears to have a section expanded that the user cannot see.
- The jump scroll waits for the target section to be composed; auto-expanding advanced before that
  wait keeps long-press shortcuts working.
- Restoring `advancedExpanded` changes the page height, so the saved scroll offset may clamp; this
  is the same behavior as an inner section already being open.
- The AI guide test depends on section titles, not on their position; renaming a title would break it.

## Release intent

Study channel: owner asked to publish `study-X.Y.Z.N` after the commit, push and manual Android
build verification. This is a user-facing APK change and uses the default Study intent; no Gradle
version constant is edited.

## Implementation result

_Filled after implementation._

## Validation result

_Filled after validation; passed / failed / not run are distinguished explicitly._
