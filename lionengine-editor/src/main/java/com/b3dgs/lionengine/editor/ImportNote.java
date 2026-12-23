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

/**
 * What an import leaves to review about one object (level-format.md, "Import of Tiled and LDtk"): a property no
 * parameter of its definition names, a value its parameter refuses, a reference to another entity, or what a shape
 * cannot hold. It is reported, one line with the file and the object, and kept in the {@code comment} of the object in
 * the level.
 *
 * @param property The name of the property, the field or the member left out.
 * @param text The text of its value.
 * @param reason Why it was left out.
 */
record ImportNote(String property, String text, String reason)
{
    /**
     * Returns the note as a part of the comment of its object.
     *
     * @return {@code property = text (reason)}.
     */
    String describe()
    {
        return property + " = " + text + " (" + reason + ")";
    }
}
