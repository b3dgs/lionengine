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

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * The scene of {@link GamepadDesktop}: a square moved by the arrow keys or by any gamepad, over one mark per device,
 * lit while the device is connected (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-DOC-001, ADR-0099, ADR-0121).
 *
 * <p>
 * The game reads two analog actions, {@link #MOVE_X} and {@link #MOVE_Y}: the arrow keys and the D-pad give
 * {@code -1} or {@code 1}, the left stick its value past the default dead zone; every device is attached to the same
 * input state, so whichever is used moves the square, at most {@link #SPEED} pixels per second on each axis, kept in
 * the logical frame. The marks, from the left: the keyboard (device {@code 0}), then each gamepad slot. A gamepad
 * plugged in or out is logged at the step that sees its edge ({@link InputState#wasConnected(int)},
 * {@link InputState#wasDisconnected(int)}).
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): {@link #RUMBLE}, the button {@code A} or the space key, rumbles every device that can
 * ({@link InputDevice#canRumble()}), the heavy motor at {@link #RUMBLE_LOW} and the light one at {@link #RUMBLE_HIGH}
 * for {@link #RUMBLE_SECONDS}; the keyboard cannot, so only the gamepads with motors rumble.
 * </p>
 *
 * @since 11.0.0
 */
public final class GamepadSquare implements Scene
{
    /** Side of the square, in pixels. */
    public static final int SIZE = 16;
    /** Speed of the square at a full action value, in pixels per second. */
    public static final double SPEED = 120.0;
    /** Color of the square. */
    public static final int COLOR = 0xFFFF8030;
    /** Side of a device mark, in pixels. */
    public static final int MARK = 8;
    /** Color of the mark of a connected device. */
    public static final int CONNECTED = 0xFF40E040;
    /** Color of the mark of a disconnected device. */
    public static final int DISCONNECTED = 0xFF404040;
    /** Horizontal move: left negative. */
    public static final Action MOVE_X = new Action(0, "move_x", ActionKind.ANALOG);
    /** Vertical move: up negative, Y down. */
    public static final Action MOVE_Y = new Action(1, "move_y", ActionKind.ANALOG);
    /** Rumble of the devices that can. */
    public static final Action RUMBLE = new Action(2, "rumble", ActionKind.DIGITAL);
    /** Intensity of the heavy motor of a rumble. */
    public static final double RUMBLE_LOW = 1.0;
    /** Intensity of the light motor of a rumble. */
    public static final double RUMBLE_HIGH = 0.5;
    /** Duration of a rumble, in seconds. */
    public static final double RUMBLE_SECONDS = 0.3;
    /** Bindings: arrow keys, D-pad and left stick. */
    public static final Bindings BINDINGS = new BindingsBuilder().bind(MOVE_X, Key.LEFT, -1)
                                                                  .bind(MOVE_X, Key.RIGHT, 1)
                                                                  .bind(MOVE_X, GamepadButton.DPAD_LEFT, -1)
                                                                  .bind(MOVE_X, GamepadButton.DPAD_RIGHT, 1)
                                                                  .bind(MOVE_X, GamepadAxis.LEFT_X)
                                                                  .bind(MOVE_Y, Key.UP, -1)
                                                                  .bind(MOVE_Y, Key.DOWN, 1)
                                                                  .bind(MOVE_Y, GamepadButton.DPAD_UP, -1)
                                                                  .bind(MOVE_Y, GamepadButton.DPAD_DOWN, 1)
                                                                  .bind(MOVE_Y, GamepadAxis.LEFT_Y)
                                                                  .bind(RUMBLE, GamepadButton.A)
                                                                  .bind(RUMBLE, Key.SPACE)
                                                                  .build();
    /** Space between the marks and around them, in pixels. */
    private static final int GAP = 4;

    /**
     * Creates the pixels of a texture of one color.
     *
     * @param side The side, in pixels.
     * @param color The color.
     * @return The pixels.
     */
    private static int[] fill(int side, int color)
    {
        final int[] pixels = new int[side * side];
        Arrays.fill(pixels, color);
        return pixels;
    }

    /** Texture store. */
    private final TextureStore textures;
    /** Commands of the frame. */
    private final CommandBuffer commands;
    /** Input state, advanced by the game before each step. */
    private final InputState state;
    /** Devices shown, attached to the state. */
    private final List<InputDevice> devices;
    /** Log of the hot-plug. */
    private final Log log;
    /** Largest horizontal position, in pixels. */
    private final double maxX;
    /** Largest vertical position, in pixels. */
    private final double maxY;
    /** Texture of the square. */
    private int squareTexture;
    /** Texture of a connected mark. */
    private int connectedTexture;
    /** Texture of a disconnected mark. */
    private int disconnectedTexture;
    /** Horizontal position, in pixels. */
    private double x;
    /** Vertical position, in pixels. */
    private double y;
    /** Horizontal position at the previous step, in pixels. */
    private double previousX;
    /** Vertical position at the previous step, in pixels. */
    private double previousY;

    /**
     * Creates the scene, the square at the center.
     *
     * @param textures The texture store of the renderer.
     * @param commands The commands of the frame.
     * @param state The input state of {@link #BINDINGS}, advanced by the game before each step.
     * @param devices The devices shown, in the order of their marks.
     * @param log The log of the hot-plug, at level {@link LogLevel#INFO} or finer to see it.
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     */
    public GamepadSquare(TextureStore textures,
                         CommandBuffer commands,
                         InputState state,
                         List<InputDevice> devices,
                         Log log,
                         int width,
                         int height)
    {
        this.textures = textures;
        this.commands = commands;
        this.state = state;
        this.devices = List.copyOf(devices);
        this.log = log;
        maxX = width - (double) SIZE;
        maxY = height - (double) SIZE;
        x = maxX / 2.0;
        y = maxY / 2.0;
        previousX = x;
        previousY = y;
    }

    /**
     * Returns the horizontal position of the square.
     *
     * @return The position of its left side, in pixels.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the square.
     *
     * @return The position of its top side, in pixels, Y down.
     */
    public double getY()
    {
        return y;
    }

    @Override
    public void enter()
    {
        squareTexture = textures.create(SIZE, SIZE, fill(SIZE, COLOR));
        connectedTexture = textures.create(MARK, MARK, fill(MARK, CONNECTED));
        disconnectedTexture = textures.create(MARK, MARK, fill(MARK, DISCONNECTED));
    }

    @Override
    public void update(double stepSeconds)
    {
        previousX = x;
        previousY = y;
        x = Math.clamp(x + SPEED * state.getValue(MOVE_X) * stepSeconds, 0.0, maxX);
        y = Math.clamp(y + SPEED * state.getValue(MOVE_Y) * stepSeconds, 0.0, maxY);
        final boolean rumble = state.wasPressed(RUMBLE);
        for (int i = 0; i < devices.size(); i++)
        {
            final InputDevice device = devices.get(i);
            if (rumble && device.canRumble())
            {
                device.rumble(RUMBLE_LOW, RUMBLE_HIGH, RUMBLE_SECONDS);
            }
            final int index = device.getIndex();
            if (state.wasConnected(index))
            {
                log.log(LogLevel.INFO, "Gamepad connected in slot:", index);
            }
            if (state.wasDisconnected(index))
            {
                log.log(LogLevel.INFO, "Gamepad disconnected from slot:", index);
            }
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        commands.add(squareTexture, 0, 0, SIZE, SIZE)
                .position((float) (previousX + (x - previousX) * alpha), (float) (previousY + (y - previousY) * alpha));
        for (int i = 0; i < devices.size(); i++)
        {
            final int texture = devices.get(i).isConnected() ? connectedTexture : disconnectedTexture;
            final int markX = GAP + i * (MARK + GAP);
            commands.add(texture, 0, 0, MARK, MARK).position((float) markX, GAP);
        }
    }

    @Override
    public void exit()
    {
        textures.release(squareTexture);
        textures.release(connectedTexture);
        textures.release(disconnectedTexture);
    }

    @Override
    public void dispose()
    {
        // Nothing more to release: the textures are released at exit.
    }
}
