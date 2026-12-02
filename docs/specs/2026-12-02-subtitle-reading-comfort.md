# Subtitle reading comfort: one emphasis for the read pair, a visible spoken word

## Status

Approved for implementation. Owner request 2026-12-02: as SA/BA/PO, make the end-user subtitle
reading experience as good as it can be, with full authority over code and docs. This is the first
reading-focused change after the settings hierarchy; it stays inside the existing one-WebView and
translation architecture.

## Context / problem

The player already marks the row being read with a border and a stronger container, but the two
lines of that row disagree:

- The original line becomes `SemiBold` while the translation stays `Normal`, so the pair reads as a
  spoken line plus a quieter caption instead of one bilingual sentence.
- Karaoke highlights the spoken word with a color and an underline only. On a bright or busy video
  frame that word can disappear, especially when the user's highlight color is close to the
  original text color.
- "Caption format" (short paired phrases or whole sentence) is a core reading decision, but the
  settings hierarchy had left it inside Advanced settings → Layout & format.

## Goals

- The translation of the row being read carries the same emphasis as its original.
- The spoken word stays visible over any video frame without hiding part-of-speech colors.
- Caption format is reachable in the always-visible Reading card.
- No layout jump when the active row moves; no second player, WebView or translation path.

## Non-goals

- No change to caption discovery, translation engines, playback, the single WebView or AI behavior.
- No change to `READ_PAIR_FOCUS_SCALE` or the owner fix that keeps the paired-reading focus at 1.0x
  with no weight change, so the pair never reflows as the focus moves.
- No font-size change for the translation line without a visual check on a device.
- No new preference, setting or string.

## User-visible behavior

- **Read pair.** Both the original and the translation of the active row use `SemiBold`; inactive
  rows stay `Normal`. Line height is unchanged, so the row does not grow.
- **Spoken word.** Without word-learning POS colors, the spoken word keeps the highlight color and
  underline and gains a soft background tint at 22% alpha. With POS colors on, it keeps the clean
  underline only, so grammar colors are not mixed with a second background.
- **Settings.** "Caption format" moves from Advanced → Layout & format into the Reading card, right
  after the text-size slider. The Layout section keeps panel position, third line, landscape split
  and its hint.

## Technical constraints / invariants

- One shared weight helper (`subtitleLineWeight`) feeds both subtitle lines, so they cannot drift.
- The soft tint is part of the same `SpanStyle` as the existing color and underline; no extra span
  and no layout change.
- `SPOKEN_WORD_BACKGROUND_ALPHA` is a named constant, asserted by the unit test.
- All strings stay in `strings_settings.xml`; no new string is needed for this change.
- The settings page keeps its advanced-section classification and page memory; only the position of
  an existing control changes.

## Acceptance criteria

- [ ] The active row's translation uses the same weight as its original; inactive rows stay normal.
- [ ] The spoken word without POS colors has highlight color, underline and a 22%-alpha background.
- [ ] The spoken word with POS colors still has underline only and no background.
- [ ] Caption format is visible in the Reading card without opening Advanced settings.
- [ ] Layout & format no longer duplicates caption format.
- [ ] No test is skipped, disabled or loosened; required validation below has recorded evidence.

## Validation plan

| Category | Command/scenario and expected result | Environment / applicability |
| --- | --- | --- |
| Unit tests | `./gradlew testDebugUnitTest --tests "duosub.study.ui.SubtitleWordHighlightTest"` passes, including the new weight and background assertions | CI JDK 17 (no local Android SDK) |
| Formatting | `./gradlew formatReport` then `python3 tools/check_format_ratchet.py` reports no new violation | Local, passed |
| Android lint/build | `./gradlew formatCheck complexityCheck lintDebug assembleDebug assembleDebugAndroidTest` | Manual Android build workflow |
| Managed-device/emulator | `SettingsPageMemoryUiTest`, `LearningPlayerUiTest`, `TranslationPositionAndThemeUiTest` pass | Managed API 36 AOSP x86_64, `--no-parallel --max-workers=2` |
| Visual/manual | Owner may check the active pair and karaoke on a phone; the 22% tint is a judgment call that needs a real frame | Owner's phone, Study APK |
| Live YouTube | Not verified by this agent; no caption or playback code changed | — |

## Risks / edge cases

- A very light highlight color could make the tinted word low-contrast; the user can pick another
  highlight color, and POS mode keeps the underline-only treatment.
- SemiBold can reflow a long translation slightly when it becomes active. The original line already
  did this, the line height is fixed, and the read-pair focus remains scale- and weight-neutral.
- Moving caption format out of Advanced changes the page height; page memory restores the scroll
  offset the same way it does for any other section change.

## Release intent

Study channel: owner asked to publish `study-X.Y.Z.N` after the commit, push and manual Android
build verification. No Gradle version constant is edited.

## Implementation result

- `ui/SubtitleCard.kt`: added `subtitleLineWeight(active)` and used it for both the original and the
  translated line; the translation no longer stays `Normal` while the original is `SemiBold`.
- `ui/SubtitleWordHighlight.kt`: added `SPOKEN_WORD_BACKGROUND_ALPHA = 0.22f`; standard karaoke now
  uses highlight color, underline and the soft background in one span. POS mode is unchanged.
- `ui/SubtitleSettingsDialog.kt`: `CaptionFormatSettings` moved into the Reading card and removed
  from the advanced Layout section.
- `test/.../SubtitleHighlightTest.kt`: asserts the tint and the shared weight; the POS test still
  asserts underline only, no background.

## Validation result

- Unit tests: `SubtitleWordHighlightTest` passed locally, then the full `testDebugUnitTest` suite
  passed locally (1142 tests) after the Android SDK was installed on 2026-12-02.
- Formatting ratchet: passed locally after the change.
- Lint, APK build, managed-device tests: the manual Android build workflow is the evidence path;
  local lint/build and CI results are recorded after the final run.
- Physical-device and live-YouTube reading quality: not verified by this agent; the 22% tint and
  the shared weight still need an owner look on a real video frame.
