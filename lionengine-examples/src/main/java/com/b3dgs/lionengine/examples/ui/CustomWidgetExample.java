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
package com.b3dgs.lionengine.examples.ui;

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.ChoiceValues;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Plays a page of a widget the game made itself, a row of color squares ({@link com.b3dgs.lionengine.ui.CustomWidget}),
 * under a {@link Choice} over the palettes the game owns ({@link ChoiceValues}), with the keys then a finger, driven by
 * a script (REQ-UI-005, ADR-0467).
 *
 * <p>
 * The page starts on the squares ({@link Page#setFocus(Widget)}), a gap under the palette
 * ({@link Widget#setGapBefore(int)}). Right goes to the second color, then to the third, the last one, where a third
 * press changes nothing. Up then right goes to the next palette, which the listener hears with its direction
 * ({@link UiListener#onStepped(Widget, int)}) and gives to the squares. A finger presses the second square and slides
 * to the third, two changes. A frame is drawn then: the squares, the chosen one larger.
 * </p>
 *
 * @since 11.0.0
 */
public final class CustomWidgetExample
{
    /** Layer of the fills and the squares; the texts are drawn on the layer above. */
    public static final int LAYER = 10;
    /** Id of the palette choice. */
    public static final String PALETTE = "palette";
    /** Id of the color squares. */
    public static final String COLOR = "color";
    /** Left edge of the widgets, in pixels of the frame. */
    static final int LEFT = 60;
    /** Top edge of the first widget, in pixels of the frame. */
    static final int TOP = 40;
    /** Width of a widget, in pixels. */
    static final int WIDTH = 200;
    /** Height of a widget, in pixels, the size of a square. */
    static final int HEIGHT = 14;
    /** Space above the squares, in pixels. */
    static final int GAP = 6;

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Vertical position of the finger over the squares. */
    private static final double SQUARES_Y = TOP + HEIGHT + GAP + HEIGHT / 2.0;
    /** Presses of right on the squares, one more than there are colors after the first. */
    private static final int PRESSES = 3;
    /** Left edge of the squares: the middle of the widget. */
    private static final double SQUARES_X = LEFT + WIDTH / 2.0;

    /**
     * Private constructor.
     */
    private CustomWidgetExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Presses a direction for one step, then releases it for one.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param direction The direction.
     */
    private static void press(UiScreen screen, UiInput input, Direction direction)
    {
        input.setHeld(direction, true);
        screen.update(input, STEP);
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Presses a finger on a square, slides it to another, then lifts it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param from The rank of the square pressed.
     * @param to The rank of the square the finger slides to.
     */
    private static void slide(UiScreen screen, UiInput input, int from, int to)
    {
        input.setPointer(SQUARES_X + (from + 1.0 / 2.0) * HEIGHT, SQUARES_Y, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPointer(SQUARES_X + (to + 1.0 / 2.0) * HEIGHT, SQUARES_Y, true, false);
        input.setPrimary(false, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
        screen.update(input, STEP);
    }

    /**
     * Plays the script on the page, draws one frame, then closes the screen and releases the font: every image and
     * texture acquired is released.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE}.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @return What the game heard, in order: {@code palette <name>} then {@code palette <direction>} for a palette
     *         chosen, {@code color <index>} for a color chosen.
     */
    public static List<String> run(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final ColorPage colors = new ColorPage();
        try (UiScreen screen = new UiScreen(TitleMenu.createTheme(sheets), cache, textures))
        {
            screen.setListener(colors);
            final Page page = colors.createPage(screen);
            screen.open(page);
            page.setFocus(colors.getSwatches());
            final UiInput input = new UiInput();

            for (int i = 0; i < PRESSES; i++)
            {
                press(screen, input, Direction.RIGHT);
            }
            press(screen, input, Direction.UP);
            press(screen, input, Direction.RIGHT);
            slide(screen, input, 1, 2);
            screen.render(commands, LAYER);
        }
        sheets.release();
        return colors.getEvents();
    }
}
