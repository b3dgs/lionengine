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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase.
 *
 * <p>
 * The fox reads three actions, bound to the keys of the settings: run left, run right and jump, held or pressed;
 * {@link #apply(Settings)} builds the bindings again when a key changes. The menu keys are fixed: arrows,
 * {@code ENTER}, {@code ESCAPE}; {@code P} pauses a game; the mouse chooses and clicks in the menu.
 * </p>
 */
final class Controls
{
    /** Run left. */
    static final Action RUN_LEFT = new Action(Settings.LEFT, "runLeft", ActionKind.DIGITAL);
    /** Run right. */
    static final Action RUN_RIGHT = new Action(Settings.RIGHT, "runRight", ActionKind.DIGITAL);
    /** Jump. */
    static final Action JUMP = new Action(Settings.JUMP, "jump", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(Settings.KEY_COUNT, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(Settings.KEY_COUNT + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(Settings.KEY_COUNT + 2, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(Settings.KEY_COUNT + 3, "right", ActionKind.DIGITAL);
    /** Menu: activate the option; after a game: back to the menu. */
    static final Action CONFIRM = new Action(Settings.KEY_COUNT + 4, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the main menu. */
    static final Action BACK = new Action(Settings.KEY_COUNT + 5, "back", ActionKind.DIGITAL);
    /** Pause or resume a game. */
    static final Action PAUSE = new Action(Settings.KEY_COUNT + 6, "pause", ActionKind.DIGITAL);
    /** Left mouse button: choice in the menu. */
    static final Action CLICK = new Action(Settings.KEY_COUNT + 7, "click", ActionKind.DIGITAL);

    /**
     * Builds the bindings of the game for the current keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        return new BindingsBuilder().bind(RUN_LEFT, settings.getKeys().get(Settings.LEFT))
                                    .bind(RUN_RIGHT, settings.getKeys().get(Settings.RIGHT))
                                    .bind(JUMP, settings.getKeys().get(Settings.JUMP))
                                    .bind(UP, Key.UP)
                                    .bind(DOWN, Key.DOWN)
                                    .bind(LEFT, Key.LEFT)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(CONFIRM, Key.ENTER)
                                    .bind(BACK, Key.ESCAPE)
                                    .bind(PAUSE, Key.P)
                                    .bind(CLICK, PointerButton.LEFT)
                                    .build();
    }

    /** Input of the keyboard and the mouse. */
    private final MenuInput input;

    /**
     * Creates the input of the game.
     *
     * @param settings The settings giving the keys.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
    }

    /**
     * Builds the bindings again after a change of key.
     *
     * @param settings The settings.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
    }

    /**
     * Returns the direction the player runs to.
     *
     * @return {@code -1} left, {@code 1} right, {@code 0} none or both.
     */
    int getMove()
    {
        final boolean left = input.getState().isDown(RUN_LEFT);
        final boolean right = input.getState().isDown(RUN_RIGHT);
        if (left == right)
        {
            return 0;
        }
        return left ? -1 : 1;
    }

    /**
     * Tells whether the jump key is held.
     *
     * @return {@code true} while held.
     */
    boolean isJump()
    {
        return input.getState().isDown(JUMP);
    }

    /**
     * Returns the input of the keyboard and the mouse.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
