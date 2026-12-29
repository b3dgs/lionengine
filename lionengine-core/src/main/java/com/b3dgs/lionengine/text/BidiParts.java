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
package com.b3dgs.lionengine.text;

import java.util.Arrays;

/**
 * Parts of a paragraph with a direction of their own: the rules X1 to X8 of the bidirectional algorithm. It holds the
 * class and the level of each character for the rules that follow.
 */
final class BidiParts
{
    /** Greatest level of a part. */
    private static final int MAX_LEVEL = 125;
    /** Entries of the stack of the parts. */
    private static final int STACK = MAX_LEVEL + 2;

    /**
     * Tells whether a class starts or ends an isolated part.
     *
     * @param type The class.
     * @return {@code true} if it does.
     */
    static boolean isIsolate(int type)
    {
        return type >= BidiClasses.LRI;
    }

    /** Class of each character, as in the text. */
    private byte[] originals;
    /** Class of each character, changed by the rules. */
    private byte[] types;
    /** Level of each character, from the parts alone. */
    private byte[] levels;
    /** Level each character ends with. */
    private byte[] results;
    /** For the start of an isolated part, its end, else {@code -1}. */
    private int[] matches;
    /** Starts of isolated parts not ended yet. */
    private int[] opened;
    /** Level of each part not ended yet. */
    private final byte[] stackLevels = new byte[STACK];
    /** Class the letters of each part take, {@code -1} for their own. */
    private final int[] stackTypes = new int[STACK];
    /** Whether each part is an isolated one. */
    private final boolean[] stackIsolates = new boolean[STACK];
    /** Index of the last part not ended. */
    private int top;
    /** Isolated parts too deep to have a level. */
    private int deepIsolates;
    /** Other parts too deep to have a level. */
    private int deepParts;
    /** Number of characters of the paragraph. */
    private int end;
    /** Isolated parts not ended. */
    private int isolates;

    /**
     * Creates the parts.
     *
     * @param size The number of characters.
     */
    BidiParts(int size)
    {
        super();
        grow(size);
    }

    /**
     * Makes room for a paragraph.
     *
     * @param size The number of characters.
     */
    void grow(int size)
    {
        originals = new byte[size];
        types = new byte[size];
        levels = new byte[size];
        results = new byte[size];
        matches = new int[size];
        opened = new int[size];
    }

    /**
     * Reads a paragraph.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param length Its number of characters.
     * @param base The level of the paragraph.
     */
    void read(CharSequence text, int start, int length, int base)
    {
        end = length;
        readTypes(text, start, length);
        matchIsolates(length);
        top = 0;
        deepIsolates = 0;
        deepParts = 0;
        isolates = 0;
        stackLevels[0] = (byte) base;
        stackTypes[0] = -1;
        stackIsolates[0] = false;
        for (int i = 0; i < length; i++)
        {
            levels[i] = stackLevels[top];
            if (types[i] == BidiClasses.B)
            {
                levels[i] = (byte) base;
            }
            else if (types[i] >= BidiClasses.LRE)
            {
                readPart(text, start, i);
            }
            else if (types[i] != BidiClasses.BN)
            {
                override(i);
            }
        }
    }

    /**
     * Reads a character that starts or ends a part.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param index The character.
     */
    private void readPart(CharSequence text, int start, int index)
    {
        switch (types[index])
        {
            case BidiClasses.PDI -> endIsolate(index);
            case BidiClasses.PDF -> endPart();
            case BidiClasses.LRI, BidiClasses.RLI, BidiClasses.FSI -> startIsolate(text, start, index);
            default -> startPart(index);
        }
    }

    /**
     * Reads the class of each character. Both halves of a character of two have its class.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param length Its number of characters.
     */
    private void readTypes(CharSequence text, int start, int length)
    {
        int i = 0;
        while (i < length)
        {
            final int codePoint = Character.codePointAt(text, start + i);
            final byte type = (byte) BidiClasses.get(codePoint);
            final int next = Math.min(length, i + Character.charCount(codePoint));
            Arrays.fill(types, i, next, type);
            i = next;
        }
        System.arraycopy(types, 0, originals, 0, length);
    }

    /**
     * Finds the end of each isolated part.
     *
     * @param length The number of characters.
     */
    private void matchIsolates(int length)
    {
        int count = 0;
        for (int i = 0; i < length; i++)
        {
            matches[i] = -1;
            if (types[i] == BidiClasses.PDI && count > 0)
            {
                count--;
                matches[opened[count]] = i;
            }
            else if (isIsolate(types[i]) && types[i] != BidiClasses.PDI)
            {
                opened[count] = i;
                count++;
            }
        }
    }

    /**
     * Gives a character the class of its part, if the part changes the letters.
     *
     * @param index The character.
     */
    private void override(int index)
    {
        if (stackTypes[top] >= 0)
        {
            types[index] = (byte) stackTypes[top];
        }
    }

    /**
     * Returns the level of a part inside the current one.
     *
     * @param right {@code true} for a right-to-left part.
     * @return The next odd or even level.
     */
    private int getInner(boolean right)
    {
        final int level = stackLevels[top] + 1;
        return level % 2 != 0 == right ? level : level + 1;
    }

