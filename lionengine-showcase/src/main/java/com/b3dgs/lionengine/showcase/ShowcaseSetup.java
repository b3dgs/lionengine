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
package com.b3dgs.lionengine.showcase;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Gives a game of the showcase what the launcher of its front-end opened, the same on the desktop and on Android
 * (ADR-0104, ADR-0138, ADR-0145, ADR-0487).
 *
 * @since 11.0.0
 */
public final class ShowcaseSetup
{
    /** Name of the saves of the showcase, the name of their folder of per-user data on the desktop. */
    public static final String STORAGE = "lionengine-showcase";

    /**
     * Attaches the devices, the saves and the sound output of a launcher to a game, offers the CRT in its settings, and
     * asks for its release at the end.
     *
     * @param game The game, created with the context.
     * @param context What the launcher gives.
     * @return The first scene of the game, for the launcher.
     */
    public static Scene prepare(Showcase game, GameContext context)
    {
        context.onClose(game::close);
        final InputDevice device = context.getDevice();
        if (device != null)
        {
            device.attach(game.getInput());
            game.attachBuiltIn(device);
        }
        final List<InputDevice> slots = getSlots(context.getGamepads());
        if (!slots.isEmpty())
        {
            game.attachGamepads(slots);
        }
        game.keepSettings(context.getSaves());
        game.enableCrt();
        game.attach(context.getAudioBackend());
        return game.getFirstScene();
    }

    /**
     * Lists the slots of the gamepads, in order.
     *
     * @param gamepads The gamepads.
     * @return The slots, the first for player 1.
     */
    private static List<InputDevice> getSlots(Gamepads gamepads)
    {
        final List<InputDevice> slots = new ArrayList<>();
        for (int slot = 0; slot < gamepads.getGamepadCount(); slot++)
        {
            slots.add(gamepads.getGamepad(slot));
        }
        return slots;
    }

    /**
     * Private constructor.
     */
    private ShowcaseSetup()
    {
        throw new UnsupportedOperationException();
    }
}
