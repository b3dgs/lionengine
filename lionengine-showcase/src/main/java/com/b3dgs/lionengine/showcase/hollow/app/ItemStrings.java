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
package com.b3dgs.lionengine.showcase.hollow.app;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemAttribute;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemTexts;
import com.b3dgs.lionengine.showcase.GameStrings;

/**
 * The texts of the items in the language of the player (ADR-0204): their names, read by the display and its notices,
 * and the lines of the tooltip of the inventory screen, in place of the English texts of the catalog.
 *
 * <p>
 * The name of an item is the text of the key {@code item.} and its id, such as {@code item.iron_sword}; its description
 * the text of {@code item.<id>.description}; the label of an attribute the text of {@code attribute.<id>}. A text value
 * of an attribute is the id of an item, the ammunition of a bow or a crossbow, written by its name.
 * </p>
 */
final class ItemStrings implements ItemTexts
{
    /** Start of the key of the name of an item. */
    private static final String ITEM = "item.";
    /** End of the key of the description of an item. */
    private static final String DESCRIPTION = ".description";
    /** Start of the key of the label of an attribute. */
    private static final String ATTRIBUTE = "attribute.";
    /** Key of the line of an attribute: its label is {@code {0}}, its value {@code {1}}. */
    private static final String LINE = "item.line";

    /** The texts of the game. */
    private final GameStrings strings;
    /** The key of the name of each item read, by id, so that a name is read without allocation. */
    private final Map<String, String> names = new HashMap<>();

    /**
     * Creates the texts of the items.
     *
     * @param strings The texts of the game.
     */
    ItemStrings(GameStrings strings)
    {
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
        return strings.get(names.computeIfAbsent(id, ItemStrings::nameKey));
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

    @Override
    public String getName(ItemDefinition definition)
    {
        return getName(definition.getId());
    }

    @Override
    public String getLabel(ItemAttribute attribute)
    {
        return strings.get(ATTRIBUTE + attribute.id());
    }

    @Override
    public String getValue(Item item, ItemAttribute attribute)
    {
        final String value;
        if (item.isNumber(attribute.id()))
        {
            value = ItemTexts.super.getValue(item, attribute);
        }
        else
        {
            value = getName(item.getText(attribute.id()));
        }
        return value;
    }

    @Override
    public String getLine(String label, String value)
    {
        return strings.append(new StringBuilder(), LINE, label, value).toString();
    }

    @Override
    public List<String> getDescription(ItemDefinition definition)
    {
        return List.of(strings.get(ITEM + definition.getId() + DESCRIPTION));
    }
}
