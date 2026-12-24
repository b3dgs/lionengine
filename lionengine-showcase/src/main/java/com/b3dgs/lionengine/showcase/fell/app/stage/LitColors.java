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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The texture store the themes write the colors of the hours in: it puts them under the light of the weather on their
 * way to the renderer. The whole landscape, drawn with these colors, is so lit at once, and no picture needs a tint,
 * which a renderer without a graphics card pays for at each pixel.
 *
 * <p>
 * Everything else goes to the store of the game as it is.
 * </p>
 */
final class LitColors implements TextureStore
{
    /**
     * Creates the store, in full light.
     *
     * @param store The store of the game.
     * @return The store to give to the themes.
     */
    static LitColors over(TextureStore store)
    {
        return new LitColors(store);
    }

    /** The store of the game. */
    private final TextureStore store;
    /** The line palettes, in the order of their creation. */
    private final List<Table> tables = new ArrayList<>();
    /** The light. */
    private int light = CommandBuffer.NO_TINT;

    /**
     * Creates the store, in full light.
     *
     * @param store The store of the game.
     */
    private LitColors(TextureStore store)
    {
        super();

        this.store = store;
    }

    /**
     * Sets the light. The colors are written again when it changes.
     *
     * @param argb The color that multiplies every color.
     */
    void setLight(int argb)
    {
        if (argb != light)
        {
            light = argb;
            for (int i = 0; i < tables.size(); i++)
            {
                write(tables.get(i));
            }
        }
    }

    /**
     * Writes the colors of a line palette under the light.
     *
     * @param table The line palette.
     */
    private void write(Table table)
    {
        final int[] source = table.source;
        final int[] lit = table.lit;
        int last = 0;
        int color = Argb.multiply(Argb.OPAQUE, light);
        for (int i = 0; i < source.length; i++)
        {
            // The lines of a band have the same colors: most are found a line above.
            if (i >= table.colors && source[i] == source[i - table.colors])
            {
                lit[i] = lit[i - table.colors];
            }
            else
            {
                if (source[i] != last)
                {
                    last = source[i];
                    color = Argb.multiply(Argb.OPAQUE | last, light);
                }
                lit[i] = color & ~Argb.OPAQUE;
            }
        }
        store.update(table.handle);
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        return store.create(width, height, argb);
    }

    @Override
    public int createIndexMap(int x, int y, int width, int height, int colors, byte[] slots)
    {
        return store.createIndexMap(x, y, width, height, colors, slots);
    }

    @Override
    public int createLinePalette(int colors, int lines, int[] rgb)
    {
        final int[] lit = rgb.clone();
        final int handle = store.createLinePalette(colors, lines, lit);
        tables.add(new Table(handle, colors, rgb, lit));
        return handle;
    }

    @Override
    public void update(int linePalette)
    {
        for (int i = 0; i < tables.size(); i++)
        {
            if (tables.get(i).handle == linePalette)
            {
                write(tables.get(i));
            }
        }
    }

    @Override
    public void prepare(int texture)
    {
        store.prepare(texture);
    }

    @Override
    public void release(int texture)
    {
        tables.removeIf(table -> table.handle == texture);
        store.release(texture);
    }

    /**
     * A line palette.
     */
    private static final class Table
    {
        /** Its handle in the store of the game. */
        private final int handle;
        /** The number of colors of a line. */
        private final int colors;
        /** The colors of the hour, written by their owner. */
        private final int[] source;
        /** The same under the light, read by the renderer. */
        private final int[] lit;

        /**
         * Creates a line palette over two arrays, which are shared.
         *
         * @param handle Its handle in the store of the game.
         * @param colors The number of colors of a line.
         * @param source The colors of the hour.
         * @param lit The same under the light.
         */
        Table(int handle, int colors, int[] source, int[] lit)
        {
            this.handle = handle;
            this.colors = colors;
            this.source = source;
            this.lit = lit;
        }
    }
}
