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

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.IntConsumer;

import javax.swing.JComponent;
import javax.swing.JScrollPane;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The tiles of a tileset in the palette of the level tab (level-format.md, "Level tab", ADR-0389): the image of its
 * sheet enlarged by a whole factor, each tile outlined with its index as the overlay of a sheet draws its cells
 * ({@link SheetOverlay}), the selected tile filled and outlined in the color of the marks. Thread: the Swing event
 * thread.
 */
@SuppressWarnings("serial")
final class TileCells extends JComponent
{
    /** The name of the component. */
    static final String NAME = "tiles";
    /** The size a cell is enlarged to, at least, by a whole factor, in AWT units. */
    private static final int CELL_SIZE = 32;
    /** What the second line of the frame of the selected tile is smaller by, in AWT units. */
    private static final int FRAME = 3;
    /** The values of the bounds of a tile: left, top, width and height. */
    private static final int FIELDS = 4;
    /** The offset of the width in the bounds of a tile. */
    private static final int OFFSET_WIDTH = 2;
    /** The offset of the height in the bounds of a tile. */
    private static final int OFFSET_HEIGHT = 3;

    /** The image of the sheet, {@code null} without tileset. */
    private transient BufferedImage image;
    /** The bounds of each tile in the image: left, top, width and height. */
    private int[] cells = new int[0];
    /** The enlargement of the image. */
    private int scale = 1;
    /** The selected tile, {@link TileMap#EMPTY} if none. */
    private int selected = TileMap.EMPTY;

    /**
     * Creates the component, without tileset.
     */
    TileCells()
    {
        super();

        setName(NAME);
        setFocusable(true);
        setToolTipText(NAME);
    }

    /**
     * Binds the presses on the tiles.
     *
     * @param pressed Receives the tile pressed (never {@code null}).
     */
    void bind(IntConsumer pressed)
    {
        addMouseListener(new MouseAdapter()
        {
            @Override
            public void mousePressed(MouseEvent event)
            {
                requestFocusInWindow();
                final int tile = getTileAt(event.getX(), event.getY());
                if (tile != TileMap.EMPTY)
                {
                    pressed.accept(tile);
                }
            }
        });
        Widgets.onKey(this, KeyEvent.VK_LEFT, () -> move(-1, 0, pressed));
        Widgets.onKey(this, KeyEvent.VK_RIGHT, () -> move(1, 0, pressed));
        Widgets.onKey(this, KeyEvent.VK_UP, () -> move(0, -1, pressed));
        Widgets.onKey(this, KeyEvent.VK_DOWN, () -> move(0, 1, pressed));
    }

    /**
     * Presses the tile beside the selected one, nothing without selection or outside the tiles.
     *
     * @param x The step to the right, in tiles.
     * @param y The step down, in tiles.
     * @param pressed Receives the tile.
     */
    private void move(int x, int y, IntConsumer pressed)
    {
        if (selected != TileMap.EMPTY)
        {
            final Rectangle bounds = getTileBounds(selected);
            final int next = getTileAt((int) bounds.getCenterX() + x * bounds.width,
                                       (int) bounds.getCenterY() + y * bounds.height);
            if (next != TileMap.EMPTY)
            {
                pressed.accept(next);
                scrollRectToVisible(getTileBounds(next));
            }
        }
    }

    /**
     * Creates the scroll pane of the tiles.
     *
     * @return The scroll pane holding this component.
     */
    JScrollPane createScroll()
    {
        return Panes.scroll(this);
    }

