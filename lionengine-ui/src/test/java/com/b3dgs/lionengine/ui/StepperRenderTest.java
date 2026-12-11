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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the drawing of the {@link Stepper} on the recording backend: its two parts with their signs, the label and
 * the value text given by the game, the part pressed inverted, the disabled look, the scale, and no allocation per
 * update and frame while the values change by the keys and the pointer (REQ-UI-005, REQ-UI-006, ADR-0198 decisions 9
 * and 12, ADR-0207, ADR-0347).
 *
 * <p>
 * The page holds the stepper {@code SPEED}, whose value text {@code ABC} is the game's, then the button {@code BACK},
 * in a column at {@code (10, 20)} 120 pixels wide, rows of 12 pixels 2 pixels apart. The font has glyphs of 8 by 8
 * pixels advancing 6 pixels and the padding is 2 pixels: the control takes the right half, from {@code x = 70}, its
 * parts are 12 pixels wide ({@code 70} to {@code 82} and {@code 118} to {@code 130}) and the value text is centered on
 * {@code x = 100}, the texts of the first row being drawn from {@code y = 22}.
 * </p>
 */
final class StepperRenderTest
{
    /** Layer of the fills. */
    private static final int LAYER = 4;
    /** Left edge of the column. */
    private static final int LEFT = 10;
    /** Top edge of the column. */
    private static final int TOP = 20;
    /** Width of the column. */
    private static final int WIDTH = 120;
    /** Height of a row. */
    private static final int ROW = 12;
    /** Spacing of the rows. */
    private static final int SPACING = 2;
    /** Top of the texts of the first row. */
    private static final int TEXT_TOP = TOP + (ROW - UiFixture.GLYPH) / 2;
    /** Left edge of the {@code -} part. */
    private static final int MINUS_X = LEFT + WIDTH / 2;
    /** Left edge of the {@code +} part. */
    private static final int PLUS_X = LEFT + WIDTH - ROW;
    /** Label of the stepper. */
    private static final String SPEED = "SPEED";
    /** Value text of the stepper. */
    private static final String VALUE = "ABC";
    /** Left edge of the value text: centered on the middle of the parts. */
    private static final int VALUE_X = (MINUS_X + ROW + PLUS_X) / 2 - VALUE.length() * UiFixture.ADVANCE / 2;
    /** Number of rectangles of the stepper: its fill, the {@code -} and its sign, the {@code +} and its two bars. */
    private static final int RECTANGLES = 6;
    /** Update steps and frames of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The commands of a frame. */
    private CommandBuffer commands;

