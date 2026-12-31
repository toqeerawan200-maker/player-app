package com.example.ui.util

import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * NaN / Infinity safe math helpers for Compose draw, layout, offset, progress,
 * and DSP calculations so Android 16 Choreographer never throws
 * `IllegalArgumentException: Cannot round NaN value`.
 */
fun Float.finiteOr(default: Float = 0f): Float = if (isFinite()) this else default

fun Double.finiteOr(default: Double = 0.0): Double = if (isFinite()) this else default

fun Float.safeRoundToInt(default: Int = 0): Int = if (isFinite()) roundToInt() else default

fun Double.safeRoundToInt(default: Int = 0): Int = if (isFinite()) roundToInt() else default

fun Float.safeRoundToLong(default: Long = 0L): Long = if (isFinite()) roundToLong() else default

fun Double.safeRoundToLong(default: Long = 0L): Long = if (isFinite()) roundToLong() else default

fun Float.safeCoerceIn(minValue: Float, maxValue: Float, default: Float = minValue): Float {
    val lo = if (minValue.isFinite()) minValue else 0f
    val hi = if (maxValue.isFinite() && maxValue >= lo) maxValue else lo
    return if (isFinite()) coerceIn(lo, hi) else default.coerceIn(lo, hi)
}

fun safeFraction(value: Float, total: Float): Float {
    if (!value.isFinite() || !total.isFinite() || total <= 0f) return 0f
    val raw = value / total
    return if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
}

fun safeFraction(value: Double, total: Double): Float {
    if (!value.isFinite() || !total.isFinite() || total <= 0.0) return 0f
    val raw = (value / total).toFloat()
    return if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
}

fun safeFraction(value: Long, total: Long): Float {
    if (total <= 0L) return 0f
    val raw = value.toDouble() / total.toDouble()
    return if (raw.isFinite()) raw.toFloat().coerceIn(0f, 1f) else 0f
}

fun safeFraction(value: Int, total: Int): Float {
    if (total <= 0) return 0f
    val raw = value.toFloat() / total.toFloat()
    return if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
}

fun safeDiv(numerator: Float, denominator: Float, default: Float = 0f): Float {
    if (!numerator.isFinite() || !denominator.isFinite() || denominator == 0f) return default
    val raw = numerator / denominator
    return if (raw.isFinite()) raw else default
}

fun safeDiv(numerator: Double, denominator: Double, default: Double = 0.0): Double {
    if (!numerator.isFinite() || !denominator.isFinite() || denominator == 0.0) return default
    val raw = numerator / denominator
    return if (raw.isFinite()) raw else default
}
