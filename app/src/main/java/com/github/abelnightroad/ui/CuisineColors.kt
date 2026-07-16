package com.github.abelnightroad.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/**
 * Deterministic per-cuisine accent colors so the same cuisine always renders with
 * the same chip color. Unknown cuisines are hashed into the palette.
 */
private val PALETTE = listOf(
    0xFF5E81AC, // nord frost blue
    0xFFBF616A, // nord red
    0xFFA3BE8C, // nord green
    0xFFEBCB8B, // nord yellow
    0xFFB48EAD, // nord purple
    0xFF88C0D0, // nord ice
    0xFFD08770, // nord orange
    0xFF8FBCBB, // nord teal
)

@Composable
fun cuisineColor(cuisine: String): Color {
    val scheme = MaterialTheme.colorScheme
    if (cuisine.isBlank()) return scheme.primary
    val base = PALETTE[cuisine.lowercase().hashCode().mod(PALETTE.size)]
    return Color(base).toSurfaceTint(scheme)
}

/** Blend the accent so it reads well on the surface in both light/dark themes. */
private fun Color.toSurfaceTint(scheme: ColorScheme): Color {
    val onSurface = scheme.surface
    // Use a semi-transparent tint over the surface for a chip-like look.
    val alpha = if (onSurface.luminance() > 0.5f) 0.18f else 0.30f
    return this.copy(alpha = alpha).compositeOver(onSurface)
}
