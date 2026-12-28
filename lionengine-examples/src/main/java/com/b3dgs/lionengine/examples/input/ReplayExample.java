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

import java.nio.ByteBuffer;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.StateHash;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.replay.Replay;
import com.b3dgs.lionengine.input.replay.ReplayInfo;
import com.b3dgs.lionengine.input.replay.ReplayPlayback;
import com.b3dgs.lionengine.input.replay.ReplayRecorder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * A run recorded into a file, read back and played again to the same state (REQ-DET-004, ADR-0560).
 *
 * <p>
 * Steps: describe what the run starts with ({@link ReplayInfo}: the game, its version, the level, the seed, the step,
 * the players and their actions); at each step capture the input of each player, add the orders that are not actions
 * ({@link ReplayRecorder#addCommand(int, byte[], int, int)}), update the game, and end the step, once per second with
 * the {@link StateHash} of the state. At the end, save {@link Replay#encode()} in the {@link SaveStore}. To play it,
 * read it with {@link Replay#decode(byte[])}, start the same run, and take the inputs from a {@link ReplayPlayback} in
 * place of the devices; {@link ReplayPlayback#getDivergence()} tells a run that went another way, after a change of the
 * rules for example. Headless: {@link #run(SaveStore, Log)}.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplayExample
{
    /** The file of the replay. */
    public static final ResourceKey FILE = new ResourceKey("replays/last.replay");
    /** Version of the game: a replay of another one is not played. */
    public static final String VERSION = "1.0";

    /** Step of the game, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of the run: ten seconds. */
    private static final int STEPS = 600;
    /** Steps between two hashes. */
    private static final int HASH_INTERVAL = 60;
    /** Steps between two orders. */
    private static final int ORDER_INTERVAL = 150;
    /** Steps the player holds or releases the key. */
    private static final int WALK_INTERVAL = 45;
    /** Seed of the run. */
    private static final long SEED = 2026L;
    /** Largest gust, in meters per step. */
    private static final double GUST = 0.01;

    /**
     * Private constructor.
     */
    private ReplayExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Plays a run from the keyboard, saves its replay, then plays the replay.
     *
     * @param saves The save store of the game.
     * @param log The log.
     * @return The end of both runs.
     */
    public static Result run(SaveStore saves, Log log)
    {
        final double end = play(saves).x;
        final Replay replay = load(saves);
        final ReplayPlayback playback = new ReplayPlayback(replay);
        final Walk played = play(playback);
        log.log(LogLevel.INFO,
                "Steps replayed and first step that differs:",
                replay.getSteps(),
                playback.getDivergence());
        return new Result(end, played.x, replay.getSteps(), playback.getDivergence());
    }

    /**
     * Reads the saved replay.
     *
     * @param saves The save store.
     * @return The replay.
     * @throws IllegalStateException If it was recorded by another version of the game.
     */
    private static Replay load(SaveStore saves)
    {
        final Replay replay = saves.read(FILE, (key, data) -> Replay.decode(data));
        if (!VERSION.equals(replay.getInfo().version()))
        {
            throw new IllegalStateException("Replay of another version: " + replay.getInfo().version());
        }
        return replay;
    }

    /**
     * Plays the run of the keyboard and saves its replay.
     *
     * @param saves The save store.
     * @return The end of the run.
     */
    private static Walk play(SaveStore saves)
    {
        final Walk walk = new Walk(SEED);
        final ReplayRecorder recorder = new ReplayRecorder(new ReplayInfo("example:walk",
                                                                          VERSION,
                                                                          "",
                                                                          SEED,
                                                                          STEP,
                                                                          1,
                                                                          PlayersExample.ACTIONS));
        final ByteBuffer order = ByteBuffer.allocate(Double.BYTES);
        for (int step = 0; step < STEPS; step++)
        {
            pressKeys(walk.input, step);
            walk.input.advance();
            recorder.capture(0, walk.input);
            if (step % ORDER_INTERVAL == 1)
            {
                order.putDouble(0, step);
                recorder.addCommand(0, order.array(), 0, Double.BYTES);
                walk.moveTo(step);
            }
            walk.update(STEP);
            if (step % HASH_INTERVAL == 0)
            {
                recorder.endStep(walk.hash());
            }
            else
            {
                recorder.endStep();
            }
        }
        saves.write(FILE, recorder.toReplay().encode());
        return walk;
    }

    /**
     * Plays a replay to its end.
     *
     * @param playback The playback, before its first step.
     * @return The end of the run.
     */
    private static Walk play(ReplayPlayback playback)
    {
        final Walk walk = new Walk(SEED);
        while (playback.hasNext())
        {
            playback.next();
            playback.advance(0, walk.input);
            for (int i = 0; i < playback.getCommandCount(); i++)
            {
                walk.moveTo(ByteBuffer.wrap(playback.getCommand(i)).getDouble());
            }
            walk.update(STEP);
            if (playback.hasHash())
            {
                playback.check(walk.hash());
            }
        }
        return walk;
    }

    /**
     * Does what the keyboard adapter does when the player walks right now and then.
     *
     * @param input The input of the player.
     * @param step The step.
     */
    private static void pressKeys(InputState input, int step)
    {
        if (step % WALK_INTERVAL == 0)
        {
            if (step / WALK_INTERVAL % 2 == 0)
            {
                input.press(Key.D);
            }
            else
            {
                input.release(Key.D);
            }
        }
    }

    /**
     * The game: a character that walks in gusts of wind drawn from the seed, and that an order puts elsewhere.
     */
    private static final class Walk
    {
        /** The input of the player. */
        private final InputState input = new InputState(PlayersExample.KEYBOARD);
        /** The random source of the game. */
        private final RandomSource random;
        /** The position, in meters. */
        private double x;

        /**
         * Starts a run.
         *
         * @param seed The seed.
         */
        Walk(long seed)
        {
            random = new RandomSource(seed);
        }

        /**
         * Obeys an order.
         *
         * @param destination The place, in meters.
         */
        void moveTo(double destination)
        {
            x = destination;
        }

        /**
         * Updates the game.
         *
         * @param stepSeconds The step, in seconds.
         */
        void update(double stepSeconds)
        {
            x += input.getValue(PlayersExample.MOVE) * PlayersExample.SPEED * stepSeconds;
            x += random.nextDouble(-GUST, GUST);
        }

        /**
         * Returns the hash of the state.
         *
         * @return The hash.
         */
        long hash()
        {
            final StateHash hash = new StateHash();
            hash.add(x);
            return hash.get();
        }
    }

    /**
     * Outcome of {@link ReplayExample#run(SaveStore, Log)}.
     *
     * @param live The position at the end of the run, in meters.
     * @param replayed The position at the end of the replay, in meters.
     * @param steps The number of steps of the replay.
     * @param divergence The first step that differs, {@link ReplayPlayback#NO_STEP} if none.
     */
    public record Result(double live, double replayed, int steps, int divergence)
    {
        // Values only.
    }
}
