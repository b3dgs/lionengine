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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The check of a format: the engine's own reader of the format, run on a document before it opens and before each
 * group applies (ADR-0332 decision 3, ADR-0341 decision 3, ADR-0344).
 *
 * <p>
 * An implementation calls the reader of the format and lets its {@link DefinitionException} out, the error of
 * REQ-DEF-002 at the first faulty value; what the reader returns is not kept. A reader of a root reads {@code root},
 * for example {@code (root, resources, key) -> ObjectDefinition.read(root, registry)}; a reader that loads its file
 * through the resources reads the key, which the resources serve with the content to check first, for example
 * {@code (root, resources, key) -> new ParticleLoader(resources).load(key)}. The editor never re-implements a rule of
 * the engine (ADR-0330 decision 2).
 * </p>
 *
 * <p>
 * Called on the thread that opens the document or applies the group.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface DocumentCheck
{
    /**
     * Checks the content of a document.
     *
     * @param root The root of the content to check, read from its bytes with the key as source (never {@code null}).
     * @param resources The resources of the game, which serve the bytes of the content to check under {@code key}
     *            first; read only (never {@code null}).
     * @param key The resource key of the document (never {@code null}).
     * @throws DefinitionException If the content is not a valid file of the format, located at the faulty value.
     */
    void check(JsonValue root, Resources resources, ResourceKey key);
}
