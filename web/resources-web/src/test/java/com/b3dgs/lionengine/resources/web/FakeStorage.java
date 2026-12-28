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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Storage in memory, with a limit of length.
 */
final class FakeStorage implements SaveStorage
{
    /** Texts by name. */
    private final Map<String, String> texts = new ConcurrentHashMap<>();
    /** Longest text accepted. */
    private final int limit;

    /**
     * Creates the storage.
     *
     * @param limit The longest text accepted.
     */
    FakeStorage(int limit)
    {
        super();
        this.limit = limit;
    }

    @Override
    public String[] getNames()
    {
        return texts.keySet().toArray(new String[0]);
    }

    @Override
    public String get(String name)
    {
        return texts.get(name);
    }

    @Override
    public void set(String name, String text) throws IOException
    {
        if (text.length() > limit)
        {
            throw new IOException(name);
        }
        texts.put(name, text);
    }

    @Override
    public void remove(String name)
    {
        texts.remove(name);
    }
}
