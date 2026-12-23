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

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.WorkerPool;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The next level loaded during the play, then changed in one step (REQ-SCENE-009, ADR-0443): a level of
 * {@value #WIDTH} by {@value #HEIGHT} cells over two tilesets of 256 tiles, with {@value #OBJECTS} runners, is played
 * while the second is preloaded; the player then enters its exit, of transition {@code SEAMLESS}, and the game changes
 * to the second level in one step, placed so that its entry lies on the exit.
 *
 * <p>
 * The preload ({@link com.b3dgs.lionengine.level.LevelPreload}) reads the level and its tileset files on a loading
 * worker, decodes their images on a worker, and makes the textures and the tile maps on the runtime thread, one image
 * or one map per step. The change ({@link com.b3dgs.lionengine.composition.level.LevelChange}) removes the objects of
 * the old level, builds those of the new one at the offset, places the new maps, gives the collision the new ground and
 * queues the old maps, which it closes one per step. The example runs the scenario on a controllable clock, one update
 * step per iteration of the loop, and measures the longest iteration (the delivery of the inbox, which creates a
 * texture, and the step) of each phase, in nanoseconds with {@link System#nanoTime()}: the budget is one update step,
 * {@link #FRAME_BUDGET_NANOS}. The files are generated in memory ({@link #createResources()}), so that the same
 * scenario runs on any platform: on Android, in the device test of the verification job, with the platform's
 * {@link TextureStore} and {@link WorkerPool}.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelStreamingExample
{
    /** The key of the first level, played from the start. */
    public static final ResourceKey FIRST = new ResourceKey("streaming/first.json");
    /** The key of the second level, preloaded. */
    public static final ResourceKey SECOND = new ResourceKey("streaming/second.json");
    /** The width of a level, in cells. */
    public static final int WIDTH = 212;
    /** The height of a level, in cells. */
    public static final int HEIGHT = 15;
    /** The number of objects of a level. */
    public static final int OBJECTS = 60;
    /** The duration of one update step at 60 steps per second, in nanoseconds: the budget of a step. */
    public static final long FRAME_BUDGET_NANOS = 16_666_667L;

    /** The conversion from nanoseconds to milliseconds. */
    private static final double NANOS_PER_MILLI = 1_000_000.0;

    /**
     * Creates the resources of the two levels, their tilesets and their images, generated in memory.
     *
     * @return The resources.
     * @throws java.io.UncheckedIOException If a file cannot be written to memory.
     */
    public static Resources createResources()
    {
        return StreamingData.createResources();
    }

    /**
     * Runs the scenario: the first level is played, the second is preloaded, then changed to, then the old maps are
     * closed.
     *
     * @param resources The resources, from {@link #createResources()}.
     * @param textures The texture store of the render backend.
     * @param workers The loading worker pool of the platform; a pool without worker decodes inside the steps.
     * @param log The log of the loop; the longest steps are logged at the {@link LogLevel#INFO} level.
     * @return The measure.
     * @throws IllegalStateException If the scenario does not end.
     */
    public static Result run(Resources resources, TextureStore textures, WorkerPool workers, Log log)
    {
        final StreamingGame game = new StreamingGame(resources, textures);
        final Result result;
        try
        {
            final StreamingMeasure measure = new StreamingMeasure(game, workers, log);
            measure.run();
            final StreamingScene scene = measure.getScene();
            result = new Result(scene.getPreloadSteps(),
                                game.getIds().length,
                                scene.getOffset().x(),
                                scene.getOffset().y(),
                                measure.getLongest());
            check(scene, measure.getFrames());
        }
        finally
        {
            game.close();
        }
        log.log(LogLevel.INFO, "Longest step (ms): play", result.longestPlayNanos() / NANOS_PER_MILLI);
        log.log(LogLevel.INFO, "Longest step (ms): preload", result.longestPreloadNanos() / NANOS_PER_MILLI);
        log.log(LogLevel.INFO, "Longest step (ms): change", result.changeNanos() / NANOS_PER_MILLI);
        return result;
    }

    /**
     * Checks that the scenario ended without failure.
     *
     * @param scene The scene of the scenario.
     * @param frames The frames of the loop.
     * @throws IllegalStateException If the scenario did not end.
     */
    private static void check(StreamingScene scene, int frames)
    {
        final RuntimeException failure = scene.getFailure();
        if (failure != null)
        {
            throw failure;
        }
        if (scene.getPhase() != StreamingScene.Phase.DONE)
        {
            throw new IllegalStateException("The scenario did not end in " + frames + " frames");
        }
    }

    /**
     * Private constructor.
     */
    private LevelStreamingExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The measure of a run: the longest iteration of the loop (the delivery of its inbox, then one update step) in each
     * phase, in nanoseconds.
     *
     * @param preloadSteps The updates the preload was pending for.
     * @param objects The objects of the level changed to.
     * @param offsetX The horizontal offset the second level was placed at, in meters.
     * @param offsetY The vertical offset the second level was placed at, in meters.
     * @param longest The longest iteration of each phase of the scenario: play, preload, change, release, done.
     * @since 11.0.0
     */
    public record Result(int preloadSteps, int objects, double offsetX, double offsetY, long[] longest)
    {
        @Override
        public boolean equals(Object object)
        {
            return object instanceof Result(int steps, int count, double x, double y, long[] times)
                   && preloadSteps == steps && objects == count && Double.compare(offsetX, x) == 0
                   && Double.compare(offsetY, y) == 0 && Arrays.equals(longest, times);
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(preloadSteps, objects, offsetX, offsetY, Arrays.hashCode(longest));
        }

        @Override
        public String toString()
        {
            return "Result" + List.of(preloadSteps, objects, offsetX, offsetY, Arrays.toString(longest));
        }

        /**
         * Returns the longest iteration while the first level was played alone.
         *
         * @return The duration in nanoseconds.
         */
        public long longestPlayNanos()
        {
            return longest[StreamingScene.Phase.PLAY.ordinal()];
        }

        /**
         * Returns the longest iteration while the second level was preloading.
         *
         * @return The duration in nanoseconds.
         */
        public long longestPreloadNanos()
        {
            return longest[StreamingScene.Phase.PRELOAD.ordinal()];
        }

        /**
         * Returns the iteration that changed the level.
         *
         * @return The duration in nanoseconds.
         */
        public long changeNanos()
        {
            return longest[StreamingScene.Phase.CHANGE.ordinal()];
        }

        /**
         * Returns the longest iteration while the old maps were closed.
         *
         * @return The duration in nanoseconds.
         */
        public long longestReleaseNanos()
        {
            return longest[StreamingScene.Phase.RELEASE.ordinal()];
        }

        /**
         * Returns the longest iteration of the whole scenario: the number the budget of a step is compared with.
         *
         * @return The duration in nanoseconds.
         */
        public long longestNanos()
        {
            return Arrays.stream(longest).max().orElse(0L);
        }
    }
}
