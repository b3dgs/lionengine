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

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;

/**
 * Logical frame of the AWT renderer: an image of the logical frame size on which the render commands are drawn
 * (ADR-0026, ADR-0196, ADR-0245, REQ-SPRITE-008, REQ-SPRITE-010, REQ-SPRITE-014, REQ-RASTER-001).
 *
 * <p>
 * With a guard band (ADR-0452), the entries are drawn on an image wider than the logical frame by the guard on each
 * side, whose middle columns are copied after the last stage into the image of the logical frame, the one presented
 * and captured; without guard the two images are one. Each frame starts cleared to opaque black. Each entry is
 * clipped to its viewport and offset by it, its position and its scale multiplied by the zoom of the viewport
 * (ADR-0351), then drawn with nearest-neighbor sampling, unless its texture is smooth, which {@link AwtShapes} draws
 * (ADR-0643): its pivot at its position, rotated counter-clockwise on screen, scaled, its colors multiplied by the
 * tint, and its opacity multiplied by the alpha of the tint and by its alpha. A tinted entry first copies its source
 * rectangle on the CPU into a scratch image drawn in its place, each color channel multiplied by the tint channel over
 * 255 (the scale rounded to single precision) and truncated. A {@link BlendMode#NORMAL} entry is drawn over the frame
 * with the source-over composite of its opacity; the composites of the last {@value #MAX_COMPOSITES} distinct opacities
 * are kept, so entries alternating between a few opacities reuse them. An entry of another blend mode is combined with
 * the frame on the CPU by {@link AwtBlend}. An entry with a raster that applies is drawn by {@link AwtRaster} instead,
 * by a loop over the pixels of the frame (ADR-0245), and so is an entry of a finite scale and rotation, by {@link
 * AwtScaled}, with the pixels and the colors of Java2D: in the {@link BlendMode#NORMAL} mode at its own size or scaled,
 * mirrored or flipped (ADR-0253, REQ-DEPTH-005), or rotated (ADR-0302), and in another blend mode copied into the image
 * of {@link AwtBlend} (ADR-0300, ADR-0302); {@link AwtEntryLoops} chooses. The stages of the buffer run between the
 * entries of two layers through {@link AwtEffects} (ADR-0209), which draws the normals of each entry after it with the
 * same transform, in a frame with normal maps and a lighting (REQ-SPRITE-017).
 * </p>
 *
 * <p>
 * Allocation: in steady state the engine code allocates only when an entry has an opacity not among the last ones (one
 * {@link AlphaComposite}), or when a tinted entry needs a larger scratch than any before (an image and an array, grown
 * to the largest rectangle seen), or when a blended entry has larger bounds than any before (two arrays, grown, and the
 * image of {@link AwtBlend} at the first one), and once per frame for the clip; the command buffer never allocates.
 * The entries drawn by the loops allocate nothing, whatever the just-in-time compiler does
 * ({@code AwtFrameAllocationTest}, run without escape analysis, ADR-0300, ADR-0302). Java2D draws only an entry whose
 * scale or rotation is not finite. Runtime thread only.
 * </p>
 */
final class AwtFrame
{
    /** Color of a cleared frame: opaque black. */
    static final int CLEAR = 0xFF000000;

    /** Maximum value of a color channel. */
    private static final double CHANNEL_MAX = 255.0;
    /** Mask of a color channel. */
    private static final int CHANNEL = 0xFF;
    /** Mask of the color channels of a tint. */
    private static final int RGB = 0xFFFFFF;
    /** Shift of the alpha channel. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green channel. */
    private static final int GREEN_SHIFT = 8;
    /** Mask of the alpha channel of a pixel. */
    private static final int ALPHA = 0xFF000000;
    /** Opacities whose composite is kept. */
    private static final int MAX_COMPOSITES = 8;

