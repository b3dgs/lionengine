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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntSupplier;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelPress;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.LevelTools;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.editor.view.level.TilePainter;
import com.b3dgs.lionengine.level.Level;

/**
 * The view of the level tab and what the pointer does in it (level-format.md "The level tab", decisions 22 and 23,
 * ADR-0389, ADR-0391): the view of the {@link LevelPreview} under its {@link LevelOverlay}, with the scroll bars of its
 * {@link LevelNavigation}. The left button runs the selected tool on the selected layer: each position of the view
 * becomes the {@link LevelPress} given to the {@link LevelTools}, whose gestures are each applied as one group
 * (REQ-EDIT-015, ADR-0436); the positions of the object tools snap to half a tile, and the marks tool adds its mark,
 * unless the menu shortcut key of the system is held; the middle button drags the level; the cell under the pointer is
 * outlined. While the view has the focus, {@code Delete} removes the selected place, object or shape and {@code Escape}
 * drops the gesture ({@link LevelKeys}). Thread: the Swing event thread.
 */
final class LevelCanvas
{
    /** The distance a point may be from a shape or a point to pick it, in AWT units. */
    static final int PICK = 6;
    /**
     * The width of the palettes at the right of the view, the same for every tool, in AWT units: a palette wider
     * scrolls or is clipped rather than taking the width of the view (issue #1390).
     */
    static final int PALETTE_WIDTH = 288;

    /** The view. */
    private final ViewPanel view;
    /** The view of the level. */
    private final LevelPreview preview;
    /** The tools. */
    private final LevelTools tools;
    /** The assistant of the brush. */
    private final BrushAssistant assistant;
    /** The overlay. */
    private final LevelOverlay overlay;
    /** The navigation. */
    private final LevelNavigation navigation;
    /** The controls, which give the selected tool. */
    private final LevelControls controls;
    /** Gives the index of the selected layer. */
    private final IntSupplier layer;
    /** The view under its overlay. */
    private final JComponent layered;
    /** The last cell of the level under the pointer, kept when the pointer leaves the view, {@code null} if none. */
    private TileCell cursor;

    /**
     * Creates the view of the tab; {@link #bind()} binds the pointer.
     *
     * @param view The view of the level preview (never {@code null}).
     * @param sides The palette and the tools (never {@code null}).
     * @param controls The controls, which give the selected tool, the grid and the families (never {@code null}).
     * @param layer Gives the index of the selected layer (never {@code null}).
     */
    LevelCanvas(ViewPanel view, LevelSides sides, LevelControls controls, IntSupplier layer)
    {
        super();

        this.view = view;
        this.controls = controls;
        this.layer = layer;
        tools = sides.getTools();
        assistant = sides.getAssistant();
        preview = (LevelPreview) view.getView().getScene();
        overlay = new LevelOverlay(preview, sides, controls, layer);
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
        LevelKeys.bind(view, this::remove, this::cancel);
        assistant.bind(layered::repaint);
        navigation.bind();
        return this;
    }

    /**
     * Creates the middle and the right of the tab: the view under its overlay with its scroll bars, and the palette at
     * its right, {@link #PALETTE_WIDTH} wide whatever the tool, so that the view keeps its width when the tool
     * changes.
     *
     * @param palette The palette.
     * @return The panel.
     */
    JComponent createCenter(JComponent palette)
    {
        final JPanel center = new JPanel(new BorderLayout());
        center.add(navigation.wrap(layered), BorderLayout.CENTER);
        center.add(TabContents.fixWidth(palette, PALETTE_WIDTH), BorderLayout.EAST);
        return center;
    }

    /**
     * Starts a gesture of the selected tool on the selected layer at a point of the view, by a single click, the
     * positions snapped.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @return {@code true} if a gesture started, a tile was picked, an item was selected or a group was applied.
     */
    boolean press(int x, int y)
    {
        return press(x, y, 1, false);
    }

    /**
     * Starts a gesture of the selected tool on the selected layer at a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @param clicks The number of clicks of the press, {@code 2} for a double click.
     * @param free {@code true} if the positions of the object tools do not snap to half a tile, or if the marks tool
     *            removes its mark.
     * @return {@code true} if a gesture started, a tile was picked, an item was selected or a group was applied.
     */
    boolean press(int x, int y, int clicks, boolean free)
    {
        final LevelPress press = toPress(x, y, clicks, free);
        final boolean done = press != null && tools.press(press);
        layered.repaint();
        return done;
    }

    /**
     * Continues the gesture to a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void drag(int x, int y)
    {
        drag(x, y, false);
    }

    /**
     * Continues the gesture to a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @param free {@code true} if the positions of the object tools do not snap to half a tile.
     */
    void drag(int x, int y, boolean free)
    {
        final LevelPress press = toPress(x, y, 1, free);
        if (press != null)
        {
            tools.drag(press);
        }
        hover(x, y, free);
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
        return release(x, y, false);
    }

