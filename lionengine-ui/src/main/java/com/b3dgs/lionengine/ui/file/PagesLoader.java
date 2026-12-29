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
package com.b3dgs.lionengine.ui.file;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads files of pages ({@link PagesDefinition}) from the resources (REQ-UI-010, ADR-0594).
 *
 * <p>
 * Holds no state between two readings. Runtime thread, or a loading thread with its own loader.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesLoader
{
    /** The resources. */
    private final Resources resources;
    /** Reads the JSON. */
    private final JsonReader reader;

    /**
     * Creates a loader with a reader of its own.
     *
     * @param resources The resources (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public PagesLoader(Resources resources)
    {
        super();
        Checks.notNull(resources, "Resources");
        this.resources = resources;
        reader = new JsonReader();
    }

    /**
     * Reads a file of pages.
     *
     * @param key The key of the file (never {@code null}).
     * @return The pages.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not a valid file of pages.
     */
    public PagesDefinition load(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return PagesDefinition.read(resources.readJson(key, reader));
    }
}
