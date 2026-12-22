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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The default {@link ItemDescriber}: the name in the quality color, the attributes in the order and colors of the
 * catalog, then the description lines in the description color (REQ-INV-009, ADR-0170 decision 13, ADR-0174), each
 * text given by an {@link ItemTexts} (ADR-0467).
 */
final class CatalogDescriber implements ItemDescriber
{
    /** Separator between the label and the value of an attribute line. */
    static final String SEPARATOR = ": ";
    /** The texts of the catalog. */
    static final ItemTexts CATALOG_TEXTS = new ItemTexts()
    {
        // Every text of the catalog
    };
    /** Largest number of decimals of a number that is not whole. */
    private static final int DECIMALS = 2;

    /**
     * Writes a number of an attribute: without decimals when it is whole, otherwise rounded half up to at most two
     * decimals, with a period whatever the locale; {@code NaN} and the infinities as {@link Double#toString(double)}
     * writes them.
     *
     * @param value The number.
     * @return The text.
     */
    static String format(double value)
    {
        final String text;
        if (Double.isNaN(value) || Double.isInfinite(value))
        {
            text = Double.toString(value);
        }
        else
        {
            text = BigDecimal.valueOf(value)
                             .setScale(DECIMALS, RoundingMode.HALF_UP)
                             .stripTrailingZeros()
                             .toPlainString();
        }
        return text;
    }

    /** The catalog declaring the qualities and the attributes. */
    private final ItemCatalog catalog;
    /** The texts. */
    private final ItemTexts texts;

    /**
     * Creates the describer of a catalog.
     *
     * @param catalog The catalog (never {@code null}).
     * @param texts The texts (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    CatalogDescriber(ItemCatalog catalog, ItemTexts texts)
    {
        super();

        if (catalog == null || texts == null)
        {
            throw new IllegalArgumentException("Catalog and texts must not be null");
        }
        this.catalog = catalog;
        this.texts = texts;
    }

    /**
     * Returns the value of an attribute of an item, as written in its line.
     *
     * @param item The item.
     * @param attribute The attribute id, one the item has.
     * @return The text of the value.
     */
    static String value(Item item, String attribute)
    {
        final String text;
        if (item.isNumber(attribute))
        {
            text = format(item.getNumber(attribute));
        }
        else
        {
            text = item.getText(attribute);
        }
        return text;
    }

    /**
     * Checks that the catalog declares every attribute of a definition.
     *
     * @param definition The definition.
     * @throws IllegalArgumentException If an attribute is not declared.
     */
    private void checkAttributes(ItemDefinition definition)
    {
        final List<String> attributes = definition.getAttributeIds();
        final int count = attributes.size();
        for (int i = 0; i < count; i++)
        {
            final String attribute = attributes.get(i);
            if (!catalog.hasAttribute(attribute))
            {
                throw new IllegalArgumentException("Attribute " + attribute + " of item " + definition.getId()
                                                   + " not declared by the catalog");
            }
        }
    }

    @Override
    public List<DescriptionLine> describe(Item item)
    {
        if (item == null)
        {
            throw new IllegalArgumentException("Item must not be null");
        }
        final ItemDefinition definition = item.getDefinition();
        final ItemQuality quality = catalog.getQuality(definition.getQuality());
        checkAttributes(definition);
        final List<String> description = texts.getDescription(definition);
        final List<DescriptionLine> lines = new ArrayList<>(1 + definition.getAttributeIds().size()
                                                            + description.size());
        lines.add(new DescriptionLine(texts.getName(definition), quality.color()));
        final List<ItemAttribute> attributes = catalog.getAttributes();
        final int count = attributes.size();
        for (int i = 0; i < count; i++)
        {
            final ItemAttribute attribute = attributes.get(i);
            if (item.hasAttribute(attribute.id()))
            {
                final String line = texts.getLine(texts.getLabel(attribute), texts.getValue(item, attribute));
                lines.add(new DescriptionLine(line, attribute.color()));
            }
        }
        final int color = catalog.getDescriptionColor();
        final int size = description.size();
        for (int i = 0; i < size; i++)
        {
            lines.add(new DescriptionLine(description.get(i), color));
        }
        return Collections.unmodifiableList(lines);
    }
}
