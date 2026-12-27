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
package com.b3dgs.lionengine.composition;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Reads the icon of a window from a PNG image of the game, before the window opens (REQ-PLATFORM-003).
 *
 * <pre>
 * LaunchOptions.of("My game", 320, 180).withIcon(WindowIcons.load(resources, new ResourceKey("icon.png")))
 * </pre>
 *
 * <p>
 * Android takes the icon of a game from its manifest instead: only a desktop launcher needs it. Any thread that may
 * read the resources.
 * </p>
 *
 * @since 11.0.0
 */
public final class WindowIcons
{
    /**
     * Reads an icon. The file is read whole and closed; nothing is kept.
     *
     * @param resources The resources of the game (never {@code null}).
     * @param key The key of a PNG image, 64 by 64 pixels for example (never {@code null}).
     * @return The icon, of the size of the image.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be opened.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the file is not a valid PNG image.
     * @throws UncheckedIOException If the reading fails on the way.
     */
    public static WindowIcon load(Resources resources, ResourceKey key)
    {
        Checks.notNull(resources, "Resources");
        Checks.notNull(key, "Key");
        try (InputStream input = resources.open(key))
        {
            final PixelBuffer image = new PngDecoder().decode(input);
            return new WindowIcon(image.getWidth(), image.getHeight(), image.copyPixels());
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException("Icon not read: " + key.path(), exception);
        }
    }

    /**
     * Private constructor.
     */
    private WindowIcons()
    {
        throw new UnsupportedOperationException();
    }
}
