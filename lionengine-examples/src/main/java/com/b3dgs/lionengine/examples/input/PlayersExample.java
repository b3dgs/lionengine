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

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;

/**
 * Two local players with their own devices and bindings, focus loss, a gamepad plugged in and out, and a replay of
 * recorded action states (REQ-IN-005, REQ-IN-007, REQ-MP-001, ADR-0024, ADR-0035, ADR-0099, ADR-0472).
 *
 * <p>
 * Steps: create one {@link Player} per local player with its {@link Bindings}, assign each its devices
 * ({@link Player#assign}), then in the update callback advance the state of each player once per step
 * ({@link InputState#advance()}) before its game logic ({@link Runner}). Player 1 plays the keyboard (device index
 * {@code 0}, always connected); player 2 a gamepad slot (index {@code 1}), created disconnected: its connection and
 * disconnection are edges of its player's state ({@link InputState#wasConnected(int)},
 * {@link InputState#wasDisconnected(int)}), and a disconnection releases what it held. {@link
 * Player#isGamepadConnected()} tells whether it is there, and {@link Player#rumble(double, double, double)} rumbles it
 * at each jump when it has motors. When the application loses the
 * focus, each adapter posts {@link DeviceEvents#releaseAll()}: every held key, button and axis is released at the
 * next step, and a key still held counts from its next press.
 * </p>
 *
 * <p>
 * Recording: each step of player 1 is copied into an {@link ActionFrame} ({@link InputState#capture(ActionFrame)}); a
 * third runner replays them ({@link InputState#advance(ActionFrame)}) and ends exactly where player 1 ended. Headless:
 * {@link #run(Log)} plays a script, posting the platform events of the adapters from the calling thread and delivering
 * the inbox before each step as the loop does, and logs the runners.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayersExample
{
    /** Jump: one jump per press. */
    public static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Walk: {@code -1} full speed left to {@code 1} full speed right. */
    public static final Action MOVE = new Action(1, "move", ActionKind.ANALOG);
    /** Actions of the game, the same for both players. */
    public static final List<Action> ACTIONS = List.of(JUMP, MOVE);
    /** Bindings of player 1: the keyboard. */
    public static final Bindings KEYBOARD = new BindingsBuilder().bind(JUMP, Key.W)
                                                                 .bindNegative(MOVE, Key.A)
                                                                 .bind(MOVE, Key.D)
                                                                 .build();
    /** Part of its course from which the right trigger jumps. */
    public static final double TRIGGER = 0.6;
    /** Bindings of player 2: a gamepad, the left stick with the default dead zone, the right trigger as a button. */
    public static final Bindings GAMEPAD = new BindingsBuilder().bind(JUMP, GamepadButton.A)
                                                                .bindThreshold(JUMP,
                                                                               GamepadAxis.RIGHT_TRIGGER,
                                                                               1,
                                                                               TRIGGER)
                                                                .bindNegative(MOVE, GamepadButton.DPAD_LEFT)
                                                                .bind(MOVE, GamepadButton.DPAD_RIGHT)
                                                                .bind(MOVE, GamepadAxis.LEFT_X)
                                                                .build();
    /** Device index of the keyboard. */
    public static final int KEYBOARD_INDEX = 0;
    /** Device index of the gamepad slot. */
    public static final int GAMEPAD_INDEX = 1;
    /** Walking speed of the runners, in meters per second. */
    public static final double SPEED = 4.0;

    /** Step of the script, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of the script. */
    private static final int STEPS = 70;
    /** Intensity of the light motor when player 2 jumps. */
    private static final double RUMBLE = 0.5;
    /** Duration of the rumble when player 2 jumps, in seconds. */
    private static final double RUMBLE_SECONDS = 0.1;
    /** Centimeters per meter, for the log. */
    private static final double CENTIMETERS_PER_METER = 100.0;

    /**
     * Private constructor.
     */
    private PlayersExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: player 1 walks right and jumps, player 2 plugs in, jumps and walks left, the focus is lost and
     * found again, player 2 unplugs, and player 1 is replayed from its recorded frames.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the runners.
     * @return The runners of player 1, player 2 and the replay, and the plug events seen.
     */
    public static Result run(Log log)
    {
        final PlayersPlatform platform = new PlayersPlatform(log);
        final Player first = new Player(KEYBOARD);
        final Player second = new Player(GAMEPAD);
        first.assign(platform.getKeyboard());
        second.assign(platform.getGamepad());
        final Runner one = new Runner(first.getState());
        final Runner two = new Runner(second.getState());
        final ActionFrame[] frames = new ActionFrame[STEPS];
        int plugs = 0;
        int gamepadSteps = 0;
        for (int step = 0; step < STEPS; step++)
        {
            platform.post(step);
            // What the loop does at the start of an iteration, then what its update callback does at each step.
            platform.getInbox().deliverAll();
            first.getState().advance();
            second.getState().advance();
            if (second.getState().wasConnected(GAMEPAD_INDEX))
            {
                log.log(LogLevel.INFO, "Player 2 plugged in at step", step);
                plugs++;
            }
            if (second.getState().wasDisconnected(GAMEPAD_INDEX))
            {
                log.log(LogLevel.INFO, "Player 2 unplugged at step", step);
                plugs++;
            }
            one.update(STEP);
            two.update(STEP);
            rumbleJump(second);
            gamepadSteps += second.isGamepadConnected() ? 1 : 0;
            frames[step] = new ActionFrame(ACTIONS);
            first.getState().capture(frames[step]);
        }
        final Runner replay = Runner.replay(KEYBOARD, frames, STEP);
        log(log, "Player 1", one);
        log(log, "Player 2", two);
        log(log, "Replay of player 1", replay);
        return new Result(one, two, replay, plugs, gamepadSteps);
    }

    /**
     * Rumbles every device of a player that can when it jumps, unless the player turned the rumble off in the options.
     *
     * @param player The player.
     */
    private static void rumbleJump(Player player)
    {
        if (player.getState().wasPressed(JUMP))
        {
            player.rumble(0.0, RUMBLE, RUMBLE_SECONDS);
        }
    }

    /**
     * Logs a runner.
     *
     * @param log The log.
     * @param name The name of the runner.
     * @param runner The runner.
     */
    private static void log(Log log, String name, Runner runner)
    {
        log.log(LogLevel.INFO,
                name + " jumps and x in centimeters:",
                runner.getJumps(),
                Math.round(runner.getX() * CENTIMETERS_PER_METER));
    }

    /**
     * Outcome of {@link PlayersExample#run(Log)}.
     *
     * @param first The runner of player 1.
     * @param second The runner of player 2.
     * @param replay The runner replayed from the frames of player 1.
     * @param plugs The number of plug and unplug edges seen by player 2.
     * @param gamepadSteps The number of steps player 2 had its gamepad.
     */
    public record Result(Runner first, Runner second, Runner replay, int plugs, int gamepadSteps)
    {
        // Values only.
    }
}
