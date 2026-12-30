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
 * Chooses the plural category of a count in one language (REQ-L10N-002, ADR-0200).
 *
 * <p>
 * The engine gives the integer rules of the Unicode CLDR for a listed set of languages through
 * {@link #forLanguage(String)}; a game that ships another language implements this interface itself and gives it to
 * the {@link StringTableBuilder} or to {@link StringTable#read(JsonValue, PluralRule)}. Counts are whole numbers: a
 * negative count takes the category of its absolute value. A rule must give a category for every count, never
 * {@code null}, allocate nothing and keep no state: it may be called on any thread.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface PluralRule
{
    /**
     * Returns the built-in rule of a language, from its language tag (BCP 47, {@code -} or {@code _} between the
     * subtags, any letter case). The whole tag is looked up first, then its first subtag, so {@code pt-PT} has its own
     * rule and {@code fr-CA} takes the rule of {@code fr}. Languages and their categories (CLDR, whole numbers):
     * <ul>
     * <li>{@code ja}, {@code zh}, {@code ko}, {@code vi}, {@code th}, {@code id}, {@code ms}: {@code other} only;</li>
     * <li>{@code en}, {@code de}, {@code nl}, {@code sv}, {@code da}, {@code nb}, {@code nn}, {@code no}, {@code fi},
     * {@code et}, {@code el}, {@code hu}, {@code tr}, {@code bg}: {@code one} for 1, {@code other} otherwise;</li>
     * <li>{@code es}, {@code it}, {@code ca}, {@code pt-PT}: {@code one} for 1, {@code many} for a whole non-zero
     * number of millions, {@code other} otherwise;</li>
     * <li>{@code fr}, {@code pt} (Brazil): {@code one} for 0 and 1, {@code many} for a whole non-zero number of
     * millions, {@code other} otherwise;</li>
     * <li>{@code hi}: {@code one} for 0 and 1, {@code other} otherwise;</li>
     * <li>{@code he}: {@code one} for 1, {@code two} for 2, {@code other} otherwise;</li>
     * <li>{@code ru}, {@code uk}: {@code one} when the last digit is 1 except 11, {@code few} when it is 2 to 4 except
     * 12 to 14, {@code many} otherwise;</li>
     * <li>{@code pl}: {@code one} for 1, {@code few} when the last digit is 2 to 4 except 12 to 14, {@code many}
     * otherwise;</li>
     * <li>{@code cs}, {@code sk}: {@code one} for 1, {@code few} for 2 to 4, {@code other} otherwise;</li>
     * <li>{@code ar}: {@code zero} for 0, {@code one} for 1, {@code two} for 2, {@code few} when the last two digits
     * are 3 to 10, {@code many} when they are 11 to 99, {@code other} otherwise.</li>
     * </ul>
     *
     * @param language The language tag, for example {@code en}, {@code pt-BR} (never {@code null}).
     * @return The rule of the language.
     * @throws IllegalArgumentException If the tag is {@code null}, malformed (empty, or with a character other than an
     *             ASCII letter, a digit, {@code -} and {@code _}) or of a language without a built-in rule.
     */
    static PluralRule forLanguage(String language)
    {
        return CldrPluralRule.find(language);
    }

    /**
     * Returns the category of a count.
     *
     * @param count The count, any whole number; a negative count is read as its absolute value.
     * @return The category (never {@code null}).
     */
    PluralCategory select(long count);
}
