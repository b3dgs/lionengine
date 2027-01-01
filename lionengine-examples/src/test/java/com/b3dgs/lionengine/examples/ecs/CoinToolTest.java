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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.editor.swing.GameToolPress;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the tool of a game of the level tab, {@link CoinTool}, over a context of the test, without a window.
 */
final class CoinToolTest
{
    /** The level: one object layer with a coin. */
    private final Level level = new Level(10,
                                          4,
                                          2.0,
                                          List.of(new ObjectLayer("things", List.of(coin(1.0, 1.0)), List.of())),
                                          null,
                                          null);
    /** The context. */
    private final Context context = new Context(level);
    /** The tool. */
    private final CoinTool tool = new CoinTool(context);

    /**
     * Creates a coin.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The coin.
     */
    private static LevelObject coin(double x, double y)
    {
        return new LevelObject(null, BombEditor.COIN, null, x, y, null);
    }

    /**
     * Opens a level as its document does.
     *
     * @param level The level.
     * @return Its changes.
     */
    private static LevelEdits edit(Level level)
    {
        return new LevelEdits(new JsonReader().read(new LevelWriter().write(level), "level.json").asObject());
    }

    /**
     * Test a click: a coin in the middle of its cell, one group; none without an object layer selected.
     */
    @Test
    void testPress()
    {
        final GameToolPress press = new GameToolPress(4.3, 3.9, 0.1, 1, false);
        tool.press(press);
        tool.release(press);

        assertEquals(1, context.groups.size());
        final Operation added = context.groups.get(0).get(1);
        final JsonObject coin = added.getValue().asObject();
        assertEquals("/layers/0/objects/-", added.getPath().toString());
        assertEquals(BombEditor.COIN, coin.get("id").asString());
        assertEquals(5.0, coin.get("x").asDouble());
        assertEquals(3.0, coin.get("y").asDouble());

        context.layer = -1;
        tool.press(press);
        assertEquals(1, context.groups.size());
        assertEquals(CoinTool.NO_LAYER, context.message);
    }

    /**
     * Test the coin to put, drawn in the cell under the pointer, and what the tab shows of the tool.
     */
    @Test
    void testDraw()
    {
        tool.drag(new GameToolPress(0.1, 0.1, 0.1, 1, false));
        final List<String> drawn = new ArrayList<>();
        final LevelPen pen = (LevelPen) Proxy.newProxyInstance(getClass().getClassLoader(),
                                                               new Class<?>[]
                                                               {
                                                                   LevelPen.class
                                                               },
                                                               (proxy, method, args) ->
                                                               {
                                                                   drawn.add(method.getName() + List.of(args));
                                                                   return null;
                                                               });
        tool.draw(new LevelShown(new ResourceKey("level.json"), new Resources(), level, null), pen);

        assertEquals(List.of("setColor[" + CoinTool.COLOR + "]", "circle[1.0, 1.0, 1.0]"), drawn);
        assertEquals("Coins", tool.getName());
        assertEquals("put coins", tool.getUse());
        assertEquals('C', tool.getKey());
        assertNotNull(tool.getIcon());
        assertNotNull(tool.getPalette());
        assertEquals(List.of("Coins", "Ground brush", "Decorations", "Move"),
                     BombEditor.getTools().stream().map(factory -> factory.create(context).getName()).toList());
    }

    /**
     * A level tab without a window, which keeps the groups.
     */
    private static final class Context implements GameToolContext
    {
        /** The level. */
        private final Level level;
        /** The groups applied. */
        private final List<OperationGroup> groups = new ArrayList<>();
        /** The layer selected. */
        private int layer;
        /** The last message. */
        private String message;

        /**
         * Creates the context.
         *
         * @param level The level.
         */
        private Context(Level level)
        {
            super();
            this.level = level;
        }

        @Override
        public Workspace getWorkspace()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public File getFile()
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public Level getLevel()
        {
            return level;
        }

        @Override
        public int getLayer()
        {
            return layer;
        }

        @Override
        public long getSeed()
        {
            return 1L;
        }

        @Override
        public boolean apply(LevelEdit edit)
        {
            return groups.add(edit.create(edit(level)));
        }

        @Override
        public EditDocument open(File file)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean apply(File file, OperationGroup group)
        {
            throw new UnsupportedOperationException();
        }

        @Override
        public void showProperties(boolean shown)
        {
            // No panel
        }

        @Override
        public void center(double x, double y)
        {
            // No view
        }

        @Override
        public void tell(String text)
        {
            message = text;
        }

        @Override
        public void repaint()
        {
            // No view
        }
    }
}
