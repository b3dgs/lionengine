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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;

import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.TileArea;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.tilemap.TileAdjacency;

/**
 * The grid of the cells of a level drawn by its overlay ({@link LevelOverlay}, level-format.md, "Level tab"): lines
 * between square cells, the outlines of the cells of another shape, and the pairs of cells the brush has never seen.
 * Thread: the Swing event thread.
 */
final class GridOverlay
{
    /** The width of the edge of a pair never seen, in AWT units. */
    static final int UNSEEN_WIDTH = 3;
    /** The smallest side of a cell for which the grid is drawn, in AWT units. */
    private static final int MIN_GRID_CELL = 4;

    /** The view of the level. */
    private final LevelPreview preview;
    /** The outlines of the cells. */
    private final CellShapes shapes;

    /**
     * Creates the drawing of the grid.
     *
     * @param preview The view of the level.
     * @param shapes The outlines of its cells.
     */
    GridOverlay(LevelPreview preview, CellShapes shapes)
    {
        super();

        this.preview = preview;
        this.shapes = shapes;
    }

    /**
     * Paints the lines between the cells of the level, when a cell is large enough.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     * @param bounds The bounds of the level in the component.
     */
    void paint(Graphics2D g, ViewPanel view, Level level, Rectangle bounds)
    {
        final Shape cell = shapes.getCell(view, 0, 0);
        if (cell != null && isLarge(cell.getBounds()))
        {
            g.setColor(LevelOverlay.LINES);
            if (shapes.isSquare())
            {
                paintLines(g, view, level, bounds);
            }
            else
            {
                CellShapes.draw(g, shapes.getArea(view, new TileArea(0, 0, level.width(), level.height())));
            }
        }
    }

    /**
     * Tells whether a cell is large enough for the lines around it.
     *
     * @param cell The bounds of the cell.
     * @return {@code true} to paint the lines.
     */
    private static boolean isLarge(Rectangle cell)
    {
        return cell.width >= MIN_GRID_CELL && cell.height >= MIN_GRID_CELL;
    }

    /**
     * Paints the lines between square cells.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     * @param bounds The bounds of the level in the component.
     */
    private void paintLines(Graphics2D g, ViewPanel view, Level level, Rectangle bounds)
    {
        final Rectangle clip = bounds.intersection(new Rectangle(0, 0, view.getWidth(), view.getHeight()));
        final double size = level.tileSize();
        for (int tx = 1; tx < level.width(); tx++)
        {
            final int x = view.toComponentX(preview.toFrameX(tx * size));
            if (x >= clip.x && x < clip.x + clip.width)
            {
                g.drawLine(x, clip.y, x, clip.y + clip.height - 1);
            }
        }
        for (int ty = 1; ty < level.height(); ty++)
        {
            final int y = view.toComponentY(preview.toFrameY(ty * size));
            if (y >= clip.y && y < clip.y + clip.height)
            {
                g.drawLine(clip.x, y, clip.x + clip.width - 1, y);
            }
        }
    }

    /**
     * Paints in red the edge between the two cells of each pair never seen (ADR-0447), {@value #UNSEEN_WIDTH} units
     * wide; a line between their centers when the cells are not square.
     *
     * @param g The graphics.
     * @param view The view.
     * @param pairs The pairs never seen.
     */
    void paintUnseen(Graphics2D g, ViewPanel view, List<LevelBrush.UnseenPair> pairs)
    {
        g.setColor(LevelOverlay.REPORTED);
        for (int i = 0; i < pairs.size(); i++)
        {
            final LevelBrush.UnseenPair pair = pairs.get(i);
            final Rectangle cell = shapes.getCell(view, pair.tx(), pair.ty()).getBounds();
            final boolean across = pair.direction() == TileAdjacency.HORIZONTAL;
            if (!shapes.isSquare())
            {
                final int tx = across ? pair.tx() + 1 : pair.tx();
                final int ty = across ? pair.ty() : pair.ty() + 1;
                final Rectangle next = shapes.getCell(view, tx, ty).getBounds();
                g.drawLine((int) cell.getCenterX(),
                           (int) cell.getCenterY(),
                           (int) next.getCenterX(),
                           (int) next.getCenterY());
            }
            else if (across)
            {
                g.fillRect(cell.x + cell.width - UNSEEN_WIDTH / 2, cell.y, UNSEEN_WIDTH, cell.height);
            }
            else
            {
                g.fillRect(cell.x, cell.y - UNSEEN_WIDTH / 2, cell.width, UNSEEN_WIDTH);
            }
        }
    }
}
