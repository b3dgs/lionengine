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
 * Tests of the drawing of the value widgets on the recording backend: the track and the knob of a slider, the value
 * texts, the value markers of the focused or pressed value widget, and no allocation per update and frame while the
 * values change by the keys and the pointer (REQ-UI-005, REQ-UI-006, ADR-0198 decisions 9 and 12, ADR-0207).
 *
 * <p>
 * The page holds the slider {@code MUSIC} from 0 to 100 on 50, then the button {@code BACK}, in a column at
 * {@code (10, 20)} 120 pixels wide, rows of 12 pixels 2 pixels apart. The font has glyphs of 8 by 8 pixels advancing 6
 * pixels and the padding is 2 pixels: the value column of the slider is 20 pixels wide, its track runs from
 * {@code x = 70} over 40 pixels, and the texts of the first row are drawn from {@code y = 22}.
 * </p>
 */
final class ValueWidgetsRenderTest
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
    /** Left edge of the track. */
    private static final int TRACK_X = LEFT + WIDTH / 2;
    /** Width of the track. */
    private static final int TRACK_WIDTH = 40;
    /** Label of the slider. */
    private static final String MUSIC = "MUSIC";
    /** Value text of the slider. */
    private static final String FIFTY = "50";
    /** Color of the markers. */
    private static final int MARKER = 0xFF00FF00;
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
     * @param scale The scale.
     * @param tint The text color.
     * @return The rank after the last glyph.
     */
    private static int assertText(List<RecordedCommand> frame, int first, String text, int left, int scale, int tint)
    {
        for (int i = 0; i < text.length(); i++)
        {
            final RecordedCommand glyph = frame.get(first + i);
            assertEquals(UiFixture.CHARACTERS.indexOf(text.charAt(i)) * UiFixture.GLYPH, glyph.getSourceX());
            final int x = left + i * UiFixture.ADVANCE * scale;
            assertEquals((float) x, glyph.getX());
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
     * Creates the page of the slider and the button, opened.
     *
     * @param screen The screen.
     * @param rowHeight The height of a row.
     * @param width The width of the column.
     * @return The page, focused on the slider.
     */
    private static Page open(UiScreen screen, int rowHeight, int width)
    {
        final Page page = new Page(screen);
        final Slider slider = new Slider("music", MUSIC, 0, 100);
        slider.setValue(50);
        page.add(slider);
        page.add(new Button("back", "BACK"));
        page.column(LEFT, TOP, width, rowHeight, SPACING);
        screen.open(page);
        return page;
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
     * With the default theme, the focused slider draws its fill, then its track, a line of 1 pixel centered in the row
     * in gray, then its knob, 3 pixels wide and 8 high at the top of the texts, centered on the middle of the track for
     * 50, in white, all on the layer of the fills; its label and its number above; no marker without markers.
     */
    @Test
    void testSliderDefaultTheme()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            open(screen, ROW, WIDTH);

            final List<RecordedCommand> frame = draw(screen);

            assertEquals(3 + MUSIC.length() + FIFTY.length() + "BACK".length(), frame.size());
            assertRectangle(frame.get(0), LEFT, TOP, WIDTH, ROW, UiTheme.DEFAULT_FILL_FOCUSED);
            assertRectangle(frame.get(1), TRACK_X, TOP + 5, TRACK_WIDTH, 1, UiTheme.DEFAULT_TRACK_COLOR);
            assertRectangle(frame.get(2), TRACK_X + 20 - 1, TEXT_TOP, 3, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
            int rank = assertText(frame, 3, MUSIC, LEFT + 2, 1, UiTheme.DEFAULT_TEXT_FOCUSED);
            rank = assertText(frame, rank, FIFTY, LEFT + WIDTH - 2 - 12, 1, UiTheme.DEFAULT_TEXT_FOCUSED);
            assertText(frame, rank, "BACK", LEFT + 2, 1, UiTheme.DEFAULT_TEXT_NORMAL);
        }
    }

    /**
     * The knob follows the value: on the left end of the track at the minimum, on its right end at the maximum.
     */
    @Test
    void testKnobAtEnds()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final Slider slider = (Slider) open(screen, ROW, WIDTH).getWidgets().get(0);

            slider.setValue(0);
            assertRectangle(draw(screen).get(2), TRACK_X - 1, TEXT_TOP, 3, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
            slider.setValue(100);
            final RecordedCommand knob = draw(screen).get(2);
            assertRectangle(knob, TRACK_X + TRACK_WIDTH - 1, TEXT_TOP, 3, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
        }
    }

    /**
     * At scale 2 with a knob 4 pixels wide and other colors: the value column is {@code 3 * 12 + 2 = 38} pixels wide,
     * the track runs from {@code x = 90} over 42 pixels and is 2 pixels thick, the knob is 8 pixels wide and 16 high,
     * centered on {@code 90 + 21}.
     */
    @Test
    void testSliderScaled()
    {
        final int track = 0xFF102030;
        final int knob = 0xFF405060;
        final UiTheme theme = new UiTheme(fixture.getFont()).withScale(2)
                                                            .withKnobWidth(4)
                                                            .withSliderColors(track, knob)
                                                            .withFillColor(WidgetState.FOCUSED, UiTheme.NO_FILL);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            open(screen, 20, 160);

            final List<RecordedCommand> frame = draw(screen);

            assertRectangle(frame.get(0), 90, TOP + 9, 42, 2, track);
            assertRectangle(frame.get(1), 90 + 21 - 4, TOP + 2, 8, 16, knob);
        }
    }

    /**
     * With the markers on, the focused slider has a {@code <} 5 pixels left of its number and a {@code >} 5 pixels
     * right of it, in the marker color, after its texts; the focused button has none, and neither has the slider once
     * the focus left it.
     */
    @Test
    void testMarkers()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withMarkers(true, MARKER);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            open(screen, ROW, WIDTH);

            List<RecordedCommand> frame = draw(screen);
            final int valueLeft = LEFT + WIDTH - 2 - 12;
            int rank = assertText(frame, 3 + MUSIC.length() + FIFTY.length(), "<", valueLeft - 5 - 6, 1, MARKER);
            rank = assertText(frame, rank, ">", LEFT + WIDTH - 2 + 5, 1, MARKER);
            assertEquals(rank + "BACK".length(), frame.size());

            screen.update(held(Direction.DOWN), STEP);
            frame = draw(screen);
            assertEquals(3 + MUSIC.length() + FIFTY.length() + "BACK".length(), frame.size());
        }
    }

    /**
     * With the markers on, a finger pressing the slider draws it pressed with its markers; once released, the focus is
     * hidden and the markers with it. A focused choice and a focused toggle draw them around their value text.
     */
    @Test
    void testMarkersPressedAndOtherWidgets()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withMarkers(true, MARKER);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            open(screen, ROW, WIDTH);
            final UiInput input = new UiInput();
            input.setPointer(TRACK_X + 20.0, TOP + 1.0, true, false);
            input.setPrimary(true, true, false);
            screen.update(input, STEP);

            List<RecordedCommand> frame = draw(screen);
            int rank = 3 + MUSIC.length();
            rank = assertText(frame, rank, FIFTY, LEFT + WIDTH - 2 - 12, 1, UiTheme.DEFAULT_TEXT_PRESSED);
            assertText(frame, rank, "<", LEFT + WIDTH - 2 - 12 - 5 - 6, 1, MARKER);

            input.setPrimary(false, false, true);
            screen.update(input, STEP);
            frame = draw(screen);
            assertEquals(2 + MUSIC.length() + FIFTY.length() + "BACK".length(), frame.size());

            final Page values = new Page(screen);
            values.add(new Toggle("toggle", "T", "OFF", "ON"));
            values.add(new Choice("choice", "C", "AB"));
            values.column(LEFT, TOP, WIDTH, ROW, SPACING);
            screen.open(values);
            screen.update(held(Direction.DOWN), STEP);
            frame = draw(screen);
            rank = 1 + "T".length() + "OFF".length() + "C".length() + "AB".length();
            rank = assertText(frame, rank, "<", LEFT + WIDTH - 2 - 12 - 5 - 6, 1, MARKER);
            assertText(frame, rank, ">", LEFT + WIDTH - 2 + 5, 1, MARKER);

            screen.update(new UiInput(), STEP);
            screen.update(held(Direction.UP), STEP);
            frame = draw(screen);
            rank = 1 + "T".length() + "OFF".length();
            rank = assertText(frame, rank, "<", LEFT + WIDTH - 2 - 18 - 5 - 6, 1, MARKER);
            rank = assertText(frame, rank, ">", LEFT + WIDTH - 2 + 5, 1, MARKER);
            assertEquals(rank + "C".length() + "AB".length(), frame.size());
        }
    }

    /**
     * Returns an input with one direction held and nothing else.
     *
     * @param direction The direction held.
     * @return The input of a step.
     */
    private static UiInput held(Direction direction)
    {
        final UiInput input = new UiInput();
        input.setHeld(direction, true);
        return input;
    }

    /**
     * Updating with the values changing by the keys, the repeat, {@code confirm} and the pointer dragging the slider,
     * then drawing the frame with the markers, allocates nothing (ADR-0019): a round of {@value #STEPS} steps allocates
     * less than {@value #ALLOCATION_TOLERANCE} bytes, where one allocation per step would be at least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withMarkers(true, MARKER);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Page page = new Page(screen);
            page.add(new Toggle("toggle", "T", "OFF", "ON"));
            page.add(new Choice("choice", "C", "A", "B", "C"));
            final Slider slider = new Slider("slider", "S", -1000, 1000, 5);
            page.add(slider);
            page.column(LEFT, TOP, WIDTH, ROW, SPACING);
            screen.open(page);
            final UiInput input = new UiInput();
            final int[] result = new int[2];
            final UiListener counter = new UiListener()
            {
                @Override
                public void onChanged(Widget widget)
                {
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
                    input.setConfirmPressed(i % 16 == 3);
                    final double px = LEFT + (double) (i * 7 % WIDTH);
                    final double py = TOP + (double) (i % (3 * ROW + 2 * SPACING));
                    input.setPointer(px, py, true, i % 32 < 16);
                    input.setPrimary(i % 8 == 1, i % 8 >= 1 && i % 8 <= 5, i % 8 == 6);
                    screen.update(input, STEP);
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
