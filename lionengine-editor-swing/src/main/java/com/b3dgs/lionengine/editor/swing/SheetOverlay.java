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

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.plaf.LayerUI;

import com.b3dgs.lionengine.editor.view.SheetPreview;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SpriteSheet;

/**
 * The overlay of the view of a sprite sheet (object-editors.md "The sprite sheet editor", decision 11, ADR-0374),
 * painted by Swing over the frame of the engine, outside its render commands, so it never changes the render parity.
 *
 * <p>
 * In the {@link SheetPreview.Mode#SHEET} mode, every cell of the sheet is outlined and numbered with its index, from
 * the getters of the {@link SpriteSheet} at the place and zoom of the image ({@link SheetPreview#getImageX()},
 * {@link SheetPreview#getImageY()}, {@link SheetPreview#getZoom()}); the cells of the selected animation are outlined
 * in the color of the marks, each with its places in the animation in play order ({@code #1} for the first frame),
 * and the cell of the current frame of the animated sprite is filled. In the {@link SheetPreview.Mode#ANIMATION} mode,
 * a cross shows the pivot of the sheet, at the center of the logical frame. A point of the logical frame is painted
 * where the {@link ViewPanel} paints it: scaled by its whole factor ({@link ViewPanel#fit(int, int, int, int)}) and
 * centered. Thread: the Swing event thread.
 * </p>
 */
@SuppressWarnings("serial")
final class SheetOverlay extends LayerUI<ViewPanel>
{
    /** The color of the outline of a cell. */
    static final Color CELL = new Color(0xFF, 0xFF, 0xFF, 0x90);
    /** The color of the cells of the selected animation and of the pivot. */
    static final Color MARK = new Color(0xFF, 0xA0, 0x20);
    /** The color filling the cell of the current frame. */
    static final Color CURRENT = new Color(0xFF, 0xA0, 0x20, 0x60);
    /** The color of the shadow of a text. */
    private static final Color SHADOW = Color.BLACK;
    /** The margin of a text in its cell, in AWT units. */
    private static final int MARGIN = 2;
    /** The half size of the cross of the pivot, in AWT units. */
    private static final int CROSS = 6;

    /** The scene of the preview. */
    private final transient SheetPreview preview;

    /**
     * Creates the overlay of a preview.
     *
     * @param preview The scene of the preview (never {@code null}).
     */
    SheetOverlay(SheetPreview preview)
    {
        super();
        this.preview = preview;
    }

    /**
     * Returns a view under this overlay.
     *
     * @param view The view of the preview.
     * @return The layer of the view and the overlay.
     */
    JComponent over(ViewPanel view)
    {
        return new JLayer<>(view, this);
    }

    /**
     * Returns the bounds of a cell in the component of a view, as painted in the {@link SheetPreview.Mode#SHEET} mode.
     *
     * @param view The view of the preview.
     * @param index The index of a cell of the sheet.
     * @return The bounds, in AWT units of the component.
     */
    Rectangle getCellBounds(ViewPanel view, int index)
    {
        final SpriteSheet sheet = preview.getSheet();
        final int zoom = preview.getZoom();
        final int scale = getScale(view);
        final int x = getLeft(view) + (preview.getImageX() + sheet.getCellX(index) * zoom) * scale;
        final int y = getTop(view) + (preview.getImageY() + sheet.getCellY(index) * zoom) * scale;
        final int factor = zoom * scale;
        return new Rectangle(x, y, sheet.getCellWidth(index) * factor, sheet.getCellHeight(index) * factor);
    }

    /**
     * Returns the pivot in the component of a view, as painted in the {@link SheetPreview.Mode#ANIMATION} mode: the
     * center of the logical frame.
     *
     * @param view The view of the preview.
     * @return The point, in AWT units of the component.
     */
    static Point getPivot(ViewPanel view)
    {
        final int scale = getScale(view);
        return new Point(getLeft(view) + view.getFrame().getWidth() * scale / 2,
                         getTop(view) + view.getFrame().getHeight() * scale / 2);
    }

