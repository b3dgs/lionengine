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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.composition.level.LevelOffset;
import com.b3dgs.lionengine.composition.level.LevelProgress;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Entries, checkpoints and exits of a level file, and the progress of a character through them (REQ-EDIT-014,
 * ADR-0428), headless.
 *
 * <p>
 * The level {@value #ROAD_PATH} is a road of 30 by 4 tiles of 1 m. Its object layer gives two entries, two
 * checkpoints and an exit to the entry {@code from-road} of the level {@value #CAVE_PATH}, whose exit leads back:
 * </p>
 *
 * <pre>
 * {"name": "places", "objects": [],
 *  "entries": [{"name": "start", "point": [1.0, 1.0]}, {"name": "from-cave", "point": [27.0, 1.0]}],
 *  "checkpoints": [{"name": "post", "area": [10.0, 0.0, 1.0, 4.0], "restart": [10.5, 1.0], "order": 1},
 *                  {"name": "bridge", "area": [20.0, 0.0, 1.0, 4.0], "restart": [20.5, 1.0], "order": 2}],
 *  "exits": [{"name": "cave-door", "area": [29.0, 0.0, 1.0, 4.0], "level": "composition/checkpoint/cave.json",
 *             "entry": "from-road", "transition": "CUT"}]}
 * </pre>
 *
 * <p>
 * {@link LevelLoader#load(com.b3dgs.lionengine.resources.ResourceKey)} checks the links of the exits: the cave is read
 * for its entries and has {@code from-road}; the two levels link to each other without a loop. A character of 0.5 m by
 * 1 m arrives by the entry {@code start} and walks right by steps of {@value #STEP} m to {@value #FORWARD_X} m; a
 * {@link LevelProgress} given its box at each step reports the checkpoints reached, {@code post} then {@code bridge}.
 * It walks back to {@value #BACK_X} m: crossing {@code post} again keeps {@code bridge}, the farthest, so after a loss
 * it comes back at {@code bridge}. It walks right again into the exit: the tracker reports it, and the game, not the
 * tracker, performs it: here it loads the cave and tracks the character from the entry the exit names. A game that
 * keeps both levels in one world, as a streaming one does, places the cave at the right end of the road and gives the
 * tracker that {@link LevelOffset}: the areas and the restart point are then those of the world.
 * </p>
 *
 * @since 11.0.0
 */
public final class CheckpointExample
{
    /** Path of the road level in the resources of the examples. */
    public static final String ROAD_PATH = "composition/checkpoint/road.json";
    /** Key of the road level. */
    public static final ResourceKey ROAD = new ResourceKey(ROAD_PATH);
    /** Path of the cave level in the resources of the examples. */
    public static final String CAVE_PATH = "composition/checkpoint/cave.json";
    /** The walking step, in meters. */
    public static final double STEP = 0.25;
    /** Where the character walks to first, in meters. */
    public static final double FORWARD_X = 25.0;
    /** Where the character walks back to, in meters. */
    public static final double BACK_X = 5.0;
    /** The width of the character, in meters. */
    public static final double WIDTH = 0.5;
    /** The height of the character, in meters. */
    public static final double HEIGHT = 1.0;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Private constructor.
     */
    private CheckpointExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Places the box of the character standing at a position.
     *
     * @param box The box set.
     * @param x The middle of its bottom, in meters.
     * @param y Its bottom, in meters.
     * @return The box.
     */
    private static Box stand(Box box, double x, double y)
    {
        box.set(x, y + HEIGHT * HALF, WIDTH, HEIGHT);
        return box;
    }

    /**
     * Walks the character from a position to another, recording the checkpoints reached, until it enters an exit.
     *
     * @param progress The progress.
     * @param box The box of the character.
     * @param from Where it starts, in meters.
     * @param to Where it stops, in meters.
     * @param reached The names of the checkpoints reached, in order.
     * @return The exit entered, {@code null} if none.
     */
    private static LevelExit walk(LevelProgress progress, Box box, double from, double to, List<String> reached)
    {
        final double step = from < to ? STEP : -STEP;
        final int steps = (int) Math.round(Math.abs(to - from) / STEP);
        final double y = progress.getEntry().y();
        LevelExit exit = null;
        for (int i = 1; i <= steps && exit == null; i++)
        {
            progress.update(stand(box, from + i * step, y));
            if (progress.getReached() != null)
            {
                reached.add(progress.getReached().name());
            }
            exit = progress.getExit();
        }
        return exit;
    }

    /**
     * Loads the road with its links checked, walks it forward, back and into its exit, then follows the exit into the
     * cave.
     *
     * @param resources The resources of the examples, the levels under {@value #ROAD_PATH} and {@value #CAVE_PATH}.
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the walk.
     * @return What the character reached.
     */
    public static Result run(Resources resources, Log log)
    {
        final Level road = new LevelLoader(resources).load(ROAD);
        final LevelProgress progress = new LevelProgress(road, "start");
        final Box box = new Box();
        final List<String> reached = new ArrayList<>();
        final double start = progress.getEntry().x();
        final double end = road.width() * road.tileSize();

        walk(progress, box, start, FORWARD_X, reached);
        walk(progress, box, FORWARD_X, BACK_X, reached);
        final double restartX = progress.getRestartX();
        final int order = progress.getOrder();
        final LevelExit exit = walk(progress, box, BACK_X, end, reached);

        final Level cave = new LevelLoader(resources).load(exit.level());
        final LevelProgress arrived = new LevelProgress(cave, exit.entry());
        final LevelProgress placed = new LevelProgress(cave, exit.entry(), new LevelOffset(end, 0.0));
        log.log(LogLevel.INFO, "Checkpoints reached: " + String.join(", ", reached));
        log.log(LogLevel.INFO, "Restart after walking back:", restartX);
        log.log(LogLevel.INFO, "Exit entered: " + exit.name());
        log.log(LogLevel.INFO, "Arrived in the cave at:", arrived.getRestartX());
        log.log(LogLevel.INFO, "In the world of the road, at:", placed.getRestartX());
        return new Result(List.copyOf(reached),
                          order,
                          restartX,
                          exit,
                          arrived.getRestartX(),
                          arrived.getRestartY(),
                          placed.getRestartX());
    }

    /**
     * Result of the example.
     *
     * @param reached The names of the checkpoints reached, in order.
     * @param order The order kept after walking back.
     * @param restartX The restart point after walking back, in meters.
     * @param exit The exit entered.
     * @param caveX The restart point in the cave, the entry of the exit, in meters.
     * @param caveY The restart point in the cave, in meters, Y up.
     * @param worldX The same point in the world of the road, the cave being placed at its right end, in meters.
     * @since 11.0.0
     */
    public record Result(List<String> reached,
                         int order,
                         double restartX,
                         LevelExit exit,
                         double caveX,
                         double caveY,
                         double worldX)
    {
        // Data only
    }
}
