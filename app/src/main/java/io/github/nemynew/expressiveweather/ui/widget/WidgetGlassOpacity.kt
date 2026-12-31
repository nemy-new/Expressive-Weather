package io.github.nemynew.expressiveweather.ui.widget

internal const val MIN_WIDGET_GLASS_OPACITY = 0f
internal const val MAX_WIDGET_GLASS_OPACITY = 0.95f

internal fun normalizeWidgetGlassOpacity(value: Float): Float {
    if (!value.isFinite()) return MIN_WIDGET_GLASS_OPACITY
    return value.coerceIn(MIN_WIDGET_GLASS_OPACITY, MAX_WIDGET_GLASS_OPACITY)
}

internal fun widgetGlassAlphaByte(value: Float): Int {
    return (normalizeWidgetGlassOpacity(value) * 255f).toInt().coerceIn(0, 245)
}

internal fun isWidgetGlassTransparent(value: Float): Boolean {
    return normalizeWidgetGlassOpacity(value) == 0f
}
