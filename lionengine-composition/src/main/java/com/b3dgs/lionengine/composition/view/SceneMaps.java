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
package com.b3dgs.lionengine.composition.view;

import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.traits.CollisionSystem;

/**
 * The tile maps of a {@link WorldScene}, which a change of level replaces: the maps in their order of drawing, how many
 * are drawn under the objects of the game, and the one handed to the collision system while the scene is in the stack
 * (ADR-0463, ADR-0481). It owns none of them. Runtime thread only; the update and the drawing allocate nothing.
 */
final class SceneMaps
{
    /**
     * Returns the place of the origin of a map in the pixels of the camera.
     *
     * @param origin The origin of the map, in meters.
     * @param tileSize The size of a tile, in meters.
     * @param tilePixels The size of a tile, in pixels.
     * @return The place, in whole pixels.
     */
    private static int toPixels(double origin, double tileSize, int tilePixels)
    {
        return (int) Math.round(origin / tileSize * tilePixels);
    }

    /** The collision system given the ground map, {@code null} if none. */
    private final CollisionSystem collision;
    /** The maps, from the bottom one. */
    private TileMap[] maps = new TileMap[0];
    /** The views that draw the maps of a level whose grid is not square, empty when the maps draw themselves. */
    private TileLayoutView[] views = new TileLayoutView[0];
    /** The number of maps drawn under the objects of the game. */
    private int under;
    /** The map that stops the objects, {@code null} if none. */
    private TileMap ground;
    /** The marks of the ground of a level, {@code null} without a level or a collision system. */
    private TileMarks marks;
    /** Whether the scene is in the stack. */
    private boolean entered;

    /**
     * Creates the maps of a scene, without any map.
     *
     * @param collision The collision system, {@code null} if none.
     */
    SceneMaps(CollisionSystem collision)
    {
        super();

        this.collision = collision;
    }

    /**
     * Takes one map, drawn under the objects of the game.
     *
     * @param map The map.
     */
    void setMap(TileMap map)
    {
        maps = new TileMap[]
        {
            map
        };
        views = new TileLayoutView[0];
        under = 1;
        ground = map;
    }

    /**
     * Takes the maps of a level in place of those it had, and hands its ground to the collision system when the scene
     * is in the stack. The ground of a level whose grid is not square stops no object: the shapes of its tiles are
     * those of squares, not of its cells.
     *
     * @param level The maps of the level.
     * @param name The name of the ground layer.
     * @throws IllegalArgumentException If no tile layer has that name; nothing is changed.
     */
    void setLevel(LevelMaps level, String name)
    {
        final TileMap map = level.getLayers().getMap(name);
        final boolean square = level.getViews().isEmpty();
        TileMarks groundMarks = null;
        if (collision != null && square)
        {
            groundMarks = level.getMarks(name);
        }
        final boolean shown = entered;
        if (shown)
        {
            exit();
        }
        maps = level.getLayers().getMaps().toArray(new TileMap[0]);
        views = level.getViews().toArray(new TileLayoutView[0]);
        under = level.getLayers().getNames().indexOf(name) + 1;
        ground = square ? map : null;
        marks = groundMarks;
        if (shown)
        {
            enter();
        }
    }

    /**
     * Hands the ground to the collision system, with the marks of the ground of a level.
     */
    void enter()
    {
        entered = true;
        if (collision != null)
        {
            collision.setTiles(ground);
            if (marks != null)
            {
                collision.setMarkQuery(marks);
            }
        }
    }

    /**
     * Removes the ground and its marks from the collision system, where it still has them.
     */
    void exit()
    {
        entered = false;
        if (collision != null)
        {
            if (collision.getTiles() == ground)
            {
                collision.setTiles(null);
            }
            if (marks != null && collision.getMarkQuery() == marks)
            {
                collision.setMarkQuery(null);
            }
        }
    }

    /**
     * Advances the animated tiles of every map.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        for (final TileMap map : maps)
        {
            map.update(stepSeconds);
        }
    }

    /**
     * Draws the maps under the objects of the game, the ground included.
     *
     * @param buffer The command buffer.
     * @param frame The frame of the view.
     */
    void renderUnder(CommandBuffer buffer, ViewFrame frame)
    {
        render(buffer, frame, 0, under);
    }

    /**
     * Draws the maps over the objects of the game.
     *
     * @param buffer The command buffer.
     * @param frame The frame of the view.
     */
    void renderOver(CommandBuffer buffer, ViewFrame frame)
    {
        render(buffer, frame, under, maps.length);
    }

    /**
     * Draws some maps, each where it is placed.
     *
     * @param buffer The command buffer.
     * @param frame The frame of the view.
     * @param first The index of the first map.
     * @param end The index after the last map.
     */
    private void render(CommandBuffer buffer, ViewFrame frame, int first, int end)
    {
        for (int i = first; i < end; i++)
        {
            if (views.length > 0)
            {
                render(buffer, frame, views[i]);
            }
            else
            {
                render(buffer, frame, maps[i]);
            }
        }
    }

    /**
     * Draws a map of square cells where it is placed.
     *
     * @param buffer The command buffer.
     * @param frame The frame of the view.
     * @param map The map.
     */
    private static void render(CommandBuffer buffer, ViewFrame frame, TileMap map)
    {
        final double tileSize = map.getTileSize();
        map.render(buffer,
                   frame.getPixelX() - toPixels(map.getOriginX(), tileSize, map.getTileWidth()),
                   frame.getPixelY() - toPixels(map.getOriginY(), tileSize, map.getTileHeight()),
                   frame.getWidth(),
                   frame.getHeight(),
                   frame.getCameraView().getMarginX(),
                   frame.getCameraView().getMarginY());
    }

    /**
     * Draws a map whose cells are not square where it is placed: a cell is one tile size wide on the image, both axes
     * at the same scale.
     *
     * @param buffer The command buffer.
     * @param frame The frame of the view.
     * @param view The view of the map.
     */
    private static void render(CommandBuffer buffer, ViewFrame frame, TileLayoutView view)
    {
        final TileMap map = view.getMap();
        final double tileSize = map.getTileSize();
        final int cell = view.getLayout().getCellWidth();
        view.render(buffer,
                    frame.getPixelX() - toPixels(map.getOriginX(), tileSize, cell),
                    frame.getPixelY() - toPixels(map.getOriginY(), tileSize, cell),
                    frame.getWidth(),
                    frame.getHeight(),
                    frame.getCameraView().getMarginX(),
                    frame.getCameraView().getMarginY());
    }
}
