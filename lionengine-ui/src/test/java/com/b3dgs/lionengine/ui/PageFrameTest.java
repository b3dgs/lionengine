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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the frame of a {@link Page} and of a page over another ({@link Page#setOverlay(boolean)}): what is drawn, on
 * which layers, and what the pointer meets (KIT-5, ADR-0467).
 */
final class PageFrameTest
{
    /** Layer of the lowest page. */
    private static final int LAYER = 4;
    /** Duration of a step. */
    private static final double STEP = 0.1;
    /** Color of the frame. */
    private static final int FRAME = 0xFF203040;
    /** Fill of the focus. */
    private static final int FOCUS = 0xFF00FF00;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The page under the dialog. */
    private Page title;
    /** The dialog, framed. */
    private Page dialog;

    /**
     * Creates a page of a button, and a framed dialog of a button over it.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        final UiTheme theme = new UiTheme(fixture.getFont()).withFrameColor(FRAME)
                                                            .withFillColor(WidgetState.FOCUSED, FOCUS);
        screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend());
        commands = new CommandBuffer(320, 180, 64);
        title = new Page(screen);
        title.add(new Button("play", "P"));
        title.column(0, 0, 100, 10, 0);
        dialog = new Page(screen);
        dialog.add(new Button("yes", "Y"));
        dialog.column(50, 50, 20, 10, 0);
        dialog.setFrame(40, 40, 60, 30);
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
     * Draws a frame of a screen.
     *
     * @param target The screen.
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw(UiScreen target)
    {
        commands.clear();
        target.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * The frame is drawn under the widgets of its page, in the frame color of the theme, until removed.
     */
    @Test
    void testFrame()
    {
        screen.open(dialog);

        final List<RecordedCommand> frame = draw(screen);
        assertEquals(3, frame.size());
        assertEquals(FRAME, frame.get(0).getTint());
        assertEquals(40.0F, frame.get(0).getX());
        assertEquals(40.0F, frame.get(0).getY());
        assertEquals(60.0F, frame.get(0).getScaleX());
        assertEquals(30.0F, frame.get(0).getScaleY());
        assertEquals(LAYER, frame.get(0).getLayer());
        assertEquals(FOCUS, frame.get(1).getTint());

        assertThrows(IllegalArgumentException.class, () -> dialog.setFrame(0, 0, 0, 10));
        assertEquals(3, draw(screen).size());
        dialog.removeFrame();
        assertEquals(2, draw(screen).size());
    }

    /**
     * The frame image of the theme is drawn in place of the color, and released with the screen.
     */
    @Test
    void testFrameImage()
    {
        final ResourceKey key = new ResourceKey("ui/panel.png");
        fixture.addImage(key, 6, 6);
        final NineSlice slice = new NineSlice(key, 2, 2, 2, 2);
        final UiTheme theme = new UiTheme(fixture.getFont()).withFrameImage(slice);
        assertSame(slice, theme.withScale(1).getFrameImage());
        assertEquals(UiTheme.DEFAULT_FRAME_COLOR, theme.getFrameColor());
        assertNull(new UiTheme(fixture.getFont()).getFrameImage());
        assertThrows(IllegalArgumentException.class, () -> theme.withFrameImage(null));
        try (UiScreen imaged = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            final Page page = new Page(imaged);
            page.setFrame(10, 20, 30, 40);
            imaged.open(page);

            final List<RecordedCommand> frame = draw(imaged);
            assertEquals(9, frame.size());
            assertEquals(10.0F, frame.get(0).getX());
            assertEquals(20.0F, frame.get(0).getY());
        }
    }

    /**
     * The pointer over the frame of the top page is over the interface, and activates nothing.
     */
    @Test
    void testPointerOverFrame()
    {
        screen.open(dialog);
        final UiInput input = new UiInput();
        input.setPointer(41.0, 41.0, true, true);
        assertTrue(screen.update(input, STEP));
        input.setPointer(99.9, 69.9, true, true);
        assertTrue(screen.update(input, STEP));
        input.setPointer(100.0, 41.0, true, true);
        assertFalse(screen.update(input, STEP));
        input.setPointer(39.0, 41.0, true, true);
        assertFalse(screen.update(input, STEP));
        input.setPointer(41.0, 41.0, false, true);
        assertFalse(screen.update(input, STEP));
        input.setPointer(41.0, 41.0, true, true);
        dialog.removeFrame();
        assertFalse(screen.update(input, STEP));
    }

    /**
     * An overlay is drawn two layers above the page under it, which shows no focus and hears nothing; a page that is no
     * overlay hides the ones under it.
     */
    @Test
    void testOverlay()
    {
        screen.open(title);
        screen.open(dialog);
        assertFalse(dialog.isOverlay());
        assertEquals(3, draw(screen).size());

        dialog.setOverlay(true);
        assertTrue(dialog.isOverlay());
        final List<RecordedCommand> frame = draw(screen);
        assertEquals(4, frame.size());
        assertEquals(LAYER + 1, frame.get(0).getLayer());
        assertEquals(LAYER + 2, frame.get(1).getLayer());
        assertEquals(FRAME, frame.get(1).getTint());
        assertEquals(FOCUS, frame.get(2).getTint());
        assertEquals(LAYER + 3, frame.get(3).getLayer());

        final UiInput input = new UiInput();
        input.setPointer(5.0, 5.0, true, true);
        input.setPrimary(true, false, true);
        assertFalse(screen.update(input, STEP));
        assertSame(dialog, screen.getPage());

        final Page alone = new Page(screen);
        alone.add(new Button("alone", "A"));
        screen.open(alone);
        assertEquals(2, draw(screen).size());
        alone.setOverlay(true);
        assertEquals(LAYER + 5, draw(screen).get(4).getLayer());
    }
}
