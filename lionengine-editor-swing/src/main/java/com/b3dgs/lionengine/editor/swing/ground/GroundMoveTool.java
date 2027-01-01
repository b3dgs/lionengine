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
package com.b3dgs.lionengine.editor.swing.ground;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.Objects;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.editor.swing.GameTool;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.editor.swing.GameToolPress;

/**
 * Moves what is drawn in the level tab: a click takes the decoration under the pointer, or the whole ground with what
 * stands on it, from one end to the other. While it is dragged its border is green where it fits and red elsewhere,
 * where it is refused. Both are found in the tiles themselves, whoever drew them ({@link GroundLibrary}).
 *
 * @since 11.0.0
 */
public final class GroundMoveTool implements GameTool
{
    /** Color of the border of what may be taken. */
    private static final int HOVER_COLOR = 0xFFFFFFFF;
    /** Color of the border of what is taken. */
    private static final int HELD_COLOR = 0xFFFFD040;
    /** Color of the border where it fits. */
    private static final int FITTING = 0xFF40FF60;
    /** Color of the border where it does not fit, or of what cannot move. */
    private static final int REFUSED = 0xFFFF6050;
    /** Space around the parts of the palette. */
    private static final int GAP = 6;
    /** What is told of a ground joined to another one. */
    private static final String JOINED = "This ground is joined to another one: it has no end of its own there. "
                                         + "Erase a piece between them with the ground brush first";

    /** The tab. */
    private final GameToolContext context;
    /** The ground of the level. */
    private final GroundBoard board;
    /** The palette. */
    private final JPanel palette = new JPanel(new BorderLayout(0, GAP));
    /** What is taken, and what to do. */
    private final JLabel hint = new JLabel();
    /** Removes what is taken. */
    private final JButton removing = new JButton("Remove", EditorIcon.REMOVE);
    /** The cell under the pointer, {@code null} outside. */
    private Cell over;
    /** What is under the pointer, {@code null} for nothing. */
    private GroundHold hovered;
    /** What is taken, {@code null} for nothing. */
    private GroundHold held;
    /** The cell it was taken by. */
    private Cell taken;
    /** {@code true} while it is dragged. */
    private boolean dragging;
    /** Where it is dragged, {@code null} where it was. */
    private Spot spot;

    /**
     * Creates the tool.
     *
     * @param context The tab.
     * @param library The grounds of each tileset.
     * @throws NullPointerException If an argument is {@code null}.
     * @since 11.0.0
     */
    public GroundMoveTool(GameToolContext context, GroundLibrary library)
    {
        super();
        this.context = Objects.requireNonNull(context);
        board = new GroundBoard(context, Objects.requireNonNull(library), this::update, this::fail);
        removing.setName("ground-remove");
        removing.setToolTipText("Take it away from the level. Also: the key Delete");
        removing.addActionListener(event -> remove());
        final JPanel top = new JPanel(new GridLayout(0, 1, 0, GAP));
        top.add(removing);
        final JPanel all = new JPanel(new BorderLayout(0, GAP));
        all.add(hint, BorderLayout.NORTH);
        all.add(top, BorderLayout.SOUTH);
        palette.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        palette.add(all, BorderLayout.NORTH);
        tell(null);
    }

    @Override
    public String getName()
    {
        return "Move";
    }

    @Override
    public Icon getIcon()
    {
        return EditorIcon.MOVE;
    }

    @Override
    public String getUse()
    {
        return "take a whole ground, or a decoration, to drag it or to remove it";
    }

    @Override
    public int getKey()
    {
        return KeyEvent.VK_V;
    }

    @Override
    public JComponent getPalette()
    {
        return palette;
    }

    @Override
    public void update()
    {
        final Set<GroundThing.Cell> before = held == null ? Set.of() : Set.copyOf(held.getCells());
        board.update();
        hovered = null;
        over = null;
        dragging = false;
        spot = null;
        held = held == null ? null : find(taken, held.isGround());
        if (held != null && !before.equals(Set.copyOf(held.getCells())))
        {
            held = null;
        }
        tell(null);
    }

    /**
     * Show that the grounds cannot be learnt.
     *
     * @param reason The reason.
     */
    private void fail(String reason)
    {
        tell("The grounds cannot be learnt: " + reason);
    }

    /**
     * Show what is taken, and what to do.
     *
     * @param text The text, {@code null} for the one of what is taken.
     */
    private void tell(String text)
    {
        final String shown;
        if (text != null)
        {
            shown = text;
        }
        else if (board.getMap() == null)
        {
            shown = board.getTileset() == null ? "This level has no layer of tiles."
                                               : "Learning the grounds from the maps of the tileset...";
        }
        else if (held == null)
        {
            shown = "Click a ground or a decoration to take it. With the control key: the ground under a decoration.";
        }
        else if (held.isApart())
        {
            shown = (held.isGround() ? "A ground and what stands on it" : "A decoration")
                    + " is taken: drag it. It stays where its border is green; a red border refuses it.";
        }
        else
        {
            shown = JOINED + ".";
        }
        hint.setText("<html>" + shown + "</html>");
        removing.setEnabled(held != null && held.isApart());
    }

