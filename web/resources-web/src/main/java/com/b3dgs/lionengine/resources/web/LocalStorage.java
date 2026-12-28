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

import org.teavm.jso.JSBody;

/**
 * Storage {@code localStorage} of the site.
 */
final class LocalStorage implements SaveStorage
{
    /** Name of the text written to know whether the storage works. */
    private static final String PROBE = "lionengine";

    /**
     * Opens the storage.
     *
     * @return The storage, {@code null} if the browser refuses it: a private window, or a player who blocks the
     *         cookies.
     */
    static LocalStorage open()
    {
        final boolean usable = write(PROBE, PROBE);
        if (usable)
        {
            erase(PROBE);
        }
        return usable ? new LocalStorage() : null;
    }

    /**
     * Returns the names.
     *
     * @return The names.
     */
    @JSBody(script = "return Object.keys(localStorage);")
    private static native String[] names();

    /**
     * Returns a text.
     *
     * @param name The name.
     * @return The text, {@code null} if none.
     */
    @JSBody(params = "name", script = "return localStorage.getItem(name);")
    private static native String read(String name);

    /**
     * Keeps a text.
     *
     * @param name The name.
     * @param text The text.
     * @return {@code false} if the browser refuses it.
     */
    @JSBody(params =
    {
        "name", "text"
    }, script = "try { localStorage.setItem(name, text); return true; } catch (error) { return false; }")
    private static native boolean write(String name, String text);

    /**
     * Forgets a text.
     *
     * @param name The name.
     */
    @JSBody(params = "name", script = "localStorage.removeItem(name);")
    private static native void erase(String name);

    /**
     * Private constructor.
     */
    private LocalStorage()
    {
        super();
    }

    @Override
    public String[] getNames()
    {
        return names();
    }

    @Override
    public String get(String name)
    {
        return read(name);
    }

    @Override
    public void set(String name, String text) throws IOException
    {
        if (!write(name, text))
        {
            throw new IOException("No space left for the site in the browser: " + name);
        }
    }

    @Override
    public void remove(String name)
    {
        erase(name);
    }
}
