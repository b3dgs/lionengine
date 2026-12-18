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
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.StageMap;

/**
 * The view of the stage map (REQ-EDIT-015, ADR-0438): a box per level at its place in the layout of {@link StageMap},
 * a refused level outlined in red, an arrow per exit labelled with its name and transition, two exits between the same
 * levels drawn apart, an exit to a level of no box drawn in red below its level. Thread: the Swing event thread. Not
 * meant to be serialized: no {@code serialVersionUID} is declared (Sonar S4926).
 */
@SuppressWarnings("serial")
final class StageMapView extends JComponent
{
    /** The width of a box, in AWT units. */
    static final int BOX_WIDTH = 160;
    /** The height of a box, in AWT units. */
    static final int BOX_HEIGHT = 36;
    /** The space between two columns, in AWT units. */
    static final int GAP_X = 90;
    /** The space between two rows, in AWT units. */
    static final int GAP_Y = 40;
    /** The margin around the map, in AWT units. */
    static final int MARGIN = 20;
    /** The distance between two arrows joining the same levels, in AWT units. */
    static final int APART = 8;
    /** The side of the tip of an arrow, in AWT units. */
    private static final int TIP = APART / 2;
    /** The distance from an arrow at which a click picks it, in AWT units. */
    private static final double PICK = 4.0;
    /** The color of a refused level. */
    private static final Color REFUSED = new Color(0xD0, 0x30, 0x30);

    /** The boxes, by key of level. */
    private final transient Map<String, Rectangle> boxes = new HashMap<>();
    /** The arrows, in the order of the edges. */
    private final transient List<Line2D> arrows = new ArrayList<>();
    /** Opens the level of a box. */
    private transient Consumer<StageMap.Node> nodeOpener = node ->
    {
        // Nothing opened until bound
    };
    /** Opens the level of an exit. */
    private transient Consumer<StageMap.Edge> edgeOpener = edge ->
    {
        // Nothing opened until bound
    };
    /** The map shown, {@code null} before the first {@link #show(StageMap)}. */
    private transient StageMap map;

