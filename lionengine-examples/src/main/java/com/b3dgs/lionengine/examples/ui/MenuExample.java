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
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;

/**
 * Plays a title menu with the keys or a gamepad: a title page (new game, options, quit) whose options button opens an
 * options page (music, sound, return), driven by a script of directions, {@code confirm} and {@code back}
 * (REQ-UI-001, REQ-UI-002, REQ-UI-003, ADR-0198, ADR-0201).
 *
 * <p>
 * The game builds its pages once: each {@link com.b3dgs.lionengine.ui.Page} belongs to the {@link UiScreen}, a
 * {@link com.b3dgs.lionengine.ui.Button} given a page opens it, and {@code column} places the buttons one under the
 * other. Each update step, it fills one reusable {@link UiInput} from its own actions (the arrow keys or the D-pad as
 * the four {@link Direction}s held, the confirm and back keys or buttons pressed in this step, read with
 * {@code InputState.isDown} and {@code wasPressed}) and hands it to {@link UiScreen#update(UiInput, double)} with the
 * step duration; here the steps are scripted, so the example runs headless. A held direction repeats by itself: held
 * half a second on the options page, which does not wrap, it moves to the sound button, then at 0.4 s to the return
 * button, then stops at the end. The game's {@link com.b3dgs.lionengine.ui.UiListener} plays its sounds and runs the
 * actions: the return button closes the options page ({@link UiScreen#closePage()}), which gives the focus back to the
 * options button; {@code back} on the title page asks the game, which would open a dialog; the quit button would end
 * the game. One frame is drawn on the options page while the return button is focused: its fill on the layer
 * {@value #LAYER}, the labels and the value texts on the layer above, the focused label in gold.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuExample
{
    /** Key of the font image, in the game data: 16 by 3 cells of 8 by 8 pixels. */
    public static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/menu.png");
    /** Id of the font sheet. */
    public static final ResourceKey FONT = new ResourceKey("sheets/menu");
    /** Characters of the font cells, in cell order. */
    public static final String CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    /** Layer of the fills; the texts are drawn on the layer above. */
    public static final int LAYER = 10;
    /** Text color of the focused button: gold. */
    public static final int GOLD = 0xFFFFD34D;
    /** Id of the new game button. */
    public static final String NEW_GAME = "new-game";
    /** Id of the options button. */
    public static final String OPTIONS = "options";
    /** Id of the quit button. */
    public static final String QUIT = "quit";
    /** Id of the music button. */
    public static final String MUSIC = "music";
    /** Id of the sound button. */
    public static final String SOUND = "sound";
    /** Id of the return button. */
    public static final String RETURN = "return";

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps a direction stays held after its press: half a second. */
    private static final int HOLD_STEPS = 30;

    /**
     * Private constructor.
     */
    private MenuExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Plays one step with a direction held, then one step with it released: one move.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param direction The direction.
     */
    private static void tap(UiScreen screen, UiInput input, Direction direction)
    {
        input.setHeld(direction, true);
        screen.update(input, STEP);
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
     * Holds a direction for {@value #HOLD_STEPS} steps after its press, then releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param direction The direction.
     */
    private static void hold(UiScreen screen, UiInput input, Direction direction)
    {
        input.setHeld(direction, true);
        for (int i = 0; i <= HOLD_STEPS; i++)
        {
            screen.update(input, STEP);
        }
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Plays the script on the title menu, draws one frame on the options page, then closes the screen and releases the
     * font: every image acquired is released.
     *
     * @param cache The image cache of the game, whose resources hold {@link #FONT_IMAGE}.
     * @param commands The command buffer of the frame.
     * @return What the game did, in order: {@code move <id>} for a move sound, {@code activate <id>} for an action,
     *         {@code back} for back on the title page.
     */
    public static List<String> run(ImageCache cache, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final List<String> events;
        try (UiScreen screen = new UiScreen(TitleMenu.createTheme(sheets), cache))
        {
            final TitleMenu menu = new TitleMenu(screen);
            screen.setListener(menu);
            screen.open(menu.createPages());
            final UiInput input = new UiInput();

            tap(screen, input, Direction.DOWN);
            confirm(screen, input);
            hold(screen, input, Direction.DOWN);
            screen.render(commands, LAYER);
            confirm(screen, input);
            input.setBackPressed(true);
            screen.update(input, STEP);
            input.setBackPressed(false);
            tap(screen, input, Direction.DOWN);
            confirm(screen, input);
            events = menu.getEvents();
        }
        sheets.release();
        return events;
    }
}