    /**
     * Returns the labels of the cells of the selected animation: the places of each cell in the animation.
     *
     * @return The labels by index of cell, {@code null} for a cell that is not a frame of the selected animation.
     */
    String[] getFrameLabels()
    {
        final SpriteSheet sheet = preview.getSheet();
        final String[] labels = new String[sheet.getCellCount()];
        final String selected = preview.getSelectedAnimation();
        if (selected != null && sheet.hasAnimation(selected))
        {
            final Animation animation = sheet.getAnimation(selected);
            for (int i = 0; i < animation.getFrameCount(); i++)
            {
                final int cell = animation.getFrame(i);
                final String place = "#" + (i + 1);
                labels[cell] = labels[cell] == null ? place : labels[cell] + ' ' + place;
            }
        }
        return labels;
    }

    /**
     * Returns the cell of the current frame of the animated sprite.
     *
     * @return The index of the cell, {@link SheetPreview#NO_CELL} if the sprite plays no animation.
     */
    int getCurrentCell()
    {
        final AnimatedSprite sprite = preview.getSprite();
        final Animation animation = sprite.getAnimation();
        return animation == null ? SheetPreview.NO_CELL : animation.getFrame(sprite.getFrameIndex());
    }

    @Override
    public void paint(Graphics graphics, JComponent component)
    {
        super.paint(graphics, component);
        final ViewPanel view = (ViewPanel) ((JLayer<?>) component).getView();
        final Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            if (preview.getMode() == SheetPreview.Mode.SHEET)
            {
                paintCells(g, view);
            }
            else
            {
                paintPivot(g, view);
            }
        }
        finally
        {
            g.dispose();
        }
    }

    /**
     * Paints the cells of the sheet: their outlines and indices, the cells of the selected animation and their places,
     * the cell of the current frame filled.
     *
     * @param g The graphics.
     * @param view The view.
     */
    private void paintCells(Graphics2D g, ViewPanel view)
    {
        final String[] labels = getFrameLabels();
        final int current = getCurrentCell();
        final int ascent = g.getFontMetrics().getAscent();
        final int descent = g.getFontMetrics().getDescent();
        for (int i = 0; i < labels.length; i++)
        {
            final Rectangle cell = getCellBounds(view, i);
            if (i == current)
            {
                g.setColor(CURRENT);
                g.fillRect(cell.x, cell.y, cell.width, cell.height);
            }
            g.setColor(labels[i] == null ? CELL : MARK);
            g.drawRect(cell.x, cell.y, cell.width - 1, cell.height - 1);
            text(g, String.valueOf(i), cell.x + MARGIN, cell.y + MARGIN + ascent, Color.WHITE);
            if (labels[i] != null)
            {
                text(g, labels[i], cell.x + MARGIN, cell.y + cell.height - MARGIN - descent, MARK);
            }
        }
    }

    /**
     * Paints the cross of the pivot.
     *
     * @param g The graphics.
     * @param view The view.
     */
    private static void paintPivot(Graphics2D g, ViewPanel view)
    {
        final Point pivot = getPivot(view);
        g.setColor(MARK);
        g.drawLine(pivot.x - CROSS, pivot.y, pivot.x + CROSS, pivot.y);
        g.drawLine(pivot.x, pivot.y - CROSS, pivot.x, pivot.y + CROSS);
    }

    /**
     * Paints a text over its shadow.
     *
     * @param g The graphics.
     * @param text The text.
     * @param x The horizontal position of its baseline start.
     * @param y The vertical position of its baseline.
     * @param color The color of the text.
     */
    private static void text(Graphics2D g, String text, int x, int y, Color color)
    {
        g.setColor(SHADOW);
        g.drawString(text, x + 1, y + 1);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    /**
     * Returns the whole factor by which a view paints its logical frame.
     *
     * @param view The view.
     * @return The factor.
     */
    private static int getScale(ViewPanel view)
    {
        final BufferedImage frame = view.getFrame();
        return ViewPanel.fit(view.getWidth(), view.getHeight(), frame.getWidth(), frame.getHeight());
    }

    /**
     * Returns the left of the logical frame in a view, as painted.
     *
     * @param view The view.
     * @return The position, in AWT units of the component.
     */
    private static int getLeft(ViewPanel view)
    {
        return (view.getWidth() - view.getFrame().getWidth() * getScale(view)) / 2;
    }

    /**
     * Returns the top of the logical frame in a view, as painted.
     *
     * @param view The view.
     * @return The position, in AWT units of the component.
     */
    private static int getTop(ViewPanel view)
    {
        return (view.getHeight() - view.getFrame().getHeight() * getScale(view)) / 2;
    }
}
