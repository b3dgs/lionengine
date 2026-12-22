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
package com.b3dgs.lionengine.edit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the size of what the {@code copy} operations of a group add: bounded by the largest document before the
 * copies are made, so that a group cannot exhaust the memory (ADR-0468).
 */
final class CopyLimitTest
{
    /** Key of the document. */
    private static final ResourceKey KEY = new ResourceKey("data/doc.json");
    /** Edit format of the document, whose check accepts everything. */
    private static final EditFormat FORMAT = new EditFormat("t", null, (root, resources, key) ->
    {
        // Accepts every content: this test checks the operations only.
    });
    /** Copies enough to multiply the document by a thousand million. */
    private static final int DOUBLINGS = 30;

    /**
     * Opens the document.
     *
     * @return The document, holding an object of one integer.
     */
    private static EditDocument open()
    {
        final String text = EditTesting.quote("{'format': 't', 'version': 1, 'a': {'n': 1}}");
        return EditDocument.open(text.getBytes(StandardCharsets.UTF_8), KEY, FORMAT, new Resources());
    }

    /**
     * Creates a group whose copies each double an object, copied into itself.
     *
     * @param count The number of copies.
     * @return The group.
     */
    private static OperationGroup doublings(int count)
    {
        final List<Operation> copies = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            copies.add(Operation.copy("/a", "/a/c" + i));
        }
        return new OperationGroup(copies);
    }

    /**
     * The first copy that passes the largest document is refused, before it is made, and changes nothing.
     */
    @Test
    void testRefused()
    {
        final EditDocument document = open();
        final String hash = document.getHash();
        final OperationGroup group = doublings(DOUBLINGS);

        final DefinitionException error = assertThrows(DefinitionException.class, () -> document.apply(group));

        assertTrue(error.getMessage().startsWith("Operation "), error.getMessage());
        assertTrue(error.getMessage().contains("(copy): the copies are larger than a document"), error.getMessage());
        assertEquals(hash, document.getHash());
        assertEquals(0, document.getRevision());
    }

    /**
     * Copies that stay below the limit apply.
     */
    @Test
    void testAccepted()
    {
        final EditDocument document = open();
        document.apply(doublings(4));

        assertEquals(5, document.getRoot().get("a").asObject().size());
        assertEquals(1, document.getRevision());
    }
}
