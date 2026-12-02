# Caption sanitizer: keep a word's ellipsis, drop the `<3` heart

## Status

Approved for implementation. Owner request 2026-12-02: as SA/BA/PO, make subtitle reading as
good as possible. This fixes two pre-existing unit-test failures in the caption sanitizer that
were masked while `formatCheck` stopped CI before the test task ran.

## Context / problem

`data/SubtitleTextSanitizer.kt` cleans YouTube's automatic captions. Two behaviors disagreed
with the sanitizer's own contract:

- `cool<3` became `cool3`, because only the angle bracket was stripped. The commit that added
  the sanitizer and its test says the result must be `cool`.
- `maybe...` kept its ellipsis, which is correct for a real word, but the test expected `maybe`
  even though its comment says "a word's trailing ellipsis survives".

Both failures predate the settings and reading-comfort changes on `main`.

## User-visible behavior

- A word's own ellipsis stays: `maybe...` stays `maybe...`.
- A token made only of dots or ellipses is still dropped: `thinking ……` becomes `thinking`.
- A glued `<3` or `</3` heart is removed with the word kept: `cool<3` becomes `cool`,
  `sad</3` becomes `sad`.
- A standalone `>` glued to a word is still removed: `yes>` becomes `yes`.
- Every other sanitizer rule is unchanged.

## Acceptance criteria

- [ ] `SubtitleTextSanitizerTest` passes all eight tests, including `cool<3`, `sad</3` and
      `maybe...`.
- [ ] No other sanitizer behavior changes; no caller, preference or network path changes.
- [ ] The corrected test keeps the documented intent (a word keeps its ellipsis) instead of
      accepting the old wrong output.

## Validation plan

| Category | Command/scenario and expected result | Environment / applicability |
| --- | --- | --- |
| Unit tests | `./gradlew testDebugUnitTest --tests "duosub.study.data.SubtitleTextSanitizerTest"` passes | Local JDK with Android SDK, and CI |
| Full unit suite | `./gradlew testDebugUnitTest` passes | Local and CI |
| Formatting/complexity | `formatReport` + ratchet, `complexityCheck` pass | Local |
| Device/live YouTube | Not applicable — pure data-cleaning change | — |

## Implementation result

- `data/SubtitleTextSanitizer.kt`: `GLUED_ANGLE` now matches `<3`, `</3`, a lone `<` and `>`.
- `data/SubtitleTextSanitizerTest.kt`: keeps the documented ellipsis, adds the `</3` case, and
  renames the ellipsis test to describe the actual contract.

## Validation result

- Targeted `SubtitleTextSanitizerTest`: passed locally.
- Full `testDebugUnitTest` suite: passed locally, 1142 tests, after the Android SDK was installed
  on 2026-12-02.
- Formatting ratchet: passed locally.
- Complexity and CI: the manual Android build workflow is the evidence path; recorded after the
  final run.
