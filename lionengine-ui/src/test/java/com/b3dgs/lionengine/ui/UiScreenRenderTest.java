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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the drawing of {@link UiScreen} on the recording backend: the recorded commands of a page of three buttons
 * in each state, the fills drawn by the shapes of the screen, the layers, the theme values, the pressed look and the
 * hidden focus of a touch, the shapes closed with the screen, and no allocation per update and frame with the pointer
 * moving (REQ-UI-001, REQ-UI-004, REQ-UI-006, ADR-0197, ADR-0198 decisions 4 and 9, ADR-0201, ADR-0203).
 *
 * <p>
 * The page holds {@code PLAY} (focused), {@code OPTIONS} with the value text {@code ON}, and {@code QUIT} (disabled),
 * in a column at {@code (10, 20)}, 100 pixels wide, rows of 12 pixels 2 pixels apart. The font has glyphs of 8 by 8
 * pixels advancing 6 pixels, so that a text of a row is drawn 2 pixels below its top.
 * </p>
 */
final class UiScreenRenderTest
{
    /** Layer of the fills. */
    private static final int LAYER = 4;
    /** Layer of the font before the screen draws. */
    private static final int FONT_LAYER = 9;
    /** Left edge of the column. */
    private static final int LEFT = 10;
    /** Top edge of the column. */
    private static final int TOP = 20;
    /** Width of the column. */
    private static final int WIDTH = 100;
    /** Height of a row. */
    private static final int ROW = 12;
    /** Spacing of the rows. */
    private static final int SPACING = 2;
    /** Text of the first button. */
    private static final String PLAY = "PLAY";
    /** Text of the second button. */
    private static final String OPTIONS = "OPTIONS";
    /** Value text of the second button. */
    private static final String ON = "ON";
    /** Text of the third button. */
    private static final String QUIT = "QUIT";
    /** Update steps and frames of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The page of three buttons. */
    private Page page;

    /**
     * Returns the top edge of the text of a row.
     *
     * @param row The row.
     * @return The top edge, in pixels.
     */
    private static int textTop(int row)
    {
        return TOP + row * (ROW + SPACING) + (ROW - UiFixture.GLYPH) / 2;
    }

    /**
     * Checks a fill command: the filled rectangle of the shapes, one entry of their white pixel scaled to the rectangle
     * of the widget, tinted with the fill color, its alpha the opacity (ADR-0197 decisions 2 and 3).
     *
     * @param command The command.
     * @param row The row of the widget.
     * @param argb The fill color.
     */
    private static void assertFill(RecordedCommand command, int row, int argb)
    {
        assertEquals(0, command.getSourceX());
        assertEquals(0, command.getSourceY());
        assertEquals(1, command.getSourceWidth());
        assertEquals(1, command.getSourceHeight());
        final int top = TOP + row * (ROW + SPACING);
        assertEquals((float) LEFT, command.getX());
        assertEquals((float) top, command.getY());
        assertEquals((float) WIDTH, command.getScaleX());
        assertEquals((float) ROW, command.getScaleY());
        assertEquals(0.0F, command.getRotation());
        assertEquals(argb, command.getTint());
        assertEquals(1.0F, command.getAlpha());
        assertEquals(LAYER, command.getLayer());
        assertEquals(BlendMode.NORMAL, command.getBlend());
    }

    /**
     * Checks the glyph commands of a text.
     *
     * @param frame The recorded frame.
     * @param first The rank of the first glyph.
     * @param text The text.
     * @param left The left edge of the text.
     * @param top The top edge of the text.
     * @param tint The text color.
     * @return The rank after the last glyph.
     */
    private static int assertText(List<RecordedCommand> frame, int first, String text, int left, int top, int tint)
    {
        for (int i = 0; i < text.length(); i++)
        {
            final RecordedCommand glyph = frame.get(first + i);
            final int index = UiFixture.CHARACTERS.indexOf(text.charAt(i));
            assertEquals(index * UiFixture.GLYPH, glyph.getSourceX());
            assertEquals(UiFixture.GLYPH, glyph.getSourceWidth());
            final int x = left + i * UiFixture.ADVANCE;
            assertEquals((float) x, glyph.getX());
            assertEquals((float) top, glyph.getY());
            assertEquals(tint, glyph.getTint());
            assertEquals(LAYER + 1, glyph.getLayer());
        }
        return first + text.length();
    }

