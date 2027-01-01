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
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelPress;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.LevelTools;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.editor.view.level.TilePainter;
import com.b3dgs.lionengine.level.Level;

/**
 * The view of the level tab and what the pointer does in it (level-format.md, "Level tab",
 * ADR-0389, ADR-0391): the view of the {@link LevelPreview} under its {@link LevelOverlay}, with the scroll bars of its
 * {@link LevelNavigation}. The left button runs the selected tool on the selected layer: each position of the view
 * becomes the {@link LevelPress} given to the {@link LevelTools}, whose gestures are each applied as one group
 * (REQ-EDIT-015, ADR-0436); the positions of the object tools snap to half a tile, and the marks tool adds its mark,
 * unless the menu shortcut key of the system is held; the middle button drags the level, the wheel moves it or changes
 * the zoom; the cell under the pointer is outlined. While the view has the focus, {@code Delete} removes the selected
 * place, object or shape and {@code Escape} drops the gesture ({@link LevelKeys}). Thread: the Swing event thread.
 */
final class LevelCanvas
{
    /** The distance a point may be from a shape or a point to pick it, in AWT units. */
    static final int PICK = 6;
    /** What a notch of the wheel moves the level, in pixels of the logical frame. */
    static final int NOTCH = 32;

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
    /** Width of the frame of the game in pixels. */
    private final int gameWidth;
    /** Height of the frame of the game in pixels. */
    private final int gameHeight;
    /** {@code true} once the view took the size of its panel. */
    private boolean sized;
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
        gameWidth = view.getFrame().getWidth();
        gameHeight = view.getFrame().getHeight();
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
        view.addMouseWheelListener(pointer);
        controls.getTools().bindKeys(view);
        LevelKeys.bind(view, this::remove, this::cancel);
        assistant.bind(layered::repaint);
        navigation.bind();
        view.fill(this::fill);
        return this;
    }

    /**
     * Gives the level the whole view, which took the size of its panel. The first time, the zoom becomes the largest
     * one at which the view still shows a whole frame of the game.
     */
    private void fill()
    {
        final BufferedImage frame = view.getFrame();
        preview.resize(frame.getWidth(), frame.getHeight());
        if (!sized)
        {
            sized = true;
            controls.zoom(ViewPanel.fit(frame.getWidth(), frame.getHeight(), gameWidth, gameHeight) - 1);
        }
        navigation.update();
    }

    /**
     * Creates the middle of the tab: the tools at the left of the view under its overlay with its scroll bars.
     *
     * @return The panel.
     */
    JComponent createCenter()
    {
        final JPanel center = new JPanel(new BorderLayout());
        center.add(navigation.wrap(layered), BorderLayout.CENTER);
        center.add(controls.getTools().getComponent(), BorderLayout.LINE_START);
        return center;
    }

    /**
     * Turns the wheel over the view: it moves the level up and down, to the sides with Shift held, and changes the zoom
     * with the menu shortcut key of the system held.
     *
     * @param notches The notches, positive towards the user.
     * @param shift {@code true} with Shift held.
     * @param shortcut {@code true} with the menu shortcut key held.
     */
    void turn(int notches, boolean shift, boolean shortcut)
    {
        if (shortcut)
        {
            controls.zoom(-notches);
        }
        else
        {
            final JScrollBar moved = shift ? navigation.getHorizontal() : navigation.getVertical();
            moved.setValue(moved.getValue() + notches * NOTCH);
        }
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
        final boolean done = press != null && (run(press, GameTool::press) || tools.press(press));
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
        if (press != null && !run(press, GameTool::drag))
        {
            tools.drag(press);
        }
        follow(press);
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
        if (press != null && run(press, GameTool::release))
        {
            applied = true;
        }
        else if (press != null && tools.isActive())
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
        final boolean removed = controls.getTools().getGame().run(GameTool::remove) || tools.remove();
        layered.repaint();
        return removed;
    }

    /**
     * Drops the gesture in progress and the shape in progress.
     */
    void cancel()
    {
        controls.getTools().getGame().run(GameTool::cancel);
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
        if (press != null && !run(press, GameTool::move))
        {
            tools.point(press);
        }
        follow(press);
    }

    /**
     * Gives a gesture to the tool of the game selected.
     *
     * @param press The pointer.
     * @param gesture The gesture.
     * @return {@code true} if a tool of the game is selected.
     */
    private boolean run(LevelPress press, BiConsumer<GameTool, GameToolPress> gesture)
    {
        final GameToolPress given = new GameToolPress(press.x(),
                                                      press.y(),
                                                      press.tolerance(),
                                                      press.clicks(),
                                                      press.free());
        return controls.getTools().getGame().run(tool -> gesture.accept(tool, given));
    }

    /**
     * Outlines the cell under the pointer.
     *
     * @param press The pointer, {@code null} without a level.
     */
    private void follow(LevelPress press)
    {
        final TileCell cell = press == null ? null : press.cell();
        final boolean inside = cell != null && cell.tx() >= 0 && cell.ty() >= 0 && isBelow(cell, preview.getLevel());
        overlay.setHover(inside ? cell : null);
        if (inside)
        {
            cursor = cell;
            if (controls.getTool() == LevelTool.BRUSH && controls.getTools().getGame().getSelected() == null)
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
            final TileCell cell = CellPointer.find(level, mx, my);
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
        public void mouseWheelMoved(MouseWheelEvent event)
        {
            canvas.turn(event.getWheelRotation(), event.isShiftDown(), isFree(event));
        }

        @Override
        public void mouseExited(MouseEvent event)
        {
            canvas.overlay.setHover(null);
            canvas.layered.repaint();
        }
    }
}
