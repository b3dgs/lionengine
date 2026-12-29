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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.LdtkEntity;
import com.b3dgs.lionengine.tilemap.LdtkLevel;
import com.b3dgs.lionengine.tilemap.LdtkMapLoader;

/**
 * Reads a level of an LDtk project for an import with the loader of the engine,
 * {@link LdtkMapLoader#load(SheetGroup, ResourceKey, String)} (level-format.md, "Import of Tiled and LDtk"): what it
 * refuses stays refused, with its message.
 *
 * <p>
 * The loader gives the fields of an entity as texts, an {@code EntityRef} as the instance identifier of the entity it
 * names: a field whose text, or one of whose elements, is the identifier of an entity of the level is a reference to
 * another entity, which the level format cannot hold.
 * </p>
 */
final class LdtkImport
{
    /**
     * Reads a level of a project.
     *
     * @param resources The resources of the project.
     * @param key The key of the project, a {@code .ldtk} file.
     * @param level The identifier of the level.
     * @param group The sheet group receiving the sheets of its tilesets.
     * @return The tile maps and their names, and the entities.
     * @throws com.b3dgs.lionengine.DefinitionException If the loader refuses the project or the level.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the project, a level file or an image is missing.
     */
    static SourceLevel read(Resources resources, ResourceKey key, String level, SheetGroup group)
    {
        final LdtkLevel loaded = new LdtkMapLoader(resources).load(group, key, level);
        final List<LdtkEntity> entities = loaded.objects();
        final int count = entities.size();
        final List<SourceObject> read = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final LdtkEntity entity = entities.get(i);
            read.add(new SourceObject(entity.identifier(),
                                      "",
                                      entity.x(),
                                      entity.y(),
                                      entity.width(),
                                      entity.height(),
                                      entity.fields(),
                                      entity.arrays(),
                                      references(loaded, entity)));
        }
        return new SourceLevel(loaded.layers().getNames(),
                               loaded.layers().getMaps(),
                               null,
                               null,
                               Collections.unmodifiableList(read));
    }

    /**
     * Returns the fields of an entity that name another entity of its level.
     *
     * @param level The level.
     * @param entity The entity.
     * @return The names of the fields whose text, or one of whose elements, is the identifier of an entity.
     */
    private static Set<String> references(LdtkLevel level, LdtkEntity entity)
    {
        final Set<String> references = new LinkedHashSet<>();
        for (final Map.Entry<String, String> field : entity.fields().entrySet())
        {
            if (level.hasObject(field.getValue()))
            {
                references.add(field.getKey());
            }
        }
        for (final Map.Entry<String, List<String>> field : entity.arrays().entrySet())
        {
            if (hasObject(level, field.getValue()))
            {
                references.add(field.getKey());
            }
        }
        return Collections.unmodifiableSet(references);
    }

    /**
     * Tells whether an element of an array field is the identifier of an entity.
     *
     * @param level The level.
     * @param elements The texts of the elements.
     * @return {@code true} if one of them names an entity of the level.
     */
    private static boolean hasObject(LdtkLevel level, List<String> elements)
    {
        boolean found = false;
        final int count = elements.size();
        for (int i = 0; !found && i < count; i++)
        {
            found = level.hasObject(elements.get(i));
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private LdtkImport()
    {
        throw new UnsupportedOperationException();
    }
}
