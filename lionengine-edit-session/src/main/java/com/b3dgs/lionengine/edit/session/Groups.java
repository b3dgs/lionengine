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

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;

/**
 * The texts of the journals and groups of the session: a group travels as a journal of one group.
 */
final class Groups
{
    /** Source of a group text, in the messages of its refusal. */
    static final String SOURCE_GROUP = "session group";
    /** Source of a journal text, in the messages of its refusal. */
    static final String SOURCE_JOURNAL = "session journal";

    /**
     * Returns the text of one group.
     *
     * @param group The group.
     * @return The UTF-8 bytes of a journal holding the group only.
     */
    static byte[] toBytes(JournalGroup group)
    {
        final Journal journal = new Journal();
        journal.add(group);
        return journal.toBytes();
    }

    /**
     * Returns the text of groups.
     *
     * @param groups The groups, in order.
     * @return The UTF-8 bytes of a journal holding them.
     */
    static byte[] toBytes(List<JournalGroup> groups)
    {
        final Journal journal = new Journal();
        for (int i = 0; i < groups.size(); i++)
        {
            journal.add(groups.get(i));
        }
        return journal.toBytes();
    }

    /**
     * Reads the text of one group.
     *
     * @param bytes The UTF-8 bytes of a journal of one group.
     * @return The group.
     * @throws DefinitionException If the text is not a journal of one group.
     */
    static JournalGroup read(byte[] bytes)
    {
        final Journal journal = Journal.read(bytes, SOURCE_GROUP);
        if (journal.size() != 1)
        {
            throw new DefinitionException("A group text holds " + journal.size() + " groups",
                                          SOURCE_GROUP,
                                          DefinitionException.UNKNOWN,
                                          DefinitionException.UNKNOWN,
                                          "");
        }
        return journal.get(0);
    }

    /**
     * Returns the reason a text of the session was refused, told to the other side instead of thrown.
     *
     * @param refusal The exception of the reader.
     * @return Its message.
     */
    static String reason(RuntimeException refusal)
    {
        return refusal.getMessage();
    }

    /**
     * Private constructor.
     */
    private Groups()
    {
        throw new UnsupportedOperationException();
    }
}
