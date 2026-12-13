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

import java.awt.BorderLayout;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;

/**
 * The view of the level tab and what the pointer does in it (level-format.md "The level tab", decisions 22 and 23,
 * ADR-0389): the view of the {@link LevelPreview} under its {@link LevelOverlay}, with the scroll bars of its
 * {@link LevelNavigation}. The left button runs the selected tool on the selected layer ({@link TilePainter}), the
 * gesture applied as one group at the release; the middle button drags the level; the cell under the pointer is
 * outlined. Thread: the Swing event thread.
 */
final class LevelCanvas
{
    /** The view. */
    private final ViewPanel view;
    /** The view of the level. */
    private final LevelPreview preview;
    /** The tile tools. */
    private final TilePainter painter;
    /** The overlay. */
    private final LevelOverlay overlay;
    /** The navigation. */
    private final LevelNavigation navigation;
    /** Gives the selected tool. */
    private final Supplier<LevelTool> tool;
    /** Gives the index of the selected layer. */
    private final IntSupplier layer;
    /** Applies the group of a gesture, {@code true} if the document took it. */
    private final Predicate<LevelEdit> post;
    /** The view under its overlay. */
    private final JComponent layered;

    /**
     * Creates the view of the tab; {@link #bind()} binds the pointer.
     *
     * @param view The view of the level preview (never {@code null}).
     * @param palette The palette (never {@code null}).
     * @param tool Gives the selected tool (never {@code null}).
     * @param layer Gives the index of the selected layer (never {@code null}).
     * @param grid Tells whether the grid is shown (never {@code null}).
     * @param post Applies the group of a gesture through the workspace (never {@code null}).
     */
    LevelCanvas(ViewPanel view,
                TilePalette palette,
                Supplier<LevelTool> tool,
                IntSupplier layer,
                BooleanSupplier grid,
                Predicate<LevelEdit> post)
    {
        super();

        this.view = view;
        this.tool = tool;
        this.layer = layer;
        this.post = post;
        preview = (LevelPreview) view.getView().getScene();
        painter = new TilePainter(preview, palette);
        overlay = new LevelOverlay(preview, painter, grid);
        navigation = new LevelNavigation(preview, view);
        layered = overlay.over(view);
    }

    /**
     * Binds the pointer and the scroll bars.
     *
     * @return The view of the tab.
     */
    LevelCanvas bind()
    {
        final MouseAdapter pointer = new Pointer(this);
        view.addMouseListener(pointer);
        view.addMouseMotionListener(pointer);
        navigation.bind();
        return this;
    }

    /**
     * Creates the middle and the right of the tab: the view under its overlay with its scroll bars, and the palette at
     * its right.
     *
     * @param palette The palette.
     * @return The panel.
     */
    JComponent createCenter(JComponent palette)
    {
        final JPanel center = new JPanel(new BorderLayout());
        center.add(navigation.wrap(layered), BorderLayout.CENTER);
        center.add(palette, BorderLayout.EAST);
        return center;
    }

    /**
     * Starts a gesture of the selected tool on the selected layer at a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @return {@code true} if a gesture started or a tile was picked.
     */
    boolean press(int x, int y)
    {
        final Point cell = toCell(x, y);
        final boolean pressed = cell != null && painter.press(tool.get(), layer.getAsInt(), cell.x, cell.y);
        layered.repaint();
        return pressed;
    }

    /**
     * Continues the gesture to a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void drag(int x, int y)
    {
        final Point cell = toCell(x, y);
        if (cell != null)
        {
            painter.drag(cell.x, cell.y);
        }
        hover(x, y);
    }

    /**
     * Ends the gesture at a point of the view and applies its group.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @return {@code true} if a group was applied to the document.
     */
    boolean release(int x, int y)
    {
        boolean applied = false;
        if (painter.isActive())
        {
            drag(x, y);
            final LevelEdit edit = painter.release();
            applied = edit != null && post.test(edit);
        }
        layered.repaint();
        return applied;
    }

