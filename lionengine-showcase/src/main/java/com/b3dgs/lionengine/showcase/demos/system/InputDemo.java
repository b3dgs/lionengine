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
package com.b3dgs.lionengine.showcase.demos.system;

import java.util.List;

import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The demo of the devices: a keyboard, a mouse or the fingers and a gamepad, whose keys light while they are down. Each
 * key has its own action here: a game binds its keys to what the player does.
 *
 * @since 11.0.0
 */
public final class InputDemo implements Demo
{
    /** The color of the background. */
    private static final int BACK = 0xFF141A30;
    /** The colors of the fingers. */
    private static final int[] FINGERS =
    {
        0xC0FFE87A, 0xC0FF7A6A, 0xC07AE08A, 0xC07AB8FF, 0xC0D88AFF
    };
    /** The layer of the pointers. */
    private static final int LAYER = 3;
    /** The radius of the mark of a finger, in pixels. */
    private static final float FINGER = 16.0F;
    /** The radius of the mark of the mouse, in pixels. */
    private static final float MOUSE = 4.0F;
    /** The left of the name of the last key, in pixels. */
    private static final double LAST_X = 24.0;
    /** The top of the name of the last key, in pixels. */
    private static final double LAST_Y = 224.0;
    /** The height of a line of this name, in pixels. */
    private static final double LINE = 16.0;
    /** The strength of the shake. */
    private static final double SHAKE = 0.8;
    /** The time of the shake, in seconds. */
    private static final double SHAKE_SECONDS = 0.4;
    /** The color of the texts. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The color of the name of the last key. */
    private static final int WHITE = 0xFFFFFFFF;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The state of the devices. */
    private final InputState state;
    /** The keyboard drawn. */
    private final KeyboardView keyboard;
    /** The mouse and the gamepad drawn. */
    private final PadView pad;
    /** The name of the last key, empty at the start. */
    private String last = "";

    /**
     * Creates the demo.
     *
     * @param kit What the demo is given.
     */
    public InputDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final DemoControls controls = kit.getControls();
        state = controls.getInput().getState();
        final KeyActions actions = new KeyActions();
        final Bindings before = state.getBindings();
        state.setBindings(actions.extend(before));
        keyboard = new KeyboardView(kit, actions);
        pad = new PadView(kit, actions);
        kit.own(() -> state.setBindings(before));
        controls.reserve(DemoControls.QUIT);
        kit.own(controls::free);
    }

    /**
     * Returns the name of the last key pressed.
     *
     * @return The name, empty at the start.
     */
    String getLast()
    {
        return last;
    }

    /**
     * Returns the gamepad that the player uses.
     *
     * @return The first one connected, {@code null} if none is.
     */
    private InputDevice findGamepad()
    {
        InputDevice found = null;
        final List<InputDevice> places = kit.getControls().getGamepads();
        for (int i = 0; i < places.size() && found == null; i++)
        {
            if (places.get(i).isConnected())
            {
                found = places.get(i);
            }
        }
        return found;
    }

    @Override
    public void update(double seconds)
    {
        final int code = state.getPressedCode();
        if (code != InputState.NO_CODE)
        {
            last = InputCodes.getLabel(code);
        }
        final InputDevice gamepad = findGamepad();
        if (gamepad != null && kit.getControls().wasPressed(DemoControls.FIRST))
        {
            gamepad.rumble(SHAKE, SHAKE, SHAKE_SECONDS);
        }
        pad.setConnected(gamepad != null);
    }

    /**
     * Draws where the mouse is, and the fingers that touch.
     *
     * @param commands The commands of the frame.
     */
    private void renderPointers(CommandBuffer commands)
    {
        final Shapes pen = kit.getShapes();
        pen.layer(LAYER);
        for (int i = 0; i < Math.min(FINGERS.length, InputState.POINTERS); i++)
        {
            if (state.isPointerInside(i))
            {
                final float radius = state.isPointerTouching(i) ? FINGER : MOUSE;
                pen.color(FINGERS[i]).fillCircle(commands,
                                                 (float) state.getPointerX(i),
                                                 (float) state.getPointerY(i),
                                                 radius);
            }
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        keyboard.render(commands, state);
        pad.render(commands, state);
        final GameStrings strings = kit.getGame().getStrings();
        kit.getGame().getText().draw(strings.get("input.last"), LAST_X, LAST_Y, 1, TEXT);
        kit.getGame().getText().draw(last, LAST_X, LAST_Y + LINE, 2, WHITE);
        renderPointers(commands);
    }
}
