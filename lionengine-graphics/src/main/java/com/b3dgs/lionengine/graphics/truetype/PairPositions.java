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
package com.b3dgs.lionengine.graphics.truetype;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The kerning of the OpenType fonts: the rules of the feature {@code kern} of the {@code GPOS} table, of every script
 * the font has, in its default language.
 *
 * <p>
 * The rules are in lookups. In a lookup, the first rule about a pair gives its amount; the amounts of the lookups add
 * up.
 * </p>
 */
final class PairPositions implements KerningSource
{
    /** Feature of the kerning. */
    private static final String KERNING = "kern";
    /** Offset of the list of the scripts. */
    private static final int SCRIPTS = 4;
    /** Offset of the list of the features. */
    private static final int FEATURES = 6;
    /** Offset of the list of the lookups. */
    private static final int LOOKUPS = 8;
    /** Bytes of a record, a tag then an offset. */
    private static final int RECORD = 6;
    /** Offset of the position in a record. */
    private static final int RECORD_OFFSET = 4;
    /** Offset of the number of features of a language. */
    private static final int LANGUAGE_FEATURES = 4;
    /** Feature that a language always has, none. */
    private static final int NO_FEATURE = 0xFFFF;
    /** Kind of a lookup of pairs. */
    private static final int KIND_PAIRS = 2;
    /** Kind of a lookup whose rules are elsewhere in the table. */
    private static final int KIND_EXTENSION = 9;
    /** Offset of the place of a rule that is elsewhere. */
    private static final int EXTENSION_OFFSET = 4;
    /** Offset of the number of rules of a lookup. */
    private static final int RULES = 4;

    /**
     * Returns the number of features of a language, the one it always has included.
     *
     * @param language The language.
     * @return The number of values from {@code 2} on.
     */
    private static int getFeatureCount(FontData language)
    {
        return language.getUnsigned(LANGUAGE_FEATURES);
    }

    /** The table. */
    private final FontData table;
    /** The rules of each lookup. */
    private final List<List<PairRule>> groups = new ArrayList<>();

    /**
     * Reads the rules.
     *
     * @param table The {@code GPOS} table.
     */
    PairPositions(FontData table)
    {
        super();

        this.table = table;
        final Set<Integer> used = new TreeSet<>();
        final FontData scripts = table.getRest(table.getUnsigned(SCRIPTS));
        final int count = scripts.getUnsigned(0);
        for (int i = 0; i < count; i++)
        {
            final FontData script = scripts.getRest(scripts.getUnsigned(2 + i * RECORD + RECORD_OFFSET));
            final int language = script.getUnsigned(0);
            if (language != 0)
            {
                addLanguage(script.getRest(language), used);
            }
        }
        final FontData list = table.getRest(table.getUnsigned(LOOKUPS));
        for (final Integer lookup : used)
        {
            addLookup(list.getRest(list.getUnsigned(2 + lookup.intValue() * 2)));
        }
    }

    /**
     * Tells whether the font has kerning here.
     *
     * @return {@code true} if there is at least one rule.
     */
    boolean hasRules()
    {
        return !groups.isEmpty();
    }

    @Override
    public boolean isFirst(int first)
    {
        boolean covered = false;
        for (int i = 0; i < groups.size() && !covered; i++)
        {
            final List<PairRule> rules = groups.get(i);
            for (int j = 0; j < rules.size() && !covered; j++)
            {
                covered = rules.get(j).covers(first);
            }
        }
        return covered;
    }

    @Override
    public int getKerning(int first, int second)
    {
        int amount = 0;
        for (int i = 0; i < groups.size(); i++)
        {
            amount += getKerning(groups.get(i), first, second);
        }
        return amount;
    }

    /**
     * Returns the amount a lookup gives to a pair.
     *
     * @param rules The rules of the lookup.
     * @param first The first glyph.
     * @param second The second glyph.
     * @return The amount of the first rule about the pair, {@code 0} without one.
     */
    private static int getKerning(List<PairRule> rules, int first, int second)
    {
        int amount = 0;
        int position = -1;
        for (int i = 0; i < rules.size() && position < 0; i++)
        {
            final PairRule rule = rules.get(i);
            position = rule.find(first, second);
            if (position >= 0)
            {
                amount = rule.getAdvance(position);
            }
        }
        return amount;
    }

    /**
     * Adds the lookups of the kerning of a language.
     *
     * @param language The language.
     * @param used The lookups, completed.
     */
    private void addLanguage(FontData language, Set<Integer> used)
    {
        final FontData features = table.getRest(table.getUnsigned(FEATURES));
        final int count = getFeatureCount(language);
        for (int i = -1; i < count; i++)
        {
            final int index = i < 0 ? language.getUnsigned(2) : language.getUnsigned(LANGUAGE_FEATURES + 2 + i * 2);
            if (index != NO_FEATURE)
            {
                final int entry = 2 + index * RECORD;
                if (KERNING.equals(FontTables.readTag(features, entry)))
                {
                    addFeature(features.getRest(features.getUnsigned(entry + RECORD_OFFSET)), used);
                }
            }
        }
    }

    /**
     * Adds the lookups of a feature.
     *
     * @param feature The feature.
     * @param used The lookups, completed.
     */
    private static void addFeature(FontData feature, Set<Integer> used)
    {
        final int count = feature.getUnsigned(2);
        for (int i = 0; i < count; i++)
        {
            used.add(Integer.valueOf(feature.getUnsigned(2 + 2 + i * 2)));
        }
    }

    /**
     * Adds the rules of a lookup, if it is one of pairs.
     *
     * @param lookup The lookup.
     */
    private void addLookup(FontData lookup)
    {
        final int kind = lookup.getUnsigned(0);
        final int count = lookup.getUnsigned(RULES);
        final List<PairRule> rules = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            final FontData rule = lookup.getRest(lookup.getUnsigned(RULES + 2 + i * 2));
            if (kind == KIND_PAIRS)
            {
                rules.add(new PairRule(rule));
            }
            else if (kind == KIND_EXTENSION && rule.getUnsigned(2) == KIND_PAIRS)
            {
                rules.add(new PairRule(rule.getRest(rule.getSize(EXTENSION_OFFSET))));
            }
        }
        if (!rules.isEmpty())
        {
            groups.add(rules);
        }
    }
}
