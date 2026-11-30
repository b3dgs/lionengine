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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase (pointer motion and
 * key capture).
 *
 * <p>
 * The game reads actions only. Each player has four move actions, bound to the keys of the settings;
 * {@link #apply(Settings)} builds the bindings again when a key changes. The menu keys are fixed: arrows,
 * {@code ENTER}, {@code ESCAPE}; {@code P} pauses a game; the mouse chooses and clicks in the menu.
 * </p>
 */
final class Controls
{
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

    /** Move actions, by key slot. */
    private static final Action[] MOVES = new Action[Settings.KEY_COUNT];

    static
    {
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            MOVES[slot] = new Action(slot, "move" + slot, ActionKind.DIGITAL);
        }
    }

    /**
     * Builds the bindings of the game for the current keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        final BindingsBuilder builder = new BindingsBuilder();
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            builder.bind(MOVES[slot], settings.getKeys().get(slot));
        }
        return builder.bind(UP, Key.UP)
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
     * Returns the direction a player pressed at this step.
     *
     * @param player The player.
     * @param alone {@code true} if player 1 plays alone: the keys of player 2 move it too.
     * @return The direction, {@link Direction#NONE} if none.
     */
    Direction getPressed(int player, boolean alone)
    {
        Direction pressed = Direction.NONE;
        for (int move = 0; move < Settings.MOVES && pressed == Direction.NONE; move++)
        {
            final boolean second = alone && input.wasPressed(MOVES[Settings.MOVES + move]);
            if (input.wasPressed(MOVES[player * Settings.MOVES + move]) || second)
            {
                pressed = Direction.MOVES[move];
            }
        }
        return pressed;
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
