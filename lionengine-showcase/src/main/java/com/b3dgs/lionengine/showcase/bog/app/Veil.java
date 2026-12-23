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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.bog.Fog;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Sight;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The two tile layers of the fog of the player's side (real-time-strategy.md, "Fog"; ADR-0286), the view's: the
 * {@code shroud} (black, its tiles opaque) over the cells the side has not explored, and the {@code veil} (black at
 * half opacity) over the explored cells it does not see now, both of 64 by 64 cells with the 47 shapes of their sheets
 * and the rules of {@code levels/fog.autotile}.
 *
 * <p>
 * When a match opens, the shroud is filled over every cell not explored yet and auto-tiled, the veil emptied. At each
 * update of the sight of the side, each newly explored cell is destroyed in the shroud ({@link TileMap#destroy(int,
 * int)}, its neighbours taking their soft edges), and with {@link Fog#FULL} the veil is written, the visible cells
 * cleared and the others filled, then the area that changed auto-tiled ({@link TileMap#autoTile(int, int, int, int)},
 * REQ-MAP-016). With {@link Fog#EXPLORED} the veil stays empty; with {@link Fog#OFF} neither is drawn. The layers are
 * created with the assets, on the thread that owns the cache, and reused by every match.
 * </p>
 */
final class Veil
{
    /** The sheet of the shroud. */
    static final ResourceKey SHROUD_SHEET = new ResourceKey("levels/shroud.png");
    /** The sheet of the veil. */
    static final ResourceKey VEIL_SHEET = new ResourceKey("levels/veil.png");
    /** The rules of both layers. */
    static final ResourceKey RULES = new ResourceKey("levels/fog.autotile");
    /** Side of a tile, in pixels. */
    private static final int TILE = 16;
    /** Tiles a row of a sheet. */
    private static final int COLUMNS = 16;
    /** Rows of a sheet. */
    private static final int ROWS = 3;
    /** The tiles of a sheet, the tile count its rules are read with. */
    static final int TILES = COLUMNS * ROWS;
    /** The tile of a cell whose eight neighbours are filled: the last of the 47 shapes. */
    static final int FULL = Level.SHAPES - 1;

    /**
     * Creates the layers of the fog, empty, with their sheets and rules.
     *
     * @param resources The resources of the game.
     * @param group The sheet group the two sheets join.
     * @return The layers.
     */
    static Veil create(Resources resources, SheetGroup group)
    {
        final SheetGrid grid = new SheetGrid(TILE, TILE, COLUMNS, ROWS, 0, 0);
        group.add(SHROUD_SHEET, SHROUD_SHEET, grid);
        group.add(VEIL_SHEET, VEIL_SHEET, grid);
        final TileMap shroudLayer = new TileMap(group, SHROUD_SHEET, Level.SIZE, Level.SIZE);
        final TileMap veilLayer = new TileMap(group, VEIL_SHEET, Level.SIZE, Level.SIZE);
        final int tiles = shroudLayer.getTileset().getTileCount();
        final AutoTileRules rules = new AutoTileRulesLoader(resources).load(RULES, tiles);
        shroudLayer.getTileset().setAutoTileRules(rules);
        veilLayer.getTileset().setAutoTileRules(rules);
        return new Veil(shroudLayer, veilLayer);
    }

    /** The layer over the cells not explored. */
    private final TileMap shroudLayer;
    /** The layer over the explored cells not seen now. */
    private final TileMap veilLayer;
    /** The cells explored at the last update. */
    private final boolean[] explored = new boolean[Level.SIZE * Level.SIZE];
    /** The side whose fog is drawn. */
    private int side;
    /** The revision of the sight at the last update. */
    private int revision;
    /** The option of the fog of the match. */
    private Fog fog = Fog.OFF;

    /**
     * Creates the fog over its layers.
     *
     * @param shroudLayer The layer over the cells not explored.
     * @param veilLayer The layer over the explored cells not seen now.
     */
    private Veil(TileMap shroudLayer, TileMap veilLayer)
    {
        this.shroudLayer = shroudLayer;
        this.veilLayer = veilLayer;
    }

    /**
     * Opens the fog of a match for a side: the shroud over every cell not explored, the veil written.
     *
     * @param match The match, its sight computed.
     * @param number The side whose fog is drawn.
     */
    void open(Match match, int number)
    {
        side = number;
        fog = match.getSight().getFog();
        final Sight sight = match.getSight();
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                final boolean known = fog == Fog.OFF || sight.isExplored(side, x, y);
                explored[y * Level.SIZE + x] = known;
                write(shroudLayer, x, y, !known);
                write(veilLayer, x, y, false);
            }
        }
        shroudLayer.autoTile();
        revision = sight.getRevision(side);
        writeVeil(sight);
    }

    /**
     * Writes a cell of a layer: filled with the full tile, or emptied.
     *
     * @param map The layer.
     * @param x The column.
     * @param y The row.
     * @param filled Whether the cell is filled.
     * @return {@code true} if the cell changed.
     */
    private static boolean write(TileMap map, int x, int y, boolean filled)
    {
        final boolean changed = filled == map.isEmpty(x, y);
        if (changed && filled)
        {
            map.set(x, y, FULL);
        }
        else if (changed)
        {
            map.clear(x, y);
        }
        return changed;
    }

    /**
     * Follows the sight of the side: the newly explored cells destroyed in the shroud, the veil written again.
     *
     * @param match The match.
     */
    void update(Match match)
    {
        final Sight sight = match.getSight();
        if (fog != Fog.OFF && sight.getRevision(side) != revision)
        {
            revision = sight.getRevision(side);
            for (int y = 0; y < Level.SIZE; y++)
            {
                for (int x = 0; x < Level.SIZE; x++)
                {
                    discover(sight, x, y);
                }
            }
            writeVeil(sight);
        }
    }

    /**
     * Destroys a cell newly explored in the shroud.
     *
     * @param sight The sight.
     * @param x The column.
     * @param y The row.
     */
    private void discover(Sight sight, int x, int y)
    {
        final int cell = y * Level.SIZE + x;
        if (!explored[cell] && sight.isExplored(side, x, y))
        {
            explored[cell] = true;
            shroudLayer.destroy(x, y);
        }
    }

    /**
     * Writes the veil with {@link Fog#FULL}: the explored cells not seen now filled, the others emptied, the area
     * that changed auto-tiled with its border.
     *
     * @param sight The sight.
     */
    private void writeVeil(Sight sight)
    {
        if (fog != Fog.FULL)
        {
            return;
        }
        int left = Level.SIZE;
        int bottom = Level.SIZE;
        int right = -1;
        int top = -1;
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                final boolean veiled = explored[y * Level.SIZE + x] && !sight.isVisible(side, x, y);
                if (write(veilLayer, x, y, veiled))
                {
                    left = Math.min(left, x);
                    bottom = Math.min(bottom, y);
                    right = Math.max(right, x);
                    top = Math.max(top, y);
                }
            }
        }
        if (right >= 0)
        {
            veilLayer.autoTile(left - 1, bottom - 1, right - left + 1 + 2, top - bottom + 1 + 2);
        }
    }

    /**
     * Returns the layer over the cells not explored.
     *
     * @return The shroud.
     */
    TileMap getShroud()
    {
        return shroudLayer;
    }

    /**
     * Returns the layer over the explored cells not seen now.
     *
     * @return The veil.
     */
    TileMap getVeil()
    {
        return veilLayer;
    }

    /**
     * Tells whether the fog is drawn: not with {@link Fog#OFF}.
     *
     * @return {@code true} if drawn.
     */
    boolean isDrawn()
    {
        return fog != Fog.OFF;
    }

    /**
     * Closes the layers.
     */
    void close()
    {
        shroudLayer.close();
        veilLayer.close();
    }
}
