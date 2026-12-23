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
package com.b3dgs.lionengine.editor.inspector;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;

/**
 * Asks the user the value of a parameter that no value can be built for (desktop-editor.md, "Inspector model",
 * ADR-0362): a text with a minimum length, a resource key, a registry id or a free value, required in a structure the
 * inspector creates. The desktop editor shows a dialog; a test gives the value.
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ValuePrompt
{
    /**
     * Asks the value of a parameter.
     *
     * @param pointer The pointer the value will be written at, its tokens escaped.
     * @param parameter The parameter of the value: its type, its constraints and its description.
     * @return The value, {@code null} to cancel the edit, which then posts nothing.
     */
    JsonValue ask(String pointer, Parameter<?> parameter);
}
