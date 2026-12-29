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
package com.b3dgs.lionengine.examples.material;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Minimap of a cave drawn once into a texture, then shown at each frame as one entry with the dot of the player over it
 * (REQ-DOC-001, REQ-SPRITE-022, ADR-0583).
 *
 * <p>
 * The texture is drawn again in two cases: a wall was dug, or {@link RenderBackend#isDrawn(int)} answers {@code false},
 * at the first frame and after the loss of the graphics context, on Android for example, since the engine keeps no copy
 * of what was drawn. Both are checked before the frame is built, which costs nothing while the map does not change.
 * </p>
 *
 * @since 11.0.0
 */
public final class MinimapExample
{
    /** Columns of the cave, each a pixel of the minimap. */
    public static final int COLUMNS = 32;
    /** Rows of the cave, each a pixel of the minimap. */
    public static final int ROWS = 20;

    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Color of the walls. */
    private static final int WALL = 0xFF806040;
    /** Color of the ground, which shows a part of the game under the map. */
    private static final int GROUND = 0x80102030;
    /** Color of the player. */
    private static final int PLAYER = 0xFFFFFF40;
    /** Distance between two pillars. */
    private static final int PILLARS = 4;

    /** Render backend. */
    private final RenderBackend backend;
    /** Texture store of the backend. */
    private final TextureStore textures;
    /** White texel, owned by the example. */
    private final int dot;
    /** Texture of the minimap, owned by the example. */
    private final int map;
    /** Commands drawn into the minimap, of its size. */
    private final CommandBuffer drawing = new CommandBuffer(COLUMNS, ROWS, COLUMNS * ROWS + 1);
    /** Walls by row. */
    private final boolean[][] walls = new boolean[ROWS][COLUMNS];
    /** Whether the walls changed since the minimap was drawn. */
    private boolean changed;

    /**
     * Creates the cave and the texture of its minimap.
     *
     * @param backend The render backend.
     */
    public MinimapExample(RenderBackend backend)
    {
        super();
        this.backend = backend;
        textures = backend.getTextureStore();
        dot = textures.create(1, 1, new int[]
        {
            WHITE
        });
        map = textures.createTarget(COLUMNS, ROWS);
        for (int row = 0; row < ROWS; row++)
        {
            for (int column = 0; column < COLUMNS; column++)
            {
                final boolean side = row == 0 || column == 0 || row == ROWS - 1 || column == COLUMNS - 1;
                walls[row][column] = side || row % PILLARS == 0 && column % PILLARS == 0;
            }
        }
    }

    /**
     * Digs a wall.
     *
     * @param column The column of the wall.
     * @param row The row of the wall.
     */
    public void dig(int column, int row)
    {
        changed |= walls[row][column];
        walls[row][column] = false;
    }

    /**
     * Shows the minimap and the player.
     *
     * @param commands The command buffer of the frame.
     * @param x The horizontal position of the minimap in pixels.
     * @param y The vertical position of the minimap in pixels.
     * @param column The column of the player.
     * @param row The row of the player.
     */
    public void render(CommandBuffer commands, float x, float y, int column, int row)
    {
        if (changed || !backend.isDrawn(map))
        {
            draw();
            changed = false;
        }
        commands.add(map, 0, 0, COLUMNS, ROWS).position(x, y);
        commands.add(dot, 0, 0, 1, 1).position((float) ((double) x + column), (float) ((double) y + row)).tint(PLAYER);
    }

    /**
     * Draws the cave into the texture.
     */
    private void draw()
    {
        drawing.clear();
        drawing.add(dot, 0, 0, 1, 1).scale(COLUMNS, ROWS).tint(GROUND);
        for (int row = 0; row < ROWS; row++)
        {
            for (int column = 0; column < COLUMNS; column++)
            {
                if (walls[row][column])
                {
                    drawing.add(dot, 0, 0, 1, 1).position((float) column, (float) row).tint(WALL);
                }
            }
        }
        backend.draw(map, drawing);
    }

    /**
     * Returns the texture of the minimap.
     *
     * @return The handle.
     */
    public int getMap()
    {
        return map;
    }

    /**
     * Releases the textures.
     */
    public void close()
    {
        textures.release(map);
        textures.release(dot);
    }
}