    /**
     * Shows the tiles of a tileset, the selection dropped.
     *
     * @param tileset The tileset, {@code null} for none.
     */
    void show(Tileset tileset)
    {
        selected = TileMap.EMPTY;
        if (tileset == null)
        {
            image = null;
            cells = new int[0];
            scale = 1;
        }
        else
        {
            final SpriteSheet sheet = tileset.getSheet();
            final PixelBuffer pixels = sheet.getImage().copyToBuffer();
            final BufferedImage copy = new BufferedImage(pixels.getWidth(),
                                                         pixels.getHeight(),
                                                         BufferedImage.TYPE_INT_ARGB);
            copy.setRGB(0, 0, pixels.getWidth(), pixels.getHeight(), pixels.copyPixels(), 0, pixels.getWidth());
            image = copy;
            final int count = tileset.getTileCount();
            cells = new int[count * FIELDS];
            for (int i = 0; i < count; i++)
            {
                final int offset = i * FIELDS;
                cells[offset] = sheet.getCellX(i);
                cells[offset + 1] = sheet.getCellY(i);
                cells[offset + OFFSET_WIDTH] = sheet.getCellWidth(i);
                cells[offset + OFFSET_HEIGHT] = sheet.getCellHeight(i);
            }
            scale = Math.max(1, CELL_SIZE / Math.max(1, sheet.getCellWidth()));
        }
        final int width = image == null ? 0 : image.getWidth() * scale;
        final int height = image == null ? 0 : image.getHeight() * scale;
        setPreferredSize(new Dimension(width, height));
        revalidate();
        repaint();
    }

    /**
     * Selects a tile.
     *
     * @param tile The tile, {@link TileMap#EMPTY} for none.
     */
    void setSelected(int tile)
    {
        selected = tile;
        repaint();
    }

    /**
     * Returns the selected tile.
     *
     * @return The tile, {@link TileMap#EMPTY} if none.
     */
    int getSelected()
    {
        return selected;
    }

    /**
     * Returns the number of tiles shown.
     *
     * @return The tiles of the tileset, {@code 0} without tileset.
     */
    int getTileCount()
    {
        return cells.length / FIELDS;
    }

    /**
     * Returns the bounds of a tile in the component.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The bounds, in AWT units.
     */
    Rectangle getTileBounds(int tile)
    {
        final int offset = tile * FIELDS;
        return new Rectangle(cells[offset] * scale,
                             cells[offset + 1] * scale,
                             cells[offset + OFFSET_WIDTH] * scale,
                             cells[offset + OFFSET_HEIGHT] * scale);
    }

    /**
     * Returns the tile under a point of the component.
     *
     * @param x The horizontal position, in AWT units.
     * @param y The vertical position, in AWT units.
     * @return The tile, {@link TileMap#EMPTY} outside the tiles.
     */
    int getTileAt(int x, int y)
    {
        int found = TileMap.EMPTY;
        for (int i = 0; i < getTileCount() && found == TileMap.EMPTY; i++)
        {
            if (getTileBounds(i).contains(x, y))
            {
                found = i;
            }
        }
        return found;
    }

    @Override
    public String getToolTipText(MouseEvent event)
    {
        final int tile = getTileAt(event.getX(), event.getY());
        return tile == TileMap.EMPTY ? null : "Tile " + tile;
    }

    @Override
    protected void paintComponent(Graphics graphics)
    {
        super.paintComponent(graphics);
        if (image != null)
        {
            final Graphics2D g = (Graphics2D) graphics.create();
            try
            {
                g.drawImage(image, 0, 0, image.getWidth() * scale, image.getHeight() * scale, null);
                for (int i = 0; i < getTileCount(); i++)
                {
                    paintTile(g, i);
                }
            }
            finally
            {
                g.dispose();
            }
        }
    }

    /**
     * Paints the outline of a tile, filled and thicker when selected.
     *
     * @param g The graphics.
     * @param tile The tile.
     */
    private void paintTile(Graphics2D g, int tile)
    {
        final Rectangle bounds = getTileBounds(tile);
        if (tile == selected)
        {
            g.setColor(SheetOverlay.CURRENT);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }
        g.setColor(tile == selected ? SheetOverlay.MARK : SheetOverlay.CELL);
        g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
        if (tile == selected)
        {
            g.drawRect(bounds.x + 1, bounds.y + 1, bounds.width - FRAME, bounds.height - FRAME);
        }
    }
}
