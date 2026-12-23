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
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Finds the changed documents the problem of a file comes from (ADR-0495, ADR-0496): the file is checked again with the
 * content of the changed documents in the place of their files, all of them, then without each in turn. The documents
 * kept are those without which the file is refused: saving them, and them alone, leaves the file without problem.
 */
final class UnsavedCauses
{
    /**
     * Finds the documents the problem comes from; one check, then one per document, none without document.
     *
     * @param changed The changed documents, of the same resources as the file with the problem; itself among them only
     *            when its own changes are not saved.
     * @param accepted Checks the file with the documents given by key as edited, the other files read from the disk;
     *            {@code true} if it has no problem.
     * @return The files of the documents, in the order given; a new list, empty if the problem stays with every
     *         document, or if the file has none.
     */
    static List<File> find(List<OpenedFile> changed, Predicate<Function<ResourceKey, byte[]>> accepted)
    {
        final Map<ResourceKey, byte[]> kept = new HashMap<>();
        for (final OpenedFile file : changed)
        {
            kept.put(file.getDocument().getKey(), file.getDocument().toBytes());
        }
        final List<File> causes = new ArrayList<>();
        if (!kept.isEmpty() && accepted.test(kept::get))
        {
            for (final OpenedFile file : changed)
            {
                final ResourceKey key = file.getDocument().getKey();
                final byte[] content = kept.remove(key);
                if (!accepted.test(kept::get))
                {
                    kept.put(key, content);
                    causes.add(file.getFile());
                }
            }
        }
        return causes;
    }

    /**
     * Private constructor.
     */
    private UnsavedCauses()
    {
        throw new UnsupportedOperationException();
    }
}
