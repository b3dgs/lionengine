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

import java.awt.Adjustable;
import java.awt.BorderLayout;
import java.awt.Point;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollBar;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;

/**
 * The navigation of the view of a level (level-format.md "The level tab", decision 22, ADR-0389): the scroll bars
 * beside the view, a drag with the middle button and the zoom of the controls. The scroll bars count the pixels of the
 * logical frame at the current zoom; they move the center of the view over the whole level, a drag moves the level with
 * the pointer, and the center never leaves the level. The position and the zoom are the editor's own state for the life
 * of the tab. Thread: the Swing event thread.
 */
final class LevelNavigation
{
    /** The name of the horizontal scroll bar. */
    static final String NAME_HORIZONTAL = "horizontal";
    /** The name of the vertical scroll bar. */
    static final String NAME_VERTICAL = "vertical";

    /** The view of the level. */
    private final LevelPreview preview;
    /** The view. */
    private final ViewPanel view;
    /** The horizontal scroll bar. */
    private final JScrollBar horizontal = new JScrollBar(Adjustable.HORIZONTAL);
    /** The vertical scroll bar. */
    private final JScrollBar vertical = new JScrollBar(Adjustable.VERTICAL);
    /** {@code true} while the scroll bars are set from the view: their events are not the user's. */
    private boolean updating;
    /** The last point of a drag with the middle button, {@code null} if none. */
    private Point dragged;

    /**
     * Creates the navigation of a view; {@link #bind()} binds the scroll bars.
     *
     * @param preview The view of the level (never {@code null}).
     * @param view The view (never {@code null}).
     */
    LevelNavigation(LevelPreview preview, ViewPanel view)
    {
        super();

        this.preview = preview;
        this.view = view;
        horizontal.setName(NAME_HORIZONTAL);
        vertical.setName(NAME_VERTICAL);
    }

    /**
     * Binds the scroll bars and sets them from the view.
     *
     * @return The navigation.
     */
    LevelNavigation bind()
    {
        horizontal.addAdjustmentListener(event -> scrolled());
        vertical.addAdjustmentListener(event -> scrolled());
        update();
        return this;
    }

    /**
     * Returns the view with its scroll bars.
     *
     * @param shown The view, with its overlay.
     * @return The panel of the view and its scroll bars.
     */
    JComponent wrap(JComponent shown)
    {
        final JPanel panel = new JPanel(new BorderLayout());
        panel.add(shown, BorderLayout.CENTER);
        panel.add(vertical, BorderLayout.EAST);
        panel.add(horizontal, BorderLayout.SOUTH);
        return panel;
    }

    /**
     * Sets the zoom of the view, about its center, and the scroll bars.
     *
     * @param zoom The zoom, from {@value LevelPreview#MIN_ZOOM} to {@value LevelPreview#MAX_ZOOM}.
     */
    void setZoom(int zoom)
    {
        preview.setZoom(zoom);
        update();
    }

    /**
     * Moves the center of the view, kept in the level, and sets the scroll bars.
     *
     * @param x The horizontal position, in meters from the left of the level.
     * @param y The vertical position, in meters from the bottom of the level.
     */
    void moveTo(double x, double y)
    {
        final Level level = preview.getLevel();
        if (level != null)
        {
            final double width = level.width() * level.tileSize();
            final double height = level.height() * level.tileSize();
            preview.setPosition(Math.clamp(x, 0.0, width), Math.clamp(y, 0.0, height));
            update();
        }
    }

    /**
     * Starts a drag with the middle button.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void press(int x, int y)
    {
        dragged = new Point(x, y);
    }

    /**
     * Moves the level with the pointer of a drag with the middle button; nothing without one.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void drag(int x, int y)
    {
        if (dragged != null)
        {
            final double scale = preview.getScale();
            final double dx = view.toFrameX(x) - view.toFrameX(dragged.x);
            final double dy = view.toFrameY(y) - view.toFrameY(dragged.y);
            dragged = new Point(x, y);
            moveTo(preview.getX() - dx / scale, preview.getY() + dy / scale);
        }
    }

    /**
     * Ends the drag with the middle button.
     */
    void release()
    {
        dragged = null;
    }

    /**
     * Sets the scroll bars from the view: their range the level, their extent the logical frame, their value its left
     * and its top; disabled without a level.
     */
    void update()
    {
        final Level level = preview.getLevel();
        updating = true;
        horizontal.setEnabled(level != null);
        vertical.setEnabled(level != null);
        if (level != null)
        {
            final double scale = preview.getScale();
            final double height = level.height() * level.tileSize();
            final int width = view.getFrame().getWidth();
            final int frameHeight = view.getFrame().getHeight();
            final int levelWidth = (int) Math.ceil(level.width() * level.tileSize() * scale);
            final int levelHeight = (int) Math.ceil(height * scale);
            final int left = (int) Math.round(preview.getX() * scale) - width / 2;
            final int top = (int) Math.round((height - preview.getY()) * scale) - frameHeight / 2;
            horizontal.setValues(left, width, -width / 2, levelWidth + width - width / 2);
            vertical.setValues(top, frameHeight, -frameHeight / 2, levelHeight + frameHeight - frameHeight / 2);
        }
        updating = false;
    }

    /**
     * Returns the horizontal scroll bar.
     *
     * @return The scroll bar.
     */
    JScrollBar getHorizontal()
    {
        return horizontal;
    }

    /**
     * Returns the vertical scroll bar.
     *
     * @return The scroll bar.
     */
    JScrollBar getVertical()
    {
        return vertical;
    }

    /**
     * Moves the view to the values of the scroll bars moved by the user.
     */
    private void scrolled()
    {
        final Level level = preview.getLevel();
        if (!updating && level != null)
        {
            final double scale = preview.getScale();
            final double height = level.height() * level.tileSize();
            final int width = view.getFrame().getWidth();
            final int frameHeight = view.getFrame().getHeight();
            final int centerX = horizontal.getValue() + width / 2;
            final int fromTop = vertical.getValue() + frameHeight / 2;
            moveTo(centerX / scale, height - fromTop / scale);
        }
    }
}