    /**
     * Adds a part to the stack.
     *
     * @param level Its level.
     * @param type The class its letters take, {@code -1} for their own.
     * @param isolate Whether it is an isolated one.
     */
    private void push(int level, int type, boolean isolate)
    {
        top++;
        stackLevels[top] = (byte) level;
        stackTypes[top] = type;
        stackIsolates[top] = isolate;
    }

    /**
     * Starts a part that is not isolated.
     *
     * @param index The character that starts it.
     */
    private void startPart(int index)
    {
        final int type = types[index];
        final int level = getInner(type == BidiClasses.RLE || type == BidiClasses.RLO);
        if (level <= MAX_LEVEL && deepIsolates == 0 && deepParts == 0)
        {
            final int letters = switch (type)
            {
                case BidiClasses.LRO -> BidiClasses.L;
                case BidiClasses.RLO -> BidiClasses.R;
                default -> -1;
            };
            push(level, letters, false);
        }
        else if (deepIsolates == 0)
        {
            deepParts++;
        }
    }

    /**
     * Ends the last part that is not isolated.
     */
    private void endPart()
    {
        if (deepParts > 0 && deepIsolates == 0)
        {
            deepParts--;
        }
        else if (deepIsolates == 0 && top > 0 && !stackIsolates[top])
        {
            top--;
        }
    }

    /**
     * Starts an isolated part.
     *
     * @param text The text.
     * @param start The first index of the paragraph.
     * @param index The character that starts it.
     */
    private void startIsolate(CharSequence text, int start, int index)
    {
        boolean right = types[index] == BidiClasses.RLI;
        if (types[index] == BidiClasses.FSI)
        {
            final int last = matches[index] < 0 ? end : matches[index];
            right = BidiLevels.isRightToLeft(text, start + index + 1, start + last);
        }
        override(index);
        final int level = getInner(right);
        if (level <= MAX_LEVEL && deepIsolates == 0 && deepParts == 0)
        {
            isolates++;
            push(level, -1, true);
        }
        else
        {
            deepIsolates++;
        }
    }

    /**
     * Ends the last isolated part, and the parts inside it.
     *
     * @param index The character that ends it.
     */
    private void endIsolate(int index)
    {
        if (deepIsolates > 0)
        {
            deepIsolates--;
        }
        else if (isolates > 0)
        {
            deepParts = 0;
            while (!stackIsolates[top])
            {
                top--;
            }
            top--;
            isolates--;
        }
        levels[index] = stackLevels[top];
        override(index);
    }

    /**
     * Gives the characters without part to play the level of the one before them.
     *
     * @param length The number of characters.
     */
    void fillRemoved(int length)
    {
        for (int i = 0; i < length; i++)
        {
            if (isRemoved(i))
            {
                results[i] = i > 0 ? results[i - 1] : stackLevels[0];
            }
        }
    }

    /**
     * Tells whether a character plays no part in the rules: a mark of a part, or one without effect.
     *
     * @param index The character.
     * @return {@code true} if the rules skip it.
     */
    boolean isRemoved(int index)
    {
        final int type = originals[index];
        return type == BidiClasses.BN || type >= BidiClasses.LRE && type <= BidiClasses.PDF;
    }

    /**
     * Returns the next character that plays a part.
     *
     * @param index The character.
     * @param length The number of characters.
     * @return The next one, {@code -1} for none.
     */
    int getNext(int index, int length)
    {
        int next = index + 1;
        while (next < length && isRemoved(next))
        {
            next++;
        }
        return next < length ? next : -1;
    }

    /**
     * Returns the number of characters of the paragraph.
     *
     * @return The number.
     */
    int getEnd()
    {
        return end;
    }

    /**
     * Returns the level of the character before one.
     *
     * @param index The character.
     * @return The level of the last one that plays a part, the one of the paragraph for none.
     */
    int getLevelBefore(int index)
    {
        int previous = index - 1;
        while (previous >= 0 && isRemoved(previous))
        {
            previous--;
        }
        return previous < 0 ? getBase() : levels[previous];
    }

    /**
     * Returns the end of an isolated part.
     *
     * @param index The character that starts it.
     * @return The character that ends it, {@code -1} for none or for another character.
     */
    int getMatch(int index)
    {
        return matches[index];
    }

    /**
     * Returns the level of the paragraph.
     *
     * @return {@code 0} from left to right, {@code 1} from right to left.
     */
    int getBase()
    {
        return stackLevels[0];
    }

    /**
     * Returns the level of a character from the parts alone.
     *
     * @param index The character.
     * @return Its level, odd from right to left.
     */
    int getLevel(int index)
    {
        return levels[index];
    }

    /**
     * Sets the level a character ends with.
     *
     * @param index The character.
     * @param level Its level.
     */
    void setResult(int index, int level)
    {
        results[index] = (byte) level;
    }

    /**
     * Returns the level a character ends with.
     *
     * @param index The character.
     * @return Its level, odd from right to left.
     */
    int getResult(int index)
    {
        return results[index];
    }

    /**
     * Returns the class of a character in the text.
     *
     * @param index The character.
     * @return Its class.
     */
    int getOriginal(int index)
    {
        return originals[index];
    }

    /**
     * Returns the class of a character after the rules of the parts.
     *
     * @param index The character.
     * @return Its class.
     */
    int getType(int index)
    {
        return types[index];
    }
}
