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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase (pointer motion and
 * key capture).
 *
 * <p>
 * The game reads actions only. One {@link InputState} receives the keyboard and the mouse; the mouse player reads the
 * pointer and {@link #CLICK}, the keyboard player {@link #MOVE} and {@link #SERVE}. {@link #MOVE} is analog: its keys
 * follow the view ({@link Settings#KEY_UP} and {@link Settings#KEY_DOWN} in the horizontal view,
 * {@link Settings#KEY_LEFT} and {@link Settings#KEY_RIGHT} in the vertical one), so {@link #apply(Settings)} builds the
 * bindings again when the view or a key changes. The menu keys are fixed: arrows, {@code ENTER}, {@code ESCAPE},
 * {@code TAB}.
 * </p>
 */
final class Controls
{
    /** Paddle of the keyboard player, from {@code -1} to {@code 1}. */
    static final Action MOVE = new Action(0, "move", ActionKind.ANALOG);
    /** Serve of the keyboard player. */
    static final Action SERVE = new Action(1, "serve", ActionKind.DIGITAL);
    /** Left mouse button: serve of the mouse player, and choice in the menu. */
    static final Action CLICK = new Action(2, "click", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(3, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(4, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(5, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(6, "right", ActionKind.DIGITAL);
    /** Menu: activate the option. */
    static final Action CONFIRM = new Action(7, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the menu. */
    static final Action BACK = new Action(8, "back", ActionKind.DIGITAL);
    /** Switch between the horizontal and the vertical view. */
    static final Action ROTATE = new Action(9, "rotate", ActionKind.DIGITAL);

    /**
     * Builds the bindings of the game for the current view and keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        final boolean horizontal = settings.getView() == Settings.View.HORIZONTAL;
        final int negative = settings.getKeys().get(horizontal ? Settings.KEY_UP : Settings.KEY_LEFT);
        final int positive = settings.getKeys().get(horizontal ? Settings.KEY_DOWN : Settings.KEY_RIGHT);
        return new BindingsBuilder().bind(MOVE, negative, -1)
                                    .bind(MOVE, positive, 1)
                                    .bind(SERVE, settings.getKeys().get(Settings.KEY_SERVE))
                                    .bind(CLICK, PointerButton.LEFT)
                                    .bind(UP, Key.UP)
                                    .bind(DOWN, Key.DOWN)
                                    .bind(LEFT, Key.LEFT)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(CONFIRM, Key.ENTER)
                                    .bind(BACK, Key.ESCAPE)
                                    .bind(ROTATE, Key.TAB)
                                    .build();
    }

    /** Input of the keyboard and the mouse. */
    private final MenuInput input;

    /**
     * Creates the input of the game.
     *
     * @param settings The settings giving the view and the keys.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
    }

    /**
     * Builds the bindings again after a change of view or key.
     *
     * @param settings The settings.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
    }

    /**
     * Returns the value of {@link #MOVE}.
     *
     * @return The value, from {@code -1} to {@code 1}, {@code 0} while a key is captured.
     */
    double getMove()
    {
        return input.isCapturing() ? 0.0 : input.getState().getValue(MOVE);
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
