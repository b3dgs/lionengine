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
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsLoader;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Game logic reading actions with per-step edges and analog values, and the pointer position, never devices
 * (REQ-IN-001, REQ-IN-003, REQ-IN-004, ADR-0035, ADR-0040, ADR-0096, ADR-0098, ADR-0472).
 *
 * <p>
 * Steps: declare the actions, load the bindings file by its key through the resources with {@link BindingsLoader},
 * create one {@link InputState}, then give the loop an update callback that calls {@link InputState#advance()} first
 * and then runs the game logic ({@link Hero}). The input adapter of the platform posts its presses and releases to
 * the loop's inbox; their delivery calls {@link InputState#press(int)} and {@link InputState#release(int)} on the
 * runtime thread, before the steps of the iteration.
 * </p>
 *
 * <p>
 * The hero jumps once per press of "jump" ({@link InputState#wasPressed(Action)}), so a key held for many steps jumps
 * once and a tap shorter than one step still jumps; it walks at the speed times the analog "move"
 * ({@link InputState#getValue(Action)}): {@code -1} while a left key is held, {@code 1} while a right key is held,
 * the left stick in between after its dead zone, so its distance depends on the steps only. Each shot aims at the
 * pointer position in logical-frame pixels when the pointer is inside the frame ({@link InputState#getPointerX(int)},
 * {@link InputState#isPointerInside(int)}). Headless; {@link #run(Log)}
 * plays a short script, applying the presses directly as the inbox delivery would, and logs the hero.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputExample
{
    /** Jump: one jump per press. */
    public static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Fire: one shot per press. */
    public static final Action FIRE = new Action(1, "fire", ActionKind.DIGITAL);
    /** Walk: {@code -1} full speed left to {@code 1} full speed right. */
    public static final Action MOVE = new Action(2, "move", ActionKind.ANALOG);
    /** Actions of the game. */
    public static final List<Action> ACTIONS = List.of(JUMP, FIRE, MOVE);
    /**
     * Bindings file of the example, as it would be stored under {@code resources}: several codes per action, the left
     * keys with the sign {@code -1}, the left stick with the default dead zone, the right trigger held from {@code 0.7}
     * of its course as a button.
     */
    public static final String BINDINGS = """
        {
          "format": "lionengine.bindings",
          "version": 1,
          "actions": {
            "jump": ["KEY_SPACE", "KEY_UP", "GAMEPAD_A"],
            "fire": ["KEY_CONTROL_LEFT", "POINTER_LEFT", "GAMEPAD_X",
                     { "code": "GAMEPAD_AXIS_RIGHT_TRIGGER", "threshold": 0.7 }],
            "move": ["-KEY_LEFT", "-KEY_A", "-GAMEPAD_DPAD_LEFT", "KEY_RIGHT", "KEY_D", "GAMEPAD_DPAD_RIGHT",
                     "GAMEPAD_AXIS_LEFT_X"]
          }
        }""";
    /** Walking speed of the hero, in meters per second. */
    public static final double SPEED = 4.0;

    /** Step of the script, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of the script. */
    private static final int STEPS = 60;
    /** Step of the script that presses right. */
    private static final int PRESS_RIGHT = 10;
    /** Step of the script that releases right. */
    private static final int RELEASE_RIGHT = 40;
    /** Step of the script that taps jump. */
    private static final int TAP_JUMP = 20;
    /** Step of the script that pushes the left stick half way, after the dead zone. */
    private static final int PUSH_STICK = 45;
    /** Step of the script that releases the stick. */
    private static final int RELEASE_STICK = 57;
    /** Raw stick value of the script: 0.5 after the default dead zone. */
    private static final double STICK = 0.575;
    /** Step of the script that clicks. */
    private static final int CLICK = 50;
    /** Pointer position of the click, in logical-frame pixels. */
    private static final double AIM_X = 160.5;
    /** Pointer position of the click, in logical-frame pixels. */
    private static final double AIM_Y = 90.25;
    /** Centimeters per meter, for the log. */
    private static final double CENTIMETERS_PER_METER = 100.0;

    /**
     * Private constructor.
     */
    private InputExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads the bindings file of the game through its resources (ADR-0163).
     *
     * @param resources The resources of the game.
     * @param key The resource key of the bindings file.
     * @return The bindings.
     * @throws ResourceException If the file is missing or cannot be read.
     * @throws DefinitionException If the file is not a valid bindings file for {@link #ACTIONS}.
     */
    public static Bindings load(Resources resources, ResourceKey key)
    {
        return new BindingsLoader(resources).load(key, ACTIONS);
    }

    /**
     * Loads a bindings file given as bytes, served under a key by the resources of {@link BindingsSource}, as a game
     * would store it under {@code resources}.
     *
     * @param utf8 The file content, in UTF-8.
     * @param source The resource key of the file, reported in errors.
     * @return The bindings.
     * @throws DefinitionException If the file is not a valid bindings file for {@link #ACTIONS}.
     */
    public static Bindings load(byte[] utf8, String source)
    {
        final ResourceKey key = new ResourceKey(source);
        return load(BindingsSource.serve(key, utf8), key);
    }

    /**
     * Runs the example: plays one second of steps with right held for half a second, a tap of jump inside one step,
     * the stick pushed half way for 12 steps and a click at a pointer position, then logs the hero.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the hero.
     * @return The hero after the last step.
     */
    public static Hero run(Log log)
    {
        final InputState input = new InputState(load(BINDINGS.getBytes(StandardCharsets.UTF_8), "bindings.json"));
        final Hero hero = new Hero(input);
        for (int step = 0; step < STEPS; step++)
        {
            // What the delivery of the adapter's inbox events does before the steps of an iteration.
            if (step == PRESS_RIGHT)
            {
                input.press(Key.D);
            }
            else if (step == RELEASE_RIGHT)
            {
                input.release(Key.D);
            }
            else if (step == TAP_JUMP)
            {
                input.press(Key.SPACE);
                input.release(Key.SPACE);
            }
            script(input, step);
            hero.update(STEP);
        }
        log.log(LogLevel.INFO, "Hero jumps:", hero.getJumps());
        log.log(LogLevel.INFO, "Hero shots:", hero.getShots());
        log.log(LogLevel.INFO, "Hero x in centimeters:", Math.round(hero.getX() * CENTIMETERS_PER_METER));
        log.log(LogLevel.INFO, "Hero aim in pixels:", Math.round(hero.getAimX()), Math.round(hero.getAimY()));
        return hero;
    }

    /**
     * Applies the stick and pointer events of the script, as the delivery of the adapter's inbox events does.
     *
     * @param input The input.
     * @param step The step.
     */
    private static void script(InputState input, int step)
    {
        if (step == PUSH_STICK)
        {
            input.setAxis(GamepadAxis.LEFT_X, STICK);
        }
        else if (step == RELEASE_STICK)
        {
            input.setAxis(GamepadAxis.LEFT_X, 0.0);
        }
        else if (step == CLICK)
        {
            input.setPointer(0, AIM_X, AIM_Y, true);
            input.press(PointerButton.LEFT);
            input.release(PointerButton.LEFT);
        }
    }
}