    /** Image the entries are drawn on: the logical frame and its guard band on each side. */
    private final BufferedImage canvas;
    /** Image of the logical frame, presented and captured: {@link #canvas} itself without guard. */
    private final BufferedImage image;
    /** Columns of the guard band on each side of the logical frame, {@code 0} for none. */
    private final int guard;
    /** Graphics of the image, kept for the life of the frame. */
    private final Graphics2D graphics;
    /** Entry being drawn, read once from the commands (ADR-0156). */
    private final RenderCommand command = new RenderCommand();
    /** Transform of the entry being drawn. */
    private final AffineTransform transform = new AffineTransform();
    /** Identity transform. */
    private final AffineTransform identity = new AffineTransform();
    /** Width of the image drawn on in pixels: the logical frame width plus twice the guard. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Blending of the entries whose mode is not {@link BlendMode#NORMAL}. */
    private final AwtBlend blend;
    /** Stages run between the entries of two layers. */
    private final AwtEffects effects;
    /** Entries drawn by a loop over the pixels of the frame: those with a raster and the scaled ones. */
    private final AwtEntryLoops loops;
    /** Shaders and meshes. */
    private final AwtShapes shapes;
    /** Opacities of {@link #composites}. */
    private final float[] opacities = new float[MAX_COMPOSITES];
    /** Composite of each opacity of {@link #opacities}, the first {@link #composited} entries. */
    private final AlphaComposite[] composites = new AlphaComposite[MAX_COMPOSITES];
    /** Tinted copy of a source rectangle, grown when needed, {@code null} until the first tint. */
    private BufferedImage scratch;
    /** Pixels of a source rectangle being tinted, grown when needed. */
    private int[] pixels = new int[0];
    /** Number of composites kept. */
    private int composited;
    /** Rank of the composite replaced next, once all are used. */
    private int replaced;
    /** Left edge of the current clip. */
    private int clipX;
    /** Top edge of the current clip. */
    private int clipY;
    /** Width of the current clip, {@code -1} when not clipped yet in the frame. */
    private int clipWidth;
    /** Height of the current clip. */
    private int clipHeight;
    /** Entries drawn by the last {@link #draw(CommandBuffer, AwtTextures)}. */
    private int drawn;

    /**
     * Creates the logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param filters The filters of the backend, for the effect stages.
     * @param shapes The shaders and the meshes.
     */
    AwtFrame(int width, int height, AwtFilters filters, AwtShapes shapes)
    {
        this(width, height, 0, filters, shapes);
    }

    /**
     * Creates the logical frame with a guard band (ADR-0452).
     *
     * @param logicalWidth The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param guard The columns of the guard band on each side, {@code 0} for none.
     * @param filters The filters of the backend, for the effect stages.
     * @param shapes The shaders and the meshes.
     */
    AwtFrame(int logicalWidth, int height, int guard, AwtFilters filters, AwtShapes shapes)
    {
        width = logicalWidth + 2 * guard;
        this.height = height;
        this.guard = guard;
        this.shapes = shapes;
        blend = new AwtBlend(width, height);
        effects = new AwtEffects(filters, width, height);
        loops = new AwtEntryLoops(width, height, blend);
        canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image = guard == 0 ? canvas : new BufferedImage(logicalWidth, height, BufferedImage.TYPE_INT_RGB);
        graphics = canvas.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                  RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        graphics.setBackground(Color.BLACK);
    }

    /**
     * Releases the graphics of the image, when the frame is replaced by one of another size (ADR-0451).
     */
    void dispose()
    {
        graphics.dispose();
    }

    /**
     * Tells whether the frame has a size.
     *
     * @param frameWidth The width in pixels.
     * @param frameHeight The height in pixels.
     * @return {@code true} if the frame has that size.
     */
    boolean hasSize(int frameWidth, int frameHeight)
    {
        return image.getWidth() == frameWidth && height == frameHeight;
    }

    /**
     * Tells whether the frame has a guard band (ADR-0452).
     *
     * @param columns The columns on each side.
     * @return {@code true} if the frame has that guard.
     */
    boolean hasGuard(int columns)
    {
        return guard == columns;
    }

