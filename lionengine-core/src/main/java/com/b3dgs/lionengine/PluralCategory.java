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
package com.b3dgs.lionengine;

/**
 * A plural category of the Unicode CLDR: the form of a text chosen for a count (REQ-L10N-002, ADR-0200).
 *
 * <p>
 * A {@link PluralRule} gives the category of a count in a language; a plural entry of a {@link StringTable} holds one
 * text per category it uses, {@link #OTHER} always among them. A category a language never selects is never read,
 * and a category an entry lacks reads {@link #OTHER}. In a strings file each category is written with its
 * {@linkplain #getName() name}, for example {@code "one"}.
 * </p>
 *
 * @since 11.0.0
 */
public enum PluralCategory
{
    /** The zero form, for example Arabic {@code 0}. */
    ZERO("zero"),
    /** The singular form, for example English {@code 1} or French {@code 0} and {@code 1}. */
    ONE("one"),
    /** The dual form, for example Arabic {@code 2}. */
    TWO("two"),
    /** The paucal form, for example Russian {@code 2} to {@code 4}, {@code 22} to {@code 24}. */
    FEW("few"),
    /** The form of many, for example Russian {@code 5} to {@code 20}, or French whole millions. */
    MANY("many"),
    /** The general form, used by every language and by an entry that lacks the category selected. */
    OTHER("other");

    /** Name in a strings file. */
    private final String name;

    /**
     * Creates a category.
     *
     * @param name The name in a strings file.
     */
    PluralCategory(String name)
    {
        this.name = name;
    }

    /**
     * Returns the name of the category in a strings file: the CLDR keyword, in lower case.
     *
     * @return The name, for example {@code "few"}.
     */
    public String getName()
    {
        return name;
    }
}