    /**
     * Outlines the cell under a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void hover(int x, int y)
    {
        final Point cell = toCell(x, y);
        final Level level = preview.getLevel();
        final boolean inside = cell != null
                               && cell.x >= 0
                               && cell.y >= 0
                               && isBelow(cell, level);
        overlay.setHover(inside ? cell : null);
        layered.repaint();
    }

    /**
     * Repaints the view and its overlay.
     */
    void repaint()
    {
        layered.repaint();
    }

    /**
     * Follows the level shown: the scroll bars set again, the gesture in progress dropped.
     */
    void update()
    {
        painter.cancel();
        navigation.update();
        layered.repaint();
    }

    /**
     * Returns the overlay.
     *
     * @return The overlay.
     */
    LevelOverlay getOverlay()
    {
        return overlay;
    }

    /**
     * Returns the navigation.
     *
     * @return The navigation.
     */
    LevelNavigation getNavigation()
    {
        return navigation;
    }

    /**
     * Returns the tile tools.
     *
     * @return The tools.
     */
    TilePainter getPainter()
    {
        return painter;
    }

    /**
     * Runs a press of the pointer: the left button starts the gesture of the tool, the middle button a drag of the
     * level.
     *
     * @param event The event.
     */
    private void pressed(MouseEvent event)
    {
        if (SwingUtilities.isLeftMouseButton(event))
        {
            press(event.getX(), event.getY());
        }
        else if (SwingUtilities.isMiddleMouseButton(event))
        {
            navigation.press(event.getX(), event.getY());
        }
    }

    /**
     * Runs a drag of the pointer: the left button continues the gesture of the tool, the middle button moves the level.
     *
     * @param event The event.
     */
    private void dragged(MouseEvent event)
    {
        if (SwingUtilities.isLeftMouseButton(event))
        {
            drag(event.getX(), event.getY());
        }
        else if (SwingUtilities.isMiddleMouseButton(event))
        {
            navigation.drag(event.getX(), event.getY());
        }
    }

    /**
     * Runs a release of the pointer: the left button applies the gesture of the tool, the middle button ends the drag
     * of the level.
     *
     * @param event The event.
     */
    private void released(MouseEvent event)
    {
        if (SwingUtilities.isLeftMouseButton(event))
        {
            release(event.getX(), event.getY());
        }
        else if (SwingUtilities.isMiddleMouseButton(event))
        {
            navigation.release();
        }
    }

    /**
     * Returns the cell of the level under a point of the view, outside the level too.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @return The column and the row, kept within one level size around the level; {@code null} without a level.
     */
    private Point toCell(int x, int y)
    {
        final Level level = preview.getLevel();
        Point cell = null;
        if (level != null)
        {
            final double tx = Math.floor(preview.toMetersX(view.toFrameX(x)) / level.tileSize());
            final double ty = Math.floor(preview.toMetersY(view.toFrameY(y)) / level.tileSize());
            cell = new Point((int) Math.clamp(tx, -level.width(), 2.0 * level.width()),
                             (int) Math.clamp(ty, -level.height(), 2.0 * level.height()));
        }
        return cell;
    }

    /**
     * Tells whether a cell is below the size of the level.
     *
     * @param cell The cell.
     * @param level The level.
     * @return {@code true} if its column and row are below the width and the height.
     */
    private static boolean isBelow(Point cell, Level level)
    {
        return cell.x < level.width() && cell.y < level.height();
    }

    /**
     * The pointer over the view: the left button runs the tools, the middle button drags the level.
     */
    private static final class Pointer extends MouseAdapter
    {
        /** The view of the tab. */
        private final LevelCanvas canvas;

        /**
         * Creates the pointer.
         *
         * @param canvas The view of the tab.
         */
        Pointer(LevelCanvas canvas)
        {
            super();

            this.canvas = canvas;
        }

        @Override
        public void mousePressed(MouseEvent event)
        {
            canvas.pressed(event);
        }

        @Override
        public void mouseDragged(MouseEvent event)
        {
            canvas.dragged(event);
        }

        @Override
        public void mouseReleased(MouseEvent event)
        {
            canvas.released(event);
        }

        @Override
        public void mouseMoved(MouseEvent event)
        {
            canvas.hover(event.getX(), event.getY());
        }

        @Override
        public void mouseExited(MouseEvent event)
        {
            canvas.overlay.setHover(null);
            canvas.layered.repaint();
        }
    }
}