    /**
     * Ends the gesture at a point of the view and applies its group.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @param free {@code true} if the positions of the object tools do not snap to half a tile.
     * @return {@code true} if a group was applied to the document.
     */
    boolean release(int x, int y, boolean free)
    {
        final LevelPress press = toPress(x, y, 1, free);
        boolean applied = false;
        if (press != null && tools.isActive())
        {
            drag(x, y, free);
            tools.getBrush().setSeed(controls.getSeed());
            applied = tools.release(press);
        }
        layered.repaint();
        return applied;
    }

    /**
     * Removes the selected place, object or shape, one group.
     *
     * @return {@code true} if it was removed.
     */
    boolean remove()
    {
        final boolean removed = tools.remove();
        layered.repaint();
        return removed;
    }

    /**
     * Drops the gesture in progress and the shape in progress.
     */
    void cancel()
    {
        tools.cancel();
        layered.repaint();
    }

    /**
     * Outlines the cell under a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void hover(int x, int y)
    {
        hover(x, y, false);
    }

    /**
     * Outlines the cell under a point of the view, and follows it with the shape in progress.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @param free {@code true} if the positions of the object tools do not snap to half a tile.
     */
    void hover(int x, int y, boolean free)
    {
        final LevelPress press = toPress(x, y, 1, free);
        if (press != null)
        {
            tools.point(press);
        }
        final TileCell cell = press == null ? null : press.cell();
        final boolean inside = cell != null && cell.tx() >= 0 && cell.ty() >= 0 && isBelow(cell, preview.getLevel());
        overlay.setHover(inside ? cell : null);
        if (inside)
        {
            cursor = cell;
            if (controls.getTool() == LevelTool.BRUSH)
            {
                assistant.follow(layer.getAsInt(), cell);
            }
        }
        layered.repaint();
    }

    /**
     * Returns the last cell of the level under the pointer, kept when the pointer leaves the view so that a menu item
     * still knows it (ADR-0446).
     *
     * @return The column and the row of the cell, {@code null} if the pointer has never been over the level.
     */
    TileCell getCursor()
    {
        return cursor;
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
        tools.update();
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
        return tools.getPainter();
    }

    /**
     * Runs a press of the pointer: the left button starts the gesture of the tool, the middle button a drag of the
     * level.
     *
     * @param event The event.
     */
    private void pressed(MouseEvent event)
    {
        view.requestFocusInWindow();
        if (SwingUtilities.isLeftMouseButton(event))
        {
            press(event.getX(), event.getY(), event.getClickCount(), isFree(event));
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
            drag(event.getX(), event.getY(), isFree(event));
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
            release(event.getX(), event.getY(), isFree(event));
        }
        else if (SwingUtilities.isMiddleMouseButton(event))
        {
            navigation.release();
        }
    }

    /**
     * Returns the horizontal position of the level under a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @return The position, in meters.
     */
    private double toMetersX(int x)
    {
        return preview.toMetersX(view.toFrameX(x));
    }

    /**
     * Returns the vertical position of the level under a point of the view.
     *
     * @param y The vertical position in the view, in AWT units.
     * @return The position, in meters.
     */
    private double toMetersY(int y)
    {
        return preview.toMetersY(view.toFrameY(y));
    }

    /**
     * Returns the distance a point of the view may be from a shape or a point to pick it.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @return The distance of {@value #PICK} AWT units, in meters.
     */
    private double getTolerance(int x)
    {
        return Math.abs(toMetersX(x + PICK) - toMetersX(x));
    }

    /**
     * Returns the pointer over the level at a point of the view, with the selected tool and layer.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @param clicks The number of clicks.
     * @param free {@code true} with the menu shortcut key held.
     * @return The pointer, its cell kept within one level size around the level; {@code null} without a level.
     */
    private LevelPress toPress(int x, int y, int clicks, boolean free)
    {
        final Level level = preview.getLevel();
        LevelPress press = null;
        if (level != null)
        {
            final double mx = toMetersX(x);
            final double my = toMetersY(y);
            final double tx = Math.floor(mx / level.tileSize());
            final double ty = Math.floor(my / level.tileSize());
            final TileCell cell = new TileCell((int) Math.clamp(tx, -level.width(), 2.0 * level.width()),
                                               (int) Math.clamp(ty, -level.height(), 2.0 * level.height()));
            press = new LevelPress(controls.getTool(), layer.getAsInt(), cell, mx, my, getTolerance(x), clicks, free);
        }
        return press;
    }

    /**
     * Tells whether a cell is below the size of the level.
     *
     * @param cell The cell.
     * @param level The level.
     * @return {@code true} if its column and row are below the width and the height.
     */
    private static boolean isBelow(TileCell cell, Level level)
    {
        return cell.tx() < level.width() && cell.ty() < level.height();
    }

    /**
     * Tells whether the positions of a gesture do not snap: the menu shortcut key of the system held (Ctrl, Command on
     * macOS).
     *
     * @param event The event of the pointer.
     * @return {@code true} if the key is held.
     */
    private static boolean isFree(MouseEvent event)
    {
        return ShortcutKey.isHeld(event.getModifiersEx());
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
            canvas.hover(event.getX(), event.getY(), isFree(event));
        }

        @Override
        public void mouseExited(MouseEvent event)
        {
            canvas.overlay.setHover(null);
            canvas.layered.repaint();
        }
    }
}