    /**
     * Draws the entries of a buffer on the cleared frame, by ascending layer, then submission order, and runs its
     * stages between the entries of two layers (ADR-0209). An entry whose texture is not alive draws nothing.
     *
     * @param commands The render commands.
     * @param textures The textures.
     */
    void draw(CommandBuffer commands, AwtTextures textures)
    {
        graphics.setTransform(identity);
        graphics.setClip(null);
        graphics.clearRect(0, 0, width, height);
        clipWidth = -1;
        drawn = 0;
        effects.begin(commands);
        final int size = commands.size();
        for (int rank = 0; rank < size; rank++)
        {
            commands.read(rank, command);
            effects.runBefore(command.getLayer(), canvas);
            final boolean lined = command.getLineTable() != null;
            final BufferedImage texture = lined ? null : textures.getImage(command.getTexture());
            if (lined && effects.drawLines(command, textures, canvas))
            {
                drawn++;
            }
            else if (texture != null)
            {
                drawTextured(texture, textures);
                drawn++;
            }
        }
        effects.runRest(canvas);
        crop();
    }

    /**
     * Draws the entry read, without line table, and its normals.
     *
     * @param texture The image of its texture.
     * @param textures The textures.
     */
    private void drawTextured(BufferedImage texture, AwtTextures textures)
    {
        if (shapes.takes(command, textures))
        {
            place();
            final int[] data = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
            shapes.draw(command, textures, data, width, height);
        }
        else if (loops.takes(command))
        {
            drawLooped(texture, textures);
        }
        else
        {
            drawEntry(texture);
        }
        if (command.getMesh() == null)
        {
            effects.drawNormals(command, transform, textures);
        }
        else
        {
            shapes.hideNormals(command, textures, effects.getNormals(command), width, height);
        }
    }

    /**
     * Copies the logical frame out of the image drawn on, when it has a guard band (ADR-0452): one copy per row.
     */
    private void crop()
    {
        if (guard > 0)
        {
            final int[] wide = ((DataBufferInt) canvas.getRaster().getDataBuffer()).getData();
            final int[] shown = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            final int logicalWidth = image.getWidth();
            for (int y = 0; y < height; y++)
            {
                System.arraycopy(wide, y * width + guard, shown, y * logicalWidth, logicalWidth);
            }
        }
    }

    /**
     * Returns the entries drawn by the last {@link #draw(CommandBuffer, AwtTextures)}: those whose texture was alive.
     *
     * @return The entries drawn, {@code 0} before the first frame.
     */
    int getDrawn()
    {
        return drawn;
    }

    /**
     * Leaves the entries of {@link AwtScaled} to Java2D, which drew them before it, or gives them back to the loop:
     * for the tests and the benchmarks that compare the two drawings.
     *
     * @param loop {@code true} to draw them by the loop, the default; {@code false} by Java2D.
     */
    void setEntryLoop(boolean loop)
    {
        loops.setEntryLoop(loop);
    }

    /**
     * Draws the entry read, which a loop may draw: by its raster when it applies or by the loop of
     * {@link AwtScaled}, otherwise by Java2D as any other entry.
     *
     * @param texture The image of its texture.
     * @param textures The textures.
     */
    private void drawLooped(BufferedImage texture, AwtTextures textures)
    {
        place();
        if (!loops.draw(command, transform, textures, canvas))
        {
            drawEntry(texture);
        }
    }