    /**
     * Creates the view, without map.
     */
    StageMapView()
    {
        super();

        setOpaque(true);
        setToolTipText("");
        addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                click(event.getX(), event.getY(), event.getClickCount());
            }
        });
    }

    /**
     * Returns the tooltip of a box: the key of its level, and the message of its refusal when the reader refuses it.
     *
     * @param event The position of the pointer.
     * @return The tooltip, {@code null} outside the boxes.
     */
    @Override
    public String getToolTipText(MouseEvent event)
    {
        final StageMap.Node node = map == null ? null : getNode(event.getX(), event.getY());
        String tip = null;
        if (node != null)
        {
            tip = node.isRefused() ? node.key() + ": " + node.refusal() : node.key();
        }
        return tip;
    }

    /**
     * Sets what a double click opens.
     *
     * @param nodes Opens the level of a box.
     * @param edges Opens the level of an exit with the exit selected.
     */
    void bind(Consumer<StageMap.Node> nodes, Consumer<StageMap.Edge> edges)
    {
        nodeOpener = nodes;
        edgeOpener = edges;
    }

    /**
     * Handles a click: a double click on a box opens its level, on an arrow the level of its exit.
     *
     * @param x The horizontal position, in AWT units.
     * @param y The vertical position, in AWT units.
     * @param clicks The number of clicks.
     * @return {@code true} if a level was opened.
     */
    boolean click(int x, int y, int clicks)
    {
        final StageMap.Node node = clicks == 2 && map != null ? getNode(x, y) : null;
        final StageMap.Edge edge = clicks == 2 && map != null && node == null ? getEdge(x, y) : null;
        if (node != null)
        {
            nodeOpener.accept(node);
        }
        else if (edge != null)
        {
            edgeOpener.accept(edge);
        }
        return node != null || edge != null;
    }

    /**
     * Shows a map: its boxes and arrows placed, the preferred size of the view following them.
     *
     * @param shown The map.
     */
    void show(StageMap shown)
    {
        map = shown;
        boxes.clear();
        int width = 0;
        int height = 0;
        for (final StageMap.Node node : map.getNodes())
        {
            final Rectangle box = new Rectangle(MARGIN + node.column() * (BOX_WIDTH + GAP_X),
                                                MARGIN + node.row() * (BOX_HEIGHT + GAP_Y),
                                                BOX_WIDTH,
                                                BOX_HEIGHT);
            boxes.put(node.key(), box);
            width = Math.max(width, box.x + box.width + MARGIN);
            height = Math.max(height, box.y + box.height + MARGIN);
        }
        layoutArrows();
        setPreferredSize(new Dimension(width, height + GAP_Y));
        revalidate();
        repaint();
    }

    /**
     * Returns the level under a position.
     *
     * @param x The horizontal position, in AWT units.
     * @param y The vertical position, in AWT units.
     * @return The node, {@code null} if none.
     */
    StageMap.Node getNode(int x, int y)
    {
        StageMap.Node found = null;
        for (final StageMap.Node node : map.getNodes())
        {
            if (boxes.get(node.key()).contains(x, y))
            {
                found = node;
            }
        }
        return found;
    }

    /**
     * Returns the exit whose arrow is under a position.
     *
     * @param x The horizontal position, in AWT units.
     * @param y The vertical position, in AWT units.
     * @return The edge, {@code null} if none.
     */
    StageMap.Edge getEdge(int x, int y)
    {
        StageMap.Edge found = null;
        final List<StageMap.Edge> edges = map.getEdges();
        for (int i = 0; found == null && i < edges.size(); i++)
        {
            if (arrows.get(i).ptSegDist(x, y) <= PICK)
            {
                found = edges.get(i);
            }
        }
        return found;
    }

    /**
     * Returns the box of a level.
     *
     * @param key The key of the level.
     * @return The box, {@code null} if none.
     */
    Rectangle getBox(String key)
    {
        return boxes.get(key);
    }

    /**
     * Returns the arrow of an exit.
     *
     * @param index The index of the edge in {@link StageMap#getEdges()}.
     * @return The arrow.
     */
    Line2D getArrow(int index)
    {
        return arrows.get(index);
    }

    @Override
    protected void paintComponent(Graphics graphics)
    {
        super.paintComponent(graphics);
        final Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            if (map != null)
            {
                paintArrows(g);
                paintBoxes(g);
            }
        }
        finally
        {
            g.dispose();
        }
    }

    /**
     * Places an arrow per edge, between the boxes of its levels; an edge to its own level ends below its box, an edge
     * to a level of no box ends below and right of its box.
     */
    private void layoutArrows()
    {
        arrows.clear();
        final Map<String, Integer> pairs = new HashMap<>();
        for (final StageMap.Edge edge : map.getEdges())
        {
            final Rectangle from = boxes.get(edge.from());
            final Rectangle to = boxes.get(edge.to());
            final int apart = pairs.merge(edge.from() + '>' + edge.to(),
                                          Integer.valueOf(1),
                                          (a, b) -> Integer.valueOf(a.intValue() + 1))
                                   .intValue()
                              * APART;
            final Point start = new Point(from.x + from.width, from.y + from.height / 2 - APART + apart);
            final Point end;
            if (to == null)
            {
                end = new Point(start.x + GAP_X / 2, from.y + from.height + GAP_Y / 2 + apart);
            }
            else if (to.equals(from))
            {
                end = new Point(from.x + from.width / 2, from.y + from.height + apart);
            }
            else
            {
                end = new Point(to.x, to.y + to.height / 2 - APART + apart);
            }
            arrows.add(new Line2D.Double(start, end));
        }
    }

    /**
     * Paints the arrows with their labels.
     *
     * @param g The graphics.
     */
    private void paintArrows(Graphics2D g)
    {
        final List<StageMap.Edge> edges = map.getEdges();
        for (int i = 0; i < edges.size(); i++)
        {
            final Line2D arrow = arrows.get(i);
            final StageMap.Edge edge = edges.get(i);
            g.setColor(boxes.containsKey(edge.to()) ? getForeground() : REFUSED);
            g.draw(arrow);
            final int x = (int) arrow.getX2();
            final int y = (int) arrow.getY2();
            g.fillRect(x - TIP / 2, y - TIP / 2, TIP, TIP);
            g.drawString(edge.exit() + " (" + edge.transition() + ')',
                         (int) (arrow.getX1() + arrow.getX2()) / 2,
                         (int) (arrow.getY1() + arrow.getY2()) / 2 - TIP / 2);
        }
    }

    /**
     * Paints the boxes with the keys of their levels.
     *
     * @param g The graphics.
     */
    private void paintBoxes(Graphics2D g)
    {
        for (final StageMap.Node node : map.getNodes())
        {
            final Rectangle box = boxes.get(node.key());
            g.setColor(getBackground());
            g.fillRect(box.x, box.y, box.width, box.height);
            g.setColor(node.isRefused() ? REFUSED : getForeground());
            g.drawRect(box.x, box.y, box.width, box.height);
            g.drawString(node.key(), box.x + APART, box.y + box.height / 2 + APART / 2);
        }
    }
}
