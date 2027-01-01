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
package com.b3dgs.lionengine.editor.swing.color;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.UIManager;

/**
 * A gradient from top to bottom, its key colors as handles at its right: a drag moves a key, a double click on the
 * bar adds one, the delete key removes the one selected, the arrows move it or go to the next one.
 */
@SuppressWarnings("serial")
final class GradientBar extends JPanel
{
    /** Width of the handles. */
    private static final int HANDLE = 18;
    /** Half the height of a handle. */
    private static final int HALF = 7;
    /** Width of the bar. */
    private static final int WIDTH = 96;
    /** Height of the bar. */
    private static final int HEIGHT = 380;
    /** How near a handle a press takes it. */
    private static final int NEAR = 9;
    /** Color of the focus and of the selection. */
    private static final String FOCUS = "Component.focusColor";

    /** Takes the changes. */
    private final transient Listener listener;
    /** The keys, by line. */
    private transient List<ColorKey> keys = List.of();
    /** The line after the last one shown. */
    private int lines = 1;
    /** The key selected. */
    private int selected;
    /** {@code true} while a key is dragged. */
    private boolean dragging;

    /**
     * Create a bar.
     * 
     * @param listener Takes the changes.
     */
    GradientBar(Listener listener)
    {
        super(null);
        this.listener = listener;
        setOpaque(false);
        setPreferredSize(new Dimension(WIDTH + HANDLE + 2, HEIGHT + 2 * HALF));
        setMinimumSize(getPreferredSize());
        setFocusable(true);
        setToolTipText("Drag a handle to move a color, double click on the bar to add one");
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setName("gradient");
        getAccessibleContext().setAccessibleName("Key colors by line: up and down for the next one, with control to"
                                                 + " move it, delete to remove it");
        final Mouse mouse = new Mouse();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        bind("UP", () -> listener.select(Math.max(0, selected - 1)));
        bind("DOWN", () -> listener.select(Math.min(keys.size() - 1, selected + 1)));
        bind("ctrl UP", () -> move(-1));
        bind("ctrl DOWN", () -> move(1));
        bind("DELETE", listener::remove);
        bind("BACK_SPACE", listener::remove);
    }

    /**
     * Bind a key of the keyboard.
     * 
     * @param key The key.
     * @param action What it does.
     */
    private void bind(String key, Runnable action)
    {
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent event)
            {
                if (!keys.isEmpty())
                {
                    action.run();
                }
            }
        });
    }

    /**
     * Move the key selected by lines.
     * 
     * @param by The lines.
     */
    private void move(int by)
    {
        listener.move(keys.get(selected).line() + by, false);
    }

    /**
     * Show keys.
     * 
     * @param shown The keys, by line.
     * @param index The key selected.
     * @param count The line after the last one shown.
     */
    void show(List<ColorKey> shown, int index, int count)
    {
        keys = new ArrayList<>(shown);
        selected = index;
        if (!dragging)
        {
            lines = Math.max(1, count);
        }
        repaint();
    }

    /**
     * Get the place of a line in the component.
     * 
     * @param line The line.
     * @return Its place from the top.
     */
    private int getY(int line)
    {
        return HALF + (int) Math.round(line / (double) lines * (getHeight() - 2 * HALF));
    }

    /**
     * Get the line of a place.
     * 
     * @param y The place from the top.
     * @return The line, kept in those shown.
     */
    int getLine(int y)
    {
        return Math.clamp(Math.round((y - HALF) / (double) (getHeight() - 2 * HALF) * lines), 0, lines);
    }

    /**
     * Find the key at a place.
     * 
     * @param y The place from the top.
     * @return Its index, -1 for none.
     */
    int find(int y)
    {
        int found = -1;
        int best = NEAR;
        for (int i = 0; i < keys.size(); i++)
        {
            final int distance = Math.abs(getY(keys.get(i).line()) - y);
            if (distance < best || distance == best && i == selected)
            {
                best = distance;
                found = i;
            }
        }
        return found;
    }

    @Override
    protected void paintComponent(Graphics graphics)
    {
        final Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        final int height = getHeight() - 2 * HALF;
        for (int y = 0; !keys.isEmpty() && y < height; y++)
        {
            g.setColor(new Color(ColorKey.colorAt(keys, y * lines / height)));
            g.fillRect(0, y + HALF, WIDTH, 1);
        }
        g.setColor(UIManager.getColor("Component.borderColor"));
        g.drawRect(0, HALF, WIDTH - 1, height - 1);
        for (int i = 0; i < keys.size(); i++)
        {
            if (i != selected)
            {
                paintHandle(g, i);
            }
        }
        if (selected < keys.size())
        {
            paintHandle(g, selected);
        }
        g.dispose();
    }

    /**
     * Paint a handle.
     * 
     * @param g The graphics.
     * @param index The index of its key.
     */
    private void paintHandle(Graphics2D g, int index)
    {
        final int y = getY(keys.get(index).line());
        final int left = WIDTH;
        final Polygon shape = new Polygon();
        shape.addPoint(left, y);
        shape.addPoint(left + HALF, y - HALF);
        shape.addPoint(left + HANDLE, y - HALF);
        shape.addPoint(left + HANDLE, y + HALF);
        shape.addPoint(left + HALF, y + HALF);
        g.setColor(new Color(keys.get(index).color()));
        g.fillPolygon(shape);
        final boolean chosen = index == selected;
        final String edge = isFocusOwner() ? FOCUS : "Label.foreground";
        g.setColor(UIManager.getColor(chosen ? edge : "Label.disabledForeground"));
        g.setStroke(new BasicStroke(chosen ? 2.0F : 1.0F));
        g.drawPolygon(shape);
        if (chosen)
        {
            g.drawLine(left - HALF, y, left, y);
        }
    }

    /**
     * Takes the changes of the bar.
     */
    interface Listener
    {
        /**
         * Select a key.
         * 
         * @param index Its index.
         */
        void select(int index);

        /**
         * Add a key.
         * 
         * @param line Its line.
         */
        void add(int line);

        /**
         * Move the key selected.
         * 
         * @param line Its new line.
         * @param held {@code true} while the mouse drags it.
         */
        void move(int line, boolean held);

        /**
         * End a drag.
         */
        void drop();

        /**
         * Remove the key selected.
         */
        void remove();
    }

    /**
     * The mouse over the bar.
     */
    private final class Mouse extends MouseAdapter
    {
        /**
         * Create the mouse.
         */
        Mouse()
        {
            super();
        }

        @Override
        public void mousePressed(MouseEvent event)
        {
            requestFocusInWindow();
            final int index = find(event.getY());
            if (event.getClickCount() == 2 && (index < 0 || event.getX() < WIDTH))
            {
                listener.add(getLine(event.getY()));
            }
            else if (index >= 0)
            {
                dragging = true;
                listener.select(index);
            }
        }

        @Override
        public void mouseDragged(MouseEvent event)
        {
            if (dragging)
            {
                listener.move(getLine(event.getY()), true);
            }
        }

        @Override
        public void mouseReleased(MouseEvent event)
        {
            if (dragging)
            {
                dragging = false;
                listener.drop();
            }
        }
    }
}
