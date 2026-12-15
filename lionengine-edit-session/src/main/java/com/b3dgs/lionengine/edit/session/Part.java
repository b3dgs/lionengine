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

/**
 * A part of a text of the session: the hello, the journal of the run or a group, as UTF-8 bytes of JSON.
 */
final class Part
{
    /** Kind of the hello of the game. */
    static final int HELLO = 0;
    /** Kind of the journal of the run. */
    static final int JOURNAL = 1;
    /** Kind of a group. */
    static final int GROUP = 2;
    /** Last kind. */
    static final int LAST_KIND = GROUP;

    /** The number of the transfer, counted by its sender from 1. */
    private final int transfer;
    /** The kind of the text. */
    private final int kind;
    /** The number of the group of the editor, {@code 0} for any other text. */
    private final int number;
    /** The index of the part, from 0. */
    private final int index;
    /** The parts of the text. */
    private final int count;
    /** The bytes of the part, owned by the part. */
    private final byte[] bytes;

    /**
     * Creates a part.
     *
     * @param transfer The number of the transfer.
     * @param kind The kind of the text.
     * @param number The number of the group of the editor, {@code 0} for any other text.
     * @param index The index of the part.
     * @param count The parts of the text.
     * @param bytes The bytes of the part, kept.
     */
    Part(int transfer, int kind, int number, int index, int count, byte[] bytes)
    {
        this.transfer = transfer;
        this.kind = kind;
        this.number = number;
        this.index = index;
        this.count = count;
        this.bytes = bytes;
    }

    /**
     * Returns the number of the transfer.
     *
     * @return The number.
     */
    int getTransfer()
    {
        return transfer;
    }

    /**
     * Returns the kind of the text.
     *
     * @return The kind.
     */
    int getKind()
    {
        return kind;
    }

    /**
     * Returns the number of the group.
     *
     * @return The number, {@code 0} for a text that is not a group of the editor.
     */
    int getNumber()
    {
        return number;
    }

    /**
     * Returns the index of the part.
     *
     * @return The index.
     */
    int getIndex()
    {
        return index;
    }

    /**
     * Returns the parts of the text.
     *
     * @return The count.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns the bytes of the part.
     *
     * @return The bytes, not copied.
     */
    byte[] getBytes()
    {
        return bytes;
    }
}