    /**
     * Draws the entry read with Java2D: on the frame with its opacity when its blend mode is {@link BlendMode#NORMAL},
     * otherwise through {@link AwtBlend}.
     *
     * <p>
     * An entry that is drawn passes in both cases through the one call of
     * {@link #drawSource(Graphics2D, BufferedImage)} of this method, which makes the one call of {@code drawImage}
     * for an entry. Java2D creates three rectangles at each copy of an image
     * ({@code DrawImage.blitSurfaceData}, 96 bytes); the just-in-time compiler removes them only in a compiled method
     * that inlines the copy down to these rectangles, and it stops inlining in a method once it has created 18,000
     * nodes for it. With a call per blend case here and a call per tint case in {@code drawSource}, a compiled
     * version of this method held the calls of Java2D four times and passed that limit, so that a copy kept its
     * rectangles and its entries allocated at each frame (ADR-0253 decision 12). With one call it holds them twice,
     * once for each of the two pipes of Java2D. A game draws here only the entries whose scale or rotation is not
     * finite (ADR-0302); the one call is kept for the Java2D drawing of the comparison tests and benchmarks
     * ({@link #setEntryLoop(boolean)}).
     * </p>
     *
     * @param texture The image of its texture.
     */
    private void drawEntry(BufferedImage texture)
    {
        final int viewportX = command.getViewportX();
        final int viewportY = command.getViewportY();
        place();
        final boolean normal = command.getBlend() == BlendMode.NORMAL;
        final Graphics2D target;
        if (normal)
        {
            graphics.setTransform(identity);
            clip(viewportX, viewportY, command.getViewportWidth(), command.getViewportHeight());
            graphics.setTransform(transform);
            final double tintAlpha = (command.getTint() >>> ALPHA_SHIFT) / CHANNEL_MAX;
            graphics.setComposite(composite((float) (command.getAlpha() * tintAlpha)));
            target = graphics;
        }
        else
        {
            target = blend.begin(transform, command.getSourceWidth(), command.getSourceHeight());
        }
        if (target != null)
        {
            drawSource(target, texture);
            if (!normal)
            {
                blend.end(canvas, command);
            }
        }
    }

    /**
     * Sets the transform of the entry read, from its source rectangle to the frame: its pivot at its position,
     * rotated, scaled, the position and the scale multiplied by the zoom of its viewport from the top-left corner of
     * the viewport (ADR-0351), then turned with its view (ADR-0557), in {@code double}, so that the edges of two
     * entries placed side by side on whole positions meet. At the zoom {@code 1} the transform is the one of an entry
     * without zoom, bit for bit.
     */
    private void place()
    {
        final double zoom = command.getViewportZoom();
        transform.setToTranslation(command.getPlacedX(), command.getPlacedY());
        transform.rotate(-Math.toRadians(command.getPlacedRotation()));
        transform.scale(command.getScaleX() * zoom, command.getScaleY() * zoom);
        transform.translate(-command.getPivotX(), -command.getPivotY());
    }

    /**
     * Draws the source rectangle of the entry read with the transform and the composite of a graphics: as it is, or,
     * when the entry has a tint, the part of it inside its texture with its colors multiplied by the tint.
     *
     * <p>
     * What is drawn passes in both cases through the one call of {@code drawImage} of this class for an entry, for
     * the reason given at {@link #drawEntry(BufferedImage)}; a tinted entry outside its texture draws nothing.
     * </p>
     *
     * @param target The graphics to draw with.
     * @param texture The image of its texture.
     */
    private void drawSource(Graphics2D target, BufferedImage texture)
    {
        final int argb = command.getTint();
        final int x = command.getSourceX();
        final int y = command.getSourceY();
        final boolean tinted = (argb & RGB) != RGB;
        final int left;
        final int top;
        final int insideWidth;
        final int insideHeight;
        if (tinted)
        {
            left = Math.max(x, 0);
            top = Math.max(y, 0);
            insideWidth = Math.min(x + command.getSourceWidth(), texture.getWidth()) - left;
            insideHeight = Math.min(y + command.getSourceHeight(), texture.getHeight()) - top;
        }
        else
        {
            left = x;
            top = y;
            insideWidth = command.getSourceWidth();
            insideHeight = command.getSourceHeight();
        }
        if (!tinted || insideWidth > 0 && insideHeight > 0)
        {
            final BufferedImage source = tinted ? tinted(texture, left, top, insideWidth, insideHeight, argb) : texture;
            final int sourceX = tinted ? 0 : left;
            final int sourceY = tinted ? 0 : top;
            final int offsetX = left - x;
            final int offsetY = top - y;
            target.drawImage(source,
                             offsetX,
                             offsetY,
                             offsetX + insideWidth,
                             offsetY + insideHeight,
                             sourceX,
                             sourceY,
                             sourceX + insideWidth,
                             sourceY + insideHeight,
                             null);
        }
    }

