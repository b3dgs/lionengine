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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of {@link UiTheme}: the defaults of ADR-0198 decision 12, each {@code with} method returning a new theme with
 * one value changed, and the refusals (REQ-UI-006 to REQ-UI-008, ADR-0201, ADR-0207, ADR-0276, ADR-0281).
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
        for (final WidgetState state : WidgetState.values())
        {
            assertNull(theme.getImage(state));
        }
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

    /**
     * {@code withImage} gives a state its image, kept by the next {@code with} methods, and {@code withoutImage} takes
     * it away; the theme they are called on does not change; the image of a state has no fallback in the theme.
     */
    @Test
    void testImages()
    {
        final NineSlice frame = new NineSlice(new ResourceKey("ui/frame.png"), 1, 2, 3, 4);
        final NineSlice focused = new NineSlice(new ResourceKey("ui/focused.png"), 0, 0, 0, 0);

        final UiTheme changed = theme.withImage(WidgetState.NORMAL, frame)
                                     .withImage(WidgetState.FOCUSED, focused)
                                     .withScale(2);

        assertSame(frame, changed.getImage(WidgetState.NORMAL));
        assertSame(focused, changed.getImage(WidgetState.FOCUSED));
        assertNull(changed.getImage(WidgetState.PRESSED));
        assertNull(changed.getImage(WidgetState.DISABLED));
        assertNull(theme.getImage(WidgetState.NORMAL));
        final UiTheme without = changed.withoutImage(WidgetState.FOCUSED);
        assertNull(without.getImage(WidgetState.FOCUSED));
        assertSame(frame, without.getImage(WidgetState.NORMAL));
        assertSame(focused, changed.getImage(WidgetState.FOCUSED));
        assertEquals(1, frame.left());
        assertEquals(2, frame.top());
        assertEquals(3, frame.right());
        assertEquals(4, frame.bottom());
        assertEquals(new ResourceKey("ui/frame.png"), frame.key());
    }

    /**
     * A {@code null} state or image, a nine-slice without key and a negative border are refused.
     */
    @Test
    void testImagesRefused()
    {
        final ResourceKey key = new ResourceKey("ui/frame.png");
        final NineSlice frame = new NineSlice(key, 1, 1, 1, 1);

        assertThrows(IllegalArgumentException.class, () -> theme.withImage(null, frame));
        assertThrows(IllegalArgumentException.class, () -> theme.withImage(WidgetState.NORMAL, null));
        assertThrows(IllegalArgumentException.class, () -> theme.withoutImage(null));
        assertThrows(IllegalArgumentException.class, () -> theme.getImage(null));
        assertThrows(IllegalArgumentException.class, () -> new NineSlice(null, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new NineSlice(key, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new NineSlice(key, 0, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new NineSlice(key, 0, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new NineSlice(key, 0, 0, 0, -1));
    }

    /**
     * The look of the command panels: the hint color, the disabled icon tint and the tooltip color by default, each
     * {@code with} method changing one of them in a new theme, the tooltip image set and removed, and the refusal of a
     * {@code null} image.
     */
    @Test
    void testCommandPanelLook()
    {
        assertEquals(0xFFFFC000, theme.getHintColor());
        assertEquals(0xFF808080, theme.getDisabledIconTint());
        assertEquals(0xE0181818, theme.getTooltipColor());
        assertNull(theme.getTooltipImage());

        final UiTheme hint = theme.withHintColor(COLOR);
        assertEquals(COLOR, hint.getHintColor());
        assertEquals(UiTheme.DEFAULT_HINT_COLOR, theme.getHintColor());
        final UiTheme tint = hint.withDisabledIconTint(COLOR);
        assertEquals(COLOR, tint.getDisabledIconTint());
        assertEquals(COLOR, tint.getHintColor());
        assertEquals(UiTheme.DEFAULT_DISABLED_ICON_TINT, hint.getDisabledIconTint());
        final UiTheme tooltip = tint.withTooltipColor(UiTheme.NO_FILL);
        assertEquals(UiTheme.NO_FILL, tooltip.getTooltipColor());
        assertEquals(UiTheme.DEFAULT_TOOLTIP_COLOR, tint.getTooltipColor());

        final NineSlice box = new NineSlice(new ResourceKey("ui/box.png"), 2, 2, 2, 2);
        final UiTheme imaged = tooltip.withTooltipImage(box);
        assertSame(box, imaged.getTooltipImage());
        assertEquals(COLOR, imaged.getHintColor());
        assertNull(tooltip.getTooltipImage());
        final UiTheme plain = imaged.withoutTooltipImage();
        assertNotSame(imaged, plain);
        assertNull(plain.getTooltipImage());
        assertEquals(UiTheme.NO_FILL, plain.getTooltipColor());
        assertThrows(IllegalArgumentException.class, () -> theme.withTooltipImage(null));
    }

    /**
     * The colors of a gauge: the back and the gauge color by default, {@link UiTheme#withGaugeColors(int, int)}
     * changing both in a new theme, the other values and the copies of later {@code with} methods keeping them.
     */
    @Test
    void testGaugeColors()
    {
        assertEquals(0xFF202020, theme.getGaugeBackColor());
        assertEquals(0xFF40C040, theme.getGaugeColor());

        final UiTheme gauge = theme.withHintColor(COLOR).withGaugeColors(UiTheme.NO_FILL, COLOR);
        assertEquals(UiTheme.NO_FILL, gauge.getGaugeBackColor());
        assertEquals(COLOR, gauge.getGaugeColor());
        assertEquals(COLOR, gauge.getHintColor());
        assertEquals(UiTheme.DEFAULT_GAUGE_BACK_COLOR, theme.getGaugeBackColor());
        assertEquals(UiTheme.DEFAULT_GAUGE_COLOR, theme.getGaugeColor());
        final UiTheme scaled = gauge.withScale(2);
        assertEquals(UiTheme.NO_FILL, scaled.getGaugeBackColor());
        assertEquals(COLOR, scaled.getGaugeColor());
    }
}
