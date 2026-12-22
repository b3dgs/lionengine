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
package com.b3dgs.lionengine.examples.editing;

import java.util.List;

import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.LevelGame;
import com.b3dgs.lionengine.edit.live.LevelReloader;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.tilemap.TileMarks;

/**
 * The game of {@link LevelEditExample}: the level loaded, its tile map and its objects, a player that is not part of
 * the level, the reloader of the level; the game sets the cells, builds the objects and lists them for the editor
 * ({@link LevelGame}).
 */
final class LevelEditGame implements UpdateCallback, RenderCallback, LevelGame, AutoCloseable
{
    /** Size of the box of a crate listed for the editor, in meters. */
    private static final double BOX = 1.0;
    /** Horizontal position of the player, in meters. */
    private static final double PLAYER_X = 0.5;
    /** Vertical position of the player, in meters. */
    private static final double PLAYER_Y = 2.5;

    /** The clock of the loop. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The world. */
    private final LevelEditWorld world;
    /** The edit format of the level files. */
    private final EditFormat format;
    /** The sheets of the tileset. */
    private final SheetGroup sheets;
    /** The tile maps of the level. */
    private final LevelMaps maps;
    /** The entries listed for the editor. */
    private final LiveObjects objects = new LiveObjects();
    /** The reloader of the level. */
    private final LevelReloader reloader;
    /** The player, not part of the level. */
    private final long player;
    /** The IDs of the objects of the level, in its order. */
    private long[] ids;
    /** The editor, set before the first step. */
    private LiveEditor editor;
    /** Steps run. */
    private int steps;
    /** First step at which the first crate was moved. */
    private int movedAt;

    /**
     * Creates the game: loads the level, creates its map and its objects, the player and the reloader.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    LevelEditGame(Resources resources, TextureStore textures)
    {
        world = new LevelEditWorld(resources);
        format = world.createFormat();
        final Level level = LevelReader.load(resources, LevelEditExample.LEVEL, null, world.getCheck());
        sheets = new SheetGroup(new ImageCache(resources, textures));
        maps = LevelMaps.create(level, sheets, resources);
        ids = world.build(level);
        player = world.create(PLAYER_X, PLAYER_Y);
        objects.setLevel(LevelEditExample.LEVEL,
                         List.of(new LevelObject(LevelEditExample.CRATE, null, null, 0.0, 0.0, null)));
        list();
        reloader = new LevelReloader(LevelEditExample.LEVEL, level, ids, null, world.getWorld(), this);
    }

    /**
     * Returns the clock of the loop.
     *
     * @return The clock.
     */
    SimulatedClock getClock()
    {
        return clock;
    }

    /**
     * Returns the edit format of the level files.
     *
     * @return The edit format.
     */
    EditFormat getFormat()
    {
        return format;
    }

    /**
     * Returns the reloader of the level.
     *
     * @return The reloader.
     */
    LevelReloader getReloader()
    {
        return reloader;
    }

    /**
     * Sets the editor.
     *
     * @param editor The editor.
     */
    void setEditor(LiveEditor editor)
    {
        this.editor = editor;
    }

    /**
     * Returns the steps run.
     *
     * @return The steps.
     */
    int getSteps()
    {
        return steps;
    }

    /**
     * Returns the first step at which the first crate was at its new position.
     *
     * @return The step, {@code 0} if none.
     */
    int getMovedAt()
    {
        return movedAt;
    }

    /**
     * Returns the IDs of the objects of the level.
     *
     * @return The IDs, in the order of the level.
     */
    long[] getObjects()
    {
        return ids.clone();
    }

    /**
     * Returns the horizontal position of the first crate of the level.
     *
     * @return The position, in meters.
     */
    double getCrateX()
    {
        return world.getX(ids[0]);
    }

    /**
     * Tells whether the player kept its ID and its position.
     *
     * @return {@code true} if it is alive where it was created.
     */
    boolean isPlayerKept()
    {
        return world.getWorld().isAlive(player)
               && Double.compare(world.getX(player), PLAYER_X) == 0
               && Double.compare(world.getY(player), PLAYER_Y) == 0;
    }

    /**
     * Returns the tile of a cell of the ground.
     *
     * @param tx The horizontal coordinate.
     * @param ty The vertical coordinate, from the bottom.
     * @return The tile, {@code -1} if empty.
     */
    int getTile(int tx, int ty)
    {
        return maps.getMap(LevelEditExample.GROUND).get(tx, ty);
    }

    /**
     * Lists the objects of the level for the editor: the key of the level, the index in its order as id.
     */
    private void list()
    {
        objects.clear();
        for (int i = 0; i < ids.length; i++)
        {
            objects.addObject(LevelEditExample.LEVEL, i, world.getX(ids[i]), world.getY(ids[i]), BOX, BOX);
        }
    }

    @Override
    public void setCell(String layer, int tx, int ty, int tile, int orientation)
    {
        maps.getMap(layer).set(tx, ty, tile, orientation);
    }

    @Override
    public void setMarks(String layer, int tx, int ty, int marks)
    {
        final TileMarks cells = maps.getMarks(layer);
        if (cells != null)
        {
            cells.set(tx, ty, marks);
        }
    }

    @Override
    public long[] build(Level level)
    {
        return world.build(level);
    }

    @Override
    public void setLevel(Level level, long[] built)
    {
        ids = built.clone();
        list();
    }

    @Override
    public void update(double seconds)
    {
        steps++;
        if (editor.stepsWorld())
        {
            world.getWorld().update(seconds);
        }
        if (movedAt == 0 && Double.compare(getCrateX(), LevelEditExample.MOVED_X) == 0)
        {
            movedAt = steps;
        }
    }

    @Override
    public void render(double alpha, double elapsedSeconds)
    {
        // Headless: nothing drawn.
    }

    @Override
    public void close()
    {
        maps.close();
        sheets.release();
    }
}
