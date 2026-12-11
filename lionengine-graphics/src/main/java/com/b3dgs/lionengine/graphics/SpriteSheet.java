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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Image cut into cells, the frames of sprites and the tiles of a tileset (ADR-0003, ADR-0026, ADR-0033, ADR-0057,
 * ADR-0228, ADR-0237, REQ-SHEET-001, REQ-SHEET-002, REQ-SPRITE-005, REQ-ANIM-001, REQ-ATLAS-003).
 *
 * <p>
 * A sheet is created by a {@link SheetGroup}, which holds it under its id and holds its image: every cell is a region
 * of the same cached immutable image, drawn with its texture. {@link #getCellX(int)} and {@link #getCellY(int)} give
 * the top-left corner of a cell in pixels of the texture of the image, and {@link #getCellWidth(int)} and
 * {@link #getCellHeight(int)} the rest of its source rectangle. These lookups allocate nothing.
 * </p>
 *
 * <p>
 * Two forms ({@link #isGrid()}). A grid sheet ({@link SheetGrid}) has cells of one size numbered row by row from the
 * top-left cell, starting at {@code 0}. A frame sheet ({@link SheetFrames}) has a list of frames, the cell index being
 * the index in the list: each a rectangle anywhere in the image, possibly trimmed, placed at
 * {@link #getCellOffsetX(int)} and {@link #getCellOffsetY(int)} inside a full frame of {@link #getCellWidth()} by
 * {@link #getCellHeight()} pixels, possibly of size {@code 0} (a frame with no pixel); the grid values
 * ({@link #getColumns()}, {@link #getRows()}, {@link #getMargin()}, {@link #getSpacing()}) are {@code 0}. The drawers
 * of the engine draw a trimmed cell where it lies in its full frame: {@link Sprite}, {@link AnimatedSprite} and
 * {@link ParticleEmitter}; the users of a grid (a tile map, a monospaced {@link BitmapFont}) refuse a frame sheet.
 * </p>
 *
 * <p>
 * Texture coordinates (ADR-0228): for an image with its own texture they are the pixels of the image; for an image
 * packed into an atlas page ({@link ImageCache#pack(List)}) they include the place of the image in the page,
 * {@link Image#getTextureX()} and {@link Image#getTextureY()}, read when the sheet is created, so that a cell is drawn
 * with {@code commands.add(sheet.getImage().getTexture(), sheet.getCellX(cell), sheet.getCellY(cell), width, height)}
 * whether the image is packed or not. Code that reads the pixels of a cell in the image subtracts that place.
 * </p>
 *
 * <p>
 * The pivot of the cells, the point a sprite is placed, scaled and rotated about, is in pixels from the top-left
 * corner of a cell, the cell center by default (ADR-0026, ADR-0033).
 * </p>
 *
 * <p>
 * A sheet read from a definition file keeps the {@code animations} of the file: named {@link Animation} values whose
 * frames are cells of the sheet ({@link #getAnimation(String)}); a frame sheet read from an Aseprite export
 * ({@link AsepriteLoader}) keeps its tags the same way. A sheet added in code has no animation: its animations are
 * built in code.
 * </p>
 *
 * <p>
 * A sheet read from a definition file also keeps the {@code templates} of the file: named {@link ColorMapping} values,
 * such as team colors, to bake into variants of the image with {@link ImageCache#bake(Image, ColorTransform)} and
 * {@link ColorTransform#withMapping(ColorMapping)}, then draw with {@link Sprite#Sprite(SpriteSheet, Image)}. A sheet
 * added in code has no template: its colors are mapped in code the same way.
 * </p>
 *
 * <p>
 * The cells never change, the animations may ({@link #setAnimations(Map)}, the live reload of the definition file of
 * the editor). Once the group is released, the geometry stays readable but the image is released.
 * Runtime thread only, like its group (ADR-0018).
 * </p>
 *
 * @since 11.0.0
 */
public final class SpriteSheet
{
    /** Error message of a cell outside the sheet. */
    private static final String ERROR_CELL = "Cell outside the sheet ";
    /** Error message of an animation not in the sheet. */
    private static final String ERROR_ANIMATION = "Animation not in the sheet ";
    /** Name of the animation argument, for the messages. */
    private static final String NAME_ANIMATION = "Animation name";
    /** Error message of a template not in the sheet. */
    private static final String ERROR_TEMPLATE = "Template not in the sheet ";
    /** Separator of the messages. */
    private static final String COLON = ": ";
    /** Separator of the values in the messages. */
    private static final String SEPARATOR = ", ";
    /** Values per cell of a frame sheet: left, top, width, height, offset x, offset y. */
    private static final int STRIDE = 6;
    /** Index of the left edge in the values of a cell, in the texture. */
    private static final int LEFT = 0;
    /** Index of the top edge in the values of a cell, in the texture. */
    private static final int TOP = 1;
    /** Index of the width in the values of a cell. */
    private static final int WIDTH = 2;
    /** Index of the height in the values of a cell. */
    private static final int HEIGHT = 3;
    /** Index of the horizontal offset in the values of a cell. */
    private static final int OFFSET_X = 4;
    /** Index of the vertical offset in the values of a cell. */
    private static final int OFFSET_Y = 5;
    /** Name of the template argument, for the messages. */
    private static final String NAME_TEMPLATE = "Template name";

    /**
     * Counts the cells along an axis.
     *
     * @param size The size of the image along the axis, in pixels.
     * @param cell The size of a cell along the axis, in pixels.
     * @param count The number of cells requested, {@link SheetGrid#DERIVED} to derive it.
     * @param margin The margin in pixels.
     * @param spacing The spacing in pixels.
     * @return The number of cells, {@code 0} if no cell fits or the requested cells do not fit in the image.
     */
    static int count(int size, int cell, int count, int margin, int spacing)
    {
        final long result;
        if (count == SheetGrid.DERIVED)
        {
            result = ((long) size - margin + spacing) / ((long) cell + spacing);
        }
        else
        {
            result = count;
        }
        final int fitting;
        if (result <= 0 || margin + result * cell + (result - 1) * spacing > size)
        {
            fitting = 0;
        }
        else
        {
            fitting = (int) result;
        }
        return fitting;
    }

    /**
     * Counts the cells along an axis, or fails.
     *
     * @param id The sheet id, for the messages.
     * @param size The size of the image along the axis, in pixels.
     * @param cell The size of a cell along the axis, in pixels.
     * @param count The number of cells requested, {@link SheetGrid#DERIVED} to derive it.
     * @param margin The margin in pixels.
     * @param spacing The spacing in pixels.
     * @return The number of cells.
     * @throws IllegalArgumentException If no cell fits, or the requested cells do not fit in the image.
     */
    private static int countOrFail(ResourceKey id, int size, int cell, int count, int margin, int spacing)
    {
        final int result = count(size, cell, count, margin, spacing);
        if (result == 0)
        {
            throw new IllegalArgumentException("Sheet grid outside its image: "
                                               + id
                                               + SEPARATOR
                                               + count
                                               + " cells of "
                                               + cell
                                               + " pixels in "
                                               + size);
        }
        return result;
    }

    /**
     * Creates the values of the cells of a frame sheet, checking that every frame lies in the image.
     *
     * @param id The sheet id, for the messages.
     * @param image The image.
     * @param frames The frames.
     * @return The values of the cells, {@link #STRIDE} per cell, the edges in the texture of the image.
     * @throws IllegalArgumentException If a frame is outside the image.
     */
    private static int[] createCells(ResourceKey id, Image image, SheetFrames frames)
    {
        final int count = frames.size();
        final int[] cells = new int[count * STRIDE];
        for (int i = 0; i < count; i++)
        {
            final SheetFrame frame = frames.frames().get(i);
            final boolean wide = (long) frame.x() + frame.width() > image.getWidth();
            final boolean high = (long) frame.y() + frame.height() > image.getHeight();
            if (wide || high)
            {
                throw new IllegalArgumentException("Sheet frame outside its image: "
                                                   + id
                                                   + COLON
                                                   + i
                                                   + SEPARATOR
                                                   + frame);
            }
            final int base = i * STRIDE;
            cells[base + LEFT] = image.getTextureX() + frame.x();
            cells[base + TOP] = image.getTextureY() + frame.y();
            cells[base + WIDTH] = frame.width();
            cells[base + HEIGHT] = frame.height();
            cells[base + OFFSET_X] = frame.offsetX();
            cells[base + OFFSET_Y] = frame.offsetY();
        }
        return cells;
    }

    /** The id of the sheet in its group. */
    private final ResourceKey id;
    /** The image, held by the group. */
    private final Image image;
    /** Width of a cell in pixels. */
    private final int cellWidth;
    /** Height of a cell in pixels. */
    private final int cellHeight;
    /** Number of columns. */
    private final int columns;
    /** Number of rows. */
    private final int rows;
    /** Margin in pixels. */
    private final int margin;
    /** Spacing in pixels. */
    private final int spacing;
    /** Left edge of the image in its texture, in pixels. */
    private final int originX;
    /** Top edge of the image in its texture, in pixels. */
    private final int originY;
    /** Number of cells. */
    private final int cellCount;
    /** The values of the cells of a frame sheet, {@link #STRIDE} per cell, {@code null} for a grid sheet. */
    private final int[] cells;
    /** Horizontal pivot in pixels from the left edge of a cell. */
    private final double pivotX;
    /** Vertical pivot in pixels from the top edge of a cell. */
    private final double pivotY;
    /** The animations by name, in the order of the definition, unmodifiable. */
    private Map<String, Animation> animations;
    /** The names of the animations, in the order of the definition, unmodifiable. */
    private List<String> animationNames;
    /** The templates by name, in the order of the definition, unmodifiable. */
    private final Map<String, ColorMapping> templates;
    /** The names of the templates, in the order of the definition, unmodifiable. */
    private final List<String> templateNames;

    /**
     * Creates a sheet over an image, for {@link SheetGroup} only.
     *
     * @param id The id of the sheet.
     * @param image The image, held by the group.
     * @param grid The grid; derived numbers of columns and rows are computed from the size of the image.
     * @param pivotX The horizontal pivot in pixels from the left edge of a cell.
     * @param pivotY The vertical pivot in pixels from the top edge of a cell.
     * @throws IllegalArgumentException If no cell fits, or the requested cells do not fit in the image.
     */
    SpriteSheet(ResourceKey id, Image image, SheetGrid grid, double pivotX, double pivotY)
    {
        this(id, image, grid, pivotX, pivotY, Collections.emptyMap(), Collections.emptyMap());
    }

    /**
     * Creates a sheet over an image with the animations and templates of its definition, for {@link SheetGroup}
     * only.
     *
     * @param id The id of the sheet.
     * @param image The image, held by the group.
     * @param grid The grid; derived numbers of columns and rows are computed from the size of the image.
     * @param pivotX The horizontal pivot in pixels from the left edge of a cell.
     * @param pivotY The vertical pivot in pixels from the top edge of a cell.
     * @param animations The animations by name, in the order of the definition, unmodifiable, their frames inside the
     *            sheet.
     * @param templates The templates by name, in the order of the definition, unmodifiable.
     * @throws IllegalArgumentException If no cell fits, or the requested cells do not fit in the image.
     */
    SpriteSheet(ResourceKey id,
                Image image,
                SheetGrid grid,
                double pivotX,
                double pivotY,
                Map<String, Animation> animations,
                Map<String, ColorMapping> templates)
    {
        super();

        this.id = id;
        this.image = image;
        cellWidth = grid.cellWidth();
        cellHeight = grid.cellHeight();
        margin = grid.margin();
        spacing = grid.spacing();
        columns = countOrFail(id, image.getWidth(), cellWidth, grid.columns(), margin, spacing);
        rows = countOrFail(id, image.getHeight(), cellHeight, grid.rows(), margin, spacing);
        originX = image.getTextureX();
        originY = image.getTextureY();
        cellCount = columns * rows;
        cells = null;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.animations = animations;
        animationNames = List.copyOf(animations.keySet());
        this.templates = templates;
        templateNames = List.copyOf(templates.keySet());
    }

    /**
     * Creates a frame sheet over an image, for {@link SheetGroup} only.
     *
     * @param id The id of the sheet.
     * @param image The image, held by the group.
     * @param frames The frames, each checked to lie in the image.
     * @param pivotX The horizontal pivot in pixels from the left edge of a full frame.
     * @param pivotY The vertical pivot in pixels from the top edge of a full frame.
     * @throws IllegalArgumentException If a frame is outside the image.
     */
    SpriteSheet(ResourceKey id, Image image, SheetFrames frames, double pivotX, double pivotY)
    {
        this(id, image, frames, pivotX, pivotY, Collections.emptyMap(), Collections.emptyMap());
    }

    /**
     * Creates a frame sheet over an image with the animations and templates of its file, for {@link SheetGroup} only.
     *
     * @param id The id of the sheet.
     * @param image The image, held by the group.
     * @param frames The frames, each checked to lie in the image.
     * @param pivotX The horizontal pivot in pixels from the left edge of a full frame.
     * @param pivotY The vertical pivot in pixels from the top edge of a full frame.
     * @param animations The animations by name, in the order of the file, unmodifiable, their frames inside the sheet.
     * @param templates The templates by name, in the order of the file, unmodifiable.
     * @throws IllegalArgumentException If a frame is outside the image.
     */
    SpriteSheet(ResourceKey id,
                Image image,
                SheetFrames frames,
                double pivotX,
                double pivotY,
                Map<String, Animation> animations,
                Map<String, ColorMapping> templates)
    {
        super();

        this.id = id;
        this.image = image;
        cellWidth = frames.frameWidth();
        cellHeight = frames.frameHeight();
        margin = 0;
        spacing = 0;
        columns = 0;
        rows = 0;
        originX = image.getTextureX();
        originY = image.getTextureY();
        cells = createCells(id, image, frames);
        cellCount = frames.size();
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.animations = animations;
        animationNames = List.copyOf(animations.keySet());
        this.templates = templates;
        templateNames = List.copyOf(templates.keySet());
    }

    /**
     * Returns the id of the sheet.
     *
     * @return The id, unique in its group.
     */
    public ResourceKey getId()
    {
        return id;
    }

    /**
     * Returns the image of the sheet, to draw its cells with the texture of the image.
     *
     * @return The image handle held by the group: the group releases it, never the caller.
     */
    public Image getImage()
    {
        return image;
    }

    /**
     * Tells the form of the sheet.
     *
     * @return {@code true} for a grid sheet ({@link SheetGrid}), {@code false} for a frame sheet
     *         ({@link SheetFrames}).
     */
    public boolean isGrid()
    {
        return cells == null;
    }

    /**
     * Returns the width of a cell: the size of a sprite of the sheet, and the space of its pivot.
     *
     * @return The width in pixels: the cell width of a grid, the frame width of a frame sheet.
     */
    public int getCellWidth()
    {
        return cellWidth;
    }

    /**
     * Returns the height of a cell: the size of a sprite of the sheet, and the space of its pivot.
     *
     * @return The height in pixels: the cell height of a grid, the frame height of a frame sheet.
     */
    public int getCellHeight()
    {
        return cellHeight;
    }

    /**
     * Returns the number of columns.
     *
     * @return The number of columns, given or derived from the width of the image; {@code 0} for a frame sheet.
     */
    public int getColumns()
    {
        return columns;
    }

    /**
     * Returns the number of rows.
     *
     * @return The number of rows, given or derived from the height of the image; {@code 0} for a frame sheet.
     */
    public int getRows()
    {
        return rows;
    }

    /**
     * Returns the margin.
     *
     * @return The free space in pixels between the top and left edges of the image and the first cell; {@code 0} for
     *         a frame sheet.
     */
    public int getMargin()
    {
        return margin;
    }

    /**
     * Returns the spacing.
     *
     * @return The free space in pixels between two cells; {@code 0} for a frame sheet.
     */
    public int getSpacing()
    {
        return spacing;
    }

    /**
     * Returns the number of cells.
     *
     * @return The number of cells, columns times rows of a grid or the frames of a frame sheet; valid indexes go from
     *         {@code 0} to this number minus one.
     */
    public int getCellCount()
    {
        return cellCount;
    }

    /**
     * Returns the horizontal pivot of the cells.
     *
     * @return The pivot in pixels from the left edge of a cell (of a full frame), half the cell width by default.
     */
    public double getPivotX()
    {
        return pivotX;
    }

    /**
     * Returns the vertical pivot of the cells.
     *
     * @return The pivot in pixels from the top edge of a cell (of a full frame), half the cell height by default.
     */
    public double getPivotY()
    {
        return pivotY;
    }

    /**
     * Replaces the animations of the sheet, for the live reload of its definition file (REQ-EDIT-004): the cells never
     * change, the animations do. The new map is copied; the sprites that play an animation of the sheet keep theirs
     * until they are given the new one ({@link AnimatedSprite#replace(Animation)}).
     *
     * @param newAnimations The animations by name, in the order of the file, each frame a cell of the sheet (never
     *            {@code null}).
     * @throws IllegalArgumentException If the map is {@code null}, a name or an animation is {@code null}, or a frame
     *             is not a cell of the sheet; nothing is changed.
     */
    public void setAnimations(Map<String, Animation> newAnimations)
    {
        ImageCache.checkNotNull(newAnimations, "Animations");
        final Map<String, Animation> copy = new LinkedHashMap<>();
        for (final Map.Entry<String, Animation> entry : newAnimations.entrySet())
        {
            ImageCache.checkNotNull(entry.getKey(), NAME_ANIMATION);
            ImageCache.checkNotNull(entry.getValue(), "Animation");
            checkFrames(entry.getValue());
            copy.put(entry.getKey(), entry.getValue());
        }
        animations = Collections.unmodifiableMap(copy);
        animationNames = List.copyOf(copy.keySet());
    }

    /**
     * Checks that every frame of an animation is a cell of the sheet.
     *
     * @param animation The animation.
     * @throws IllegalArgumentException If a frame is not a cell of the sheet.
     */
    private void checkFrames(Animation animation)
    {
        for (int i = 0; i < animation.getFrameCount(); i++)
        {
            if (animation.getFrame(i) >= cellCount)
            {
                throw new IllegalArgumentException(ERROR_CELL + cellCount + COLON + animation.getFrame(i));
            }
        }
    }

    /**
     * Returns the names of the animations.
     *
     * @return The names of the animations of the definition, in the order of the file, unmodifiable; empty for a sheet
     *         added in code or a definition without animation.
     */
    public List<String> getAnimationNames()
    {
        return animationNames;
    }

    /**
     * Tells whether the sheet has an animation.
     *
     * @param name The name of the animation (never {@code null}).
     * @return {@code true} if its definition has an animation of this name.
     * @throws IllegalArgumentException If the name is {@code null}.
     */
    public boolean hasAnimation(String name)
    {
        ImageCache.checkNotNull(name, NAME_ANIMATION);
        return animations.containsKey(name);
    }

    /**
     * Returns an animation of the definition, whose frames are cells of this sheet.
     *
     * @param name The name of the animation (never {@code null}).
     * @return The animation.
     * @throws IllegalArgumentException If the name is {@code null}.
     * @throws IllegalStateException If the sheet has no animation of this name (see {@link #hasAnimation(String)}).
     */
    public Animation getAnimation(String name)
    {
        ImageCache.checkNotNull(name, NAME_ANIMATION);
        final Animation animation = animations.get(name);
        if (animation == null)
        {
            throw new IllegalStateException(ERROR_ANIMATION + id + COLON + name);
        }
        return animation;
    }

    /**
     * Returns the names of the templates.
     *
     * @return The names of the templates of the definition, in the order of the file, unmodifiable; empty for a sheet
     *         added in code or a definition without template.
     */
    public List<String> getTemplateNames()
    {
        return templateNames;
    }

    /**
     * Tells whether the sheet has a template.
     *
     * @param name The name of the template (never {@code null}).
     * @return {@code true} if its definition has a template of this name.
     * @throws IllegalArgumentException If the name is {@code null}.
     */
    public boolean hasTemplate(String name)
    {
        ImageCache.checkNotNull(name, NAME_TEMPLATE);
        return templates.containsKey(name);
    }

    /**
     * Returns a template: the color mapping of its definition, such as team colors, to bake into a variant of the
     * image with {@link ColorTransform#withMapping(ColorMapping)} and {@link ImageCache#bake(Image, ColorTransform)}.
     *
     * @param name The name of the template (never {@code null}).
     * @return The color mapping, {@link ColorMapping#isIdentity()} for an empty template.
     * @throws IllegalArgumentException If the name is {@code null}.
     * @throws IllegalStateException If the sheet has no template of this name (see {@link #hasTemplate(String)}).
     */
    public ColorMapping getTemplate(String name)
    {
        ImageCache.checkNotNull(name, NAME_TEMPLATE);
        final ColorMapping mapping = templates.get(name);
        if (mapping == null)
        {
            throw new IllegalStateException(ERROR_TEMPLATE + id + COLON + name);
        }
        return mapping;
    }

    /**
     * Returns the left edge of a cell in the texture of the image: the left edge of its source rectangle in a render
     * command.
     *
     * @param index The cell index, from {@code 0} at the top-left, row by row, or in the order of the frames.
     * @return The horizontal position of the cell's top-left pixel in the texture, in pixels: its position in the
     *         image, plus {@link Image#getTextureX()} for a packed image (ADR-0228).
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    public int getCellX(int index)
    {
        checkIndex(index);
        final int x;
        if (cells == null)
        {
            x = originX + margin + index % columns * (cellWidth + spacing);
        }
        else
        {
            x = cells[index * STRIDE + LEFT];
        }
        return x;
    }

    /**
     * Returns the top edge of a cell in the texture of the image: the top edge of its source rectangle in a render
     * command.
     *
     * @param index The cell index, from {@code 0} at the top-left, row by row, or in the order of the frames.
     * @return The vertical position of the cell's top-left pixel in the texture, in pixels: its position in the image,
     *         plus {@link Image#getTextureY()} for a packed image (ADR-0228).
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    public int getCellY(int index)
    {
        checkIndex(index);
        final int y;
        if (cells == null)
        {
            y = originY + margin + index / columns * (cellHeight + spacing);
        }
        else
        {
            y = cells[index * STRIDE + TOP];
        }
        return y;
    }

    /**
     * Returns the width of the pixels of a cell: the width of its source rectangle in a render command.
     *
     * @param index The cell index.
     * @return The width in pixels: {@link #getCellWidth()} on a grid, the width of the trimmed rectangle of the frame
     *         on a frame sheet, possibly {@code 0}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    public int getCellWidth(int index)
    {
        return value(index, WIDTH, cellWidth);
    }

    /**
     * Returns the height of the pixels of a cell: the height of its source rectangle in a render command.
     *
     * @param index The cell index.
     * @return The height in pixels: {@link #getCellHeight()} on a grid, the height of the trimmed rectangle of the
     *         frame on a frame sheet, possibly {@code 0}.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    public int getCellHeight(int index)
    {
        return value(index, HEIGHT, cellHeight);
    }

    /**
     * Returns the left edge of the pixels of a cell inside its full frame: a trimmed rectangle is drawn this far right
     * of the left edge of the frame.
     *
     * @param index The cell index.
     * @return The offset in pixels: {@code 0} on a grid.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    public int getCellOffsetX(int index)
    {
        return value(index, OFFSET_X, 0);
    }

    /**
     * Returns the top edge of the pixels of a cell inside its full frame: a trimmed rectangle is drawn this far below
     * the top edge of the frame.
     *
     * @param index The cell index.
     * @return The offset in pixels: {@code 0} on a grid.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    public int getCellOffsetY(int index)
    {
        return value(index, OFFSET_Y, 0);
    }

    /**
     * Returns a value of a cell.
     *
     * @param index The cell index.
     * @param field The index of the value in the values of a frame.
     * @param grid The value on a grid sheet.
     * @return The value.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    private int value(int index, int field, int grid)
    {
        checkIndex(index);
        final int value;
        if (cells == null)
        {
            value = grid;
        }
        else
        {
            value = cells[index * STRIDE + field];
        }
        return value;
    }

    /**
     * Checks a cell index.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    private void checkIndex(int index)
    {
        if (index < 0 || index >= cellCount)
        {
            throw new IndexOutOfBoundsException(ERROR_CELL + id + COLON + index + " of " + cellCount);
        }
    }
}
