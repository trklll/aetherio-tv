package com.nuvio.tv.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class NuvioRadiusScaleTest {

    @Test
    fun `radius falls off as column density rises`() {
        assertEquals(32f, NuvioRadiusScale.designUnitsForColumns(1), 0f)
        assertEquals(28f, NuvioRadiusScale.designUnitsForColumns(2), 0f)
        assertEquals(24f, NuvioRadiusScale.designUnitsForColumns(3), 0f)
        assertEquals(20f, NuvioRadiusScale.designUnitsForColumns(4), 0f)
        assertEquals(18f, NuvioRadiusScale.designUnitsForColumns(5), 0f)
        assertEquals(16f, NuvioRadiusScale.designUnitsForColumns(6), 0f)
    }

    @Test
    fun `seven or more columns collapse to square tiles`() {
        assertEquals(0f, NuvioRadiusScale.designUnitsForColumns(7), 0f)
        assertEquals(0f, NuvioRadiusScale.designUnitsForColumns(8), 0f)
        assertEquals(0f, NuvioRadiusScale.designUnitsForColumns(12), 0f)
    }
}

class NuvioShelfGridTest {

    private fun assertVariant(
        variant: NuvioShelfVariant,
        width: Float,
        height: Float,
    ) {
        assertEquals("${variant.name} width", width, NuvioShelfGrid.itemWidthDesignUnits(variant), 0f)
        assertEquals("${variant.name} height", height, NuvioShelfGrid.itemHeightDesignUnits(variant), 0f)
    }

    @Test
    fun `named variants use the documented geometry`() {
        assertVariant(NuvioShelfGrid.A, width = 860f, height = 484f)
        assertVariant(NuvioShelfGrid.B, width = 560f, height = 315f)
        assertVariant(NuvioShelfGrid.C, width = 410f, height = 231f)
        assertVariant(NuvioShelfGrid.D, width = 320f, height = 180f)
        assertVariant(NuvioShelfGrid.E, width = 260f, height = 146f)
        assertVariant(NuvioShelfGrid.F, width = 185f, height = 104f)
    }

    @Test
    fun `logo variant is square and uses its own row rhythm`() {
        val logo = NuvioShelfGrid.L
        assertVariant(logo, width = 320f, height = 320f)
        assertEquals(104f, logo.verticalSpacingDesignUnits, 0f)
        assertEquals(24f, logo.radiusDesignUnits, 0f)
    }

    @Test
    fun `radius is part of the variant, not derived from columns`() {
        assertEquals(28f, NuvioShelfGrid.A.radiusDesignUnits, 0f)
        assertEquals(24f, NuvioShelfGrid.B.radiusDesignUnits, 0f)
        assertEquals(20f, NuvioShelfGrid.D.radiusDesignUnits, 0f)
        assertEquals(18f, NuvioShelfGrid.E.radiusDesignUnits, 0f)
        assertEquals(18f, NuvioShelfGrid.F.radiusDesignUnits, 0f)
    }

    @Test
    fun `zero columns returns zero geometry`() {
        assertEquals(0f, NuvioShelfGrid.itemWidthDesignUnits(0), 0f)
        assertEquals(0f, NuvioShelfGrid.itemHeightDesignUnits(0), 0f)
    }
}