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
package com.b3dgs.lionengine.edit.live;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The live reloader of a format: updates what the game built from a file when its document changed (ADR-0335 decision
 * 2, REQ-EDIT-004).
 *
 * <p>
 * Registered on a {@link LiveEditor} for the name of a format ({@link LiveEditor#register(String, LiveReloader)}), it
 * is called on the runtime thread at the start of a turn, before any step, each time a group, an undo or a redo
 * changed a document of that format. It reads the new content with the engine reader of the format, from the root of
 * the document ({@link EditDocument#getRoot()}) or, for a loader that takes resources and a key, through resources
 * that serve the file as edited ({@link EditDocument#over}), and updates the objects of the game built from the file
 * of the document; a document of a file it knows nothing of is left alone. What the game builds later reads the edited
 * file through {@link LiveEditor#getProvider()}. A game registers the reloaders of its own formats;
 * {@link ParticleReloader}, {@link ObjectReloader}, {@link SheetReloader}, {@link BackgroundReloader},
 * {@link WaterReloader}, {@link LevelReloader} and {@link PagesReloader} are those of the particles, of the object
 * definitions, of the sprite sheets, of the backgrounds, of the waters, of the levels and of the interface pages.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface LiveReloader
{
    /**
     * Updates what was built from the file of a document that just changed.
     *
     * @param document The document, changed and checked (never {@code null}); read during the call.
     * @throws DefinitionException If the engine reader refuses the new content; reported by the editor.
     * @throws ResourceException If a resource the reader needs cannot be read; reported by the editor.
     * @throws IllegalArgumentException If an object of the game cannot take the new content; reported by the editor.
     */
    void reload(EditDocument document);
}