    /**
     * Find what is at a cell.
     *
     * @param cell The cell, {@code null} for none.
     * @param ground {@code true} for the ground even under a decoration.
     * @return What is there, {@code null} for nothing.
     */
    private GroundHold find(Cell cell, boolean ground)
    {
        return cell == null || board.getMap() == null ? null : GroundHold.find(board, cell.x, cell.y, ground);
    }

    @Override
    public void move(GameToolPress press)
    {
        final Cell cell = Cell.of(press);
        if (!cell.equals(over))
        {
            over = cell;
            final boolean same = hovered != null
                                 && hovered.isGround()
                                 && board.getStand().find(cell.x, cell.y) == null
                                 && hovered.getCells().stream().anyMatch(cell::isAt);
            hovered = same ? hovered : find(cell, false);
            context.repaint();
        }
    }

    @Override
    public void press(GameToolPress press)
    {
        final Cell cell = Cell.of(press);
        final boolean again = held != null && !press.free() && held.getCells().stream().anyMatch(cell::isAt);
        if (board.getMap() == null)
        {
            context.tell("The grounds of this tileset are being learnt");
        }
        else if (!again || held.isGround())
        {
            held = find(cell, press.free());
        }
        taken = cell;
        spot = null;
        dragging = held != null && held.isApart();
        if (held != null && !held.isApart())
        {
            context.tell(JOINED);
        }
        tell(null);
        context.repaint();
    }

    @Override
    public void drag(GameToolPress press)
    {
        final Cell cell = Cell.of(press);
        if (dragging && !cell.equals(over))
        {
            over = cell;
            spot = held.move(cell.x - taken.x, cell.y - taken.y);
            context.repaint();
        }
    }

    @Override
    public void release(GameToolPress press)
    {
        drag(press);
        final Spot done = spot;
        dragging = false;
        spot = null;
        if (done != null && !done.isFitting())
        {
            context.tell("It does not fit there. Drag it where its border is green");
        }
        else if (done != null && !board.getChange(done.after()).isEmpty())
        {
            put(done);
        }
        context.repaint();
    }

    /**
     * Put what is taken where it was dragged, and keep it taken.
     *
     * @param done Where.
     */
    private void put(Spot done)
    {
        final boolean ground = held.isGround();
        final GroundThing.Cell first = done.cells().getFirst();
        held = null;
        if (board.apply(done.after()))
        {
            board.update();
            taken = new Cell(first.x(), first.y());
            held = find(taken, ground);
        }
        tell(null);
    }

    @Override
    public void remove()
    {
        if (held != null && held.isApart())
        {
            final GroundMap rest = held.getRest();
            held = null;
            board.apply(rest);
            tell(null);
            context.repaint();
        }
    }

    @Override
    public void cancel()
    {
        dragging = false;
        spot = null;
        held = null;
        hovered = null;
        over = null;
        tell(null);
        context.repaint();
    }

    @Override
    public void draw(LevelShown shown, LevelPen pen)
    {
        if (spot != null)
        {
            if (spot.isFitting())
            {
                board.drawChange(pen, board.getChange(spot.after()));
            }
            else
            {
                board.drawChange(pen, board.getChange(held.getRest()));
                board.drawCells(pen, spot.cells());
            }
            pen.setColor(spot.isFitting() ? FITTING : REFUSED);
            GroundBoard.drawBorder(pen, spot.cells());
        }
        else if (held != null)
        {
            pen.setColor(held.isApart() ? HELD_COLOR : REFUSED);
            GroundBoard.drawBorder(pen, held.getCells());
        }
        if (!dragging && hovered != null)
        {
            pen.setColor(HOVER_COLOR);
            GroundBoard.drawBorder(pen, hovered.getCells());
        }
    }

    /**
     * A cell of the map.
     *
     * @param x The column.
     * @param y The row.
     */
    private record Cell(int x, int y)
    {
        /**
         * Get the cell under a pointer.
         *
         * @param press The pointer.
         * @return The cell.
         */
        static Cell of(GameToolPress press)
        {
            return new Cell((int) Math.floor(press.x()), (int) Math.floor(press.y()));
        }

        /**
         * Tell whether a cell of a ground is at this place.
         *
         * @param cell The cell.
         * @return {@code true} if it is.
         */
        boolean isAt(GroundThing.Cell cell)
        {
            return cell.x() == x && cell.y() == y;
        }
    }
}
