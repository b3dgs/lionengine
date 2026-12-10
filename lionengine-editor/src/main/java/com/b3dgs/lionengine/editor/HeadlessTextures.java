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

import com.b3dgs.lionengine.render.TextureStore;

/**
 * The texture store of the images the editor decodes to check a data file: none is drawn, so a texture is a number
 * and holds nothing.
 *
 * <p>
 * Used on the thread that runs the command, by one image cache per file.
 * </p>
 */
final class HeadlessTextures implements TextureStore
{
    /** The last texture created. */
    private int last;

    /**
     * Creates an empty store.
     */
    HeadlessTextures()
    {
        super();
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        last++;
        return last;
    }

    @Override
    public void prepare(int texture)
    {
        // Nothing is drawn: a texture holds nothing to prepare.
    }

    @Override
    public void release(int texture)
    {
        // Nothing is drawn: a texture holds nothing to release.
    }
}
