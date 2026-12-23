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
package com.b3dgs.lionengine.examples.input;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionSet;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputState;

/**
 * A menu moved with the arrows, the D-pad or the left stick of a gamepad, its option chosen with a button or a trigger
 * (REQ-IN-001, REQ-IN-004, REQ-DOC-001, ADR-0472).
 *
 * <p>
 * The menu owns its actions: an {@link ActionSet} numbers them and gives their list to {@link Bindings#read(JsonValue,
 * java.util.List)}, so that no action is forgotten there. In the bindings file an axis on a digital action holds it
 * like a button while it is pushed: {@code "-GAMEPAD_AXIS_LEFT_Y"} is the upper half of the stick, half way by default,
 * and an object gives another threshold. The menu reads presses only and knows neither the stick nor its threshold: a
 * stick held up moves it once. The update step calls {@link #update()} after {@link InputState#advance()}; nothing is
 * allocated per step.
 * </p>
 *
 * @since 11.0.0
 */
public final class StickMenuExample
{
    /** Bindings file of the menu, as it would be stored under {@code resources}. */
    public static final String BINDINGS = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "actions": {
            "up": ["KEY_UP", "GAMEPAD_DPAD_UP", "-GAMEPAD_AXIS_LEFT_Y"],
            "down": ["KEY_DOWN", "GAMEPAD_DPAD_DOWN", "GAMEPAD_AXIS_LEFT_Y"],
            "confirm": ["KEY_ENTER", "GAMEPAD_A", { "code": "GAMEPAD_AXIS_RIGHT_TRIGGER", "threshold": 0.75 }]
          }
        }""";
    /** Number of options. */
    public static final int OPTIONS = 4;

    /** The actions of the menu. */
    private final ActionSet actions = new ActionSet();
    /** Previous option. */
    private final Action up = actions.digital("up");
    /** Next option. */
    private final Action down = actions.digital("down");
    /** Choose the option. */
    private final Action confirm = actions.digital("confirm");
    /** The input of the player. */
    private final InputState input;
    /** The option selected. */
    private int selected;
    /** The option chosen, {@code -1} until one is. */
    private int chosen = -1;

    /**
     * Creates the menu on its first option.
     */
    public StickMenuExample()
    {
        final JsonValue root = new JsonReader().read(BINDINGS.getBytes(StandardCharsets.UTF_8), "menu.json");
        input = new InputState(Bindings.read(root, actions.getActions()));
    }

    /**
     * Applies one update step of the menu, after {@link InputState#advance()}.
     */
    public void update()
    {
        if (input.wasPressed(up))
        {
            selected = Math.max(0, selected - 1);
        }
        if (input.wasPressed(down))
        {
            selected = Math.min(OPTIONS - 1, selected + 1);
        }
        if (input.wasPressed(confirm))
        {
            chosen = selected;
        }
    }

    /**
     * Returns the input state, to attach the devices to.
     *
     * @return The input of the player.
     */
    public InputState getInput()
    {
        return input;
    }

    /**
     * Returns the option selected.
     *
     * @return The option, from {@code 0}.
     */
    public int getSelected()
    {
        return selected;
    }

    /**
     * Returns the option chosen last.
     *
     * @return The option, {@code -1} until one is chosen.
     */
    public int getChosen()
    {
        return chosen;
    }
}