    /**
     * Creates the screen with the page of three buttons, opened.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        fixture.getFont().setLayer(FONT_LAYER);
        screen = fixture.createScreen();
        commands = new CommandBuffer(320, 180, 64);
        page = createPage(screen);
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
     * Creates the page of three buttons.
     *
     * @param owner The screen of the page.
     * @return The page, the third button disabled.
     */
    private static Page createPage(UiScreen owner)
    {
        final Page created = new Page(owner);
        created.add(new Button(PLAY, PLAY));
        final Button options = new Button(OPTIONS, OPTIONS);
        options.setValueText(ON);
        created.add(options);
        final Button quit = new Button(QUIT, QUIT);
        quit.setEnabled(false);
        created.add(quit);
        created.column(LEFT, TOP, WIDTH, ROW, SPACING);
        return created;
    }

    /**
     * Draws a frame of a screen and records it.
     *
     * @param drawn The screen.
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw(UiScreen drawn)
    {
        commands.clear();
        drawn.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * With the default theme, the focused button is filled on the layer given and the texts are drawn above: each
     * label at the padding from the left edge, the value text at the padding from the right edge, in the text color
     * of the state of their button (focused, normal, disabled); the layer of the font is restored.
     */
    @Test
    void testDefaultTheme()
    {
        final List<RecordedCommand> frame = draw(screen);

        assertEquals(1 + PLAY.length() + OPTIONS.length() + ON.length() + QUIT.length(), frame.size());
        assertFill(frame.get(0), 0, UiTheme.DEFAULT_FILL_FOCUSED);
        int rank = assertText(frame, 1, PLAY, LEFT + 2, textTop(0), UiTheme.DEFAULT_TEXT_FOCUSED);
        rank = assertText(frame, rank, OPTIONS, LEFT + 2, textTop(1), UiTheme.DEFAULT_TEXT_NORMAL);
        final int valueLeft = LEFT + WIDTH - 2 - ON.length() * UiFixture.ADVANCE;
        rank = assertText(frame, rank, ON, valueLeft, textTop(1), UiTheme.DEFAULT_TEXT_NORMAL);
        assertText(frame, rank, QUIT, LEFT + 2, textTop(2), UiTheme.DEFAULT_TEXT_DISABLED);
        assertEquals(FONT_LAYER, fixture.getFont().getLayer());
    }

    /**
     * A theme with a fill for every state fills each button in the color of its state; the fill and the text colors
     * follow the focus when it moves.
     */
    @Test
    void testStates()
    {
        final int normal = 0x20FF0000;
        final int disabled = 0x10000000;
        final UiTheme theme = screen.getTheme()
                                    .withFillColor(WidgetState.NORMAL, normal)
                                    .withFillColor(WidgetState.DISABLED, disabled);
        try (UiScreen filled = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Page filledPage = createPage(filled);
            filled.open(filledPage);
            final UiInput input = new UiInput();
            input.setHeld(Direction.DOWN, true);
            filled.update(input, STEP);

            final List<RecordedCommand> frame = draw(filled);

            assertEquals(3 + PLAY.length() + OPTIONS.length() + ON.length() + QUIT.length(), frame.size());
            assertFill(frame.get(0), 0, normal);
            assertFill(frame.get(1), 1, UiTheme.DEFAULT_FILL_FOCUSED);
            assertFill(frame.get(2), 2, disabled);
            int rank = assertText(frame, 3, PLAY, LEFT + 2, textTop(0), UiTheme.DEFAULT_TEXT_NORMAL);
            rank = assertText(frame, rank, OPTIONS, LEFT + 2, textTop(1), UiTheme.DEFAULT_TEXT_FOCUSED);
            final int valueLeft = LEFT + WIDTH - 2 - ON.length() * UiFixture.ADVANCE;
            assertText(frame, rank, ON, valueLeft, textTop(1), UiTheme.DEFAULT_TEXT_FOCUSED);
        }
    }

