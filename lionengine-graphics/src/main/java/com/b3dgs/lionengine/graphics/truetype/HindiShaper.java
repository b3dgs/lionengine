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

/**
 * Shapes the Devanagari script, of Hindi, Marathi, Nepali and other languages: the letters of a syllable are put in the
 * order they are drawn, joined or put under each other.
 */
final class HindiShaper extends ScriptShaper
{
    /** The {@code ra} that goes over the syllable. */
    static final int OVER = 2;
    /** The consonants before the main one. */
    static final int HALF = 4;
    /** The consonants under the main one. */
    static final int UNDER = 8;
    /** The consonants after the main one. */
    static final int AFTER = 16;

    /** Letters taken apart: the letter with its dot, the letter, the dot. */
    private static final int[] PARTS =
    {
        0x0929, 0x0928, 0x093C, 0x0934, 0x0933, 0x093C, 0x0958, 0x0915, 0x093C, 0x0959, 0x0916, 0x093C, 0x095A, 0x0917,
        0x093C, 0x095B, 0x091C, 0x093C, 0x095C, 0x0921, 0x093C, 0x095D, 0x0922, 0x093C, 0x095E, 0x092B, 0x093C, 0x095F,
        0x092F, 0x093C
    };
    /** Letters put together: the letter with its dot, the letter, the dot. */
    private static final int[] WHOLES =
    {
        0x0929, 0x0928, 0x093C, 0x0931, 0x0930, 0x093C, 0x0934, 0x0933, 0x093C
    };
    /** Script of the fonts made for the first order of the letters. */
    private static final String OLD = "deva";

    /** The order of the marks. */
    private final CharacterOrder order;
    /** The syllables. */
    private final HindiSyllables syllables = new HindiSyllables();
    /** The first order of the letters. */
    private final HindiOrder first;
    /** The last order of the letters. */
    private final HindiFinalOrder last;

    /**
     * Creates a shaper.
     *
     * @param font The font.
     */
    HindiShaper(ShapeFont font)
    {
        super(font, false, "dev2", OLD);

        order = new CharacterOrder(font, PARTS, WHOLES, true);
        final ShapeTable table = getSubstitutions();
        final boolean old = table != null && OLD.equals(table.getScript());
        first = new HindiOrder(font, table, old);
        last = new HindiFinalOrder(font);
        final ShapePlan plan = getPlan();
        plan.setInSyllable(true);
        plan.add(ALL, true, true, "locl", "ccmp");
        plan.end(this::orderFirst);
        addStage(ALL, "nukt");
        addStage(ALL, "akhn");
        addStage(OVER, "rphf");
        addStage(ALL, "rkrf");
        addStage(UNDER, "blwf");
        addStage(AFTER, "abvf");
        addStage(HALF, "half");
        addStage(AFTER, "pstf");
        addStage(ALL, "vatu");
        addStage(ALL, "cjct");
        plan.end(this::orderLast);
        plan.add(ALL, false, false, "pres", "abvs", "blws", "psts", "haln");
        plan.setInSyllable(false);
        plan.add(ALL, true, true, "rlig", "calt", "clig", "rclt");
        plan.end();
    }

    /**
     * Adds a stage of one feature.
     *
     * @param mask The bit of the glyphs that take it.
     * @param feature The feature.
     */
    private void addStage(int mask, String feature)
    {
        getPlan().add(mask, false, false, feature);
        getPlan().end();
    }

    @Override
    void prepare(ShapeBuffer buffer)
    {
        order.apply(buffer, (target, start, end) ->
        {
            // The class of the marks is enough
        });
        getFont().setGlyphs(buffer);
        for (int i = 0; i < buffer.getLength(); i++)
        {
            final int code = buffer.get(i, ShapeBuffer.CODE);
            final int category = HindiLetters.getClass(code);
            buffer.set(i, ShapeBuffer.CATEGORY, category);
            buffer.set(i, ShapeBuffer.PLACE, HindiLetters.getPlace(code, category));
        }
        syllables.cut(buffer);
    }

    @Override
    CharacterOrder getOrder()
    {
        return order;
    }

    /**
     * Puts the letters of each syllable in their first order.
     *
     * @param buffer The glyphs.
     */
    private void orderFirst(ShapeBuffer buffer)
    {
        first.update(buffer);
        int start = 0;
        while (start < buffer.getLength())
        {
            final int end = getSyllableEnd(buffer, start);
            if (buffer.get(start, ShapeBuffer.SYLLABLE) % 2 != 0)
            {
                first.arrange(buffer, start, end);
            }
            start = end;
        }
    }

    /**
     * Puts the letters of each syllable in their last order.
     *
     * @param buffer The glyphs.
     */
    private void orderLast(ShapeBuffer buffer)
    {
        int start = 0;
        while (start < buffer.getLength())
        {
            final int end = getSyllableEnd(buffer, start);
            last.arrange(buffer, start, end);
            start = end;
        }
    }

    /**
     * Returns the end of a syllable.
     *
     * @param buffer The glyphs.
     * @param start The first glyph.
     * @return The glyph after the last one.
     */
    private static int getSyllableEnd(ShapeBuffer buffer, int start)
    {
        final int syllable = buffer.get(start, ShapeBuffer.SYLLABLE);
        int end = start + 1;
        while (end < buffer.getLength() && buffer.get(end, ShapeBuffer.SYLLABLE) == syllable)
        {
            end++;
        }
        return end;
    }
}
