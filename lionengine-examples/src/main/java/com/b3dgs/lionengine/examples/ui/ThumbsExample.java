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
import com.b3dgs.lionengine.input.TouchSlide;
import com.b3dgs.lionengine.input.touch.Thumbs;
import com.b3dgs.lionengine.input.touch.TouchDrag;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.TouchZoneView;

/**
 * Shows the two ways to play a game by touch without a finger over what it plays (REQ-DOC-001, REQ-IN-022, ADR-0640).
 *
 * <p>
 * On foot, two thumbs hold the sides of the screen, over the borders beside the picture as well: the left one walks
 * with a stick that appears under it and follows it, the right one fights, a tap to hit, a slide up to jump, a slide
 * down to block. In the ship, {@link #setShip(boolean)}, the whole screen is a pad: the ship goes the way of the
 * finger, from a distance. The game reads its actions, as with a keyboard or a gamepad. Each update step, after
 * {@link InputState#advance()}, calls {@link #update(double)}.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThumbsExample implements AutoCloseable
{
    /** Width of the frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Way of the thumb that gives the full speed, in pixels. */
    public static final double STICK_RADIUS = 24.0;
    /** Radius the button of the right thumb is drawn at, in pixels. */
    public static final double BUTTON_RADIUS = 28.0;
    /** Way of the ship for one pixel of the finger. */
    public static final double SHIP_GAIN = 1.5;
    /** Speed of the walk, in pixels per second. */
    public static final double SPEED = 100.0;
    /** Layer of the controls, over the world. */
    public static final int LAYER = 10;
    /** Walk to the left and to the right. */
    public static final Action MOVE_X = Action.analog(0, "move_x");
    /** Hit. */
    public static final Action HIT = Action.digital(1, "hit");
    /** Jump. */
    public static final Action JUMP = Action.digital(2, "jump");
    /** Block, while held. */
    public static final Action BLOCK = Action.digital(3, "block");

    /** The bindings of the other devices. */
    private static final Bindings BINDINGS = new BindingsBuilder().bindNegative(MOVE_X, Key.LEFT)
                                                                  .bind(MOVE_X, Key.RIGHT, GamepadAxis.LEFT_X)
                                                                  .bind(HIT, Key.X, GamepadButton.X)
                                                                  .bind(JUMP, Key.SPACE, GamepadButton.A)
                                                                  .bind(BLOCK, Key.DOWN, GamepadButton.B)
                                                                  .build();

    /** The input of the player. */
    private final InputState input = new InputState(BINDINGS);
    /** The finger that moves the ship. */
    private final TouchDrag drag = new TouchDrag(SHIP_GAIN);
    /** The fingers that move the ship, kept so that a step allocates nothing. */
    private final PointerFilter free;
    /** The drawing of the thumbs. */
    private final TouchZoneView view;
    /** Whether the player is in the ship. */
    private boolean ship;
    /** Horizontal position of the hero or of the ship. */
    private double x = WIDTH / 2.0;
    /** Vertical position of the ship. */
    private double y = HEIGHT / 2.0;
    /** Number of hits. */
    private int hits;
    /** Number of jumps. */
    private int jumps;

    /**
     * Creates the game, played by touch, on foot.
     *
     * @param textures The texture store of the render backend.
     */
    public ThumbsExample(TextureStore textures)
    {
        super();
        final Thumbs thumbs = new Thumbs(input, WIDTH, HEIGHT);
        thumbs.addStick(MOVE_X, null, STICK_RADIUS);
        final TouchSlide fight = thumbs.addSlide(HIT, BUTTON_RADIUS);
        fight.setAction(SwipeDirection.UP, JUMP);
        fight.setAction(SwipeDirection.DOWN, BLOCK);
        input.getTouchAreas().setEnabled(true);
        free = input.getTouchAreas()::isFree;
        view = new TouchZoneView(textures);
    }

    /**
     * Takes the ship or leaves it: the thumbs are off in the ship, whose screen is a pad.
     *
     * @param aboard {@code true} to take it.
     */
    public void setShip(boolean aboard)
    {
        ship = aboard;
        input.getTouchAreas().setEnabled(!aboard);
        drag.reset();
    }

    /**
     * Applies one update step, after {@link InputState#advance()}.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        if (ship)
        {
            drag.update(input, free);
            x = Math.clamp(x + drag.getMoveX(), 0.0, WIDTH);
            y = Math.clamp(y + drag.getMoveY(), 0.0, HEIGHT);
        }
        else
        {
            x += input.getValue(MOVE_X) * SPEED * stepSeconds;
            if (input.wasPressed(HIT))
            {
                hits++;
            }
            if (input.wasPressed(JUMP))
            {
                jumps++;
            }
        }
    }

    /**
     * Draws the thumbs over the world.
     *
     * @param commands The command buffer of the frame.
     */
    public void render(CommandBuffer commands)
    {
        view.render(commands, input.getTouchAreas(), LAYER);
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
     * Returns the horizontal position of the hero or of the ship.
     *
     * @return The position, in pixels.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the ship.
     *
     * @return The position, in pixels, Y down.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the number of hits.
     *
     * @return The number of hits.
     */
    public int getHits()
    {
        return hits;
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
     * Tells whether the hero blocks.
     *
     * @return {@code true} while the thumb stays low.
     */
    public boolean isBlocking()
    {
        return input.isDown(BLOCK);
    }

    /**
     * Releases the drawing of the thumbs.
     */
    @Override
    public void close()
    {
        view.close();
    }
}
