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
package com.b3dgs.lionengine.edit.session;

import java.util.Arrays;
import java.util.Objects;

/**
 * A part of a text of the session: the hello, the journal of the run or a group, as UTF-8 bytes of JSON.
 *
 * @param transfer The number of the transfer, counted by its sender from 1.
 * @param kind The kind of the text.
 * @param number The number of the group of the editor, {@code 0} for any other text.
 * @param index The index of the part, from 0.
 * @param count The parts of the text.
 * @param bytes The bytes of the part, owned by the part, not copied.
 */
record Part(int transfer, int kind, int number, int index, int count, byte[] bytes)
{
    /** Kind of the hello of the game. */
    static final int HELLO = 0;
    /** Kind of the journal of the run. */
    static final int JOURNAL = 1;
    /** Kind of a group. */
    static final int GROUP = 2;
    /** Last kind. */
    static final int LAST_KIND = GROUP;

    @Override
    public boolean equals(Object object)
    {
        return object instanceof Part other
               && transfer == other.transfer
               && kind == other.kind
               && number == other.number
               && index == other.index
               && count == other.count
               && Arrays.equals(bytes, other.bytes);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(Integer.valueOf(transfer),
                            Integer.valueOf(kind),
                            Integer.valueOf(number),
                            Integer.valueOf(index),
                            Integer.valueOf(count),
                            Integer.valueOf(Arrays.hashCode(bytes)));
    }

    @Override
    public String toString()
    {
        return "Part[transfer=" + transfer + ", kind=" + kind + ", number=" + number + ", index=" + index + ", count="
               + count + ", bytes=" + bytes.length + "]";
    }
}
