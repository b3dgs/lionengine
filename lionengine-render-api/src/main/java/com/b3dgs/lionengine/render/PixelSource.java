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
package com.b3dgs.lionengine.render;

/**
 * Pixels of a texture that their owner can give again, so that nobody has to keep them
 * ({@link TextureStore#createFrom(int, int, PixelSource)}, ADR-0641, REQ-SPRITE-024).
 *
 * <p>
 * The texture store asks for the pixels when it needs them, and tells when it holds them elsewhere, such as in the
 * graphics card. The owner may then forget them, and makes them again at the next call, for example by reading their
 * file. A store that draws from the pixels themselves never tells it. Both methods are called on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public interface PixelSource
{
    /**
     * Returns the pixels, made again if they were dropped.
     *
     * @return The pixels, in the layout of {@link TextureStore#create(int, int, int[])} and always the same ones,
     *         shared read-only (never {@code null}).
     */
    int[] getPixels();

    /**
     * Tells that the store no longer uses the array it was given. The pixels can still be asked again later, such as
     * after a lost graphics context.
     */
    void dropPixels();
}
