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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;

/**
 * The check of the values of a placed object, given to {@link LevelReader} by its caller (ADR-0380, decision 9 of the
 * level format): the reader of a level knows no definition format, so its caller checks the values of each object
 * against its definition, an object definition file read with the values over it, or the schema of the factory of a
 * registry id, and refuses a wrong value where the level file writes it.
 *
 * <p>
 * Called once for each object of the level, in the order of the file, on the thread of the reader. The values of the
 * object ({@link LevelObject#values()}) are the JSON object of the level file when the object has them, so that an
 * error at a value names the level file, the line, the column and the path; the source is the object of the level
 * file the object is read from, to locate an error about a value it lacks. A check reads; it creates no object.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ValuesCheck
{
    /**
     * Checks the values of an object against its definition.
     *
     * @param object The object read, its definition, its position and its values (never {@code null}).
     * @param source The JSON object of the object in the level file, located in it (never {@code null}).
     * @throws DefinitionException If a value is refused, located in the level file, or the definition is invalid.
     */
    void check(LevelObject object, JsonObject source);
}
