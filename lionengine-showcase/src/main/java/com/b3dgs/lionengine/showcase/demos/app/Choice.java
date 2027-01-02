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
package com.b3dgs.lionengine.showcase.demos.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;

/**
 * The demo chosen in the menu, by columns of families, kept from one run to the next.
 */
final class Choice implements SettingsContent
{
    /** Member of the settings file: the demo, by its constant. */
    private static final String MEMBER_DEMO = "demo";
    /** The demos. */
    private static final List<DemoEntry> DEMOS = List.of(DemoEntry.values());

    /**
     * Returns the demos of a family, in order.
     *
     * @param family The family.
     * @return The demos.
     */
    static List<DemoEntry> list(DemoFamily family)
    {
        final List<DemoEntry> demos = new ArrayList<>();
        for (final DemoEntry demo : DEMOS)
        {
            if (demo.getFamily() == family)
            {
                demos.add(demo);
            }
        }
        return demos;
    }

    /** The demo. */
    private DemoEntry demo = DEMOS.get(0);

    /**
     * Creates the choice of the first demo.
     */
    Choice()
    {
        super();
    }

    /**
     * Returns the demo.
     *
     * @return The demo.
     */
    DemoEntry get()
    {
        return demo;
    }

    /**
     * Chooses a demo.
     *
     * @param demo The demo.
     */
    void set(DemoEntry demo)
    {
        this.demo = demo;
    }

    /**
     * Returns the number of the demo.
     *
     * @return The number, from 1.
     */
    int getNumber()
    {
        return demo.ordinal() + 1;
    }

    /**
     * Returns the number of demos.
     *
     * @return The number.
     */
    static int getCount()
    {
        return DEMOS.size();
    }

    /**
     * Chooses a demo after this one or before it, around the ends.
     *
     * @param step The number of demos.
     */
    void step(int step)
    {
        demo = DEMOS.get(Math.floorMod(demo.ordinal() + step, DEMOS.size()));
    }

    /**
     * Moves the choice in the columns of the menu, around their ends.
     *
     * @param columns The number of columns to the right.
     * @param rows The number of rows down.
     */
    void move(int columns, int rows)
    {
        final DemoFamily[] families = DemoFamily.values();
        final int row = list(demo.getFamily()).indexOf(demo);
        final int column = Math.floorMod(demo.getFamily().ordinal() + columns, families.length);
        final List<DemoEntry> demos = list(families[column]);
        demo = demos.get(columns == 0 ? Math.floorMod(row + rows, demos.size()) : Math.min(row, demos.size() - 1));
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_DEMO).value(demo.name());
    }

    @Override
    public void read(SettingsReader reader)
    {
        demo = reader.getEnum(MEMBER_DEMO, DemoEntry.class, demo);
    }
}
