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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Scene of a target to hit, played by touch on Android and with the mouse on the desktop, or with the keys or a
 * gamepad on both (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-DOC-001, ADR-0098, ADR-0122).
 *
 * <p>
 * The same code runs on both platforms: only the input adapter differs ({@code AwtInput} on the desktop,
 * {@code AndroidInput} on Android), attached by the wiring to the {@link InputState} of the scene. The scene reads
 * actions and pointers only. A cursor starts at the center of the frame and moves with the analog actions
 * {@link #MOVE_X} and {@link #MOVE_Y} (the arrows or {@code W}, {@code A}, {@code S}, {@code D}, the D-pad or the left
 * stick); {@link #HIT} (a touch or the left mouse button, {@code SPACE}, gamepad {@code A}) hits at pointer {@code 0}
 * when it is inside the frame, where the cursor jumps, and at the cursor otherwise. A hit inside the target scores a
 * point and moves the target to its next position, in a fixed cycle. Each pointer inside the frame is drawn as a
 * marker, so the ten fingers of a touch screen show; the score is a row of dots in the top-left corner.
 * </p>
 *
 * <p>
 * The textures are created when the scene enters and released when it exits, as in {@code MovingRectangle}. The scene
 * advances its input state at each step, before reading it.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchTargets implements Scene
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 240;
    /** Side of the target, in pixels. */
    public static final int TARGET = 32;
    /** Side of the cursor, in pixels. */
    public static final int CURSOR = 8;
    /** Side of a pointer marker, in pixels. */
    public static final int MARKER = 6;
    /** Speed of the cursor at full deflection, in logical-frame pixels per second. */
    public static final double SPEED = 120.0;
    /** Analog action moving the cursor horizontally. */
    public static final Action MOVE_X = new Action(0, "move_x", ActionKind.ANALOG);
    /** Analog action moving the cursor vertically, Y down. */
    public static final Action MOVE_Y = new Action(1, "move_y", ActionKind.ANALOG);
    /** Digital action hitting at the pointer or the cursor. */
    public static final Action HIT = new Action(2, "hit", ActionKind.DIGITAL);

    /** Horizontal positions of the target in turn, left edge in pixels. */
    private static final int[] TARGET_X =
    {
        32, 256, 144, 40, 248
    };
    /** Vertical positions of the target in turn, top edge in pixels. */
    private static final int[] TARGET_Y =
    {
        40, 48, 104, 168, 176
    };
    /** Largest number of score dots drawn. */
    private static final int DOTS = 40;
    /** Side of a score dot, in pixels. */
    private static final int DOT = 4;
    /** Distance between two score dots, in pixels. */
    private static final double DOT_STEP = 6.0;
    /** Color of the target. */
    private static final int TARGET_COLOR = 0xFFFF8020;
    /** Color of the cursor. */
    private static final int CURSOR_COLOR = 0xFF3080FF;
    /** Color of the pointer markers. */
    private static final int MARKER_COLOR = 0xFFFFFFFF;
    /** Color of the score dots. */
    private static final int DOT_COLOR = 0xFF40E060;

    /**
     * Returns the bindings of the scene.
     *
     * @return The bindings of {@link #MOVE_X}, {@link #MOVE_Y} and {@link #HIT}.
     */
    public static Bindings bindings()
    {
        return new BindingsBuilder().bind(MOVE_X, Key.LEFT, -1)
                                    .bind(MOVE_X, Key.A, -1)
                                    .bind(MOVE_X, Key.RIGHT, 1)
                                    .bind(MOVE_X, Key.D, 1)
                                    .bind(MOVE_X, GamepadButton.DPAD_LEFT, -1)
                                    .bind(MOVE_X, GamepadButton.DPAD_RIGHT, 1)
                                    .bind(MOVE_X, GamepadAxis.LEFT_X)
                                    .bind(MOVE_Y, Key.UP, -1)
                                    .bind(MOVE_Y, Key.W, -1)
                                    .bind(MOVE_Y, Key.DOWN, 1)
                                    .bind(MOVE_Y, Key.S, 1)
                                    .bind(MOVE_Y, GamepadButton.DPAD_UP, -1)
                                    .bind(MOVE_Y, GamepadButton.DPAD_DOWN, 1)
                                    .bind(MOVE_Y, GamepadAxis.LEFT_Y)
                                    .bind(HIT, PointerButton.LEFT)
                                    .bind(HIT, Key.SPACE)
                                    .bind(HIT, GamepadButton.A)
                                    .build();
    }

    /** Input of the scene. */
    private final InputState input;
    /** Textures of the render backend. */
    private final TextureStore textures;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Texture of the target. */
    private int targetTexture;
    /** Texture of the cursor. */
    private int cursorTexture;
    /** Texture of the pointer markers. */
    private int markerTexture;
    /** Texture of the score dots. */
    private int dotTexture;
    /** Horizontal center of the cursor at the last step, in pixels. */
    private double x = WIDTH / 2.0;
    /** Vertical center of the cursor at the last step, in pixels. */
    private double y = HEIGHT / 2.0;
    /** Horizontal center of the cursor at the step before, in pixels. */
    private double previousX = x;
    /** Vertical center of the cursor at the step before, in pixels. */
    private double previousY = y;
    /** Index of the current target position. */
    private int position;
    /** Number of targets hit. */
    private int score;

    /**
     * Creates the scene.
     *
     * @param input The input of the scene, with the {@link #bindings()} of the scene, advanced by the scene.
     * @param textures The textures of the render backend.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     */
    public TouchTargets(InputState input, TextureStore textures, CommandBuffer commands)
    {
        this.input = input;
        this.textures = textures;
        this.commands = commands;
    }

    /**
     * Creates a texture of one color.
     *
     * @param side The side, in pixels.
     * @param color The color, packed {@code 0xAARRGGBB}.
     * @return The texture.
     */
    private int square(int side, int color)
    {
        final int[] pixels = new int[side * side];
        Arrays.fill(pixels, color);
        return textures.create(side, side, pixels);
    }

    /**
     * Hits at a position: scores and moves the target when the position is inside it.
     *
     * @param hitX The horizontal position, in pixels.
     * @param hitY The vertical position, in pixels.
     */
    private void hit(double hitX, double hitY)
    {
        final double left = getTargetX();
        final double top = getTargetY();
        final boolean horizontal = hitX >= left && hitX < left + TARGET;
        if (horizontal && hitY >= top && hitY < top + TARGET)
        {
            score++;
            position = (position + 1) % TARGET_X.length;
        }
    }

    /**
     * Returns the number of targets hit.
     *
     * @return The score.
     */
    public int getScore()
    {
        return score;
    }

    /**
     * Returns the left edge of the target.
     *
     * @return The position in logical-frame pixels.
     */
    public double getTargetX()
    {
        return TARGET_X[position];
    }

    /**
     * Returns the top edge of the target.
     *
     * @return The position in logical-frame pixels.
     */
    public double getTargetY()
    {
        return TARGET_Y[position];
    }

    /**
     * Returns the horizontal center of the cursor at the last step.
     *
     * @return The position in logical-frame pixels.
     */
    public double getCursorX()
    {
        return x;
    }

    /**
     * Returns the vertical center of the cursor at the last step.
     *
     * @return The position in logical-frame pixels.
     */
    public double getCursorY()
    {
        return y;
    }

    @Override
    public void enter()
    {
        targetTexture = square(TARGET, TARGET_COLOR);
        cursorTexture = square(CURSOR, CURSOR_COLOR);
        markerTexture = square(MARKER, MARKER_COLOR);
        dotTexture = square(DOT, DOT_COLOR);
    }

    @Override
    public void update(double stepSeconds)
    {
        input.advance();
        previousX = x;
        previousY = y;
        x = Math.clamp(x + SPEED * input.getValue(MOVE_X) * stepSeconds, 0.0, WIDTH - 1.0);
        y = Math.clamp(y + SPEED * input.getValue(MOVE_Y) * stepSeconds, 0.0, HEIGHT - 1.0);
        if (input.wasPressed(HIT))
        {
            if (input.isPointerInside(0))
            {
                x = input.getPointerX(0);
                y = input.getPointerY(0);
                previousX = x;
                previousY = y;
            }
            hit(x, y);
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        commands.add(targetTexture, 0, 0, TARGET, TARGET).position((float) getTargetX(), (float) getTargetY());
        final double cursorX = previousX + (x - previousX) * alpha - CURSOR / 2.0;
        final double cursorY = previousY + (y - previousY) * alpha - CURSOR / 2.0;
        commands.add(cursorTexture, 0, 0, CURSOR, CURSOR).position((float) cursorX, (float) cursorY);
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            if (input.isPointerInside(pointer))
            {
                commands.add(markerTexture, 0, 0, MARKER, MARKER)
                        .position((float) (input.getPointerX(pointer) - MARKER / 2.0),
                                  (float) (input.getPointerY(pointer) - MARKER / 2.0));
            }
        }
        for (int i = 0; i < Math.min(score, DOTS); i++)
        {
            commands.add(dotTexture, 0, 0, DOT, DOT).position((float) (DOT + i * DOT_STEP), DOT);
        }
    }

    @Override
    public void exit()
    {
        textures.release(targetTexture);
        textures.release(cursorTexture);
        textures.release(markerTexture);
        textures.release(dotTexture);
    }

    @Override
    public void dispose()
    {
        // Nothing more to release: the textures are released at exit.
    }
}
