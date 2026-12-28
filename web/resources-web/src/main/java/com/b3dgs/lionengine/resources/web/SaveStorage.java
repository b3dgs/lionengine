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
package com.b3dgs.lionengine.resources.web;

import java.io.IOException;

/**
 * Texts the browser keeps for the site, by name: what {@link WebSaves} needs of the page.
 */
interface SaveStorage
{
    /**
     * Returns the names of the texts.
     *
     * @return A new array.
     */
    String[] getNames();

    /**
     * Returns a text.
     *
     * @param name The name.
     * @return The text, {@code null} if none.
     */
    String get(String name);

    /**
     * Keeps a text.
     *
     * @param name The name.
     * @param text The text.
     * @throws IOException If the browser refuses it, for the space it has.
     */
    void set(String name, String text) throws IOException;

    /**
     * Forgets a text.
     *
     * @param name The name.
     */
    void remove(String name);
}
