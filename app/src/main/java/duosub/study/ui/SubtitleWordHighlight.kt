package duosub.study.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import duosub.study.data.AnalyzedToken
import duosub.study.data.ChineseMorphology
import duosub.study.data.EnglishMorphology
import duosub.study.data.JapaneseMorphology
import duosub.study.data.LanguageAwareTokenizer
import duosub.study.data.PartOfSpeech
import duosub.study.data.SubtitleSegment
import duosub.study.data.SubtitleWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class SubtitleWordSpan(
    val wordIndex: Int,
    val start: Int,
    val end: Int,
)

internal fun annotatedSpokenPhrase(
    text: AnnotatedString,
    range: SubtitleTextRange?,
    highlightColor: Color,
): AnnotatedString {
    if (range == null || range.start < 0 || range.endExclusive > text.length || range.start >= range.endExclusive) {
        return text
    }
    return buildAnnotatedString {
        append(text)
        addStyle(
            SpanStyle(
                background = highlightColor.copy(alpha = 0.38f),
                textDecoration = TextDecoration.Underline,
            ),
            range.start,
            range.endExclusive,
        )
    }
}

/**
 * Maps caption word timings onto character ranges of [text]. Broken auto-caption
 * chunks are skipped individually so one malformed timing token does not disable
 * karaoke highlighting for the whole subtitle line.
 */
internal fun subtitleWordSpans(
    text: String,
    words: List<SubtitleWord>,
): List<SubtitleWordSpan> {
    if (text.isBlank() || words.isEmpty()) return emptyList()
    val spans = ArrayList<SubtitleWordSpan>(words.size)
    var searchFrom = 0
    words.forEachIndexed { index, word ->
        val token = word.text.replace(Regex("\\s+"), " ").trim()
        if (token.isEmpty()) return@forEachIndexed
        val exactStart = text.indexOf(token, searchFrom)
        val start =
            if (exactStart >= 0) {
                exactStart
            } else {
                text.indexOf(token, searchFrom, ignoreCase = true)
            }
        if (start < 0) return@forEachIndexed
        spans += SubtitleWordSpan(index, start, start + token.length)
        searchFrom = start + token.length
    }
    return spans
}

/** A soft tint behind the spoken word, so karaoke stays readable over a busy video frame. */
internal const val SPOKEN_WORD_BACKGROUND_ALPHA = 0.22f

/**
 * Renders subtitle text with optional Word Learning POS colors and real-time
 * spoken-word karaoke highlighting.
 *
 * When [wordLearningEnabled] is true, each word is tinted by its Part of Speech
 * (Issue #42 V1), and the currently spoken word gets an underline only, so grammar
 * analysis and playback progress coexist without a color conflict. Without POS
 * colors, the spoken word gets the highlight color plus a soft background tint.
 */
internal fun annotatedSubtitleText(
    text: String,
    words: List<SubtitleWord>,
    activeWordIndex: Int,
    baseColor: Color,
    highlightColor: Color,
    wordLearningEnabled: Boolean = false,
    languageCode: String? = null,
    alignedOriginalTokens: List<AnalyzedToken>? = null,
    preparedTokens: List<AnalyzedToken>? = null,
    preparedSpans: List<SubtitleWordSpan>? = null,
    newWordRanges: List<IntRange> = emptyList(),
    newWordColor: Color = Color.Unspecified,
): AnnotatedString {
    if (text.isBlank()) return AnnotatedString("")
    CaptionTimingDiagnostics.record("presentation") { "presentation word=$activeWordIndex" }

    val activeSpan =
        if (activeWordIndex >= 0 && words.isNotEmpty()) {
            (preparedSpans ?: subtitleWordSpans(text, words)).firstOrNull { it.wordIndex == activeWordIndex }
        } else {
            null
        }

    val tokens =
        preparedTokens ?: if (wordLearningEnabled) {
            if (alignedOriginalTokens != null) {
                LanguageAwareTokenizer.alignAndTokenizeTranslation(
                    text,
                    alignedOriginalTokens,
                    languageCode,
                )
            } else {
                LanguageAwareTokenizer.tokenize(text, languageCode)
            }
        } else {
            emptyList()
        }

    // Dark text means a light card, where the part-of-speech colors need their darker shades.
    val onLight = baseColor.luminance() < DARK_TEXT_LUMINANCE
    return buildAnnotatedString {
        append(text)

        // Apply POS colors when Word Learning Mode is active
        if (wordLearningEnabled && tokens.isNotEmpty()) {
            tokens.forEach { token ->
                if (token.startIndex >= 0 && token.endIndex <= text.length && token.startIndex < token.endIndex) {
                    if (token.partOfSpeech != PartOfSpeech.OTHER) {
                        addStyle(
                            SpanStyle(color = partOfSpeechColor(token.partOfSpeech, onLight)),
                            token.startIndex,
                            token.endIndex,
                        )
                    }
                    // Tag token range for tap-to-learn click detection
                    addStringAnnotation(
                        tag = "WORD",
                        annotation = token.text,
                        start = token.startIndex,
                        end = token.endIndex,
                    )
                }
            }
        }

        // Study tools: words that are neither known nor saved get a light background.
        newWordRanges.forEach { range ->
            if (range.first >= 0 && range.last < text.length && range.first <= range.last) {
                addStyle(SpanStyle(background = newWordColor), range.first, range.last + 1)
            }
        }

        // Active spoken-word karaoke highlight
        if (activeSpan != null) {
            if (wordLearningEnabled) {
                // Keep POS color, add clean underline only (no background, no bolding, zero layout shift)
                addStyle(
                    SpanStyle(
                        textDecoration = TextDecoration.Underline,
                    ),
                    activeSpan.start,
                    activeSpan.end,
                )
            } else {
                // Standard mode: highlight color, underline and a soft background tint.
                addStyle(
                    SpanStyle(
                        color = highlightColor,
                        background = highlightColor.copy(alpha = SPOKEN_WORD_BACKGROUND_ALPHA),
                        textDecoration = TextDecoration.Underline,
                    ),
                    activeSpan.start,
                    activeSpan.end,
                )
            }
        }
    }
}

