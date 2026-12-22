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
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * Plays a load page of save slots with the keys, then a finger: a {@link com.b3dgs.lionengine.ui.ListBox} of eight
 * slots of the game, four visible, whose rows the game writes without allocation
 * ({@link com.b3dgs.lionengine.ui.ListRows}), driven by a script (REQ-UI-005, ADR-0198, ADR-0216).
 *
 * <p>
 * The game builds the page and fills one {@link UiInput} per update step from its actions, as in {@link MenuExample}.
 * The list has the focus when the page opens, on the first slot. Down held half a second moves the selection three
 * slots (on its press, at 0.4 s and at 0.5 s), and one more press of down passes the last visible row, so that the list
 * scrolls by one row; {@code confirm} loads that slot, the fifth. A frame is drawn then, with the selected row filled
 * in the selection color and the scroll bar of the list. A finger then drags the rows up by two rows (30 pixels, one
 * row per 14 pixels moved, the drag starting beyond 4 pixels), which activates nothing, and taps the first visible row,
 * the fourth slot, which selects and loads it, then the third visible row, an empty slot, which the game refuses. Down
 * held two seconds runs to the last slot and stops there; a new press of down leaves the list for the return button,
 * which {@code confirm} activates. The wheel then scrolls the list back to its top, {@value #WHEEL_ROWS} rows per notch
 * as the game chose ({@link UiInput#setScroll(int)}), without moving the selection, and a tap loads the first slot.
 * {@code back} on the page asks the game to close it.
 * </p>
 *
 * @since 11.0.0
 */
public final class ListExample
{
    /** Layer of the fills and the selection; the texts are drawn on the layer above. */
    public static final int LAYER = 10;
    /** Id of the title. */
    public static final String TITLE = "title";
    /** Id of the list of the save slots. */
    public static final String SLOTS = "slots";
    /** Id of the return button. */
    public static final String RETURN = "return";

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps a direction stays held after its press: half a second. */
    private static final int HOLD_STEPS = 30;
    /** Steps a direction stays held to run through the list: two seconds. */
    private static final int LONG_HOLD_STEPS = 120;
    /** Distance of the drag, in pixels: two rows of 14 pixels and 2 more. */
    private static final double DRAG = 30.0;
    /** Steps of the drag of the finger, after its press. */
    private static final int DRAG_STEPS = 3;
    /** Rows a notch of the wheel scrolls. */
    private static final int WHEEL_ROWS = 3;
    /** Horizontal position of the finger. */
    private static final double FINGER_X = SaveSlotsMenu.LEFT + 20.0;

    /**
     * Private constructor.
     */
    private ListExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the vertical position of the finger in a visible row of the list.
     *
     * @param rank The rank of the row from the top of the list.
     * @return The position, in the middle of the row.
     */
    private static double rowY(int rank)
    {
        return SaveSlotsMenu.LIST_TOP + rank * SaveSlotsMenu.HEIGHT + SaveSlotsMenu.HEIGHT / 2.0;
    }

    /**
     * Holds a direction for some steps after its press, then releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param direction The direction.
     * @param steps The steps after the step of the press.
     */
    private static void hold(UiScreen screen, UiInput input, Direction direction, int steps)
    {
        input.setHeld(direction, true);
        for (int i = 0; i <= steps; i++)
        {
            screen.update(input, STEP);
        }
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Plays one step with {@code confirm} pressed.
     *
     * @param screen The screen.
     * @param input The input of the game.
     */
    private static void confirm(UiScreen screen, UiInput input)
    {
        input.setConfirmPressed(true);
        screen.update(input, STEP);
        input.setConfirmPressed(false);
    }

    /**
     * Touches the third visible row with a finger, drags it up by {@value #DRAG} pixels in {@value #DRAG_STEPS} steps,
     * then lifts it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     */
    private static void drag(UiScreen screen, UiInput input)
    {
        final double start = rowY(2);
        input.setPointer(FINGER_X, start, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, true, false);
        for (int i = 1; i <= DRAG_STEPS; i++)
        {
            input.setPointer(FINGER_X, start - DRAG * i / DRAG_STEPS, true, false);
            screen.update(input, STEP);
        }
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Touches a visible row with a finger and lifts it in the next step.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param rank The rank of the row from the top of the list.
     */
    private static void tap(UiScreen screen, UiInput input, int rank)
    {
        input.setPointer(FINGER_X, rowY(rank), true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Turns the wheel of a mouse over the list by one notch up: a game reads the notch from its input
     * ({@code PointerButton.WHEEL_UP}).
     *
     * @param screen The screen.
     * @param input The input of the game.
     */
    private static void wheelUp(UiScreen screen, UiInput input)
    {
        input.setPointer(FINGER_X, rowY(0), true, true);
        input.setScroll(-WHEEL_ROWS);
        screen.update(input, STEP);
        input.setScroll(0);
    }

    /**
     * Plays the script on the load page, draws one frame after the keys, then closes the screen and releases the font:
     * every image and texture acquired is released.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE}.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @return What the game did, in order: {@code select <row>} for a selection moved, {@code load slot <n> level <l>}
     *         or {@code empty slot <n>} for a slot activated, {@code move <id>} for a move sound, {@code activate <id>}
     *         for a button, {@code back} for back on the page.
     */
    public static List<String> run(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final List<String> events;
        try (UiScreen screen = new UiScreen(TitleMenu.createTheme(sheets), cache, textures))
        {
            final SaveSlotsMenu menu = new SaveSlotsMenu();
            screen.setListener(menu);
            screen.open(menu.createPage(screen));
            final UiInput input = new UiInput();

            hold(screen, input, Direction.DOWN, HOLD_STEPS);
            hold(screen, input, Direction.DOWN, 0);
            confirm(screen, input);
            screen.render(commands, LAYER);
            drag(screen, input);
            tap(screen, input, 0);
            tap(screen, input, 2);
            hold(screen, input, Direction.DOWN, LONG_HOLD_STEPS);
            hold(screen, input, Direction.DOWN, 0);
            confirm(screen, input);
            wheelUp(screen, input);
            wheelUp(screen, input);
            tap(screen, input, 0);
            input.setBackPressed(true);
            screen.update(input, STEP);
            input.setBackPressed(false);
            events = menu.getEvents();
        }
        sheets.release();
        return events;
    }
}
