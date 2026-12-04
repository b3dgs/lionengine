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
package com.b3dgs.lionengine.examples.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.inventory.DescriptionLine;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemCatalogLoader;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads the reference item catalog file of the examples and prints the description of each item, with the color of
 * each line (REQ-INV-001, REQ-INV-009, ADR-0170, ADR-0173, ADR-0174).
 *
 * <p>
 * The catalog {@code inventory/items.json}, packaged with the examples, is a definition file of format
 * {@code lionengine.items}, version 1: the qualities {@code common}, {@code magic} and {@code rare} with their colors,
 * the attributes {@code level}, {@code damage} and {@code armor} with their labels and colors, the color of the
 * description lines, and the seven items of the reference content of {@code features/inventory.md}. The
 * {@link ItemCatalogLoader} opens it by key through the {@link Resources}; a mistake in the file would be a
 * {@link com.b3dgs.lionengine.DefinitionException} naming the file, the line and the field. The default
 * {@link ItemDescriber} gives the name in the color of the quality, one {@code label: value} line per attribute in the
 * order of the catalog, then the description lines. Headless: the icon keys name images the model does not load.
 * </p>
 *
 * <p>
 * Each line prints as its color, {@code #AARRGGBB}, a space and its text; the items are separated by an empty line.
 * </p>
 *
 * @since 11.0.0
 */
public final class ItemCatalogExample
{
    /** Key of the reference catalog file. */
    public static final ResourceKey CATALOG = new ResourceKey("inventory/items.json");
    /** The root of the keys: the package of the examples. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";

    /**
     * Private constructor.
     */
    private ItemCatalogExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the resources of the packaged files of the examples.
     *
     * @return The resources over the class path.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(ItemCatalogExample.class.getClassLoader(), ROOT));
    }

    /**
     * Loads the reference catalog.
     *
     * @param resources The resources holding {@link #CATALOG} (never {@code null}).
     * @return The catalog.
     */
    public static ItemCatalog load(Resources resources)
    {
        return new ItemCatalogLoader(resources).load(CATALOG);
    }

    /**
     * Describes one item of each definition of a catalog, in the order of the catalog.
     *
     * @param catalog The catalog.
     * @return The printed lines: each description line as its color and its text, an empty line between two items.
     */
    public static List<String> describe(ItemCatalog catalog)
    {
        final ItemDescriber describer = ItemDescriber.createDefault(catalog);
        final List<String> printed = new ArrayList<>();
        final List<ItemDefinition> definitions = catalog.getDefinitions();
        for (int i = 0; i < definitions.size(); i++)
        {
            if (i > 0)
            {
                printed.add("");
            }
            final List<DescriptionLine> lines = describer.describe(new Item(definitions.get(i)));
            for (int j = 0; j < lines.size(); j++)
            {
                final DescriptionLine line = lines.get(j);
                printed.add(String.format(Locale.ROOT, "#%08X %s", Integer.valueOf(line.color()), line.text()));
            }
        }
        return printed;
    }

    /**
     * Loads the reference catalog from the class path and logs, at the level {@link LogLevel#INFO}, the description of
     * each item as {@link #describe(ItemCatalog)} prints it.
     *
     * @param log The log (never {@code null}); its level decides what is written.
     */
    public static void log(Log log)
    {
        final List<String> lines = describe(load(createResources()));
        for (int i = 0; i < lines.size(); i++)
        {
            log.log(LogLevel.INFO, lines.get(i));
        }
    }
}
