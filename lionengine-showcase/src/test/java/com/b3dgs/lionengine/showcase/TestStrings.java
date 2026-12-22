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
package com.b3dgs.lionengine.showcase;

/**
 * The texts of the tests of the shared showcase classes: the strings files of Neon Rally and the common ones, in the
 * language of the system, which the build sets to English.
 */
final class TestStrings
{
    /**
     * Reads the texts.
     *
     * @return The texts.
     */
    static GameStrings create()
    {
        return new GameStrings(PackagedResources.create(com.b3dgs.lionengine.showcase.rally.app.Game.class));
    }

    /**
     * Private constructor.
     */
    private TestStrings()
    {
        throw new UnsupportedOperationException();
    }
}
