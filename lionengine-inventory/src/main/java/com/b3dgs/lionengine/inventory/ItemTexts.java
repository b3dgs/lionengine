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
package com.b3dgs.lionengine.inventory;

import java.util.List;

/**
 * The texts of the items in the default description, read from the catalog unless a game gives others: a catalog holds
 * one text per name, label and description, a game in several languages reads them from its strings (REQ-INV-009,
 * ADR-0200, ADR-0467).
 *
 * <p>
 * Given to {@link ItemDescriber#createDefault(ItemCatalog, ItemTexts)}, which keeps the order and the colors of the
 * lines. Every method answers the text of the catalog by default, so that a game overrides only those it translates; it
 * is asked at each description, so that a change of language shows at the next one.
 * </p>
 *
 * @since 11.0.0
 */
public interface ItemTexts
{
    /**
     * Returns the name of the items of a definition, the first line of the description.
     *
     * @param definition The definition (never {@code null}).
     * @return The name (never {@code null}), {@link ItemDefinition#getName()} by default.
     */
    default String getName(ItemDefinition definition)
    {
        return definition.getName();
    }

    /**
     * Returns the label of an attribute.
     *
     * @param attribute The attribute, declared by the catalog (never {@code null}).
     * @return The label (never {@code null}), {@link ItemAttribute#label()} by default.
     */
    default String getLabel(ItemAttribute attribute)
    {
        return attribute.label();
    }

    /**
     * Returns the value of an attribute of an item, its own value when it overrides the one of its definition.
     *
     * @param item The item, which has the attribute (never {@code null}).
     * @param attribute The attribute (never {@code null}).
     * @return The value (never {@code null}); by default a text as it is, and a number without decimals when it is
     *         whole, otherwise rounded half up to at most two decimals, with a period whatever the locale ({@code 4},
     *         {@code 7.5}, {@code 1.33}).
     */
    default String getValue(Item item, ItemAttribute attribute)
    {
        return CatalogDescriber.value(item, attribute.id());
    }

    /**
     * Returns the line of an attribute, from its label and its value: a language has its own punctuation.
     *
     * @param label The label, of {@link #getLabel(ItemAttribute)} (never {@code null}).
     * @param value The value, of {@link #getValue(Item, ItemAttribute)} (never {@code null}).
     * @return The line (never {@code null}), {@code label: value} by default.
     */
    default String getLine(String label, String value)
    {
        return label + CatalogDescriber.SEPARATOR + value;
    }

    /**
     * Returns the description lines of the items of a definition, the last lines of the description.
     *
     * @param definition The definition (never {@code null}).
     * @return The lines (never {@code null}, no {@code null} line), {@link ItemDefinition#getDescription()} by default.
     */
    default List<String> getDescription(ItemDefinition definition)
    {
        return definition.getDescription();
    }
}
