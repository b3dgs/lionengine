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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.SceneManager;

/**
 * The run of {@link LevelStreamingExample}: the loop of the scenario on a controllable clock, one update step per
 * iteration, and the duration of each iteration by phase.
 */
final class StreamingMeasure
{
    /** The duration of a frame of the controllable clock, in nanoseconds: 60 Hz. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** The frames after which the run gives up. */
    private static final int MAX_FRAMES = 2_000;
    /** The pause between two frames, which lets the workers work, in milliseconds. */
    private static final long PACE_MILLIS = 1L;

    /** The longest iteration of each phase, in nanoseconds. */
    private final long[] longest = new long[StreamingScene.Phase.values().length];
    /** The scene. */
    private final StreamingScene scene;
    /** The game loop. */
    private final GameLoop loop;
    /** The scenes. */
    private final SceneManager scenes = new SceneManager();
    /** The controllable clock. */
    private final long[] now = new long[1];
    /** The frames run. */
    private int frames;

    /**
     * Creates the run.
     *
     * @param game The game.
     * @param workers The loading worker pool of the platform.
     * @param log The log of the loop.
     */
    StreamingMeasure(StreamingGame game, WorkerPool workers, Log log)
    {
        super();

        loop = new GameLoop(LoopConfig.DEFAULT, () -> now[0], log, scenes, scenes);
        scene = new StreamingScene(game, workers, loop.getInbox());
    }

    /**
     * Runs the scenario until it is done, the loop stops or the frames are used up.
     */
    void run()
    {
        scenes.switchTo(scene);
        while (scene.getPhase() != StreamingScene.Phase.DONE && frames < MAX_FRAMES
               && loop.getState() != LoopState.STOPPED)
        {
            final long start = System.nanoTime();
            loop.iterate();
            final long duration = System.nanoTime() - start;
            final int phase = scene.getPhase().ordinal();
            longest[phase] = Math.max(longest[phase], duration);
            now[0] += FRAME_NANOS;
            frames++;
            pause();
        }
        scenes.clear();
    }

    /**
     * Waits a little, so that the loading workers run between two frames, as they do between two frames of a game.
     */
    private static void pause()
    {
        try
        {
            Thread.sleep(PACE_MILLIS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Returns the scene.
     *
     * @return The scene.
     */
    StreamingScene getScene()
    {
        return scene;
    }

    /**
     * Returns the longest iteration of each phase.
     *
     * @return The durations in nanoseconds, by phase ordinal.
     */
    long[] getLongest()
    {
        return longest.clone();
    }

    /**
     * Returns the frames run.
     *
     * @return The number of frames.
     */
    int getFrames()
    {
        return frames;
    }
}
