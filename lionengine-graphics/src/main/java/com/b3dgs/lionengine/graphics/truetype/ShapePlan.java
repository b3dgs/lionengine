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
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The lookups of the features of a script, in the order they are applied: stage after stage, those of the features of a
 * stage together in the order of the font.
 */
final class ShapePlan
{
    /** The table, {@code null} for a font without rules. */
    private final ShapeTable table;
    /** The engine, {@code null} for a font without rules. */
    private final ShapeEngine engine;
    /** The lookups and the actions, in order. */
    private final List<ShapeAction> actions = new ArrayList<>();
    /** The lookups of the stage being filled. */
    private final Map<Integer, ShapeStep> stage = new TreeMap<>();
    /** The lookups of every stage. */
    private final BitSet used = new BitSet();
    /** {@code true} to look at one syllable only. */
    private boolean inSyllable;

    /**
     * Creates a plan without feature.
     *
     * @param table The table, {@code null} for a font without rules.
     * @param engine The engine, {@code null} for a font without rules.
     */
    ShapePlan(ShapeTable table, ShapeEngine engine)
    {
        super();

        this.table = table;
        this.engine = engine;
    }

    /**
     * Changes what the lookups of the next features look at.
     *
     * @param inSyllable {@code true} for one syllable only.
     */
    void setInSyllable(boolean inSyllable)
    {
        this.inSyllable = inSyllable;
    }

    /**
     * Tells whether the font has a feature.
     *
     * @param feature The feature.
     * @return {@code true} if it does.
     */
    boolean has(String feature)
    {
        return table != null && !table.getLookups(feature).isEmpty();
    }

    /**
     * Adds features to the stage.
     *
     * @param mask The bit of the glyphs that take them.
     * @param overNonJoiners {@code true} to skip a character that forbids to join.
     * @param overJoiners {@code true} to skip a character that makes join.
     * @param features The features.
     */
    void add(int mask, boolean overNonJoiners, boolean overJoiners, String... features)
    {
        if (table != null)
        {
            for (final String feature : features)
            {
                final BitSet lookups = table.getLookups(feature);
                used.or(lookups);
                for (int i = lookups.nextSetBit(0); i >= 0; i = lookups.nextSetBit(i + 1))
                {
                    final ShapeLookup lookup = table.getLookup(i);
                    stage.merge(Integer.valueOf(i),
                                new ShapeStep(lookup, mask, overNonJoiners, overJoiners, inSyllable),
                                ShapeStep::merge);
                }
            }
        }
    }

    /**
     * Ends the stage: the next features are applied after those added until now.
     */
    void end()
    {
        for (final ShapeStep step : stage.values())
        {
            actions.add(buffer -> engine.apply(buffer, step));
        }
        stage.clear();
    }

    /**
     * Ends the stage, and changes the glyphs after it.
     *
     * @param action The change.
     */
    void end(ShapeAction action)
    {
        end();
        actions.add(action);
    }

    /**
     * Applies the stages.
     *
     * @param buffer The glyphs.
     */
    void apply(ShapeBuffer buffer)
    {
        for (int i = 0; i < actions.size(); i++)
        {
            actions.get(i).run(buffer);
        }
    }

    /**
     * Returns the lookups of every stage.
     *
     * @return The lookups.
     */
    BitSet getUsed()
    {
        return used;
    }
}
