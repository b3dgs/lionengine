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
package com.b3dgs.lionengine.classlib.web.java.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.StringJoiner;

import org.junit.jupiter.api.Test;

/**
 * Test the joiner of the web against the one of the JDK (ADR-0545).
 */
final class TStringJoinerTest
{
    /**
     * Without text, with one and with several: the same text and length as the JDK gives.
     */
    @Test
    void testSameAsJdk()
    {
        final StringJoiner expected = new StringJoiner(", ", "[", "]");
        final TStringJoiner joiner = new TStringJoiner(", ", "[", "]");
        assertEquals(expected.toString(), joiner.toString());
        for (final String text : new String[]
        {
            "a", "", null, "long text"
        })
        {
            expected.add(text);
            joiner.add(text);
            assertEquals(expected.toString(), joiner.toString());
            assertEquals(expected.length(), joiner.length());
        }
        assertEquals("a-b", new TStringJoiner("-").add("a").add("b").toString());
    }

    /**
     * The text of an empty joiner is given until a text is added.
     */
    @Test
    void testEmptyValue()
    {
        final TStringJoiner joiner = new TStringJoiner(",", "(", ")").setEmptyValue("none");
        assertEquals("none", joiner.toString());
        assertEquals("(a)", joiner.add("a").toString());
        assertThrows(NullPointerException.class, () -> new TStringJoiner(null));
        assertThrows(NullPointerException.class, () -> joiner.setEmptyValue(null));
    }
}