    /**
     * Clips the following drawings to a viewport, unless it is the current one.
     *
     * @param x The viewport left edge in logical-frame pixels.
     * @param y The viewport top edge in logical-frame pixels.
     * @param viewportWidth The viewport width in pixels.
     * @param viewportHeight The viewport height in pixels.
     */
    private void clip(int x, int y, int viewportWidth, int viewportHeight)
    {
        if (clipX != x || clipY != y || clipWidth != viewportWidth || clipHeight != viewportHeight)
        {
            graphics.setClip(x, y, viewportWidth, viewportHeight);
            clipX = x;
            clipY = y;
            clipWidth = viewportWidth;
            clipHeight = viewportHeight;
        }
    }

    /**
     * Returns the composite of an opacity, among the last ones kept.
     *
     * @param value The opacity in {@code [0, 1]}.
     * @return The composite.
     */
    private AlphaComposite composite(float value)
    {
        for (int i = 0; i < composited; i++)
        {
            if (Float.compare(value, opacities[i]) == 0)
            {
                return composites[i];
            }
        }
        final int rank;
        if (composited < MAX_COMPOSITES)
        {
            rank = composited;
            composited++;
        }
        else
        {
            rank = replaced;
            replaced = (replaced + 1) % MAX_COMPOSITES;
        }
        opacities[rank] = value;
        composites[rank] = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, value);
        return composites[rank];
    }

    /**
     * Copies a rectangle of a texture, inside it, into the scratch image with its colors multiplied by a tint: each
     * channel times the tint channel over 255 (the scale rounded to single precision), truncated, the alpha kept.
     *
     * @param texture The texture image.
     * @param x The source left edge.
     * @param y The source top edge.
     * @param sourceWidth The source width.
     * @param sourceHeight The source height.
     * @param argb The tint.
     * @return The scratch image, the tinted copy at its origin.
     */
    private BufferedImage tinted(BufferedImage texture, int x, int y, int sourceWidth, int sourceHeight, int argb)
    {
        final int count = sourceWidth * sourceHeight;
        if (scratch == null || scratch.getWidth() < sourceWidth || scratch.getHeight() < sourceHeight)
        {
            final int scratchWidth = scratch == null ? sourceWidth : Math.max(sourceWidth, scratch.getWidth());
            final int scratchHeight = scratch == null ? sourceHeight : Math.max(sourceHeight, scratch.getHeight());
            scratch = new BufferedImage(scratchWidth, scratchHeight, BufferedImage.TYPE_INT_ARGB);
        }
        if (pixels.length < count)
        {
            pixels = new int[count];
        }
        texture.getRaster().getDataElements(x, y, sourceWidth, sourceHeight, pixels);
        final double red = (float) (((argb >> RED_SHIFT) & CHANNEL) / CHANNEL_MAX);
        final double green = (float) (((argb >> GREEN_SHIFT) & CHANNEL) / CHANNEL_MAX);
        final double blue = (float) ((argb & CHANNEL) / CHANNEL_MAX);
        for (int i = 0; i < count; i++)
        {
            final int pixel = pixels[i];
            final int redChannel = (int) (((pixel >> RED_SHIFT) & CHANNEL) * red) << RED_SHIFT;
            final int greenChannel = (int) (((pixel >> GREEN_SHIFT) & CHANNEL) * green) << GREEN_SHIFT;
            final int blueChannel = (int) ((pixel & CHANNEL) * blue);
            final int colors = redChannel | greenChannel | blueChannel;
            pixels[i] = (pixel & ALPHA) | colors;
        }
        scratch.getRaster().setDataElements(0, 0, sourceWidth, sourceHeight, pixels);
        return scratch;
    }

    /**
     * Returns the image of the logical frame, without its guard band.
     *
     * @return The image, {@link BufferedImage#TYPE_INT_RGB}.
     */
    BufferedImage getImage()
    {
        return image;
    }
}