    /**
     * The scale and the padding of the theme move and scale the texts; a hidden widget is not drawn; a label is drawn
     * in the normal look and an empty label draws nothing.
     */
    @Test
    void testScalePaddingHiddenLabel()
    {
        final UiTheme theme = screen.getTheme().withScale(2).withPadding(4);
        try (UiScreen scaled = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Page scaledPage = new Page(scaled);
            final Label title = new Label("title", "AB");
            title.setBounds(0, 0, 50, 20);
            scaledPage.add(title);
            final Button hidden = new Button("hidden", "HIDDEN");
            hidden.setVisible(false);
            scaledPage.add(hidden);
            final Button empty = new Button("empty", "");
            empty.setBounds(0, 30, 50, 10);
            scaledPage.add(empty);
            scaled.open(scaledPage);

            final List<RecordedCommand> frame = draw(scaled);

            assertEquals(1 + 2, frame.size());
            final RecordedCommand fill = frame.get(0);
            assertEquals(30.0F, fill.getY());
            assertEquals(LAYER, fill.getLayer());
            for (int i = 0; i < 2; i++)
            {
                final RecordedCommand glyph = frame.get(1 + i);
                assertEquals(4.0F + i * 2 * UiFixture.ADVANCE, glyph.getX());
                assertEquals(2.0F, glyph.getY());
                assertEquals(2.0F, glyph.getScaleX());
                assertEquals(UiTheme.DEFAULT_TEXT_NORMAL, glyph.getTint());
            }
        }
    }

    /**
     * A screen without page draws nothing; a {@code null} buffer is refused; a closed screen cannot be drawn.
     */
    @Test
    void testRenderRefused()
    {
        final UiScreen empty = fixture.createScreen();
        assertEquals(List.of(), draw(empty));
        assertThrows(IllegalArgumentException.class, () -> empty.render(null, LAYER));
        empty.close();
        assertThrows(IllegalStateException.class, () -> empty.render(commands, LAYER));
    }

    /**
     * Each screen owns the shapes of its fills: their texture of one white pixel lives in the store of the backend
     * until the close of its screen, not in the image cache, and a second close is harmless.
     */
    @Test
    void testShapesClosed()
    {
        final int texture = draw(screen).get(0).getTexture();
        assertTrue(fixture.getBackend().isAlive(texture));
        final UiScreen second = fixture.createScreen();
        final Page secondPage = createPage(second);
        second.open(secondPage);
        final int secondTexture = draw(second).get(0).getTexture();
        assertNotEquals(texture, secondTexture);

        screen.close();
        assertFalse(fixture.getBackend().isAlive(texture));
        assertTrue(fixture.getBackend().isAlive(secondTexture));
        second.close();
        second.close();
        assertFalse(fixture.getBackend().isAlive(secondTexture));
    }

