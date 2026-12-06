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
package com.b3dgs.lionengine.showcase.hollow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.inventory.DescriptionLine;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemAttribute;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.showcase.GameStrings;

/**
 * The texts of the items in the language of the player (ADR-0204): their names, read by the display and the notices,
 * and the description of the tooltip of the inventory screen, in place of the English texts of the catalog.
 *
 * <p>
 * The name of an item is the text of the key {@code item.} and its id, such as {@code item.iron_sword}; its description
 * the text of {@code item.<id>.description}; the label of an attribute the text of {@code attribute.<id>}. A text value
 * of an attribute is the id of an item, the ammunition of a bow or a crossbow, written by its name. The tooltip has
 * the layout of the default describer of the engine: the name in the color of the quality, one line per attribute of
 * the item in the order and colors of the catalog, then the description in the description color.
 * </p>
 */
final class ItemTexts implements ItemDescriber
{
    /** Start of the key of the name of an item. */
    private static final String ITEM = "item.";
    /** End of the key of the description of an item. */
    private static final String DESCRIPTION = ".description";
    /** Start of the key of the label of an attribute. */
    private static final String ATTRIBUTE = "attribute.";
    /** Key of the line of an attribute: its label is {@code {0}}, its value {@code {1}}. */
    private static final String LINE = "item.line";
    /** Largest number of decimals of a number that is not whole. */
    private static final int DECIMALS = 2;

    /**
     * Writes a number of an attribute: without decimals when it is whole, otherwise rounded half up to at most two
     * decimals, with a period, as the default describer of the engine does.
     *
     * @param value The number, finite.
     * @return The text.
     */
    static String format(double value)
    {
        return BigDecimal.valueOf(value).setScale(DECIMALS, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** The catalog declaring the qualities and the attributes. */
    private final ItemCatalog catalog;
    /** The texts of the game. */
    private final GameStrings strings;
    /** The key of the name of each item read, by id, so that a name is read without allocation. */
    private final Map<String, String> names = new HashMap<>();

    /**
     * Creates the texts of the items of a catalog.
     *
     * @param catalog The catalog.
     * @param strings The texts of the game.
     */
    ItemTexts(ItemCatalog catalog, GameStrings strings)
    {
        this.catalog = catalog;
        this.strings = strings;
    }

    /**
     * Returns the name of an item in the language of the player.
     *
     * @param id The id of the item.
     * @return The name.
     */
    String getName(String id)
    {
        return strings.get(names.computeIfAbsent(id, ItemTexts::nameKey));
    }

    /**
     * Returns the name of an item in the language of the player.
     *
     * @param definition The definition of the item.
     * @return The name.
     */
    String getName(ItemDefinition definition)
    {
        return getName(definition.getId());
    }

    /**
     * Returns the texts of the game.
     *
     * @return The texts.
     */
    GameStrings getStrings()
    {
        return strings;
    }

    /**
     * Returns the key of the name of an item.
     *
     * @param id The id of the item.
     * @return The key.
     */
    private static String nameKey(String id)
    {
        return ITEM + id;
    }

    /**
     * Returns the value of an attribute of an item, as written in its line.
     *
     * @param item The item.
     * @param attribute The attribute id, one the item has.
     * @return The number, or the name of the item a text value names.
     */
    private String value(Item item, String attribute)
    {
        final String text;
        if (item.isNumber(attribute))
        {
            text = format(item.getNumber(attribute));
        }
        else
        {
            text = getName(item.getText(attribute));
        }
        return text;
    }

    @Override
    public List<DescriptionLine> describe(Item item)
    {
        if (item == null)
        {
            throw new IllegalArgumentException("Item must not be null");
        }
        final ItemDefinition definition = item.getDefinition();
        final List<DescriptionLine> lines = new ArrayList<>();
        lines.add(new DescriptionLine(getName(definition), catalog.getQuality(definition.getQuality()).color()));
        final List<ItemAttribute> attributes = catalog.getAttributes();
        final int count = attributes.size();
        for (int i = 0; i < count; i++)
        {
            final ItemAttribute attribute = attributes.get(i);
            if (item.hasAttribute(attribute.id()))
            {
                final StringBuilder line = new StringBuilder();
                strings.append(line, LINE, strings.get(ATTRIBUTE + attribute.id()), value(item, attribute.id()));
                lines.add(new DescriptionLine(line.toString(), attribute.color()));
            }
        }
        lines.add(new DescriptionLine(strings.get(ITEM + definition.getId() + DESCRIPTION),
                                      catalog.getDescriptionColor()));
        return Collections.unmodifiableList(lines);
    }
}
