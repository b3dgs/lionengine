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
package com.b3dgs.lionengine.examples.render;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Saves a screenshot of what the player sees as a PNG file in the writable storage of the game (REQ-FE-004,
 * REQ-SAVE-002, REQ-DOC-001, ADR-0199).
 *
 * <p>
 * The game calls {@link #save()} on the runtime thread, in the render callback right after
 * {@link RenderBackend#present}: the capture reads the frame presented last. {@link FrameSource#SURFACE} gives the
 * output surface as presented, at its size in device pixels, with the scaling, the bars and the filters. The capture is
 * given to a {@link PixelBuffer}, which {@link PngEncoder} writes to a stream opened with
 * {@link Resources#openWrite}: the per-user folder on the desktop, the files folder on Android. The engine chooses
 * neither the key nor the folder: this example names the files {@code screenshot-N.png}, N being the first number
 * whose file does not exist yet. A capture takes the time of the GPU on an OpenGL renderer, so a game saves on a key
 * press, never on every frame. The arrays are kept while the surface keeps its size.
 * </p>
 *
 * @since 11.0.0
 */
public final class ScreenshotExample
{
    /** Start of the name of a screenshot. */
    public static final String PREFIX = "screenshot-";
    /** End of the name of a screenshot. */
    public static final String EXTENSION = ".png";

    /** The storage the files are written to. */
    private final Resources resources;
    /** The renderer that is captured. */
    private final RenderBackend backend;
    /** The platform, which gives the size of the surface. */
    private final Platform platform;
    /** The encoder, stateless. */
    private final PngEncoder encoder = new PngEncoder();
    /** The capture target, {@code null} before the first one. */
    private int[] target;
    /** The image written, of the size of the target, {@code null} before the first capture. */
    private PixelBuffer image;
    /** The number of the last screenshot saved, {@code 0} before the first. */
    private int number;

    /**
     * Creates the saver.
     *
     * @param resources The resources of the game, with a writable provider.
     * @param backend The renderer, with the capture of the surface (the AWT and OpenGL renderers have it).
     * @param platform The platform the renderer presents on.
     */
    public ScreenshotExample(Resources resources, RenderBackend backend, Platform platform)
    {
        this.resources = resources;
        this.backend = backend;
        this.platform = platform;
    }

    /**
     * Returns the key of a screenshot.
     *
     * @param number The number, from 1.
     * @return The key, {@code screenshot-<number>.png}.
     */
    public static ResourceKey getKey(int number)
    {
        return new ResourceKey(PREFIX + number + EXTENSION);
    }

    /**
     * Captures the surface and writes it as the next free {@code screenshot-N.png}. Runtime thread, after the
     * {@code present} of the frame to save.
     *
     * @return The key written.
     * @throws IllegalStateException If nothing was presented yet, or the renderer cannot capture.
     * @throws UncheckedIOException If the file cannot be written.
     */
    public ResourceKey save()
    {
        final int width = platform.getSurfaceWidth();
        final int height = platform.getSurfaceHeight();
        if (image == null || image.getWidth() != width || image.getHeight() != height)
        {
            target = new int[width * height];
            image = new PixelBuffer(width, height);
        }
        try
        {
            backend.capture(FrameSource.SURFACE, target);
        }
        catch (final UnsupportedOperationException exception)
        {
            throw new IllegalStateException("The renderer cannot capture", exception);
        }
        image.setPixels(target);

        do
        {
            number++;
        }
        while (resources.exists(getKey(number)));
        final ResourceKey key = getKey(number);
        try (OutputStream output = resources.openWrite(key))
        {
            encoder.encode(image, output);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return key;
    }
}
