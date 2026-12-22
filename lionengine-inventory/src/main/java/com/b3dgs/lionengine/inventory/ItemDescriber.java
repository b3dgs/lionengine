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
 * Turns an item into the ordered lines of its description, each a text and a color (REQ-INV-009, ADR-0170).
 *
 * <p>
 * {@link #createDefault(ItemCatalog)} gives the default layout: the name of the item in the color of its quality, one
 * line {@code label: value} per attribute of the item in the order of the catalog declarations and in the color of
 * the attribute, then the description lines of the definition in the description color of the catalog.
 * {@link #createDefault(ItemCatalog, ItemTexts)} keeps this layout with the texts of the game, for its languages. A
 * game gives its own describer for another layout or more lines.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ItemDescriber
{
    /**
     * Returns the default describer of the items of a catalog.
     *
     * <p>
     * A value is the one of the item when it overrides the definition's ({@link Item#isOverridden(String)}). A number
     * is written without decimals when it is whole, otherwise rounded half up to at most two decimals, with a period
     * whatever the locale ({@code 4}, {@code 7.5}, {@code 1.33}); a text is written as it is. The describer is
     * immutable and may be shared; each call returns a new unmodifiable list.
     * </p>
     *
     * @param catalog The catalog declaring the qualities and the attributes of the items (never {@code null}).
     * @return The default describer.
     * @throws IllegalArgumentException If the catalog is {@code null}.
     */
    static ItemDescriber createDefault(ItemCatalog catalog)
    {
        return new CatalogDescriber(catalog, CatalogDescriber.CATALOG_TEXTS);
    }

    /**
     * Returns the default describer of the items of a catalog, with the texts of a game: the order and the colors of
     * the lines are those of {@link #createDefault(ItemCatalog)}. Immutable, it may be shared as far as the texts may.
     *
     * @param catalog The catalog declaring the qualities and the attributes of the items (never {@code null}).
     * @param texts The texts of the items, asked at each description (never {@code null}).
     * @return The describer.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    static ItemDescriber createDefault(ItemCatalog catalog, ItemTexts texts)
    {
        return new CatalogDescriber(catalog, texts);
    }

    /**
     * Describes an item.
     *
     * @param item The item (never {@code null}).
     * @return The lines, in their order (never {@code null}).
     * @throws IllegalArgumentException If the item is {@code null}, or the describer cannot describe it (the default
     *             one: its definition names a quality or an attribute its catalog does not declare).
     */
    List<DescriptionLine> describe(Item item);
}
