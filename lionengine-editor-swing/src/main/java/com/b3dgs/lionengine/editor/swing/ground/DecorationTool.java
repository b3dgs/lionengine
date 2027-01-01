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

import java.awt.event.KeyEvent;
import java.util.Objects;

import javax.swing.Icon;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.editor.swing.GameTool;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.editor.swing.GameToolPress;

/**
 * Puts the decorations of a tileset in the level tab: the trees, plants or statues that stand on the grounds of its
 * maps ({@link GroundLibrary}), chosen by their picture. One goes only on a ground of the shape it was seen on, the
 * nearest to the pointer: its border is green there, red where it fits nowhere. The control key takes one away.
 *
 * @since 11.0.0
 */
public final class DecorationTool implements GameTool
{
    /** Color of the border where it fits. */
    private static final int FITTING = 0xFF40FF60;
    /** Color of the border where it does not fit, or of what is taken away. */
    private static final int REFUSED = 0xFFFF6050;

    /** The tab. */
    private final GameToolContext context;
    /** The ground of the level. */
    private final GroundBoard board;
    /** The palette. */
    private final DecorationPalette palette;
    /** The pointer, {@code null} outside. */
    private GameToolPress pointer;
    /** What was looked for last, {@code null} for nothing. */
    private Look look;
    /** What was found for it, {@code null} for nothing. */
    private Spot spot;

    /**
     * Creates the tool.
     *
     * @param context The tab.
     * @param library The grounds of each tileset.
     * @throws NullPointerException If an argument is {@code null}.
     * @since 11.0.0
     */
    public DecorationTool(GameToolContext context, GroundLibrary library)
    {
        super();
        this.context = Objects.requireNonNull(context);
        palette = new DecorationPalette();
        board = new GroundBoard(context, Objects.requireNonNull(library), this::update, palette::fail);
    }

    @Override
    public String getName()
    {
        return "Decorations";
    }

    @Override
    public Icon getIcon()
    {
        return EditorIcon.DECORATION;
    }

    @Override
    public String getUse()
    {
        return "put the trees, plants and other things of the maps on the grounds";
    }

    @Override
    public int getKey()
    {
        return KeyEvent.VK_T;
    }

    @Override
    public JComponent getPalette()
    {
        return palette.getComponent();
    }

    /**
     * Get the palette.
     *
     * @return The palette.
     */
    DecorationPalette getControls()
    {
        return palette;
    }

    @Override
    public void update()
    {
        board.update();
        look = null;
        palette.show(board.getSet(), board.getTileset());
    }

    @Override
    public void move(GameToolPress press)
    {
        pointer = press;
        context.repaint();
    }

    @Override
    public void drag(GameToolPress press)
    {
        move(press);
    }

    @Override
    public void press(GameToolPress press)
    {
        pointer = press;
        final Spot found = find();
        if (board.getMap() == null)
        {
            context.tell("The decorations of this tileset are being learnt");
        }
        else if (found == null)
        {
            context.tell(press.free() ? "No decoration to take away here" : "Choose a decoration in the palette");
        }
        else if (!found.isFitting())
        {
            context.tell("It fits no ground near the pointer: it stands on " + palette.getChosen().describeGround()
                         + ", of the kind it has in the maps, with nothing in its way");
        }
        else
        {
            board.apply(found.after());
        }
        context.repaint();
    }

    @Override
    public void release(GameToolPress press)
    {
        move(press);
    }

    @Override
    public void cancel()
    {
        pointer = null;
        context.repaint();
    }

    /**
     * Find what a click would do: put the decoration chosen, or take one away with the control key.
     *
     * @return The decoration, {@code null} for none.
     */
    private Spot find()
    {
        final Look wanted = new Look(palette.getChosen(),
                                     (int) Math.floor(pointer.x()),
                                     (int) Math.floor(pointer.y()),
                                     pointer.free());
        if (board.getMap() == null)
        {
            spot = null;
        }
        else if (!wanted.equals(look))
        {
            look = wanted;
            spot = wanted.free ? findPlaced(wanted) : findPlace(wanted);
        }
        return spot;
    }

    /**
     * Find the decoration to take away.
     *
     * @param wanted What is looked for.
     * @return The decoration with the map without it, {@code null} for none.
     */
    private Spot findPlaced(Look wanted)
    {
        final GroundThings.Placed placed = board.getStand().find(wanted.x, wanted.y);
        return placed == null ? null
                              : new Spot(placed.thing().move(placed.x(), placed.y()), board.getStand().remove(placed));
    }

    /**
     * Find the place of the decoration chosen, its foot at the pointer.
     *
     * @param wanted What is looked for.
     * @return The decoration there, {@code null} without one chosen.
     */
    private Spot findPlace(Look wanted)
    {
        Spot found = null;
        if (wanted.thing != null)
        {
            final int x = wanted.x - wanted.thing.width() / 2;
            final int y = wanted.y - 1;
            final Spot near = board.getStand().put(wanted.thing, x, y);
            found = near == null ? new Spot(wanted.thing.move(x, y), null) : near;
        }
        return found;
    }

    @Override
    public void draw(LevelShown shown, LevelPen pen)
    {
        final Spot found = pointer == null ? null : find();
        if (found != null)
        {
            if (found.isFitting())
            {
                board.drawChange(pen, board.getChange(found.after()));
            }
            else
            {
                board.drawCells(pen, found.cells());
            }
            pen.setColor(found.isFitting() && !pointer.free() ? FITTING : REFUSED);
            GroundBoard.drawBorder(pen, found.cells());
        }
    }

    /**
     * What is looked for.
     *
     * @param thing The decoration chosen, {@code null} for none.
     * @param x The column of the pointer.
     * @param y Its row.
     * @param free {@code true} to take one away.
     */
    private record Look(GroundThing thing, int x, int y, boolean free)
    {
        // Data only.
    }
}
