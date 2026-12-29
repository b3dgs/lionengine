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

import java.util.BitSet;

/**
 * Tells which forms a Devanagari font has for the consonants: under the main one, after it, or over the syllable.
 */
final class HindiForms
{
    /** The table, {@code null} for a font without rules. */
    private final ShapeTable table;
    /** {@code true} to refuse the rules that have surroundings. */
    private final boolean alone;
    /** The rule being compared. */
    private final ShapeSequence sequence;
    /** The lookups of the consonants under the main one. */
    private final BitSet under = new BitSet();
    /** The lookups of the consonants after the main one. */
    private final BitSet after = new BitSet();
    /** The lookups of the {@code ra} over the syllable. */
    private final BitSet over = new BitSet();

    /**
     * Creates the forms.
     *
     * @param table The substitutions, {@code null} for a font without rules.
     * @param alone {@code true} to refuse the rules that have surroundings.
     */
    HindiForms(ShapeTable table, boolean alone)
    {
        super();

        this.table = table;
        this.alone = alone;
        sequence = table == null ? null : new ShapeSequence(table.getData());
        if (table != null)
        {
            under.or(table.getLookups("blwf"));
            under.or(table.getLookups("vatu"));
            after.or(table.getLookups("pstf"));
            after.or(table.getLookups("pref"));
            over.or(table.getLookups("rphf"));
        }
    }

    /**
     * Returns the place of a consonant.
     *
     * @param consonant The glyph of the consonant.
     * @param virama The glyph of the sign that removes the vowel.
     * @return The place.
     */
    int getPlace(int consonant, int virama)
    {
        final int place;
        if (is(under, virama, consonant) || is(under, consonant, virama))
        {
            place = HindiLetters.UNDER;
        }
        else if (is(after, virama, consonant) || is(after, consonant, virama))
        {
            place = HindiLetters.AFTER;
        }
        else
        {
            place = HindiLetters.MAIN;
        }
        return place;
    }

    /**
     * Tells whether the font has a form over the syllable for two glyphs.
     *
     * @param first The first glyph.
     * @param second The second glyph.
     * @return {@code true} if it does.
     */
    boolean isOver(int first, int second)
    {
        return is(over, first, second);
    }

    /**
     * Tells whether a lookup would change two glyphs.
     *
     * @param lookups The lookups.
     * @param first The first glyph.
     * @param second The second glyph.
     * @return {@code true} if one would.
     */
    private boolean is(BitSet lookups, int first, int second)
    {
        boolean found = false;
        for (int i = lookups.nextSetBit(0); i >= 0 && !found; i = lookups.nextSetBit(i + 1))
        {
            final ShapeLookup lookup = table.getLookup(i);
            if (lookup.isStart(first))
            {
                for (int j = 0; j < lookup.getCount() && !found; j++)
                {
                    found = isPair(lookup.getKind(), lookup.getRule(j), first, second);
                }
            }
        }
        return found;
    }

    /**
     * Tells whether a rule would change two glyphs.
     *
     * @param kind The kind of the rule.
     * @param rule The offset of the rule.
     * @param first The first glyph.
     * @param second The second glyph.
     * @return {@code true} if it would.
     */
    private boolean isPair(int kind, int rule, int first, int second)
    {
        final boolean chain = kind == GlyphSubstitution.KINDS.chain();
        boolean found = false;
        if (kind == GlyphSubstitution.LIGATURE)
        {
            found = isLigature(rule, first, second);
        }
        else if (chain || kind == GlyphSubstitution.KINDS.sequence())
        {
            sequence.open(rule, chain, first);
            for (int i = 0; i < sequence.getRuleCount() && !found; i++)
            {
                sequence.select(i);
                found = sequence.isPair(first, second, alone);
            }
        }
        return found;
    }

    /**
     * Tells whether a rule of ligatures joins two glyphs.
     *
     * @param rule The offset of the rule.
     * @param first The first glyph.
     * @param second The second glyph.
     * @return {@code true} if it does.
     */
    private boolean isLigature(int rule, int first, int second)
    {
        final FontData data = table.getData();
        final int item = GlyphSet.getCoverage(data, rule + data.getUnsigned(rule + 2), first);
        boolean found = false;
        if (item != GlyphSet.NOT_COVERED)
        {
            sequence.openLigatures(rule + data.getUnsigned(rule + GlyphSubstitution.ITEMS + item * 2));
            for (int i = 0; i < sequence.getRuleCount() && !found; i++)
            {
                sequence.selectLigature(i);
                found = sequence.isPair(first, second, false);
            }
        }
        return found;
    }
}