    /**
     * A finger pressing the second button draws it pressed (fill and text) and hides the focus of the first; slid off
     * it, the button is drawn normal and the focus stays hidden; a direction shows the focus again. A mouse press keeps
     * the focus shown on the pressed button once the pointer slides off.
     */
    @Test
    void testPressedLook()
    {
        final UiInput input = new UiInput();
        final int optionsLeft = LEFT + 1;
        final int optionsTop = TOP + ROW + SPACING + 1;
        final double optionsX = (double) optionsLeft;
        final double optionsY = (double) optionsTop;
        input.setPointer(optionsX, optionsY, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);

        List<RecordedCommand> frame = draw(screen);
        assertEquals(1 + PLAY.length() + OPTIONS.length() + ON.length() + QUIT.length(), frame.size());
        assertFill(frame.get(0), 1, UiTheme.DEFAULT_FILL_PRESSED);
        int rank = assertText(frame, 1, PLAY, LEFT + 2, textTop(0), UiTheme.DEFAULT_TEXT_NORMAL);
        assertText(frame, rank, OPTIONS, LEFT + 2, textTop(1), UiTheme.DEFAULT_TEXT_PRESSED);

        input.setPointer(0.0, 0.0, true, false);
        input.setPrimary(false, true, false);
        screen.update(input, STEP);
        frame = draw(screen);
        assertEquals(PLAY.length() + OPTIONS.length() + ON.length() + QUIT.length(), frame.size());
        rank = assertText(frame, 0, PLAY, LEFT + 2, textTop(0), UiTheme.DEFAULT_TEXT_NORMAL);
        assertText(frame, rank, OPTIONS, LEFT + 2, textTop(1), UiTheme.DEFAULT_TEXT_NORMAL);

        input.setPrimary(false, false, true);
        input.setHeld(Direction.UP, true);
        screen.update(input, STEP);
        frame = draw(screen);
        assertFill(frame.get(0), 0, UiTheme.DEFAULT_FILL_FOCUSED);

        input.setHeld(Direction.UP, false);
        input.setPointer(optionsX, optionsY, true, true);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPointer(0.0, 0.0, true, true);
        input.setPrimary(false, true, false);
        screen.update(input, STEP);
        frame = draw(screen);
        assertFill(frame.get(0), 1, UiTheme.DEFAULT_FILL_FOCUSED);
    }

    /**
     * Drawing on another thread than the one of the first frame is refused (ADR-0018).
     *
     * @throws InterruptedException If the test thread is interrupted.
     */
    @Test
    void testRenderOtherThread() throws InterruptedException
    {
        draw(screen);
        final boolean[] refused = new boolean[1];
        final Thread thread = new Thread(() ->
        {
            try
            {
                screen.render(commands, LAYER);
            }
            catch (final IllegalStateException exception)
            {
                refused[0] = true;
            }
        });

        thread.start();
        thread.join();

        assertTrue(refused[0]);
    }

    /**
     * Updating with the focus moving, the pointer moving, hovering, pressing and releasing, pages opening and closing,
     * then drawing the frame, allocates nothing (ADR-0019): a round of {@value #STEPS} steps allocates less than
     * {@value #ALLOCATION_TOLERANCE} bytes, the bytes the JVM may allocate once while it compiles the code, where one
     * allocation per step would be at least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        try (UiScreen menu = fixture.createScreen())
        {
            final Page options = new Page(menu);
            options.add(new Button("sound", "SOUND"));
            options.add(new Button("video", "VIDEO"));
            options.column(LEFT, TOP, WIDTH, ROW, SPACING);
            final Page title = new Page(menu);
            title.add(new Button("start", "START", options));
            title.add(new Button("leave", "LEAVE"));
            title.column(LEFT, TOP, WIDTH, ROW, SPACING);
            menu.open(title);
            final UiInput input = new UiInput();
            final int[] result = new int[2];

            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < STEPS; i++)
                {
                    input.setHeld(Direction.DOWN, i % 2 == 0);
                    input.setConfirmPressed(i % 16 == 3);
                    input.setBackPressed(i % 8 == 6);
                    final int px = LEFT + i % WIDTH;
                    final int py = TOP + i % (2 * ROW + SPACING);
                    input.setPointer((double) px, (double) py, i % 64 != 0, i % 32 < 16);
                    input.setPrimary(i % 4 == 1, i % 4 == 1 || i % 4 == 2, i % 4 == 3);
                    if (menu.update(input, STEP))
                    {
                        result[1]++;
                    }
                    commands.clear();
                    menu.render(commands, LAYER);
                    result[0] += commands.size();
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertTrue(result[0] > 0);
            assertTrue(result[1] > 0);
        }
    }
}
