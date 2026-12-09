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
package com.b3dgs.lionengine.render.awt;

import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Entries of the AWT renderer drawn by a loop over the pixels of the frame instead of Java2D (ADR-0245, ADR-0253,
 * ADR-0300, ADR-0302, REQ-RASTER-001, REQ-DEPTH-005, REQ-PERF-001): an entry with a raster that applies, by
 * {@link AwtRaster}; otherwise an entry with a finite scale and rotation, scaled or not, rotated or not, by
 * {@link AwtScaled}: drawn on the frame in the normal blend mode, copied in another one into the image of
 * {@link AwtBlend}, which blends it.
 *
 * <p>
 * The frame asks {@link #takes(RenderCommand)} for each entry, so that the others go to Java2D by the same calls as
 * before the loops. A frame allocates nothing. Runtime thread only.
 * </p>
 */
final class AwtEntryLoops
{
    /** Drawing of the entries with a raster. */
    private final AwtRaster raster;
    /** Drawing of the entries of a finite scale and rotation. */
    private final AwtScaled scaled;
    /** Blending of the entries of another blend mode than the normal one. */
    private final AwtBlend blend;
    /** {@code true} to draw the entries by {@link AwtScaled}, {@code false} to leave them to Java2D. */
    private boolean looped = true;

    /**
     * Creates the loops of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param blend The blending of the frame, shared with its Java2D drawing.
     */
    AwtEntryLoops(int width, int height, AwtBlend blend)
    {
        raster = new AwtRaster(width, height);
        scaled = new AwtScaled(width, height);
        this.blend = blend;
    }

    /**
     * Leaves the entries of {@link AwtScaled} to Java2D, which drew them before it, or gives them back to the loop:
     * for the tests and the benchmarks that compare the two drawings.
     *
     * @param loop {@code true} to draw them by the loop, the default; {@code false} by Java2D.
     */
    void setEntryLoop(boolean loop)
    {
        looped = loop;
    }

    /**
     * Tells whether an entry may be drawn by a loop: it names a raster, or it is an entry of
     * {@link AwtScaled#applies(RenderCommand)} or {@link AwtScaled#copies(RenderCommand)}.
     *
     * @param command The entry.
     * @return {@code true} to give it to {@link #draw(RenderCommand, AffineTransform, AwtTextures, BufferedImage)},
     *         {@code false} if it is drawn by Java2D.
     */
    boolean takes(RenderCommand command)
    {
        return command.getIndexMap() != CommandBuffer.NO_RASTER || looped && isLooped(command);
    }

    /**
     * Tells whether an entry is drawn or copied by {@link AwtScaled}.
     *
     * @param command The entry.
     * @return {@code true} if it is.
     */
    private static boolean isLooped(RenderCommand command)
    {
        return AwtScaled.applies(command) || AwtScaled.copies(command);
    }

    /**
     * Draws an entry by its raster when it has one that applies, otherwise by the loop of {@link AwtScaled} when it
     * takes it: on the frame in the normal blend mode, through {@link AwtBlend} in another one.
     *
     * @param command The entry, its texture alive.
     * @param transform The transform of its colors, from its source rectangle to the frame.
     * @param textures The textures.
     * @param image The image of the logical frame, {@link BufferedImage#TYPE_INT_RGB}.
     * @return {@code true} if the entry was drawn here, {@code false} if it is left to Java2D: an entry naming a
     *         raster that does not apply, and whose scale or rotation is not finite.
     */
    boolean draw(RenderCommand command, AffineTransform transform, AwtTextures textures, BufferedImage image)
    {
        final boolean rastered = command.getIndexMap() != CommandBuffer.NO_RASTER
                                 && raster.draw(command, transform, textures, image);
        final boolean loop = !rastered && looped && isLooped(command);
        if (loop && command.getBlend() == BlendMode.NORMAL)
        {
            scaled.draw(command, transform, textures, image);
        }
        else if (loop && blend.begin(transform, command.getSourceWidth(), command.getSourceHeight()) != null)
        {
            scaled.copy(command, transform, textures, blend.getPixels());
            blend.end(image, command);
        }
        return rastered || loop;
    }
}