/**
 * Changes once the Japanese, English or Chinese analyzer finishes loading in the background. Use
 * it as a `remember` key wherever subtitle text is tokenized, so lines shown before it loaded are
 * split again. Each revision only grows, so their sum changes whenever one does.
 */
@Composable
internal fun tokenizerRevision(): Int =
    JapaneseMorphology.revision.collectAsState().value +
        EnglishMorphology.revision.collectAsState().value +
        ChineseMorphology.revision.collectAsState().value

/** Rows split ahead of the playing line; about a screenful of subtitle rows. */
private const val UPCOMING_TOKEN_ROWS = 12

/**
 * While word learning is on, splits the rows about to play on a background thread, so the screen
 * thread finds them in [LanguageAwareTokenizer]'s cache instead of running the analyzer itself.
 */
@Composable
internal fun PrepareUpcomingTokens(
    segments: List<SubtitleSegment>,
    currentIndex: Int,
    languageCode: String?,
    enabled: Boolean,
) {
    val revision = tokenizerRevision()
    LaunchedEffect(segments, currentIndex, languageCode, enabled, revision) {
        if (!enabled || segments.isEmpty()) return@LaunchedEffect
        val first = currentIndex.coerceIn(0, segments.lastIndex)
        val texts = segments.subList(first, minOf(segments.size, first + UPCOMING_TOKEN_ROWS)).map { it.originalText }
        withContext(Dispatchers.Default) {
            texts.forEach { LanguageAwareTokenizer.tokenize(it, languageCode) }
        }
    }
}

/** Expensive language analysis is independent of the changing spoken-word index. */
@Composable
internal fun rememberAnnotatedSubtitleText(
    text: String,
    words: List<SubtitleWord>,
    activeWordIndex: Int,
    baseColor: Color,
    highlightColor: Color,
    wordLearningEnabled: Boolean = false,
    languageCode: String? = null,
    alignedOriginalTokens: List<AnalyzedToken>? = null,
    markNewWords: Boolean = false,
): AnnotatedString {
    val spans = remember(text, words) { subtitleWordSpans(text, words) }
    val study = LocalStudyTools.current?.takeIf { markNewWords && it.marksNewWords(languageCode) }
    val tokens =
        remember(text, wordLearningEnabled, languageCode, alignedOriginalTokens, tokenizerRevision()) {
            when {
                !wordLearningEnabled -> emptyList()
                alignedOriginalTokens != null ->
                    LanguageAwareTokenizer.alignAndTokenizeTranslation(
                        text,
                        alignedOriginalTokens,
                        languageCode,
                    )
                else -> LanguageAwareTokenizer.tokenize(text, languageCode)
            }
        }
    val newWordRanges =
        remember(text, tokens, languageCode, study?.known, study?.learning) {
            if (study == null) {
                emptyList()
            } else {
                tokens
                    .ifEmpty { LanguageAwareTokenizer.tokenize(text, languageCode) }
                    .filter(study::isNew)
                    .map { it.startIndex until it.endIndex }
            }
        }
    return remember(text, spans, tokens, activeWordIndex, baseColor, highlightColor, wordLearningEnabled, newWordRanges) {
        annotatedSubtitleText(
            text,
            words,
            activeWordIndex,
            baseColor,
            highlightColor,
            wordLearningEnabled,
            languageCode,
            alignedOriginalTokens,
            tokens,
            spans,
            newWordRanges,
            newWordTint(highlightColor),
        )
    }
}

/** Renders the original line with the currently spoken word tinted and underlined. */
internal fun annotatedSpokenText(
    segment: SubtitleSegment,
    activeWordIndex: Int,
    baseColor: Color,
    highlightColor: Color,
): AnnotatedString =
    annotatedSubtitleText(
        text = segment.originalText,
        words = segment.words,
        activeWordIndex = activeWordIndex,
        baseColor = baseColor,
        highlightColor = highlightColor,
        wordLearningEnabled = false,
    )

/** Finds the analyzed word at [charOffset] in [text], for Tap-to-learn inspection. */
internal fun findWordAtOffset(
    text: String,
    charOffset: Int,
    languageCode: String? = null,
    alignedOriginalTokens: List<AnalyzedToken>? = null,
): AnalyzedToken? {
    if (text.isBlank() || charOffset < 0 || charOffset >= text.length) return null
    return subtitleWordTokens(text, languageCode, alignedOriginalTokens)
        .firstOrNull { charOffset >= it.startIndex && charOffset < it.endIndex }
}
