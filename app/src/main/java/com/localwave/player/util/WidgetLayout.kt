package com.localwave.player.util

/** Widget families offered in the picker. */
enum class WidgetKind { LARGE, COMPACT, TWO_BY_ONE }

/**
 * Responsive RemoteViews variant (1.9.3).
 *
 * Launchers do not all give a 4-cell widget the same dp width: grid
 * size, display size and font scale change the real bounds, and the
 * old fixed large layout needed about 386dp (92dp art + a 252dp
 * five-button row), so on a narrower launcher shuffle/repeat were
 * clipped at the edges and the compact bar's previous button was
 * squeezed under the text column. The variant is chosen from the
 * bounds the launcher itself reports in the app-widget options, so
 * every placed widget gets a layout that fits its own cell.
 */
enum class WidgetVariant {
    LARGE_FULL, LARGE_MEDIUM, LARGE_NARROW,
    COMPACT_FULL, COMPACT_MEDIUM, COMPACT_NARROW,
    TWO_BY_ONE
}

data class WidgetPlan(
    val variant: WidgetVariant,
    val showHeart: Boolean,
    val showShuffleRepeat: Boolean,
    /** Fixed dp the variant's non-text content needs; must fit. */
    val requiredWidthDp: Int
)

/**
 * Pick a variant for [kind] at [widthDp] x [heightDp] (0 = unknown,
 * e.g. a launcher that reports no options; then assume the narrow
 * end of typical so nothing clips).
 */
fun widgetPlan(kind: WidgetKind, widthDp: Int, heightDp: Int): WidgetPlan =
    when (kind) {
        WidgetKind.LARGE -> when {
            // Full: 12+12 padding, 84 art, 12 gap, controls
            // 36+4+40+6+52+6+40+4+36 = 224 -> 344dp total.
            widthDp >= 350 && (heightDp == 0 || heightDp >= 100) ->
                WidgetPlan(WidgetVariant.LARGE_FULL, true, true, 344)
            // Medium: shuffle/repeat hidden, heart kept.
            // 10+10 padding, 68 art, 10 gap, controls
            // 42+6+52+6+42 = 148 -> 246dp of fixed content,
            // the rest is the flexible text column.
            widthDp >= 290 && (heightDp == 0 || heightDp >= 88) ->
                WidgetPlan(WidgetVariant.LARGE_MEDIUM, true, false, 246)
            // Narrow: heart/shuffle/repeat hidden, prev/play/next
            // always fully visible. 8+8 padding, 56 art, 8 gap,
            // controls 40+4+48+4+40 = 136 -> 216dp fixed.
            else ->
                WidgetPlan(WidgetVariant.LARGE_NARROW, false, false, 216)
        }
        WidgetKind.COMPACT -> when {
            // Full: 10+8 padding, 48 art, 10 gap, heart 32 in the
            // text column, buttons 38+6+48+4+4+38 = 138.
            widthDp >= 330 ->
                WidgetPlan(WidgetVariant.COMPACT_FULL, true, false, 252)
            // Medium: heart hidden so the text column can shrink
            // without squeezing previous. 8+8 padding, 44 art,
            // 8 gap, buttons 36+4+46+4+4+36 = 130.
            widthDp >= 265 ->
                WidgetPlan(WidgetVariant.COMPACT_MEDIUM, false, false, 206)
            // Narrow: 8+8 padding, 36 art, 8 gap, buttons
            // 34+4+44+4+4+34 = 124 -> 184dp fixed.
            else ->
                WidgetPlan(WidgetVariant.COMPACT_NARROW, false, false, 184)
        }
        WidgetKind.TWO_BY_ONE ->
            WidgetPlan(WidgetVariant.TWO_BY_ONE, false, false, 152)
    }

/**
 * Current widget width/height from app-widget option bounds.
 * The options carry min/max for the two orientations: in portrait
 * the width is the min width and height the max height, and the
 * other way round in landscape.
 */
fun widgetBoundsDp(
    minWidth: Int, maxWidth: Int, minHeight: Int, maxHeight: Int,
    landscape: Boolean
): Pair<Int, Int> =
    if (landscape) maxWidth to minHeight else minWidth to maxHeight
