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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link Gauge} and its drawing on the recording backend: the fraction clamped and refused when not finite,
 * the bar inside the padding in the gauge colors of the theme or its own color, the filled width rounded, the label
 * centered, never focused nor pressed, a tooltip, and no allocation per frame (REQ-UI-008, ADR-0272 decision 10,
 * ADR-0281).
 *
 * <p>
 * The gauge {@code HP} is at {@code (10, 20)}, 104 by 12 pixels: with the padding of 2 pixels its bar is at
 * {@code (12, 22)}, 100 by 8 pixels. The font has glyphs of 8 by 8 pixels advancing 6 pixels.
 * </p>
 */
final class GaugeTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Layer of the fills. */
    private static final int LAYER = 4;
    /** Left edge of the gauge. */
    private static final int LEFT = 10;
    /** Top edge of the gauge. */
    private static final int TOP = 20;
    /** Width of the gauge. */
    private static final int WIDTH = 104;
    /** Height of the gauge. */
    private static final int HEIGHT = 12;
    /** Padding of the default theme. */
    private static final int PADDING = UiTheme.DEFAULT_PADDING;
    /** Width of the bar. */
    private static final int BAR = WIDTH - 2 * PADDING;
    /** Label of the gauge. */
    private static final String LABEL = "HP";
    /** Frames of the allocation test. */
    private static final int FRAMES = 1000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Returns the commands of a layer.
     *
     * @param frame The recorded frame.
     * @param layer The layer.
     * @return The commands of that layer, in presentation order.
     */
    private static List<RecordedCommand> layer(List<RecordedCommand> frame, int layer)
    {
        return frame.stream().filter(command -> command.getLayer() == layer).toList();
    }

    /**
     * Checks a filled rectangle of the bar.
     *
     * @param command The command.
     * @param width The width of the rectangle.
     * @param argb The color.
     */
    private static void assertBar(RecordedCommand command, int width, int argb)
    {
        assertEquals((float) LEFT + PADDING, command.getX());
        assertEquals((float) TOP + PADDING, command.getY());
        assertEquals((float) width, command.getScaleX());
        assertEquals((float) HEIGHT - 2 * PADDING, command.getScaleY());
        assertEquals(argb, command.getTint());
    }

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The screen. */
    private UiScreen screen;
    /** The page. */
    private Page page;
    /** The gauge. */
    private Gauge gauge;
    /** The button after the gauge. */
    private Button button;

    /**
     * Creates a screen of the default theme with a page of the gauge and a button, opened.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        commands = new CommandBuffer(320, 180, 64);
        screen = fixture.createScreen();
        page = new Page(screen);
        gauge = new Gauge("hp", LABEL);
        page.add(gauge);
        gauge.setBounds(LEFT, TOP, WIDTH, HEIGHT);
        button = new Button("ok", "OK");
        page.add(button);
        button.setBounds(LEFT, TOP + 20, WIDTH, HEIGHT);
        screen.open(page);
    }

    /**
     * Closes the screen and releases the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Draws a frame of the screen and records the commands of the gauge (the button draws only its label).
     *
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw()
    {
        button.setVisible(false);
        commands.clear();
        screen.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * A new gauge is empty, in the color of the theme, never focusable, without tooltip.
     */
    @Test
    void testDefaults()
    {
        assertEquals(0.0, gauge.getFraction());
        assertEquals(Gauge.THEME_COLOR, gauge.getColor());
        assertFalse(gauge.isFocusable());
        assertSame(button, page.getFocus());
        assertEquals(0xFF202020, UiTheme.DEFAULT_GAUGE_BACK_COLOR);
        assertEquals(0xFF40C040, UiTheme.DEFAULT_GAUGE_COLOR);
    }

    /**
     * The filled part is {@code round(fraction * barWidth)} pixels wide from the left edge of the bar, over the back
     * drawn over the whole bar; nothing is filled at {@code 0}.
     *
     * @param fraction The fraction.
     * @param width The width of the filled part.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 0", "0.5, 50", "1.0, 100", "0.334, 33", "0.335, 34", "0.005, 1", "0.004, 0"
    })
    void testFillWidth(double fraction, int width)
    {
        gauge.setFraction(fraction);
        assertEquals(fraction, gauge.getFraction());

        final List<RecordedCommand> fills = layer(draw(), LAYER);

        assertBar(fills.get(0), BAR, UiTheme.DEFAULT_GAUGE_BACK_COLOR);
        if (width == 0)
        {
            assertEquals(1, fills.size());
        }
        else
        {
            assertEquals(2, fills.size());
            assertBar(fills.get(1), width, UiTheme.DEFAULT_GAUGE_COLOR);
        }
    }

    /**
     * A half of an odd bar is rounded half up: 1.5 pixels of a bar of 3 are 2.
     */
    @Test
    void testRoundingHalfUp()
    {
        gauge.setBounds(LEFT, TOP, 3 + 2 * PADDING, HEIGHT);
        gauge.setFraction(0.5);

        final List<RecordedCommand> fills = layer(draw(), LAYER);

        assertEquals(2, fills.size());
        assertEquals(3.0F, fills.get(0).getScaleX());
        assertEquals(2.0F, fills.get(1).getScaleX());
    }

    /**
     * A fraction below {@code 0} is kept as {@code 0}, above {@code 1} as {@code 1}.
     *
     * @param fraction The fraction given.
     * @param kept The fraction kept.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-0.5, 0.0", "-0.0, 0.0", "1.5, 1.0", "1000.0, 1.0", "0.25, 0.25"
    })
    void testClamped(double fraction, double kept)
    {
        gauge.setFraction(fraction);

        assertEquals(kept, gauge.getFraction());
    }

    /**
     * A fraction not finite is refused, the fraction kept.
     *
     * @param fraction The fraction refused.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testNotFiniteRefused(double fraction)
    {
        gauge.setFraction(0.75);

        assertThrows(IllegalArgumentException.class, () -> gauge.setFraction(fraction));
        assertEquals(0.75, gauge.getFraction());
    }

    /**
     * The own color of a gauge is drawn in place of the gauge color of the theme, and {@link Gauge#THEME_COLOR} goes
     * back to it.
     */
    @Test
    void testOwnColor()
    {
        gauge.setFraction(1.0);
        gauge.setColor(0xFFC04040);
        assertEquals(0xFFC04040, gauge.getColor());

        assertBar(layer(draw(), LAYER).get(1), BAR, 0xFFC04040);

        gauge.setColor(Gauge.THEME_COLOR);

        assertBar(layer(draw(), LAYER).get(1), BAR, UiTheme.DEFAULT_GAUGE_COLOR);
    }

    /**
     * The gauge colors of the theme are drawn, and {@link UiTheme#NO_FILL} draws no back; the fill color of the state
     * of the gauge is drawn under its bar.
     */
    @Test
    void testThemeColors()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withGaugeColors(UiTheme.NO_FILL, 0xFF4040C0)
                                                            .withFillColor(WidgetState.NORMAL, 0xFF101010);
        assertEquals(UiTheme.NO_FILL, theme.getGaugeBackColor());
        assertEquals(0xFF4040C0, theme.getGaugeColor());
        try (UiScreen other = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Page own = new Page(other);
            final Gauge bar = new Gauge("bar", "");
            own.add(bar);
            bar.setBounds(LEFT, TOP, WIDTH, HEIGHT);
            bar.setFraction(0.5);
            other.open(own);
            commands.clear();
            other.render(commands, LAYER);
            fixture.getBackend().present(commands);

            final List<RecordedCommand> fills = layer(fixture.getBackend().getLastFrame(), LAYER);

            assertEquals(2, fills.size());
            assertEquals((float) LEFT, fills.get(0).getX());
            assertEquals((float) WIDTH, fills.get(0).getScaleX());
            assertEquals(0xFF101010, fills.get(0).getTint());
            assertBar(fills.get(1), BAR / 2, 0xFF4040C0);
        }
    }

    /**
     * The label is centered over the bar, its line centered in the rectangle, in the text color of the state; a
     * disabled gauge takes the disabled text color.
     */
    @Test
    void testLabelCentered()
    {
        final List<RecordedCommand> texts = layer(draw(), LAYER + 1);

        assertEquals(LABEL.length(), texts.size());
        final float left = LEFT + WIDTH / 2.0F - LABEL.length() * UiFixture.ADVANCE / 2.0F;
        assertEquals(left, texts.get(0).getX());
        assertEquals((float) TOP + 2, texts.get(0).getY());
        assertEquals(UiTheme.DEFAULT_TEXT_NORMAL, texts.get(0).getTint());

        gauge.setEnabled(false);

        assertEquals(UiTheme.DEFAULT_TEXT_DISABLED, layer(draw(), LAYER + 1).get(0).getTint());
    }

    /**
     * A gauge no wider or higher than twice the padding draws no bar, only its label.
     */
    @Test
    void testNoRoomForBar()
    {
        gauge.setFraction(1.0);
        gauge.setBounds(LEFT, TOP, 2 * PADDING, HEIGHT);

        assertTrue(layer(draw(), LAYER).isEmpty());

        gauge.setBounds(LEFT, TOP, WIDTH, 2 * PADDING);

        assertTrue(layer(draw(), LAYER).isEmpty());
        assertEquals(LABEL.length(), layer(draw(), LAYER + 1).size());
    }

    /**
     * A gauge is never focused nor pressed: the directions skip it, a press and release over it activate nothing, and
     * its shortcut code does nothing; it shows its tooltip under a resting mouse.
     */
    @Test
    void testNeverFocusedShowsTooltip()
    {
        final Recorder listener = new Recorder();
        screen.setListener(listener);
        gauge.setShortcut('G');
        gauge.setTooltip("HEALTH");
        final UiInput input = new UiInput();
        input.setHeld(Direction.UP, true);
        screen.update(input, STEP);
        input.setHeld(Direction.UP, false);
        assertSame(button, page.getFocus());

        input.addShortcut('G');
        screen.update(input, STEP);
        input.clearShortcuts();
        input.setPointer(LEFT + 1.0, TOP + 1.0, true, true);
        input.setPrimary(true, true, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
        assertSame(button, page.getFocus());
        assertEquals(List.of(), listener.take());

        input.setPointer(0.0, 0.0, true, true);
        screen.update(input, STEP);
        input.setPointer(LEFT + 2.0, TOP + 1.0, true, true);
        for (int i = 0; i < 40; i++)
        {
            screen.update(input, STEP);
        }
        assertEquals("HEALTH".length(), layer(draw(), LAYER + 3).size());
        assertEquals(List.of(), listener.take());
    }

    /**
     * Drawing a gauge whose fraction and color change allocates nothing: at least one allocation per frame would be at
     * least 16 bytes per frame.
     */
    @Test
    void testNoAllocation()
    {
        button.setVisible(false);
        final StringBuilder label = new StringBuilder("HP 0");
        gauge.setLabel(label);
        final int[] result = new int[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                gauge.setFraction(i % 101 / 100.0);
                gauge.setColor(i % 2 * 0xFFC04040);
                label.setCharAt(3, (char) ('0' + i % 10));
                commands.clear();
                screen.render(commands, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }
}
