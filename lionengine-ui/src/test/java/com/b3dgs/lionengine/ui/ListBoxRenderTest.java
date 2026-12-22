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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the drawing of {@link ListBox} on the recording backend: the fill of its state, the selection fill, the
 * visible rows and their colors, and no allocation per update and frame while the list is played by the keys and the
 * pointer (REQ-UI-005, REQ-UI-006, ADR-0198 decisions 6 and 9, ADR-0216).
 *
 * <p>
 * The page holds the list {@code list} of five rows of 12 pixels at {@code (10, 20)} 100 by 36 pixels (three visible
 * rows), then the button {@code BACK} at {@code (10, 56)} 100 by 12 pixels. The font has glyphs of 8 by 8 pixels
 * advancing 6 pixels and the padding is 2 pixels: the text of a row starts at {@code x = 12}, 2 pixels under the top of
 * the row.
 * </p>
 */
final class ListBoxRenderTest
{
    /** Layer of the fills. */
    private static final int LAYER = 4;
    /** Left edge of the widgets. */
    private static final int LEFT = 10;
    /** Top edge of the list. */
    private static final int TOP = 20;
    /** Width of the widgets. */
    private static final int WIDTH = 100;
    /** Height of a row. */
    private static final int ROW = 12;
    /** Visible rows. */
    private static final int VISIBLE = 3;
    /** Rows of the source. */
    private static final int COUNT = 5;
    /** Top of the button. */
    private static final int BUTTON_TOP = TOP + VISIBLE * ROW;
    /** Left edge of the texts. */
    private static final int TEXT_LEFT = LEFT + 2;
    /** Offset of a text from the top of its row. */
    private static final int TEXT_OFFSET = (ROW - UiFixture.GLYPH) / 2;
    /** Label of the button. */
    private static final String BACK = "BACK";
    /** Characters of the text of a row of one digit. */
    private static final int ROW_TEXT = Rows.PREFIX.length() + 1;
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
     * Checks a filled rectangle of the shapes of the screen, the width of the widgets.
     *
     * @param command The command.
     * @param y The top edge.
     * @param height The height.
     * @param argb The color.
     */
    private static void assertBand(RecordedCommand command, int y, int height, int argb)
    {
        assertEquals((float) LEFT, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals((float) WIDTH, command.getScaleX());
        assertEquals((float) height, command.getScaleY());
        assertEquals(argb, command.getTint());
        assertEquals(LAYER, command.getLayer());
    }

    /**
     * Checks the glyph commands of a text drawn from the left edge of the texts.
     *
     * @param frame The recorded frame.
     * @param first The rank of the first glyph.
     * @param text The text.
     * @param top The top of the text.
     * @param tint The text color.
     * @return The rank after the last glyph.
     */
    private static int assertText(List<RecordedCommand> frame, int first, String text, int top, int tint)
    {
        for (int i = 0; i < text.length(); i++)
        {
            final RecordedCommand glyph = frame.get(first + i);
            assertEquals(UiFixture.CHARACTERS.indexOf(text.charAt(i)) * UiFixture.GLYPH, glyph.getSourceX());
            assertEquals((float) (TEXT_LEFT + i * UiFixture.ADVANCE), glyph.getX());
            assertEquals((float) top, glyph.getY());
            assertEquals(tint, glyph.getTint());
            assertEquals(LAYER + 1, glyph.getLayer());
        }
        return first + text.length();
    }

    /**
     * Returns the top of the text of a visible row.
     *
     * @param rank The rank of the row from the top of the list.
     * @return The top of its text.
     */
    private static int rowTextTop(int rank)
    {
        return TOP + rank * ROW + TEXT_OFFSET;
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
     * Creates the page of the list and the button, opened, focused on the list.
     *
     * @param screen The screen.
     * @param rows The source of the list.
     * @return The list.
     */
    private static ListBox open(UiScreen screen, Rows rows)
    {
        final Page page = new Page(screen);
        final ListBox list = new ListBox("list", rows, ROW);
        page.add(list);
        final Button button = new Button("back", BACK);
        page.add(button);
        list.setBounds(LEFT, TOP, WIDTH, VISIBLE * ROW);
        button.setBounds(LEFT, BUTTON_TOP, WIDTH, ROW);
        screen.open(page);
        return list;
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
     * The focused list draws the focused fill over its rectangle, the selection fill over its first row, then the
     * three visible rows, the selected one in the focused text color, the others in the normal one; neither its label
     * nor its value text; the button follows.
     */
    @Test
    void testFocusedList()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final ListBox list = open(screen, new Rows(COUNT));
            list.setLabel("LABEL");

            final List<RecordedCommand> frame = draw(screen);

            assertEquals(2 + VISIBLE * ROW_TEXT + BACK.length(), frame.size());
            assertBand(frame.get(0), TOP, VISIBLE * ROW, UiTheme.DEFAULT_FILL_FOCUSED);
            assertBand(frame.get(1), TOP, ROW, UiTheme.DEFAULT_SELECTION_COLOR);
            int rank = assertText(frame, 2, "ROW0", rowTextTop(0), UiTheme.DEFAULT_TEXT_FOCUSED);
            rank = assertText(frame, rank, "ROW1", rowTextTop(1), UiTheme.DEFAULT_TEXT_NORMAL);
            rank = assertText(frame, rank, "ROW2", rowTextTop(2), UiTheme.DEFAULT_TEXT_NORMAL);
            assertText(frame, rank, BACK, BUTTON_TOP + TEXT_OFFSET, UiTheme.DEFAULT_TEXT_NORMAL);
        }
    }

    /**
     * A selection set at the last row scrolls the list: the rows 2 to 4 are drawn, the selection fill over the third
     * visible row; a source of two rows draws two rows.
     */
    @Test
    void testScrolledAndShortSource()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final Rows rows = new Rows(COUNT);
            final ListBox list = open(screen, rows);
            list.setSelected(COUNT - 1);

            List<RecordedCommand> frame = draw(screen);
            assertBand(frame.get(1), TOP + 2 * ROW, ROW, UiTheme.DEFAULT_SELECTION_COLOR);
            int rank = assertText(frame, 2, "ROW2", rowTextTop(0), UiTheme.DEFAULT_TEXT_NORMAL);
            rank = assertText(frame, rank, "ROW3", rowTextTop(1), UiTheme.DEFAULT_TEXT_NORMAL);
            assertText(frame, rank, "ROW4", rowTextTop(2), UiTheme.DEFAULT_TEXT_FOCUSED);

            rows.setCount(2);
            frame = draw(screen);
            assertEquals(2 + 2 * ROW_TEXT + BACK.length(), frame.size());
            assertBand(frame.get(1), TOP + ROW, ROW, UiTheme.DEFAULT_SELECTION_COLOR);
            rank = assertText(frame, 2, "ROW0", rowTextTop(0), UiTheme.DEFAULT_TEXT_NORMAL);
            assertText(frame, rank, "ROW1", rowTextTop(1), UiTheme.DEFAULT_TEXT_FOCUSED);
        }
    }

    /**
     * Without selection color, no selection fill is drawn; a disabled list draws no fill and its rows in the disabled
     * text color, the selected one included; an empty list draws its fill only.
     */
    @Test
    void testNoSelectionColorDisabledAndEmpty()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withSelectionColor(UiTheme.NO_FILL);
        try (UiScreen screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Rows rows = new Rows(COUNT);
            final ListBox list = open(screen, rows);

            List<RecordedCommand> frame = draw(screen);
            assertEquals(1 + VISIBLE * ROW_TEXT + BACK.length(), frame.size());
            assertText(frame, 1, "ROW0", rowTextTop(0), UiTheme.DEFAULT_TEXT_FOCUSED);

            list.setEnabled(false);
            screen.update(new UiInput(), STEP);
            frame = draw(screen);
            assertBand(frame.get(0), BUTTON_TOP, ROW, UiTheme.DEFAULT_FILL_FOCUSED);
            int rank = assertText(frame, 1, "ROW0", rowTextTop(0), UiTheme.DEFAULT_TEXT_DISABLED);
            assertText(frame, rank, "ROW1", rowTextTop(1), UiTheme.DEFAULT_TEXT_DISABLED);

            list.setEnabled(true);
            rows.setCount(0);
            screen.update(new UiInput(), STEP);
            assertEquals(1 + BACK.length(), draw(screen).size());
        }
    }

    /**
     * A list pressed by a finger is drawn pressed: the pressed fill, the selection fill, the selected row in the
     * pressed text color; once the finger has tapped the button, the list is drawn normal with its selection fill.
     */
    @Test
    void testPressedAndNormal()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            open(screen, new Rows(COUNT));
            final UiInput input = new UiInput();
            input.setPointer(LEFT + 1.0, TOP + ROW + 1.0, true, false);
            input.setPrimary(true, true, false);
            screen.update(input, STEP);

            List<RecordedCommand> frame = draw(screen);
            assertBand(frame.get(0), TOP, VISIBLE * ROW, UiTheme.DEFAULT_FILL_PRESSED);
            assertBand(frame.get(1), TOP, ROW, UiTheme.DEFAULT_SELECTION_COLOR);
            int rank = assertText(frame, 2, "ROW0", rowTextTop(0), UiTheme.DEFAULT_TEXT_PRESSED);
            assertText(frame, rank, "ROW1", rowTextTop(1), UiTheme.DEFAULT_TEXT_NORMAL);

            input.setPrimary(false, false, true);
            input.setPointer(LEFT + 1.0, BUTTON_TOP + 1.0, true, false);
            screen.update(input, STEP);
            input.setPrimary(true, false, true);
            screen.update(input, STEP);
            frame = draw(screen);
            assertBand(frame.get(0), TOP, ROW, UiTheme.DEFAULT_SELECTION_COLOR);
            rank = assertText(frame, 1, "ROW0", rowTextTop(0), UiTheme.DEFAULT_TEXT_NORMAL);
            assertText(frame, rank, "ROW1", rowTextTop(1), UiTheme.DEFAULT_TEXT_NORMAL);
        }
    }

    /**
     * Updating with the selection moved by held directions, {@code confirm}, the pointer tapping and dragging the
     * rows, then drawing the frame, allocates nothing (ADR-0019): a round of {@value #STEPS} steps allocates less than
     * {@value #ALLOCATION_TOLERANCE} bytes, where one allocation per step would be at least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            open(screen, new Rows(COUNT * COUNT));
            final UiInput input = new UiInput();
            final int[] result = new int[3];
            final UiListener counter = new UiListener()
            {
                @Override
                public void onChanged(Widget widget)
                {
                    result[1]++;
                }

                @Override
                public void onActivated(Widget widget)
                {
                    result[2]++;
                }
            };
            screen.setListener(counter);

            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < STEPS; i++)
                {
                    input.setHeld(Direction.DOWN, i % 100 < 40);
                    input.setHeld(Direction.UP, i % 100 > 50 && i % 100 < 90);
                    input.setConfirmPressed(i % 16 == 3);
                    final double py = TOP + (double) (i * 3 % (VISIBLE * ROW + ROW));
                    input.setPointer(LEFT + 1.0, py, true, i % 64 < 32);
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
            assertTrue(result[2] > 0);
        }
    }

    /**
     * The scroll bar, off by default, is drawn after the rows while some are out of view: its knob is as high as the
     * share of the rows shown, at the place of the first one (KIT-15, ADR-0467).
     */
    @Test
    void testScrollBar()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final Rows rows = new Rows(COUNT);
            final ListBox list = open(screen, rows);
            final int before = draw(screen).size();
            assertFalse(list.hasScrollBar());
            list.setScrollBar(true);
            assertTrue(list.hasScrollBar());
            list.setSelected(COUNT - 1);

            final List<RecordedCommand> frame = draw(screen);
            assertEquals(before + 2, frame.size());
            final float left = LEFT + WIDTH - UiTheme.DEFAULT_KNOB_WIDTH;
            final RecordedCommand track = tinted(frame, UiTheme.DEFAULT_TRACK_COLOR);
            assertEquals(left, track.getX());
            assertEquals((float) TOP, track.getY());
            assertEquals((float) UiTheme.DEFAULT_KNOB_WIDTH, track.getScaleX());
            assertEquals((float) (VISIBLE * ROW), track.getScaleY());
            final int height = VISIBLE * ROW * VISIBLE / COUNT;
            final RecordedCommand knob = frame.stream()
                                              .filter(command -> command.getX() == left && command != track)
                                              .findFirst()
                                              .orElseThrow();
            assertEquals(UiTheme.DEFAULT_KNOB_COLOR, knob.getTint());
            assertEquals((float) height, knob.getScaleY());
            assertEquals((float) (TOP + VISIBLE * ROW - height), knob.getY());

            rows.setCount(VISIBLE);
            assertTrue(draw(screen).stream().noneMatch(command -> command.getX() == left));
        }
    }

    /**
     * Returns the first command of a tint.
     *
     * @param frame The recorded frame.
     * @param tint The tint.
     * @return The command.
     */
    private static RecordedCommand tinted(List<RecordedCommand> frame, int tint)
    {
        return frame.stream().filter(command -> command.getTint() == tint).findFirst().orElseThrow();
    }

    /**
     * The knob of a long list is not lower than it is wide, and reaches the bottom of the track at the last row.
     */
    @Test
    void testScrollBarSmallestKnob()
    {
        try (UiScreen screen = fixture.createScreen())
        {
            final int many = VISIBLE * ROW * COUNT;
            final ListBox list = open(screen, new Rows(many));
            list.setScrollBar(true);
            list.setSelected(many - 1);

            final RecordedCommand knob = tinted(draw(screen), UiTheme.DEFAULT_KNOB_COLOR);
            assertEquals((float) UiTheme.DEFAULT_KNOB_WIDTH, knob.getScaleY());
            assertEquals((float) (TOP + VISIBLE * ROW - UiTheme.DEFAULT_KNOB_WIDTH), knob.getY());
        }
    }
}
