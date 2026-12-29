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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link TextClusters}: the steps of a caret (REQ-TEXT-009).
 */
final class TextClustersTest
{
    /**
     * Checks the steps of a text made of parts, in both directions.
     *
     * @param parts The parts, one step each.
     */
    private static void check(String... parts)
    {
        final String text = String.join("", parts);
        int index = 0;
        for (final String part : parts)
        {
            assertTrue(TextClusters.isEdge(text, index));
            assertEquals(index + part.length(), TextClusters.getNext(text, index));
            assertEquals(index, TextClusters.getPrevious(text, index + part.length()));
            index += part.length();
        }
        assertEquals(index, TextClusters.getNext(text, index));
        assertEquals(0, TextClusters.getPrevious(text, 0));
    }

    /**
     * Letters with their marks, flags, joined pictures and skin tones are one step.
     */
    @Test
    void testSteps()
    {
        check("a", "b", " ", "c");
        check("e\u0301", "a");
        check("\u0628\u064E\u0651", "\u0627");
        check("\u0915\u094D", "\u0937\u093F");
        check("\uD83C\uDDEB\uD83C\uDDF7", "\uD83C\uDDE9\uD83C\uDDEA", "a");
        check("\uD83D\uDC69\u200D\uD83D\uDCBB", "\uD83D\uDC4B\uD83C\uDFFD", "\u2764\uFE0F");
        check(" ", "a");
        assertFalse(TextClusters.isEdge("\uD83D\uDC69", 1));
    }

    /**
     * An index outside the text is refused.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> TextClusters.getNext("a", 2));
        assertThrows(IllegalArgumentException.class, () -> TextClusters.getPrevious("a", -1));
        assertThrows(IllegalArgumentException.class, () -> TextClusters.isEdge(null, 0));
    }
}
