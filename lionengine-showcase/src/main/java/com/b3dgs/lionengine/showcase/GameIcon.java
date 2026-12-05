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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The window icon of a game of the showcase: the image {@code images/icon.png} packaged with the game, decoded by the
 * PNG decoder of {@code graphics} into the pixels of a {@link WindowIcon} (REQ-PLATFORM-003, ADR-0139, ADR-0186).
 *
 * <p>
 * Each game has its own icon, drawn by {@code lionengine-showcase/src/assets/generate-icons.py} from its hero; the
 * desktop launcher sets it on the window. On Android the launcher icon of each activity comes from the manifest
 * instead.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameIcon
{
    /** The icon of a game, relative to its package. */
    public static final ResourceKey KEY = new ResourceKey("images/icon.png");

    /**
     * Reads the icon of a game.
     *
     * @param owner A class of the game, whose package holds the files of the game ({@link PackagedResources}).
     * @return The icon of the game.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the game has no icon.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the icon is not a valid PNG image.
     * @throws UncheckedIOException If the icon cannot be read.
     */
    public static WindowIcon load(Class<?> owner)
    {
        try (InputStream input = PackagedResources.create(owner).open(KEY))
        {
            final PixelBuffer image = new PngDecoder().decode(input);
            return new WindowIcon(image.getWidth(), image.getHeight(), image.copyPixels());
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Private constructor.
     */
    private GameIcon()
    {
        throw new UnsupportedOperationException();
    }
}
