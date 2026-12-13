package com.nuvio.tv.ui.theme

import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Aetherio TV shares its type system with Aetherio PC Big Picture: one global
 * Inter family and the same weight/tracking hierarchy used by the web shell.
 */
class AetherioTypographyTest {

    private val typography = buildNuvioTypography()

    @Test
    fun `every material role uses the single global Inter family`() {
        val roles = listOf(
            typography.displayLarge,
            typography.displayMedium,
            typography.displaySmall,
            typography.headlineLarge,
            typography.headlineMedium,
            typography.headlineSmall,
            typography.titleLarge,
            typography.titleMedium,
            typography.titleSmall,
            typography.bodyLarge,
            typography.bodyMedium,
            typography.bodySmall,
            typography.labelLarge,
            typography.labelMedium,
            typography.labelSmall
        )
        roles.forEach { style ->
            assertEquals("Role must use the global Aetherio family", InterFamily, style.fontFamily)
        }
    }

    @Test
    fun `weight hierarchy matches Aetherio Big Picture`() {
        assertEquals(FontWeight.ExtraBold, typography.displayLarge.fontWeight)
        assertEquals(FontWeight.ExtraBold, typography.displayMedium.fontWeight)
        assertEquals(FontWeight.ExtraBold, typography.displaySmall.fontWeight)
        assertEquals(FontWeight.Bold, typography.headlineLarge.fontWeight)
        assertEquals(FontWeight.Bold, typography.headlineMedium.fontWeight)
        assertEquals(FontWeight.Bold, typography.headlineSmall.fontWeight)
        assertEquals(FontWeight.Bold, typography.titleLarge.fontWeight)
        assertEquals(FontWeight.Bold, typography.titleMedium.fontWeight)
        assertEquals(FontWeight.SemiBold, typography.titleSmall.fontWeight)
        assertEquals(FontWeight.Normal, typography.bodyLarge.fontWeight)
        assertEquals(FontWeight.Normal, typography.bodyMedium.fontWeight)
        assertEquals(FontWeight.Normal, typography.bodySmall.fontWeight)
        assertEquals(FontWeight.Bold, typography.labelLarge.fontWeight)
        assertEquals(FontWeight.SemiBold, typography.labelMedium.fontWeight)
        assertEquals(FontWeight.SemiBold, typography.labelSmall.fontWeight)
    }

    @Test
    fun `body copy uses neutral Inter tracking`() {
        assertEquals(0.sp, typography.bodyLarge.letterSpacing)
        assertEquals(0.sp, typography.bodyMedium.letterSpacing)
        assertEquals(0.sp, typography.bodySmall.letterSpacing)
    }

    @Test
    fun `display and heading tracking follows Big Picture`() {
        assertEquals((-1).sp, typography.displayLarge.letterSpacing)
        assertEquals((-0.7).sp, typography.displayMedium.letterSpacing)
        assertEquals((-0.5).sp, typography.headlineLarge.letterSpacing)
        assertEquals((-0.4).sp, typography.headlineMedium.letterSpacing)
        assertEquals((-0.2).sp, typography.titleLarge.letterSpacing)
    }

    @Test
    fun `text tokens preserve the Big Picture roles`() {
        val tokens = buildNuvioTextStyles(typography)
        assertEquals(FontWeight.ExtraBold, tokens.sectionTitle.fontWeight)
        assertEquals(FontWeight.ExtraBold, tokens.button.fontWeight)
        assertEquals(FontWeight.Medium, tokens.nav.fontWeight)
        assertEquals(0.sp, tokens.nav.letterSpacing)
        assertEquals(FontWeight.Medium, tokens.metadata.fontWeight)
        assertEquals(1.2.sp, tokens.badge.letterSpacing)
    }

    @Test
    fun `synthetic bold is disabled like the web shell`() {
        val roles = listOf(
            typography.displayLarge,
            typography.headlineLarge,
            typography.titleMedium,
            typography.bodyLarge,
            typography.labelLarge
        )
        roles.forEach { style ->
            assertEquals(FontSynthesis.None, style.fontSynthesis)
        }
    }
}
