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
package com.b3dgs.lionengine.editor.swing;

import java.io.File;
import java.util.function.Supplier;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The file of the level of a tab, as the drawings of the game read it (ADR-0449): the key of the level file and its
 * resources as edited.
 *
 * @param key The key of the level file.
 * @param resources Gives new resources of the level file as edited, the documents of its folder giving their bytes.
 */
record LevelSource(ResourceKey key, Supplier<Resources> resources)
{
    /**
     * Returns the source of a level file of the workspace.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The source: the key of its document, its resources as edited.
     * @throws IllegalStateException If the file is not opened.
     */
    static LevelSource of(Workspace workspace, File file)
    {
        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalStateException("Level file not opened: " + file);
        }
        return new LevelSource(document.getKey(), () -> workspace.getEditedResources(file));
    }
}