    /**
     * Checks a filled rectangle of the shapes of the screen.
     *
     * @param command The command.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @param argb The color.
     */
    private static void assertRectangle(RecordedCommand command, int x, int y, int width, int height, int argb)
    {
        assertEquals((float) x, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals((float) width, command.getScaleX());
        assertEquals((float) height, command.getScaleY());
        assertEquals(argb, command.getTint());
        assertEquals(LAYER, command.getLayer());
    }

    /**
     * Checks the glyph commands of a text.
     *
     * @param frame The recorded frame.
     * @param first The rank of the first glyph.
     * @param text The text.
     * @param left The left edge of the text.
     * @param tint The text color.
     * @return The rank after the last glyph.
     */
    private static int assertText(List<RecordedCommand> frame, int first, String text, int left, int tint)
    {
        for (int i = 0; i < text.length(); i++)
        {
            final RecordedCommand glyph = frame.get(first + i);
            assertEquals(UiFixture.CHARACTERS.indexOf(text.charAt(i)) * UiFixture.GLYPH, glyph.getSourceX());
            assertEquals((float) (left + i * UiFixture.ADVANCE), glyph.getX());
            assertEquals(tint, glyph.getTint());
            assertEquals(LAYER + 1, glyph.getLayer());
        }
        return first + text.length();
    }

    /**
     * Creates the fixture and the command buffer.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        commands = new CommandBuffer(320, 180, 64);
    }

    /**
     * Releases the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Creates the page of the stepper and the button, opened.
     *
     * @param screen The screen.
     * @param rowHeight The height of a row.
     * @param width The width of the column.
     * @return The stepper, focused.
     */
    private static Stepper open(UiScreen screen, int rowHeight, int width)
    {
        final Page page = new Page(screen);
        final Stepper stepper = new Stepper("speed", SPEED, 1.0);
        stepper.setValueText(VALUE);
        page.add(stepper);
        page.add(new Button("back", "BACK"));
        page.column(LEFT, TOP, width, rowHeight, SPACING);
        screen.open(page);
        return stepper;
    }

    /**
     * Draws a frame of a screen and records it.
     *
     * @param screen The screen.
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw(UiScreen screen)
    {
        commands.clear();
        screen.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * With the default theme, the focused stepper draws its fill, then its {@code -} part in the track color with a
     * bar of 6 by 1 pixels in the knob color, then its {@code +} part with the same bar crossed by a vertical one, all
     * on the layer of the fills; its label at the padding and its value text centered between the parts above; no
     * glyph of the font is used for the signs.
     */
    @Test
    void testDefaultTheme()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            open(screen, ROW, WIDTH);

            final List<RecordedCommand> frame = draw(screen);

            assertEquals(RECTANGLES + SPEED.length() + VALUE.length() + "BACK".length(), frame.size());
            assertRectangle(frame.get(0), LEFT, TOP, WIDTH, ROW, UiTheme.DEFAULT_FILL_FOCUSED);
            assertRectangle(frame.get(1), MINUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(2), MINUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_KNOB_COLOR);
            assertRectangle(frame.get(3), PLUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(4), PLUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_KNOB_COLOR);
            assertRectangle(frame.get(5), PLUS_X + 5, TOP + 3, 1, 6, UiTheme.DEFAULT_KNOB_COLOR);
            int rank = assertText(frame, RECTANGLES, SPEED, LEFT + 2, UiTheme.DEFAULT_TEXT_FOCUSED);
            rank = assertText(frame, rank, VALUE, VALUE_X, UiTheme.DEFAULT_TEXT_FOCUSED);
            assertText(frame, rank, "BACK", LEFT + 2, UiTheme.DEFAULT_TEXT_NORMAL);
        }
    }

    /**
     * An empty value text draws no glyph, and the markers of a theme with markers are not drawn around a focused
     * stepper.
     */
    @Test
    void testEmptyValueAndNoMarkers()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withMarkers(true, 0xFF00FF00);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Stepper stepper = open(screen, ROW, WIDTH);
            stepper.setValueText("");

            final List<RecordedCommand> frame = draw(screen);

            assertEquals(RECTANGLES + SPEED.length() + "BACK".length(), frame.size());
        }
    }

    /**
     * A finger pressing the {@code +} part draws the stepper pressed: the part pressed is inverted, in the knob color
     * with its sign in the track color, the other part as before, the texts in the pressed color; once released, the
     * part is drawn as before.
     */
    @Test
    void testPressedPartInverted()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            open(screen, ROW, WIDTH);
            final UiInput input = new UiInput();
            input.setPointer(PLUS_X + 2.0, TOP + 1.0, true, false);
            input.setPrimary(true, true, false);
            screen.update(input, STEP);

            List<RecordedCommand> frame = draw(screen);

            assertRectangle(frame.get(0), LEFT, TOP, WIDTH, ROW, UiTheme.DEFAULT_FILL_PRESSED);
            assertRectangle(frame.get(1), MINUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(2), MINUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_KNOB_COLOR);
            assertRectangle(frame.get(3), PLUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_KNOB_COLOR);
            assertRectangle(frame.get(4), PLUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(5), PLUS_X + 5, TOP + 3, 1, 6, UiTheme.DEFAULT_TRACK_COLOR);
            assertText(frame, RECTANGLES, SPEED, LEFT + 2, UiTheme.DEFAULT_TEXT_PRESSED);

            input.setPrimary(false, false, true);
            screen.update(input, STEP);
            input.setPrimary(false, false, false);
            frame = draw(screen);
            assertRectangle(frame.get(2), PLUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(3), PLUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_KNOB_COLOR);
        }
    }

    /**
     * A finger pressing the {@code -} part inverts it; a press on the label inverts no part.
     */
    @Test
    void testPressedMinusAndLabel()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            open(screen, ROW, WIDTH);
            final UiInput input = new UiInput();
            input.setPointer(MINUS_X + 2.0, TOP + 1.0, true, false);
            input.setPrimary(true, true, false);
            screen.update(input, STEP);

            List<RecordedCommand> frame = draw(screen);
            assertRectangle(frame.get(1), MINUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_KNOB_COLOR);
            assertRectangle(frame.get(2), MINUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(3), PLUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);

            input.setPrimary(false, false, true);
            screen.update(input, STEP);
            input.setPointer(LEFT + 2.0, TOP + 1.0, true, false);
            input.setPrimary(true, true, false);
            screen.update(input, STEP);
            frame = draw(screen);
            assertRectangle(frame.get(1), MINUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(3), PLUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
        }
    }

    /**
     * A disabled stepper draws its parts in the track color with the signs in the disabled text color, and its texts
     * in the disabled text color.
     */
    @Test
    void testDisabled()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final Stepper stepper = open(screen, ROW, WIDTH);
            stepper.setEnabled(false);

            final List<RecordedCommand> frame = draw(screen);

            assertEquals(RECTANGLES - 1 + SPEED.length() + VALUE.length() + "BACK".length(), frame.size());
            assertRectangle(frame.get(0), MINUS_X, TOP, ROW, ROW, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(1), MINUS_X + 3, TOP + 5, 6, 1, UiTheme.DEFAULT_TEXT_DISABLED);
            assertRectangle(frame.get(4), PLUS_X + 5, TOP + 3, 1, 6, UiTheme.DEFAULT_TEXT_DISABLED);
            assertText(frame, RECTANGLES - 1, SPEED, LEFT + 2, UiTheme.DEFAULT_TEXT_DISABLED);
        }
    }

    /**
     * At scale 2 with other slider colors: the parts are 20 pixels wide on rows of 20 ({@code 90} to {@code 110} and
     * {@code 150} to {@code 170}), the signs 10 pixels long and 2 thick, the value text centered on {@code x = 130}.
     */
    @Test
    void testScaled()
    {
        final int track = 0xFF102030;
        final int knob = 0xFF405060;
        final UiTheme theme = new UiTheme(fixture.getFont()).withScale(2)
                                                            .withSliderColors(track, knob)
                                                            .withFillColor(WidgetState.FOCUSED, UiTheme.NO_FILL);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            open(screen, 20, 160);

            final List<RecordedCommand> frame = draw(screen);

            assertRectangle(frame.get(0), 90, TOP, 20, 20, track);
            assertRectangle(frame.get(1), 95, TOP + 9, 10, 2, knob);
            assertRectangle(frame.get(2), 150, TOP, 20, 20, track);
            assertRectangle(frame.get(3), 155, TOP + 9, 10, 2, knob);
            assertRectangle(frame.get(4), 159, TOP + 5, 2, 10, knob);
            final int rank = assertTextScaled(frame, 5 + SPEED.length());
            assertEquals(rank, 5 + SPEED.length() + VALUE.length());
        }
    }

    /**
     * Checks the value text at scale 2: each glyph advances 12 pixels, from {@code 130 - 18}.
     *
     * @param frame The recorded frame.
     * @param first The rank of the first glyph of the value text.
     * @return The rank after the last glyph.
     */
    private static int assertTextScaled(List<RecordedCommand> frame, int first)
    {
        for (int i = 0; i < VALUE.length(); i++)
        {
            assertEquals((float) (130 - 18 + i * 2 * UiFixture.ADVANCE), frame.get(first + i).getX());
        }
        return first + VALUE.length();
    }

    /**
     * Updating with the values changing by the keys, the repeat and the pointer pressing and holding the parts, the
     * game writing the value text in its listener, then drawing the frame, allocates nothing (ADR-0019): a round of
     * {@value #STEPS} steps allocates less than {@value #ALLOCATION_TOLERANCE} bytes, where one allocation per step
     * would be at least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final Page page = new Page(screen);
            final Stepper unbounded = new Stepper("unbounded", "U", 1.0);
            final Stepper bounded = new Stepper("bounded", "B", -50.0, 50.0, 5.0);
            page.add(unbounded);
            page.add(bounded);
            page.add(new Button("back", "BACK"));
            page.column(LEFT, TOP, WIDTH, ROW, SPACING);
            screen.open(page);
            final UiInput input = new UiInput();
            final int[] result = new int[2];
            final StringBuilder text = new StringBuilder(16);
            final UiListener counter = new UiListener()
            {
                @Override
                public void onChanged(Widget widget)
                {
                    final Stepper stepper = (Stepper) widget;
                    text.setLength(0);
                    text.append((long) stepper.getValue());
                    stepper.setValueText(text);
                    result[1]++;
                }
            };
            screen.setListener(counter);

            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < STEPS; i++)
                {
                    input.setHeld(Direction.DOWN, i % 50 == 0);
                    input.setHeld(Direction.RIGHT, i % 50 > 10 && i % 50 < 30);
                    input.setHeld(Direction.LEFT, i % 50 > 32 && i % 50 < 48);
                    final boolean plus = i % 64 < 32;
                    final double px = MINUS_X + 2.0 + (plus ? ROW * 4.0 : 0.0);
                    final double py = TOP + (double) (i % (2 * ROW + SPACING));
                    input.setPointer(px, py, true, i % 32 < 16);
                    input.setPrimary(i % 8 == 1, i % 8 >= 1 && i % 8 <= 5, i % 8 == 6);
                    screen.update(input, STEP * 4.0);
                    commands.clear();
                    screen.render(commands, LAYER);
                    result[0] += commands.size();
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertTrue(result[0] > 0);
            assertTrue(result[1] > 0);
        }
    }
}
