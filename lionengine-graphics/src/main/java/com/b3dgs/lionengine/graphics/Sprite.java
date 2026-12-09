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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Lightweight mutable instance of a shared immutable source: where and how one frame of an image is drawn, by adding
 * one render command (ADR-0003, ADR-0014, ADR-0016, ADR-0026, ADR-0056, REQ-SPRITE-001, REQ-SPRITE-003,
 * REQ-SPRITE-004, REQ-SPRITE-006, REQ-SPRITE-007).
 *
 * <p>
 * The source is an {@link Image} of an {@link ImageCache}, whose whole area is the only frame, or a
 * {@link SpriteSheet}, whose cells are the frames, numbered as in the sheet; the first frame is shown until
 * {@link #setFrame(int)}. The frames of a frame sheet (ADR-0237) are drawn trimmed: the entry reads only the
 * rectangle of the frame in the image, placed by its offset in the frame size, which keeps the picture, the pivot and
 * the transform of the untrimmed frame; an empty frame adds no entry. The frames of a sheet can also be drawn from a
 * variant of its image of the same size, such as one baked with {@link ImageCache#bake(Image, ColorTransform)}.
 * Loading a sprite is loading its image:
 * {@link ImageCache#load(com.b3dgs.lionengine.resources.ResourceKey)} raises the
 * {@link com.b3dgs.lionengine.resources.ResourceException} of a missing resource and the
 * {@link ImageDecodingException} of invalid data, and {@link SheetGroup} and {@link SheetLoader} do the same for a
 * sheet. Any number of sprites share one source, with its pixels and its texture. A sprite holds no image and releases
 * nothing: the image stays owned by the code that acquired it, the handle of the cache or the sheet group, and once it
 * is released the sprite can no longer be drawn. The size of the frames is read from the source when the sprite is
 * created and never changes.
 * </p>
 *
 * <p>
 * Transform (ADR-0026): the frame is scaled, then rotated, then translated, all about its pivot. The pivot is in
 * pixels from the top-left corner of the frame, by default the center of the image, or for a sheet its pivot (the
 * cell center unless its definition says otherwise); it may lie outside the frame. The position is where the pivot is
 * drawn, in pixels of the logical frame relative to the viewport of the command buffer, Y down (ADR-0014); it is
 * given by the caller, usually from the view transform of the camera. A negative scale mirrors the frame, a scale of
 * zero hides it. The rotation is in degrees, counter-clockwise as seen on screen: the sprite hands it to the command
 * unchanged, and the render backends turn it on the screen, whose Y axis points down (ADR-0014). It is not normalized
 * (ADR-0016): a game that accumulates it normalizes it itself.
 * </p>
 *
 * <p>
 * Color (ADR-0056): the tint and the alpha are the per-frame part of a {@link ColorTransform}, written into every
 * command and applied by a backend that supports them ({@link com.b3dgs.lionengine.render.ColorEffect}); no tint and
 * full opacity by default. A sprite never bakes: the static part of a transform (grading, mask), and the tint or alpha
 * a backend cannot apply per frame, are baked into a variant of the image by the cache, which the sprite then draws.
 * </p>
 *
 * <p>
 * Rendering adds one entry to the command buffer, none for an empty frame, and draws nothing directly: the texture
 * of the image (its page for an image packed in an atlas, ADR-0228), the source rectangle of the frame in that
 * texture, the position, scale, rotation and pivot, the tint and alpha, the normal map and the layer. Entries are
 * presented by ascending layer, then submission order.
 * </p>
 *
 * <p>
 * Normal map (REQ-SPRITE-017, ADR-0209, ADR-0223): {@link #setNormalMap(Image)} gives the sprite the image of its
 * normals, of the size of the image the frames are drawn from, so that the same source rectangle, transform and
 * sampling read it; every entry the sprite adds then carries its texture, and a lighting stage lights the sprite by its
 * direction. No normal map by default. Like the image, the normal map stays owned by its acquirer: once it is released
 * the sprite can no longer be drawn.
 * </p>
 *
 * <p>
 * Threads and phases: runtime thread only (ADR-0018). The setters belong to the update phase; rendering reads the
 * sprite and never changes it, so a position computed for the frame, interpolated between two steps or converted by
 * the camera, is given to {@link #render(CommandBuffer, double, double)} instead of being set. Neither the setters nor
 * rendering allocate (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class Sprite
{
    /** Error message of a value that is not finite. */
    private static final String ERROR_NOT_FINITE = " not finite: ";
    /** Error message of a value that is not finite: separator. */
    private static final String ERROR_SEPARATOR = ", ";
    /** Name of the position, for the messages. */
    private static final String NAME_POSITION = "Position";
    /** Separator of a name and a detail in the messages. */
    private static final String COLON = ": ";
    /** Name of the sheet, for the messages. */
    private static final String NAME_SHEET = "Sheet";
    /** Name of the image, for the messages. */
    private static final String NAME_IMAGE = "Image";
    /** Separator of the width and the height of a size, for the messages. */
    private static final String SIZE_SEPARATOR = "x";

    /**
     * Checks that two values are finite.
     *
     * @param name The name of the values, for the message.
     * @param first The first value.
     * @param second The second value.
     * @throws IllegalArgumentException If a value is not finite.
     */
    private static void checkFinite(String name, double first, double second)
    {
        if (!Double.isFinite(first) || !Double.isFinite(second))
        {
            throw new IllegalArgumentException(name + ERROR_NOT_FINITE + first + ERROR_SEPARATOR + second);
        }
    }

    /**
     * Checks that a normal map has the same place in its texture as the image it lights, so that the source rectangle
     * of an entry reads both (ADR-0228 decision 2).
     *
     * @param normalMap The normal map.
     * @param image The image.
     * @throws IllegalArgumentException If their places differ, a packed image and a normal map with its own texture
     *             for example.
     * @throws IllegalStateException If an image is released.
     */
    static void checkSamePlace(Image normalMap, Image image)
    {
        if (normalMap.getTextureX() != image.getTextureX() || normalMap.getTextureY() != image.getTextureY())
        {
            throw new IllegalArgumentException("Normal map not at the place of the image in its texture "
                                               + image.getKey()
                                               + COLON
                                               + normalMap.getTextureX()
                                               + ERROR_SEPARATOR
                                               + normalMap.getTextureY());
        }
    }

    /**
     * Checks that a raster fits an image: an index map of the size of the image, at its place in its texture, with as
     * many colors as the line palette (ADR-0249).
     *
     * @param indexMap The index map.
     * @param linePalette The line palette.
     * @param image The image the entries are drawn from.
     * @throws IllegalArgumentException If one of the two is {@code null}, or they do not fit.
     * @throws IllegalStateException If the index map or the image is released, or the line palette is closed.
     */
    static void checkRaster(IndexMap indexMap, LinePalette linePalette, Image image)
    {
        if (indexMap == null || linePalette == null)
        {
            throw new IllegalArgumentException("Raster with an index map and no line palette, or the reverse: "
                                               + image.getKey());
        }
        linePalette.getHandle();
        final int width = indexMap.getWidth();
        final int height = indexMap.getHeight();
        if (width != image.getWidth() || height != image.getHeight())
        {
            throw new IllegalArgumentException("Index map not of the size of the image "
                                               + image.getKey()
                                               + COLON
                                               + width
                                               + SIZE_SEPARATOR
                                               + height);
        }
        if (indexMap.getTextureX() != image.getTextureX() || indexMap.getTextureY() != image.getTextureY())
        {
            throw new IllegalArgumentException("Index map not at the place of the image in its texture "
                                               + image.getKey()
                                               + COLON
                                               + indexMap.getTextureX()
                                               + ERROR_SEPARATOR
                                               + indexMap.getTextureY());
        }
        if (indexMap.getColorCount() != linePalette.getColorCount())
        {
            throw new IllegalArgumentException("Index map of "
                                               + indexMap.getColorCount()
                                               + " colors for a line palette of "
                                               + linePalette.getColorCount());
        }
    }

    /**
     * Returns the image of a sheet, for the constructor drawing the sheet from its own image.
     *
     * @param sheet The sheet.
     * @return Its image.
     * @throws IllegalArgumentException If the sheet is {@code null}.
     */
    private static Image imageOf(SpriteSheet sheet)
    {
        ImageCache.checkNotNull(sheet, NAME_SHEET);
        return sheet.getImage();
    }

    /** The image of the source, owned by its acquirer. */
    private final Image image;
    /** The sheet of the frames, {@code null} when the whole image is the only frame. */
    private final SpriteSheet sheet;
    /** Width of a frame in pixels. */
    private final int width;
    /** Height of a frame in pixels. */
    private final int height;
    /** Number of frames. */
    private final int frameCount;
    /** Current frame. */
    private int frame;
    /** Horizontal shift from the texture of the sheet image to the texture of the image drawn, in pixels. */
    private final int shiftX;
    /** Vertical shift from the texture of the sheet image to the texture of the image drawn, in pixels. */
    private final int shiftY;
    /** Left edge of the current frame in the texture of the image. */
    private int sourceX;
    /** Top edge of the current frame in the texture of the image. */
    private int sourceY;
    /** Width of the rectangle of the current frame in the image, in pixels, {@code 0} for an empty frame. */
    private int sourceWidth;
    /** Height of the rectangle of the current frame in the image, in pixels, {@code 0} for an empty frame. */
    private int sourceHeight;
    /** Horizontal offset of the rectangle of the current frame in the frame size, in pixels. */
    private int offsetX;
    /** Vertical offset of the rectangle of the current frame in the frame size, in pixels. */
    private int offsetY;
    /** Horizontal position of the pivot in logical-frame pixels. */
    private double x;
    /** Vertical position of the pivot in logical-frame pixels. */
    private double y;
    /** Horizontal scale. */
    private double scaleX = 1.0;
    /** Vertical scale. */
    private double scaleY = 1.0;
    /** Rotation in degrees, counter-clockwise on screen. */
    private double rotation;
    /** Horizontal pivot in pixels from the left edge of the frame. */
    private double pivotX;
    /** Vertical pivot in pixels from the top edge of the frame. */
    private double pivotY;
    /** Tint of the render command, {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;
    /** Alpha of the render command, in {@code [0, 1]}. */
    private double alpha = 1.0;
    /** Layer of the render command. */
    private int layer;
    /** The normal map and the raster of the entries, {@code null} while none was ever set. */
    private SpriteMaps maps;

    /**
     * Creates a sprite showing a whole image, with its pivot at the center of the image.
     *
     * @param image The image, which stays owned by its acquirer (never {@code null}).
     * @throws IllegalArgumentException If the image is {@code null}.
     * @throws IllegalStateException If the image is released.
     */
    public Sprite(Image image)
    {
        super();

        ImageCache.checkNotNull(image, NAME_IMAGE);
        this.image = image;
        sheet = null;
        width = image.getWidth();
        height = image.getHeight();
        frameCount = 1;
        shiftX = 0;
        shiftY = 0;
        sourceX = image.getTextureX();
        sourceY = image.getTextureY();
        sourceWidth = width;
        sourceHeight = height;
        pivotX = width / 2.0;
        pivotY = height / 2.0;
    }

    /**
     * Creates a sprite showing the cells of a sheet, its first cell first, with the pivot of the sheet.
     *
     * @param sheet The sheet, whose image stays owned by its group (never {@code null}).
     * @throws IllegalArgumentException If the sheet is {@code null}.
     * @throws IllegalStateException If the image of the sheet is released, with its group.
     */
    public Sprite(SpriteSheet sheet)
    {
        this(sheet, imageOf(sheet));
    }

    /**
     * Creates a sprite showing the cells of a sheet drawn from another image of the same size, such as a variant of
     * the image of the sheet baked by the cache, its first cell first, with the pivot of the sheet.
     *
     * @param sheet The sheet, giving the frames and the pivot (never {@code null}).
     * @param image The image the frames are drawn from, of the size of the image of the sheet, which stays owned by
     *            its acquirer (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the image is not of the size of the image
     *             of the sheet.
     * @throws IllegalStateException If the image of the sheet, with its group, or the image is released.
     */
    public Sprite(SpriteSheet sheet, Image image)
    {
        super();

        ImageCache.checkNotNull(sheet, NAME_SHEET);
        ImageCache.checkNotNull(image, NAME_IMAGE);
        final Image own = sheet.getImage();
        if (own.isReleased())
        {
            throw new IllegalStateException("Image of the sheet released: " + sheet.getId());
        }
        if (image.getWidth() != own.getWidth() || image.getHeight() != own.getHeight())
        {
            throw new IllegalArgumentException("Image not of the size of the sheet "
                                               + sheet.getId()
                                               + COLON
                                               + image.getWidth()
                                               + SIZE_SEPARATOR
                                               + image.getHeight());
        }
        this.image = image;
        this.sheet = sheet;
        width = sheet.getCellWidth();
        height = sheet.getCellHeight();
        frameCount = sheet.getCellCount();
        shiftX = image.getTextureX() - own.getTextureX();
        shiftY = image.getTextureY() - own.getTextureY();
        show(0);
        pivotX = sheet.getPivotX();
        pivotY = sheet.getPivotY();
    }

    /**
     * Returns the image of the source.
     *
     * @return The image handle, owned by its acquirer: the sprite never releases it.
     */
    public Image getImage()
    {
        return image;
    }

    /**
     * Returns the width of a frame.
     *
     * @return The width in pixels: the width of the image, or of a cell of the sheet (the frame size of a frame
     *         sheet).
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of a frame.
     *
     * @return The height in pixels: the height of the image, or of a cell of the sheet (the frame size of a frame
     *         sheet).
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns the number of frames.
     *
     * @return {@code 1} for an image, the number of cells for a sheet.
     */
    public int getFrameCount()
    {
        return frameCount;
    }

    /**
     * Returns the frame shown.
     *
     * @return The frame, from {@code 0}: the cell index of the sheet.
     */
    public int getFrame()
    {
        return frame;
    }

    /**
     * Shows a frame.
     *
     * @param frame The frame, from {@code 0} at the top-left cell of the sheet, row by row; {@code 0} for an image.
     * @throws IndexOutOfBoundsException If the frame is outside {@code [0, getFrameCount())}.
     */
    public void setFrame(int frame)
    {
        if (frame < 0 || frame >= frameCount)
        {
            throw new IndexOutOfBoundsException("Frame outside the sprite "
                                                + image.getKey()
                                                + COLON
                                                + frame
                                                + " of "
                                                + frameCount);
        }
        if (sheet != null)
        {
            show(frame);
        }
        this.frame = frame;
    }

    /**
     * Reads the rectangle and the offset of a cell of the sheet.
     *
     * @param cell The cell index, in the sheet.
     */
    private void show(int cell)
    {
        sourceX = sheet.getCellX(cell) + shiftX;
        sourceY = sheet.getCellY(cell) + shiftY;
        sourceWidth = sheet.getCellWidth(cell);
        sourceHeight = sheet.getCellHeight(cell);
        offsetX = sheet.getCellOffsetX(cell);
        offsetY = sheet.getCellOffsetY(cell);
    }

    /**
     * Returns the horizontal position, used by {@link #render(CommandBuffer)}.
     *
     * @return The position of the pivot in logical-frame pixels, {@code 0} by default.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position, used by {@link #render(CommandBuffer)}.
     *
     * @return The position of the pivot in logical-frame pixels, {@code 0} by default.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Sets where the pivot is drawn by {@link #render(CommandBuffer)}.
     *
     * @param x The horizontal position in logical-frame pixels, relative to the viewport (finite).
     * @param y The vertical position in logical-frame pixels, relative to the viewport, Y down (finite).
     * @throws IllegalArgumentException If a value is not finite.
     */
    public void setPosition(double x, double y)
    {
        checkFinite(NAME_POSITION, x, y);
        this.x = x;
        this.y = y;
    }

    /**
     * Returns the horizontal scale.
     *
     * @return The scale, {@code 1} by default.
     */
    public double getScaleX()
    {
        return scaleX;
    }

    /**
     * Returns the vertical scale.
     *
     * @return The scale, {@code 1} by default.
     */
    public double getScaleY()
    {
        return scaleY;
    }

    /**
     * Sets the scale about the pivot, applied before the rotation.
     *
     * @param x The horizontal scale: {@code 1} for none, negative to mirror (finite).
     * @param y The vertical scale: {@code 1} for none, negative to flip (finite).
     * @throws IllegalArgumentException If a value is not finite.
     */
    public void setScale(double x, double y)
    {
        checkFinite("Scale", x, y);
        scaleX = x;
        scaleY = y;
    }

    /**
     * Returns the rotation.
     *
     * @return The rotation in degrees, counter-clockwise on screen, {@code 0} by default, as set.
     */
    public double getRotation()
    {
        return rotation;
    }

    /**
     * Sets the rotation about the pivot, applied after the scale; the value is kept as given, not normalized
     * (ADR-0016).
     *
     * @param degrees The rotation in degrees, counter-clockwise as seen on screen (finite).
     * @throws IllegalArgumentException If the value is not finite.
     */
    public void setRotation(double degrees)
    {
        if (!Double.isFinite(degrees))
        {
            throw new IllegalArgumentException("Rotation" + ERROR_NOT_FINITE + degrees);
        }
        rotation = degrees;
    }

    /**
     * Returns the horizontal pivot.
     *
     * @return The pivot in pixels from the left edge of the frame.
     */
    public double getPivotX()
    {
        return pivotX;
    }

    /**
     * Returns the vertical pivot.
     *
     * @return The pivot in pixels from the top edge of the frame.
     */
    public double getPivotY()
    {
        return pivotY;
    }

    /**
     * Sets the pivot: the point of the frame drawn at the position, scaled and rotated about.
     *
     * @param x The horizontal pivot in pixels from the left edge of the frame (finite; may be outside the frame).
     * @param y The vertical pivot in pixels from the top edge of the frame (finite; may be outside the frame).
     * @throws IllegalArgumentException If a value is not finite.
     */
    public void setPivot(double x, double y)
    {
        checkFinite("Pivot", x, y);
        pivotX = x;
        pivotY = y;
    }

    /**
     * Returns the tint.
     *
     * @return The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} by default.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Sets the tint of the render command, multiplied with the colors and the opacity of the frame by a backend that
     * supports {@link com.b3dgs.lionengine.render.ColorEffect#TINT}; bake it with the cache for another backend.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     */
    public void setTint(int argb)
    {
        tint = argb;
    }

    /**
     * Returns the alpha.
     *
     * @return The alpha in {@code [0, 1]}, {@code 1} by default.
     */
    public double getAlpha()
    {
        return alpha;
    }

    /**
     * Sets the alpha of the render command, multiplied with the opacity of the frame by a backend that supports
     * {@link com.b3dgs.lionengine.render.ColorEffect#ALPHA}, for a fade; bake it with the cache for another backend.
     *
     * @param value The alpha in {@code [0, 1]}: {@code 1} opaque, {@code 0} invisible.
     * @throws IllegalArgumentException If the value is outside {@code [0, 1]} or not a number.
     */
    public void setAlpha(double value)
    {
        if (Double.isNaN(value) || value < 0.0 || value > 1.0)
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + value);
        }
        alpha = value;
    }

    /**
     * Returns the layer.
     *
     * @return The layer of the render command, {@code 0} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the layer of the render command: commands are presented by ascending layer, then submission order.
     *
     * @param layer The layer.
     */
    public void setLayer(int layer)
    {
        this.layer = layer;
    }

    /**
     * Returns the normal map.
     *
     * @return The image of the normals, owned by its acquirer, or {@code null} for none, the default.
     */
    public Image getNormalMap()
    {
        return maps == null ? null : maps.getNormalMap();
    }

    /**
     * Sets the normal map written on every entry of the sprite: tangent-space normals as the file convention of the
     * lights (red to the right, green up, blue toward the viewer), of the size of the image the frames are drawn from.
     * The sprite releases nothing.
     *
     * @param normalMap The image of the normals, or {@code null} for none.
     * @throws IllegalArgumentException If the image is not of the size of the image of the sprite, or not at its place
     *             in its texture (a packed image takes a normal map packed at the same place, ADR-0228); nothing is
     *             changed.
     * @throws IllegalStateException If the image is released; nothing is changed.
     */
    public void setNormalMap(Image normalMap)
    {
        if (normalMap != null)
        {
            final int normalWidth = normalMap.getWidth();
            final int normalHeight = normalMap.getHeight();
            if (normalWidth != image.getWidth() || normalHeight != image.getHeight())
            {
                throw new IllegalArgumentException("Normal map not of the size of the image "
                                                   + image.getKey()
                                                   + COLON
                                                   + normalWidth
                                                   + SIZE_SEPARATOR
                                                   + normalHeight);
            }
            checkSamePlace(normalMap, image);
        }
        if (normalMap != null || maps != null)
        {
            maps().setNormalMap(normalMap);
        }
    }

    /**
     * Returns the index map of the raster.
     *
     * @return The index map, owned by the code that baked it, or {@code null} for none, the default.
     */
    public IndexMap getIndexMap()
    {
        return maps == null ? null : maps.getIndexMap();
    }

    /**
     * Returns the line palette of the raster.
     *
     * @return The line palette, owned by the code that created it, or {@code null} for none, the default.
     */
    public LinePalette getLinePalette()
    {
        return maps == null ? null : maps.getLinePalette();
    }

    /**
     * Sets the raster written on every entry of the sprite (ADR-0245, ADR-0249, REQ-RASTER-004): the sprite is then
     * drawn with a palette per line of the logical frame, each pixel whose color is a source color of the palette
     * taking the color the line palette holds for the frame line it is drawn on, whatever the position, the scale and
     * the rotation of the sprite. The index map is the one of the image the frames are drawn from
     * ({@link ImageCache#bakeIndexMap(Image, RasterPalette)}), or of an image of its size at its place; the line
     * palette is resolved from a {@link LineProgram} by its owner, once per frame. The sprite releases nothing.
     *
     * @param indexMap The index map, or {@code null} with a {@code null} line palette for no raster.
     * @param linePalette The line palette, or {@code null} with a {@code null} index map for no raster.
     * @throws IllegalArgumentException If only one of the two is {@code null}, if the index map is not of the size of
     *             the image of the sprite or not at its place in its texture, or if it does not have as many colors
     *             as the line palette; nothing is changed.
     * @throws IllegalStateException If the index map is released or the line palette is closed; nothing is changed.
     */
    public void setRaster(IndexMap indexMap, LinePalette linePalette)
    {
        if (indexMap != null || linePalette != null)
        {
            checkRaster(indexMap, linePalette, image);
            maps().setRaster(indexMap, linePalette);
        }
        else if (maps != null)
        {
            maps.setRaster(null, null);
        }
    }

    /**
     * Returns the normal map and the raster of the entries, created at the first one set.
     *
     * @return The second textures of the entries.
     */
    private SpriteMaps maps()
    {
        if (maps == null)
        {
            maps = new SpriteMaps();
        }
        return maps;
    }

    /**
     * Adds the render command of the sprite at its position ({@link #setPosition(double, double)}); none for an
     * empty frame of a frame sheet.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If the image, the normal map or the raster is released; nothing is added then.
     */
    public void render(CommandBuffer commands)
    {
        render(commands, x, y);
    }

    /**
     * Adds the render command of the sprite at a position computed for the frame, for example interpolated between
     * two steps or converted from the world by the camera, without changing the sprite; none for an empty frame of a
     * frame sheet.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The horizontal position of the pivot in logical-frame pixels, relative to the viewport (finite).
     * @param y The vertical position of the pivot in logical-frame pixels, relative to the viewport, Y down (finite).
     * @throws IllegalArgumentException If the buffer is {@code null} or a position is not finite.
     * @throws IllegalStateException If the image, the normal map or the raster is released; nothing is added then.
     */
    public void render(CommandBuffer commands, double x, double y)
    {
        ImageCache.checkNotNull(commands, "Commands");
        checkFinite(NAME_POSITION, x, y);
        final int texture = image.getTexture();
        final int normal = maps == null ? CommandBuffer.NO_NORMAL_MAP : maps.normal();
        final int slots = maps == null ? CommandBuffer.NO_RASTER : maps.slots();
        final int colors = maps == null ? CommandBuffer.NO_RASTER : maps.colors();
        if (sourceWidth > 0 && sourceHeight > 0)
        {
            commands.add(texture, sourceX, sourceY, sourceWidth, sourceHeight)
                    .position((float) x, (float) y)
                    .scale((float) scaleX, (float) scaleY)
                    .rotation((float) rotation)
                    .pivot((float) (pivotX - offsetX), (float) (pivotY - offsetY))
                    .tint(tint)
                    .alpha((float) alpha)
                    .layer(layer)
                    .normalMap(normal)
                    .raster(slots, colors);
        }
    }
}
