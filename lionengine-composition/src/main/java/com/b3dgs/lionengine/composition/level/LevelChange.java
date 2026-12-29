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
package com.b3dgs.lionengine.composition.level;

import java.util.ArrayDeque;
import java.util.Deque;

import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelPreload;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.traits.CollisionSystem;

/**
 * The change from the level played to the level preloaded, in one step (REQ-SCENE-009, ADR-0443): the objects of the
 * new level enter the world, the objects of the old one leave it, the new maps are placed, the collision uses them, and
 * the old maps are closed over the steps that follow.
 *
 * <p>
 * <b>The change.</b> {@link #change(LevelPreload, long[], LevelMaps, LevelOffset)} is called on the runtime thread,
 * between two steps of the world, with a {@link AsyncState#READY} preload. In that order: the maps of the preload are
 * placed at the offset ({@link TileMap#setPlacement(double, double, double)}, the origin of the level at the offset,
 * its tile size kept); the objects of the new level are built at the offset by the {@link LevelObjects} of the game,
 * which flushes the world; the collision gets the ground map of the new level, with all its tiles ({@link
 * CollisionSystem#setTiles(com.b3dgs.lionengine.physics.TileShapes)}), and its marks, those of the layer or the marks
 * of its tiles, or neither when the grid of the new level is not square (REQ-MAP-028); the objects of the old level
 * still in the world are removed, and the world is flushed again. A refusal of the builder (a value, a file) is raised
 * before the world or the collision is touched: the old level stays whole, and the new maps are back at the origin. The
 * new objects exist before the old ones leave, for the length of the call only; no step of the world runs between.
 * </p>
 *
 * <p>
 * <b>The release.</b> The old maps are not closed by the change: they are queued, and {@link #update()}, called once
 * per step of the game, closes one per call, each releasing its handle on the sheet group
 * ({@link TileMap#close()}). The game stops drawing the old maps at the change. The sheets of the tilesets stay in the
 * group of the game, shared with the levels that use the same tileset files, and are released with it.
 * </p>
 *
 * <p>
 * <b>Seamless.</b> {@link #seamless(LevelExit, Level, LevelOffset)} gives the offset that puts the entry of the new
 * level on the exit of the old one; the {@link LevelProgress} of the new level takes the same offset. The game moves
 * its camera and its character by the same offset in the same step; the engine checks nothing of the ground.
 * </p>
 *
 * <p>
 * Thread: the runtime thread, outside an update and a flush of the world. Not thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelChange
{
    /** Error: the preload is not ready. */
    private static final String ERROR_NOT_READY = "Level preload not ready: ";
    /** Name of the argument in the message of a check. */
    private static final String OFFSET_NAME = "Offset";

    /**
     * Returns the offset that puts the entry of a level on the exit of the level played: the position of the area of
     * the exit, its bottom-left corner, less the position of the entry, plus the offset the level played has.
     *
     * @param exit The exit entered, of the level played.
     * @param next The level to change to (never {@code null}), which has the entry the exit names.
     * @param current The offset of the level played in the world (never {@code null}).
     * @return The offset of the new level, in meters.
     * @throws IllegalArgumentException If an argument is {@code null}, or the level has no entry of the name of the
     *             exit.
     * @since 11.0.0
     */
    public static LevelOffset seamless(LevelExit exit, Level next, LevelOffset current)
    {
        Checks.notNull(exit, "Exit");
        Checks.notNull(next, "Level");
        Checks.notNull(current, OFFSET_NAME);
        final LevelEntry entry = findEntry(next, exit.entry());
        return new LevelOffset(exit.area().x() + current.x() - entry.x(), exit.area().y() + current.y() - entry.y());
    }

    /**
     * Returns the offset that puts the entry of a level on the exit of the level played, when the level played is at
     * the origin of the world.
     *
     * @param exit The exit entered.
     * @param next The level to change to, which has the entry the exit names.
     * @return The offset of the new level, in meters.
     * @throws IllegalArgumentException If an argument is {@code null}, or the level has no entry of the name of the
     *             exit.
     * @since 11.0.0
     */
    public static LevelOffset seamless(LevelExit exit, Level next)
    {
        return seamless(exit, next, LevelOffset.ZERO);
    }

    /**
     * Finds an entry of a level.
     *
     * @param level The level.
     * @param name The name of the entry.
     * @return The entry.
     * @throws IllegalArgumentException If the level has no entry of that name.
     */
    private static LevelEntry findEntry(Level level, String name)
    {
        final LevelEntry entry = level.findEntry(name);
        if (entry == null)
        {
            throw new IllegalArgumentException("No entry in the level: " + name);
        }
        return entry;
    }

    /** The world of the objects. */
    private final World world;
    /** The builder of the objects of a level. */
    private final LevelObjects objects;
    /** The collision system of the world. */
    private final CollisionSystem collision;
    /** The name of the tile layer the objects walk on. */
    private final String ground;
    /** The old maps still to close, in order. */
    private final Deque<TileMap> releasing = new ArrayDeque<>();

    /**
     * Creates the change of level of a game.
     *
     * @param world The world of the objects of its levels (never {@code null}).
     * @param objects The builder of the objects of its levels, over {@code world} (never {@code null}).
     * @param collision The collision system of the world (never {@code null}).
     * @param ground The name of the tile layer that stops the objects, in every level that is changed to (never
     *            {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public LevelChange(World world, LevelObjects objects, CollisionSystem collision, String ground)
    {
        super();

        Checks.notNull(world, "World");
        Checks.notNull(objects, "Objects");
        Checks.notNull(collision, "Collision");
        Checks.notNull(ground, "Ground layer");
        this.world = world;
        this.objects = objects;
        this.collision = collision;
        this.ground = ground;
    }

    /**
     * Changes to the level preloaded, at the origin of the world.
     *
     * @param next The preload of the new level, {@link AsyncState#READY} (never {@code null}).
     * @param oldIds The IDs the builder returned for the old level, {@code null} or empty for none; an object no
     *            longer alive is skipped.
     * @param old The maps of the old level, {@code null} for none: they are closed over the next steps.
     * @return The IDs of the objects of the new level, alive, in the order of the level. A new array.
     * @throws IllegalArgumentException If {@code next} is {@code null}, or the new level has no tile layer named as
     *             the ground.
     * @throws IllegalStateException If the preload is not ready, or as {@link LevelObjects#build(Level, double,
     *             double)}.
     * @since 11.0.0
     */
    public long[] change(LevelPreload next, long[] oldIds, LevelMaps old)
    {
        return change(next, oldIds, old, LevelOffset.ZERO);
    }

    /**
     * Changes to the level preloaded, in one step.
     *
     * @param next The preload of the new level, {@link AsyncState#READY} (never {@code null}).
     * @param oldIds The IDs the builder returned for the old level, {@code null} or empty for none; an object no
     *            longer alive is skipped.
     * @param old The maps of the old level, {@code null} for none: they are closed over the next steps.
     * @param offset Where the new level is placed (never {@code null}).
     * @return The IDs of the objects of the new level, alive, in the order of the level. A new array.
     * @throws IllegalArgumentException If {@code next} or {@code offset} is {@code null}, or the new level has no tile
     *             layer named as the ground.
     * @throws IllegalStateException If the preload is not ready, or as {@link LevelObjects#build(Level, double,
     *             double)}.
     * @throws com.b3dgs.lionengine.DefinitionException As {@link LevelObjects#build(Level, double, double)}: nothing
     *             is changed.
     * @since 11.0.0
     */
    public long[] change(LevelPreload next, long[] oldIds, LevelMaps old, LevelOffset offset)
    {
        Checks.notNull(next, "Preload");
        Checks.notNull(offset, OFFSET_NAME);
        if (next.getState() != AsyncState.READY)
        {
            throw new IllegalStateException(ERROR_NOT_READY + next.getState());
        }
        final Level level = next.getLevel();
        final LevelMaps maps = next.getMaps();
        final TileMap map = maps.getLayers().getMap(ground);
        final long[] ids = build(level, maps, offset);
        useMap(map, maps);
        removeAll(oldIds);
        if (old != null)
        {
            releasing.addAll(old.getLayers().getMaps());
        }
        return ids;
    }

    /**
     * Closes one old map, the next of the queue: called once per step of the game.
     *
     * @return {@code true} if a map was closed.
     * @since 11.0.0
     */
    public boolean update()
    {
        final TileMap map = releasing.pollFirst();
        if (map != null)
        {
            map.close();
        }
        return map != null;
    }

    /**
     * Returns the number of old maps still to close.
     *
     * @return The number of maps in the queue.
     * @since 11.0.0
     */
    public int getReleasing()
    {
        return releasing.size();
    }

    /**
     * Places the maps of the new level at the offset, then builds its objects, so that an object finds its map in place
     * when it is created.
     *
     * @param level The new level.
     * @param maps The maps of the new level.
     * @param offset Where the new level is placed.
     * @return The IDs of the objects, in the order of the level.
     */
    private long[] build(Level level, LevelMaps maps, LevelOffset offset)
    {
        place(maps, offset, level.tileSize());
        long[] ids = null;
        try
        {
            ids = objects.build(level, offset.x(), offset.y());
        }
        finally
        {
            if (ids == null)
            {
                place(maps, LevelOffset.ZERO, level.tileSize());
            }
        }
        return ids;
    }

    /**
     * Places the maps of a level.
     *
     * @param maps The maps.
     * @param offset Where the origin of the level is.
     * @param tileSize The size of a tile, in meters.
     */
    private static void place(LevelMaps maps, LevelOffset offset, double tileSize)
    {
        for (final TileMap map : maps.getLayers().getMaps())
        {
            map.setPlacement(offset.x(), offset.y(), tileSize);
        }
    }

    /**
     * Gives the ground map of the new level to the collision, with its marks; none when the grid of the level is not
     * square, since the shapes of tiles are those of squares.
     *
     * @param map The ground map.
     * @param maps The maps of the level.
     */
    private void useMap(TileMap map, LevelMaps maps)
    {
        final TileMarks marks = maps.getMarks(ground);
        final boolean square = maps.getViews().isEmpty();
        collision.setTiles(square ? map : null);
        collision.setMarkQuery(square ? marks : null);
    }

    /**
     * Removes the objects of the old level that are still in the world, then flushes it.
     *
     * @param oldIds The IDs of the old objects, {@code null} for none.
     */
    private void removeAll(long[] oldIds)
    {
        if (oldIds != null)
        {
            for (final long id : oldIds)
            {
                if (world.isAlive(id))
                {
                    world.remove(id);
                }
            }
        }
        world.flush();
    }
}
