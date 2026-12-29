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
 * The scripts of a font that need rules to be drawn, among those of the characters chosen.
 */
final class FontScripts
{
    /** Number of a character of no such script. */
    static final int NONE = -1;

    /** The blocks of characters: the first one, the last one, the script. */
    private static final int[] BLOCKS =
    {
        0x0590, 0x05FF, 0, 0x0600, 0x06FF, 1, 0x0750, 0x077F, 1, 0x0870, 0x08FF, 1, 0x0900, 0x097F, 2, 0xA8E0, 0xA8FF, 2
    };
    /** Values of a block. */
    private static final int BLOCK = 3;
    /** Number of scripts. */
    private static final int COUNT = 3;

    /**
     * Returns the script of a character.
     *
     * @param character The character.
     * @return Its number, {@link #NONE} for a character drawn as it is.
     */
    static int getScript(char character)
    {
        int script = NONE;
        for (int i = 0; i < BLOCKS.length && script == NONE; i += BLOCK)
        {
            if (character >= BLOCKS[i] && character <= BLOCKS[i + 1])
            {
                script = BLOCKS[i + 2];
            }
        }
        return script;
    }

    /** The rules of each script, {@code null} for one not chosen. */
    private final ScriptShaper[] shapers = new ScriptShaper[COUNT];
    /** The characters drawn with the rules. */
    private final BitSet characters = new BitSet();

    /**
     * Reads the rules of the scripts of the characters chosen.
     *
     * @param font The font.
     * @param chosen The characters chosen, which the font has.
     */
    FontScripts(TrueTypeFont font, String chosen)
    {
        super();

        final ShapeFont shape = new ShapeFont(font);
        for (int i = 0; i < chosen.length(); i++)
        {
            final char character = chosen.charAt(i);
            final int script = getScript(character);
            if (script != NONE)
            {
                characters.set(character);
                if (shapers[script] == null)
                {
                    shapers[script] = create(shape, script);
                }
            }
        }
        if (!characters.isEmpty())
        {
            characters.set(ShapeBuffer.NON_JOINER);
            characters.set(ShapeBuffer.JOINER);
        }
    }

    /**
     * Creates the rules of a script.
     *
     * @param font The font.
     * @param script The script.
     * @return The rules.
     */
    private static ScriptShaper create(ShapeFont font, int script)
    {
        return switch (script)
        {
            case 0 -> new HebrewShaper(font);
            case 1 -> new ArabicShaper(font);
            default -> new HindiShaper(font);
        };
    }

    /**
     * Tells whether a character is drawn with the rules.
     *
     * @param character The character.
     * @return {@code true} if it is.
     */
    boolean has(char character)
    {
        return characters.get(character);
    }

    /**
     * Returns the rules of a script.
     *
     * @param script The script of a character drawn with the rules.
     * @return The rules.
     */
    ScriptShaper get(int script)
    {
        return shapers[script];
    }

    /**
     * Returns the characters chosen of a script.
     *
     * @param script The script.
     * @return The characters.
     */
    private BitSet getCodes(int script)
    {
        final BitSet codes = new BitSet();
        for (int code = characters.nextSetBit(0); code >= 0; code = characters.nextSetBit(code + 1))
        {
            if (getScript((char) code) == script)
            {
                codes.set(code);
            }
        }
        return codes;
    }

    /**
     * Returns the glyphs that the rules may give from the characters chosen, with those of the characters.
     *
     * @param font The font.
     * @return The glyphs, empty without such a script.
     */
    BitSet getGlyphs(TrueTypeFont font)
    {
        final BitSet all = new BitSet();
        for (int script = 0; script < COUNT; script++)
        {
            if (shapers[script] != null)
            {
                final BitSet codes = getCodes(script);
                codes.set(ShapeBuffer.NON_JOINER);
                codes.set(ShapeBuffer.JOINER);
                shapers[script].getOrder().close(codes);
                final BitSet glyphs = new BitSet();
                codes.stream()
                     .map(code -> font.getGlyph((char) code))
                     .filter(glyph -> glyph != CharacterMap.MISSING)
                     .forEach(glyphs::set);
                shapers[script].close(glyphs);
                all.or(glyphs);
            }
        }
        return all;
    }
}
