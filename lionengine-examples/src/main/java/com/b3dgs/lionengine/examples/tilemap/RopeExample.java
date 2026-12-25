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
package com.b3dgs.lionengine.examples.tilemap;

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A box catching a rope while it falls, moving along it, letting go, catching a second rope two tiles under it after
 * its delay, then the edge of a ledge, climbing up onto the ledge and back down from it, a climb stopped by a hit; then
 * a box sliding down a rope that slopes, until it falls past its end (REQ-STD-024, ADR-0426, ADR-0444, ADR-0517).
 *
 * <p>
 * The map is {@value #WIDTH} by {@value #HEIGHT} tiles of 16 by 16 pixels, one meter each, over a tileset of one rock
 * tile ({@link #ROCK}, solid) and one slope of 45 degrees ({@link #SLOPE}): the bottom row, and a ledge over the
 * columns {@code 11} to {@code 15}, its top at {@value #LEDGE_TOP} m. The cells are marked with a {@code TileMarks}:
 * the mark {@link #ROPE_MARK} over the row {@code 8} from the column {@code 2} to {@code 5} (the upper rope, its line
 * at {@value #UPPER_ROPE} m from 2 to 6 m) and over the row {@code 6} from the column {@code 4} to {@code 10} (the
 * lower rope, at {@value #LOWER_ROPE} m from 4 to 11 m), the mark {@link #EDGE_MARK} on the top cell of the ledge at
 * the column {@code 11} (the edge, at {@value #LEDGE_TOP} m), the mark {@link #SLOPE_MARK} over two slopes and a flat
 * cell from the column {@code 12} to {@code 14}, one row lower each (the sloping rope, from {@value #SLOPE_TOP} m down
 * to {@value #SLOPE_BOTTOM} m at 14 m, then flat to {@value #SLOPE_END} m). The standard {@code HangSystem} knows three
 * kinds: the rope (kind {@code 0}, moved along, not climbed), the edge (kind {@code 1}, climbed, not moved along) and
 * the sloping rope (kind {@code 2}, its line on the slopes of its cells); it reads the marks and the slopes of the map,
 * and checks the climb against its solid tiles, which the {@code CollisionSystem} pushes the box out of.
 * </p>
 *
 * <p>
 * The box, {@value #BOX_WIDTH} by {@value #BOX_HEIGHT} m under a gravity of {@value #GRAVITY} m/s², has its hands
 * {@value #HANDS_X} m right of the middle of its top, beyond its right side, so that it hangs beside a ledge it grabs.
 * It falls onto the upper rope, moves right along it at {@value #SPEED} m/s and stops at its end, lets go, catches the
 * lower rope once its delay of a quarter of a second is over, moves right to its end beside the ledge, lets go, catches
 * the edge of the ledge, and climbs up onto it in {@value #CLIMB_DURATION} s: it stands on the ledge, the middle of its
 * bottom at its hands. Then it climbs back down from the edge it stands on, in the same time, and hangs from it beside
 * the ledge, its hands where the middle of its bottom stood. A last climb up is stopped at once, as by a hit: the box
 * falls. A second box catches the sloping rope and goes down it at {@value #SPEED} m/s along the rope, its horizontal
 * speed read from the gradient under its hands, then falls once they are more than {@value #END_MARGIN} m past the end.
 * Each event of the system is printed, one line. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class RopeExample
{
    /** Key of the tileset image, in the game data: 32 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/ropes.png");
    /** Id of the tileset sheet. */
    public static final ResourceKey TILES = new ResourceKey("tiles/ropes");
    /** The rock tile, solid. */
    public static final int ROCK = 0;
    /** The tile of the sloping rope: 45 degrees down to the right. */
    public static final int SLOPE = 1;
    /** The mask of the mark of a rope, the mark {@code 0}. */
    public static final int ROPE_MARK = 1;
    /** The mask of the mark of a climbing edge, the mark {@code 1}. */
    public static final int EDGE_MARK = 2;
    /** The mask of the mark of the sloping rope, the mark {@code 2}. */
    public static final int SLOPE_MARK = 4;
    /** Width of the map in tiles. */
    public static final int WIDTH = 16;
    /** Height of the map in tiles. */
    public static final int HEIGHT = 11;
    /** Gravity, in meters per second squared. */
    public static final double GRAVITY = -20.0;
    /** Speed along a rope, in meters per second. */
    public static final double SPEED = 2.0;
    /** Width of the box, in meters. */
    public static final double BOX_WIDTH = 0.5;
    /** Height of the box, in meters. */
    public static final double BOX_HEIGHT = 1.0;
    /** Place of the hands right of the middle of the top of the box, in meters. */
    public static final double HANDS_X = 0.375;
    /** Duration of the climb, in seconds. */
    public static final double CLIMB_DURATION = 0.2;
    /** Height of the line of the upper rope, in meters. */
    public static final double UPPER_ROPE = 9.0;
    /** Height of the line of the lower rope, in meters. */
    public static final double LOWER_ROPE = 7.0;
    /** Top of the ledge and height of its edge, in meters. */
    public static final double LEDGE_TOP = 4.0;
    /** Left side of the ledge and left end of its edge, in meters. */
    public static final double LEDGE_LEFT = 11.0;
    /** Where the hands of the box start, in meters. */
    public static final double START_X = 3.0;
    /** Where the top of the box starts, in meters. */
    public static final double START_TOP = 10.0;

    /** Height of the top of the sloping rope, in meters. */
    public static final double SLOPE_TOP = 10.0;
    /** Height of the bottom of the sloping rope, in meters. */
    public static final double SLOPE_BOTTOM = 8.0;
    /** Right end of the sloping rope, in meters. */
    public static final double SLOPE_END = 15.0;
    /** Distance past the end of the sloping rope before the box lets go, in meters. */
    public static final double END_MARGIN = 0.25;
    /** Where the hands of the second box start, in meters: the sloping rope is half a meter under its top there. */
    public static final double SLIDE_X = 12.5;

    /** Side of a tile, in pixels. */
    private static final int TILE_SIZE = 16;
    /** Most steps of a phase, a guard against a box stuck. */
    private static final int MAX_STEPS = 10_000;

    /**
     * Private constructor.
     */
    private RopeExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the level, plays the box through it, then closes the map and releases the scene's handle.
     *
     * @param resources The resources, holding {@link #TILES_IMAGE}.
     * @param textures The textures of the render backend.
     * @param stepSeconds The step of the game, in seconds, positive.
     * @return What the box did.
     */
    public static Result run(Resources resources, TextureStore textures, double stepSeconds)
    {
        final SheetGroup scene = new SheetGroup(new ImageCache(resources, textures));
        scene.add(TILES, TILES_IMAGE, new SheetGrid(TILE_SIZE, TILE_SIZE));
        final TileMap map = new TileMap(scene, TILES, WIDTH, HEIGHT);
        build(map);
        final RopeClimber box = new RopeClimber(map, START_X - HANDS_X, START_TOP);
        hang(box, stepSeconds);
        final double upperY = box.getTop();
        alongToEnd(box, stepSeconds);
        final double upperEnd = box.getHandsX();
        box.release();
        hang(box, stepSeconds);
        final double lowerY = box.getTop();
        alongToEnd(box, stepSeconds);
        box.release();
        hang(box, stepSeconds);
        final double edgeY = box.getTop();
        final boolean climbed = box.climb();
        for (int i = 0; i < MAX_STEPS && !box.isGrounded(); i++)
        {
            box.step(stepSeconds);
        }
        final double endX = box.getX();
        final double endBottom = box.getBottom();
        final boolean descended = box.descend();
        hang(box, stepSeconds);
        final double hangX = box.getX();
        final double hangTop = box.getTop();
        box.climb();
        final boolean cancelled = box.cancel();
        final Result result = new Result(upperY,
                                         upperEnd,
                                         lowerY,
                                         edgeY,
                                         climbed,
                                         endX,
                                         endBottom,
                                         descended,
                                         hangX,
                                         hangTop,
                                         cancelled,
                                         box.getLines(),
                                         RopeSlider.play(map, stepSeconds));
        map.close();
        scene.release();
        return result;
    }

    /**
     * Sets the tiles of the tileset and fills the map.
     *
     * @param map The map.
     */
    private static void build(TileMap map)
    {
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        for (int tx = (int) LEDGE_LEFT; tx < WIDTH; tx++)
        {
            for (int ty = 1; ty < (int) LEDGE_TOP; ty++)
            {
                map.set(tx, ty, ROCK);
            }
        }
        RopeLines.setSlopes(map);
    }

    /**
     * Plays steps until the box hangs.
     *
     * @param box The box.
     * @param stepSeconds The step, in seconds.
     */
    static void hang(RopeClimber box, double stepSeconds)
    {
        for (int i = 0; i < MAX_STEPS && !box.isHanging(); i++)
        {
            box.step(stepSeconds);
        }
    }

    /**
     * Moves the box right along its rope until it stops at its end.
     *
     * @param box The box, hanging.
     * @param stepSeconds The step, in seconds.
     */
    private static void alongToEnd(RopeClimber box, double stepSeconds)
    {
        box.move(SPEED);
        box.step(stepSeconds);
        for (int i = 0; i < MAX_STEPS && box.getSpeed() > 0.0; i++)
        {
            box.step(stepSeconds);
        }
    }

    /**
     * What the box did.
     *
     * @param upperY The top of the box hanging from the upper rope, in meters: its line, 9 m.
     * @param upperEnd Its hands stopped at the end of the upper rope, in meters: 6 m.
     * @param lowerY The top of the box hanging from the lower rope, in meters: its line, 7 m.
     * @param edgeY The top of the box hanging from the edge, in meters: the top of the ledge, 4 m.
     * @param climbed {@code true} if the climb started.
     * @param endX The center of the box standing on the ledge, in meters: its hands, the left side of the ledge, 11 m.
     * @param endBottom The bottom of the box standing on the ledge, in meters: the top of the ledge, 4 m.
     * @param descended {@code true} if the climb down from the ledge started.
     * @param hangX The center of the box hanging from the edge at the end, in meters: its hands at 11 m, beside the
     *            ledge, 10.625 m.
     * @param hangTop The top of the box hanging from the edge at the end, in meters: the top of the ledge, 4 m.
     * @param cancelled {@code true} if the last climb was stopped.
     * @param lines The events printed, one line each.
     * @param slide What the second box did on the sloping rope.
     * @since 11.0.0
     */
    public record Result(double upperY,
                         double upperEnd,
                         double lowerY,
                         double edgeY,
                         boolean climbed,
                         double endX,
                         double endBottom,
                         boolean descended,
                         double hangX,
                         double hangTop,
                         boolean cancelled,
                         List<String> lines,
                         Slide slide)
    {
        /**
         * Creates a result, the lines copied.
         *
         * @param upperY The top of the box hanging from the upper rope, in meters.
         * @param upperEnd Its hands stopped at the end of the upper rope, in meters.
         * @param lowerY The top of the box hanging from the lower rope, in meters.
         * @param edgeY The top of the box hanging from the edge, in meters.
         * @param climbed {@code true} if the climb started.
         * @param endX The center of the box standing on the ledge, in meters.
         * @param endBottom The bottom of the box standing on the ledge, in meters.
         * @param descended {@code true} if the climb down from the ledge started.
         * @param hangX The center of the box hanging from the edge at the end, in meters.
         * @param hangTop The top of the box hanging from the edge at the end, in meters.
         * @param cancelled {@code true} if the last climb was stopped.
         * @param lines The events printed.
         * @param slide What the second box did on the sloping rope.
         */
        public Result
        {
            lines = List.copyOf(lines);
        }
    }

    /**
     * What the box of the sloping rope did.
     *
     * @param startY The top of the box when it caught the rope, in meters: its line at its hands, 9.5 m.
     * @param gradient The gradient of the rope there: {@code -1}, down to the right.
     * @param endY The top of the box at the last step it hung, in meters: the bottom of the rope, 8 m.
     * @param endX Its hands when it let go, in meters: past the end by more than the margin.
     * @param lines The events printed, one line each.
     * @since 11.0.0
     */
    public record Slide(double startY, double gradient, double endY, double endX, List<String> lines)
    {
        /**
         * Creates a result, the lines copied.
         *
         * @param startY The top of the box when it caught the rope, in meters.
         * @param gradient The gradient of the rope there.
         * @param endY The top of the box at the last step it hung, in meters.
         * @param endX Its hands when it let go, in meters.
         * @param lines The events printed.
         */
        public Slide
        {
            lines = List.copyOf(lines);
        }
    }
}
