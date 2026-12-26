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

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Two local players on one keyboard: the device is shared, and the bindings of each player name its own keys
 * (REQ-MP-001, REQ-IN-016, ADR-0519).
 *
 * <p>
 * Steps: create one {@link Player} per local player with the same actions on other keys, then
 * {@link Player#share(InputDevice)} the keyboard with each; the state of each is advanced once per update step, as with
 * devices of their own ({@link PlayersExample}). A player who picks up a gamepad leaves the keyboard with
 * {@link Player#unassign(InputDevice)}, and the other keeps it. Headless: {@link #run(Log)} posts the keys itself,
 * where a game shares the keyboard its launcher gives.
 * </p>
 *
 * @since 11.0.0
 */
public final class SharedKeyboardExample
{
    /** Bindings of player 1: the letters. */
    public static final Bindings LETTERS = new BindingsBuilder().bind(PlayersExample.JUMP, Key.W)
                                                                .bindNegative(PlayersExample.MOVE, Key.A)
                                                                .bind(PlayersExample.MOVE, Key.D)
                                                                .build();
    /** Bindings of player 2: the arrows. */
    public static final Bindings ARROWS = new BindingsBuilder().bind(PlayersExample.JUMP, Key.UP)
                                                               .bindNegative(PlayersExample.MOVE, Key.LEFT)
                                                               .bind(PlayersExample.MOVE, Key.RIGHT)
                                                               .build();

    /** Step of the script, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps both players play. */
    private static final int TOGETHER = 30;
    /** Steps player 2 plays alone. */
    private static final int ALONE = 15;

    /**
     * Private constructor.
     */
    private SharedKeyboardExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: player 1 walks right and jumps while player 2 walks left, then player 1 leaves the keyboard,
     * its keys still held, and player 2 goes on.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the runners.
     * @return The runners.
     */
    public static Result run(Log log)
    {
        final Inbox inbox = new GameLoop(LoopConfig.DEFAULT, log, step ->
        {
            // The example runs the steps itself.
        }, (alpha, delta) ->
        {
            // No rendering in this example.
        }).getInbox();
        final DeviceEvents keyboard = new DeviceEvents(inbox);
        final Player first = new Player(LETTERS);
        final Player second = new Player(ARROWS);
        first.share(keyboard);
        second.share(keyboard);
        final Runner one = new Runner(first.getState());
        final Runner two = new Runner(second.getState());

        keyboard.press(Key.D);
        keyboard.press(Key.W);
        keyboard.press(Key.LEFT);
        inbox.deliverAll();
        play(first, one, TOGETHER);
        play(second, two, TOGETHER);

        first.unassign(keyboard);
        play(first, one, ALONE);
        play(second, two, ALONE);

        log.log(LogLevel.INFO, "Jumps of player 1 and of player 2:", one.getJumps(), two.getJumps());
        return new Result(one, two);
    }

    /**
     * Plays steps of a player.
     *
     * @param player The player.
     * @param runner Its runner.
     * @param steps The number of steps.
     */
    private static void play(Player player, Runner runner, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            player.getState().advance();
            runner.update(STEP);
        }
    }

    /**
     * Outcome of {@link SharedKeyboardExample#run(Log)}.
     *
     * @param first The runner of player 1.
     * @param second The runner of player 2.
     */
    public record Result(Runner first, Runner second)
    {
        // Values only.
    }
}
