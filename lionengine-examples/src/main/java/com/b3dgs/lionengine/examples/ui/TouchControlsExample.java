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

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.SwipeDirection;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.input.TouchGesture;
import com.b3dgs.lionengine.input.TouchStick;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.TouchControls;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * A game played by touch: a floating stick on the left half of the screen walks, a button jumps, and a finger on the
 * rest of the screen plays with the world: a tap picks a place, a drag moves the view, a swipe to the left opens the
 * bag (REQ-IN-019, REQ-IN-020, REQ-DOC-001, ADR-0551).
 *
 * <p>
 * The stick and the button are the {@link TouchAreas} of the input state, drawn by {@link TouchControls}: the game
 * reads its actions, as with a keyboard or a gamepad. The world reads one {@link TouchGesture}, whose filter is
 * {@link TouchAreas#isFree(int)}, so that the finger of a control does not play it. Each update step, after {@link
 * InputState#advance()}, calls {@link #update(double)}. A game turns the controls on when a finger touches the screen,
 * and off at the first key or gamepad button.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchControlsExample implements AutoCloseable
{
    /** Width of the frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Way of the knob of the stick, in pixels. */
    public static final int RADIUS = 24;
    /** Left edge of the jump button, in pixels. */
    public static final int BUTTON_X = 264;
    /** Top edge of the jump button, in pixels. */
    public static final int BUTTON_Y = 124;
    /** Side of the jump button, in pixels. */
    public static final int BUTTON_SIZE = 48;
    /** Speed of the walk, in pixels per second. */
    public static final double SPEED = 100.0;
    /** Layer of the controls, over the world. */
    public static final int LAYER = 10;
    /** Walk to the left and to the right. */
    public static final Action MOVE_X = Action.analog(0, "move_x");
    /** Walk up and down. */
    public static final Action MOVE_Y = Action.analog(1, "move_y");
    /** Jump. */
    public static final Action JUMP = Action.digital(2, "jump");

    /** The bindings of the other devices. */
    private static final Bindings BINDINGS = new BindingsBuilder().bindNegative(MOVE_X, Key.LEFT)
                                                                  .bind(MOVE_X, Key.RIGHT, GamepadAxis.LEFT_X)
                                                                  .bindNegative(MOVE_Y, Key.UP)
                                                                  .bind(MOVE_Y, Key.DOWN, GamepadAxis.LEFT_Y)
                                                                  .bind(JUMP, Key.SPACE, GamepadButton.A)
                                                                  .build();

    /** The input of the player. */
    private final InputState input = new InputState(BINDINGS);
    /** The gesture on the world. */
    private final TouchGesture gesture = new TouchGesture();
    /** The fingers that play the world, kept so that a step allocates nothing. */
    private final PointerFilter free;
    /** The drawing of the controls. */
    private final TouchControls controls;
    /** Horizontal position of the hero. */
    private double heroX;
    /** Vertical position of the hero. */
    private double heroY;
    /** Horizontal position of the view. */
    private double viewX;
    /** Vertical position of the view. */
    private double viewY;
    /** Horizontal position of the place picked in the world. */
    private double pickedX;
    /** Vertical position of the place picked in the world. */
    private double pickedY;
    /** Number of jumps. */
    private int jumps;
    /** Whether the bag is open. */
    private boolean bag;

    /**
     * Creates the game, played by touch.
     *
     * @param theme The theme of the labels.
     * @param textures The texture store of the render backend.
     */
    public TouchControlsExample(UiTheme theme, TextureStore textures)
    {
        super();
        final TouchAreas areas = input.getTouchAreas();
        final TouchStick stick = areas.addStick(MOVE_X, MOVE_Y, 0.0, HEIGHT / 2.0, WIDTH / 2.0, HEIGHT / 2.0);
        stick.setFloating(true);
        stick.setRadius(RADIUS);
        final int jump = areas.add(JUMP, BUTTON_X, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE);
        areas.setEnabled(true);
        free = areas::isFree;
        controls = new TouchControls(input, theme, textures);
        controls.setLabel(jump, "JUMP");
    }

    /**
     * Applies one update step, after {@link InputState#advance()}.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        heroX += input.getValue(MOVE_X) * SPEED * stepSeconds;
        heroY += input.getValue(MOVE_Y) * SPEED * stepSeconds;
        if (input.wasPressed(JUMP))
        {
            jumps++;
        }

        gesture.update(input, free, stepSeconds);
        viewX -= gesture.getMoveX();
        viewY -= gesture.getMoveY();
        if (gesture.wasTapped())
        {
            pickedX = viewX + gesture.getStartX();
            pickedY = viewY + gesture.getStartY();
        }
        if (gesture.getSwipe() == SwipeDirection.LEFT)
        {
            bag = true;
        }
    }

    /**
     * Draws the controls over the world.
     *
     * @param commands The command buffer of the frame.
     */
    public void render(CommandBuffer commands)
    {
        controls.render(commands, LAYER);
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
     * Returns the horizontal position of the hero.
     *
     * @return The position, in pixels.
     */
    public double getHeroX()
    {
        return heroX;
    }

    /**
     * Returns the vertical position of the hero.
     *
     * @return The position, in pixels, Y down.
     */
    public double getHeroY()
    {
        return heroY;
    }

    /**
     * Returns the horizontal position of the place picked by the last tap.
     *
     * @return The position in the world, in pixels.
     */
    public double getPickedX()
    {
        return pickedX;
    }

    /**
     * Returns the vertical position of the place picked by the last tap.
     *
     * @return The position in the world, in pixels, Y down.
     */
    public double getPickedY()
    {
        return pickedY;
    }

    /**
     * Returns the number of jumps.
     *
     * @return The number of jumps.
     */
    public int getJumps()
    {
        return jumps;
    }

    /**
     * Tells whether a swipe opened the bag.
     *
     * @return {@code true} once open.
     */
    public boolean isBagOpen()
    {
        return bag;
    }

    /**
     * Releases the drawing of the controls.
     */
    @Override
    public void close()
    {
        controls.close();
    }
}
