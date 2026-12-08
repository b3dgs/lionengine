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
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * Plays the command panel of a strategy game with its keys, a mouse and a finger: nine commands of a worker as
 * {@link com.b3dgs.lionengine.ui.ImageButton}s in a grid of 3 by 3, each with its {@link com.b3dgs.lionengine.ui.Icon}
 * from one sheet, its key hint, its shortcut code and its tooltip, two of them disabled, the build command opening a
 * page of buildings, driven by a script (REQ-UI-007, ADR-0272 decision 10, ADR-0276).
 *
 * <p>
 * The game builds its pages once ({@link CommandPanel}) and gives the screen its frame as the bounds of the tooltips
 * ({@link UiScreen#setTooltipBounds(int, int, int, int)}). Each update step, it fills one reusable {@link UiInput} as
 * in {@link MenuExample}, and turns its key presses into the shortcut codes it gave its buttons
 * ({@link UiInput#addShortcut(int)} after {@link UiInput#clearShortcuts()}; here the character code of the key, a game
 * using the codes of its keys). The script: the key {@code A} attacks; the keys {@code R} (return, disabled: the
 * worker carries nothing) and {@code Z} (no command) do nothing. The mouse enters the stop button, which takes the
 * focus, then rests on the disabled return button: after half a second its tooltip tells why it is disabled, and a
 * frame is drawn then, the icon of the return button dimmed, its tooltip box above it moved left to stay in the frame.
 * The mouse clicks the gather button. A finger holds the patrol button for 0.6 s: its tooltip shows and the release
 * gives no order; a tap on the build button opens the build page; the key {@code F} builds a farm, the key {@code K}
 * (barracks, disabled) does nothing, the escape key goes back, and the key {@code H} holds the ground, as the hall on
 * the build page has the same key on another page.
 * </p>
 *
 * @since 11.0.0
 */
public final class CommandPanelExample
{
    /** Layer of the fills and the icons; the hints are drawn on the layer above, the tooltip on the two after. */
    public static final int LAYER = 10;
    /** Key of the sheet of the icons, in the game data: 4 by 4 icons of 16 by 16 pixels. */
    public static final ResourceKey ICONS = new ResourceKey("ui/command-icons.png");
    /** Size of an icon of the sheet. */
    public static final int ICON_SIZE = 16;
    /** Width of the frame, the bounds of the tooltips. */
    public static final int WIDTH = 320;
    /** Height of the frame, the bounds of the tooltips. */
    public static final int HEIGHT = 180;
    /** Id of the move command. */
    public static final String MOVE = "move";
    /** Id of the stop command. */
    public static final String STOP = "stop";
    /** Id of the attack command. */
    public static final String ATTACK = "attack";
    /** Id of the gather command. */
    public static final String GATHER = "gather";
    /** Id of the return command, disabled. */
    public static final String RETURN = "return";
    /** Id of the build command, which opens the build page. */
    public static final String BUILD = "build";
    /** Id of the repair command, disabled. */
    public static final String REPAIR = "repair";
    /** Id of the patrol command. */
    public static final String PATROL = "patrol";
    /** Id of the hold command. */
    public static final String HOLD = "hold";
    /** Id of the town hall of the build page. */
    public static final String HALL = "hall";
    /** Id of the farm of the build page. */
    public static final String FARM = "farm";
    /** Id of the barracks of the build page, disabled. */
    public static final String BARRACKS = "barracks";
    /** Id of the back button of the build page. */
    public static final String BACK = "back";

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of the default tooltip delay, after the step the pointer entered. */
    private static final int DELAY_STEPS = 30;
    /** Steps of the long press of the finger: 0.6 s. */
    private static final int LONG_PRESS_STEPS = 36;

    /**
     * Private constructor.
     */
    private CommandPanelExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the horizontal center of a cell of the grid.
     *
     * @param column The column.
     * @return The position, in pixels of the frame.
     */
    private static double cellX(int column)
    {
        return CommandPanel.LEFT + column * (CommandPanel.SIZE + CommandPanel.SPACING) + CommandPanel.SIZE / 2.0;
    }

    /**
     * Returns the vertical center of a cell of the grid.
     *
     * @param row The row.
     * @return The position, in pixels of the frame.
     */
    private static double cellY(int row)
    {
        return CommandPanel.TOP + row * (CommandPanel.SIZE + CommandPanel.SPACING) + CommandPanel.SIZE / 2.0;
    }

    /**
     * Plays one step with the shortcut codes of keys pressed in it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param codes The codes of the keys pressed.
     */
    private static void keys(UiScreen screen, UiInput input, int... codes)
    {
        input.clearShortcuts();
        for (final int code : codes)
        {
            input.addShortcut(code);
        }
        screen.update(input, STEP);
        input.clearShortcuts();
    }

    /**
     * Moves the mouse over a cell, then rests it there for some steps.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param column The column of the cell.
     * @param row The row of the cell.
     * @param steps The steps after the step it entered.
     */
    private static void rest(UiScreen screen, UiInput input, int column, int row, int steps)
    {
        input.setPointer(cellX(column), cellY(row), true, true);
        for (int i = 0; i <= steps; i++)
        {
            screen.update(input, STEP);
        }
    }

    /**
     * Presses the pointer where it is, holds it for some steps, then releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param steps The steps it is held after the step of the press.
     */
    private static void press(UiScreen screen, UiInput input, int steps)
    {
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, true, false);
        for (int i = 0; i < steps; i++)
        {
            screen.update(input, STEP);
        }
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Puts a finger on a cell, holds it for some steps, then lifts it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param column The column of the cell.
     * @param row The row of the cell.
     * @param steps The steps it is held after the step of the press.
     */
    private static void finger(UiScreen screen, UiInput input, int column, int row, int steps)
    {
        input.setPointer(cellX(column), cellY(row), true, false);
        press(screen, input, steps);
        input.setPointer(0.0, 0.0, false, false);
    }

    /**
     * Plays the script on the command panel, draws one frame with the tooltip of the return command shown, then closes
     * the screen and releases the font: every image and texture acquired is released.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE} and
     *            {@link #ICONS}.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @return What the game did, in order: {@code focus <id>} for a move sound, {@code command <id>} for a command
     *         given.
     */
    public static List<String> run(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final List<String> events;
        try (UiScreen screen = new UiScreen(TitleMenu.createTheme(sheets), cache, textures))
        {
            screen.setTooltipBounds(0, 0, WIDTH, HEIGHT);
            final CommandPanel panel = new CommandPanel(screen);
            screen.setListener(panel);
            screen.open(panel.createPages());
            final UiInput input = new UiInput();

            keys(screen, input, 'A');
            keys(screen, input, 'R', 'Z');
            rest(screen, input, 1, 0, 1);
            rest(screen, input, 1, 1, DELAY_STEPS);
            screen.render(commands, LAYER);
            rest(screen, input, 0, 1, 0);
            press(screen, input, 0);
            finger(screen, input, 1, 2, LONG_PRESS_STEPS);
            finger(screen, input, 2, 1, 0);
            keys(screen, input, 'F');
            keys(screen, input, 'K');
            keys(screen, input, CommandPanel.ESCAPE);
            keys(screen, input, 'H');
            events = panel.getEvents();
        }
        sheets.release();
        return events;
    }
}
