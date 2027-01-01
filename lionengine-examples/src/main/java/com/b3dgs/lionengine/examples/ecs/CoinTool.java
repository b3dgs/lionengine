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
package com.b3dgs.lionengine.examples.ecs;

import java.awt.event.KeyEvent;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.editor.swing.GameTool;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.editor.swing.GameToolFactory;
import com.b3dgs.lionengine.editor.swing.GameToolPress;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * A tool of a game in the level tab of the desktop editor (level-format.md, "Tools of a game", ADR-0631): each click
 * puts a {@value BombEditor#COIN} in the middle of a cell, in the object layer selected. {@link BombEditor} gives
 * {@link #FACTORY} to the launcher, which creates one tool per level opened.
 *
 * @since 11.0.0
 */
public final class CoinTool implements GameTool
{
    /** What creates the tool of a level, given to the launcher. */
    public static final GameToolFactory FACTORY = CoinTool::new;
    /** The message of a click while no object layer is selected. */
    public static final String NO_LAYER = "Select an object layer to put coins in it.";
    /** The color of the coin to put: opaque yellow, {@code 0xAARRGGBB}. */
    public static final int COLOR = 0xFFFFD000;
    /** The middle of a cell, from its left, in cells. */
    private static final double HALF = 0.5;

    /** The level tab. */
    private final GameToolContext context;
    /** The palette: what the tool does. */
    private final JLabel palette = new JLabel("Click to put a coin.");
    /** The horizontal position of the next coin, in meters. */
    private double x;
    /** The vertical position of the next coin, in meters. */
    private double y;

    /**
     * Creates the tool.
     *
     * @param context The level tab.
     */
    public CoinTool(GameToolContext context)
    {
        super();
        this.context = context;
    }

    @Override
    public String getName()
    {
        return "Coins";
    }

    @Override
    public Icon getIcon()
    {
        return EditorIcon.OBJECT;
    }

    @Override
    public String getUse()
    {
        return "put coins";
    }

    @Override
    public int getKey()
    {
        return KeyEvent.VK_C;
    }

    @Override
    public JComponent getPalette()
    {
        return palette;
    }

    @Override
    public void press(GameToolPress press)
    {
        move(press);
        final int layer = context.getLayer();
        if (layer >= 0 && context.getLevel().layers().get(layer) instanceof ObjectLayer)
        {
            final LevelObject coin = new LevelObject(null, BombEditor.COIN, null, x, y, null);
            context.apply(edits -> edits.addObject(layer, coin));
        }
        else
        {
            context.tell(NO_LAYER);
        }
    }

    @Override
    public void drag(GameToolPress press)
    {
        move(press);
    }

    @Override
    public void release(GameToolPress press)
    {
        move(press);
    }

    @Override
    public void move(GameToolPress press)
    {
        final Level level = context.getLevel();
        x = snap(press.x(), level.tileSize());
        y = snap(press.y(), level.tileSize());
        context.repaint();
    }

    @Override
    public void draw(LevelShown shown, LevelPen pen)
    {
        pen.setColor(COLOR);
        pen.circle(x, y, shown.level().tileSize() * HALF);
    }

    /**
     * Returns the middle of the cell of a position.
     *
     * @param position The position, in meters.
     * @param side The side of a cell, in meters.
     * @return The middle, in meters.
     */
    private static double snap(double position, double side)
    {
        return (Math.floor(position / side) + HALF) * side;
    }
}
