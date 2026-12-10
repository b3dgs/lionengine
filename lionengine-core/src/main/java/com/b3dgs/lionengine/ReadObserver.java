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
package com.b3dgs.lionengine;

/**
 * Observes the names a {@link Configuration} is asked for, present or not: how the completeness suite of the
 * {@code core} test JAR checks that a factory reads only the parameters its {@link Schema} declares (ADR-0331 decision
 * 6, REQ-EDIT-002).
 *
 * <p>
 * Set on a configuration before the factory reads it; inherited by the objects obtained from it. Not used by games:
 * no observer is set outside the suite, and a configuration without observer pays one {@code null} check per read.
 * </p>
 */
@FunctionalInterface
interface ReadObserver
{
    /**
     * Notifies that a member was asked for.
     *
     * @param object The object the member was asked of.
     * @param name The member name, present in the object or not.
     */
    void notifyRead(JsonObject object, String name);
}
