/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link UiTheme}: the defaults of ADR-0198 decision 12, each {@code with} method returning a new theme with
 * one value changed, and the refusals (REQ-UI-006, ADR-0201, ADR-0207).
 */
final class UiThemeTest
{
    /** A color. */
    private static final int COLOR = 0x80123456;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The default theme. */
    private UiTheme theme;

    /**
     * Creates the default theme.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        theme = new UiTheme(fixture.getFont());
    }

    /**
     * Releases the font.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * The defaults: the colors of each state, a padding of 2 pixels, a scale of 1 and the markers off in white.
     */
    @Test
    void testDefaults()
    {
        assertSame(fixture.getFont(), theme.getFont());
        assertEquals(1, theme.getScale());
        assertEquals(2, theme.getPadding());
        assertEquals(0xFFFFFFFF, theme.getTextColor(WidgetState.NORMAL));
        assertEquals(0xFFFFFF00, theme.getTextColor(WidgetState.FOCUSED));
        assertEquals(0xFFFFC000, theme.getTextColor(WidgetState.PRESSED));
        assertEquals(0xFF808080, theme.getTextColor(WidgetState.DISABLED));
        assertEquals(UiTheme.NO_FILL, theme.getFillColor(WidgetState.NORMAL));
        assertEquals(0x40FFFFFF, theme.getFillColor(WidgetState.FOCUSED));
        assertEquals(0x60FFFFFF, theme.getFillColor(WidgetState.PRESSED));
        assertEquals(UiTheme.NO_FILL, theme.getFillColor(WidgetState.DISABLED));
        assertFalse(theme.hasMarkers());
        assertEquals(0xFFFFFFFF, theme.getMarkerColor());
        assertEquals(0xFF808080, theme.getTrackColor());
        assertEquals(0xFFFFFFFF, theme.getKnobColor());
        assertEquals(3, theme.getKnobWidth());
        assertEquals(0x40FFFFFF, theme.getSelectionColor());
    }

    /**
     * Each {@code with} method returns a new theme with its value changed and every other kept; the theme it was
     * called on does not change.
     */
    @Test
    void testWith()
    {
        final UiTheme changed = theme.withScale(3)
                                     .withPadding(0)
                                     .withTextColor(WidgetState.PRESSED, COLOR)
                                     .withFillColor(WidgetState.DISABLED, COLOR)
                                     .withMarkers(true, COLOR)
                                     .withSliderColors(COLOR, ~COLOR)
                                     .withKnobWidth(5)
                                     .withSelectionColor(UiTheme.NO_FILL);

        assertNotSame(theme, changed);
        assertSame(theme.getFont(), changed.getFont());
        assertEquals(3, changed.getScale());
        assertEquals(0, changed.getPadding());
        assertEquals(COLOR, changed.getTextColor(WidgetState.PRESSED));
        assertEquals(0xFFFFFF00, changed.getTextColor(WidgetState.FOCUSED));
        assertEquals(COLOR, changed.getFillColor(WidgetState.DISABLED));
        assertEquals(0x40FFFFFF, changed.getFillColor(WidgetState.FOCUSED));
        assertTrue(changed.hasMarkers());
        assertEquals(COLOR, changed.getMarkerColor());
        assertEquals(COLOR, changed.getTrackColor());
        assertEquals(~COLOR, changed.getKnobColor());
        assertEquals(5, changed.getKnobWidth());
        assertEquals(UiTheme.NO_FILL, changed.getSelectionColor());

        assertEquals(1, theme.getScale());
        assertEquals(2, theme.getPadding());
        assertEquals(0xFFFFC000, theme.getTextColor(WidgetState.PRESSED));
        assertEquals(UiTheme.NO_FILL, theme.getFillColor(WidgetState.DISABLED));
        assertFalse(theme.hasMarkers());
        assertEquals(UiTheme.DEFAULT_TRACK_COLOR, theme.getTrackColor());
        assertEquals(UiTheme.DEFAULT_KNOB_COLOR, theme.getKnobColor());
        assertEquals(UiTheme.DEFAULT_KNOB_WIDTH, theme.getKnobWidth());
        assertEquals(UiTheme.DEFAULT_SELECTION_COLOR, theme.getSelectionColor());
    }

    /**
     * A {@code null} font or state, a scale below 1, a negative padding and a knob width below 1 are refused.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new UiTheme(null));
        assertThrows(IllegalArgumentException.class, () -> theme.withScale(0));
        assertThrows(IllegalArgumentException.class, () -> theme.withPadding(-1));
        assertThrows(IllegalArgumentException.class, () -> theme.getTextColor(null));
        assertThrows(IllegalArgumentException.class, () -> theme.getFillColor(null));
        assertThrows(IllegalArgumentException.class, () -> theme.withTextColor(null, COLOR));
        assertThrows(IllegalArgumentException.class, () -> theme.withFillColor(null, COLOR));
        assertThrows(IllegalArgumentException.class, () -> theme.withKnobWidth(0));
    }
}
