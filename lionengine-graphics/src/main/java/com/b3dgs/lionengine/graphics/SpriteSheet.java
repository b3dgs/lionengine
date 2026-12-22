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

import com.b3dgs.lionengine.render.CommandBuffer;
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
 * {@link Image#getTextureX()} and {@link Image#getTextureY()}, read when the sheet is created. Code that draws a cell
 * without a {@link Sprite} calls {@link #draw(CommandBuffer, int)}, or {@link #draw(CommandBuffer, int, Image)} for a
 * variant of the image, whether they are packed or not (ADR-0461): it never adds that place itself. Code that reads
 * the pixels of a cell in the image subtracts it.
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
    /** Name of the template argument, for the messages. */
    private static final String NAME_TEMPLATE = "Template name";

    /** The id of the sheet in its group. */
    private final ResourceKey id;
    /** The image, held by the group. */
    private final Image image;
    /** The cells. */
    private final SheetCells cells;
    /** Left edge of the image in its texture, in pixels. */
    private final int originX;
    /** Top edge of the image in its texture, in pixels. */
    private final int originY;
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
     * @param cells The cells, cut in this image.
     * @param pivotX The horizontal pivot in pixels from the left edge of a cell (of a full frame).
     * @param pivotY The vertical pivot in pixels from the top edge of a cell (of a full frame).
     * @param animations The animations by name, in the order of the file, unmodifiable, their frames inside the sheet.
     * @param templates The templates by name, in the order of the file, unmodifiable.
     */
    SpriteSheet(ResourceKey id,
                Image image,
                SheetCells cells,
                double pivotX,
                double pivotY,
                Map<String, Animation> animations,
                Map<String, ColorMapping> templates)
    {
        super();

        this.id = id;
        this.image = image;
        this.cells = cells;
        originX = image.getTextureX();
        originY = image.getTextureY();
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
        return cells.getColumns() > 0;
    }

    /**
     * Returns the width of a cell: the size of a sprite of the sheet, and the space of its pivot.
     *
     * @return The width in pixels: the cell width of a grid, the frame width of a frame sheet.
     */
    public int getCellWidth()
    {
        return cells.getWidth();
    }

    /**
     * Returns the height of a cell: the size of a sprite of the sheet, and the space of its pivot.
     *
     * @return The height in pixels: the cell height of a grid, the frame height of a frame sheet.
     */
    public int getCellHeight()
    {
        return cells.getHeight();
    }

    /**
     * Returns the number of columns.
     *
     * @return The number of columns, given or derived from the width of the image; {@code 0} for a frame sheet.
     */
    public int getColumns()
    {
        return cells.getColumns();
    }

    /**
     * Returns the number of rows.
     *
     * @return The number of rows, given or derived from the height of the image; {@code 0} for a frame sheet.
     */
    public int getRows()
    {
        return cells.getRows();
    }

    /**
     * Returns the margin.
     *
     * @return The free space in pixels between the top and left edges of the image and the first cell; {@code 0} for
     *         a frame sheet.
     */
    public int getMargin()
    {
        return cells.getMargin();
    }

    /**
     * Returns the spacing.
     *
     * @return The free space in pixels between two cells; {@code 0} for a frame sheet.
     */
    public int getSpacing()
    {
        return cells.getSpacing();
    }

    /**
     * Returns the number of cells.
     *
     * @return The number of cells, columns times rows of a grid or the frames of a frame sheet; valid indexes go from
     *         {@code 0} to this number minus one.
     */
    public int getCellCount()
    {
        return cells.size();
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
            if (animation.getFrame(i) >= cells.size())
            {
                throw new IllegalArgumentException(ERROR_CELL + cells.size() + COLON + animation.getFrame(i));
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
        return value(index, SheetCells.LEFT);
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
        return value(index, SheetCells.TOP);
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
        return value(index, SheetCells.WIDTH);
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
        return value(index, SheetCells.HEIGHT);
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
        return value(index, SheetCells.OFFSET_X);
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
        return value(index, SheetCells.OFFSET_Y);
    }

    /**
     * Returns the values of cells in a row, for the drawers of the package that read them in place.
     *
     * @param first The first cell, in {@code [0, getCellCount())}.
     * @param count The number of cells, inside the sheet.
     * @return A copy of the values, {@link SheetCells#STRIDE} per cell.
     */
    int[] copyCells(int first, int count)
    {
        return cells.copy(first, count);
    }

    /**
     * Returns a value of a cell.
     *
     * @param index The cell index.
     * @param field The index of the value in the values of a cell.
     * @return The value.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    private int value(int index, int field)
    {
        checkIndex(index);
        return cells.get(index, field);
    }

    /**
     * Adds a render entry drawing the pixels of a cell from the image of the sheet, packed or not, with the default
     * values of an entry: at the position {@code (0, 0)}, unscaled, opaque, in the layer {@code 0}. The entry is the
     * trimmed rectangle of the cell: the caller adds {@link #getCellOffsetX(int)} and {@link #getCellOffsetY(int)}
     * to its place on a frame sheet that is trimmed, or draws with a {@link Sprite}. Allocates nothing.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param cell The cell index.
     * @return The commands given, to set the other fields of the entry.
     * @throws IllegalArgumentException If the commands are {@code null}, or the cell has no pixel; nothing is added
     *             then.
     * @throws IllegalStateException If the image is released, with the group; nothing is added then.
     * @throws IndexOutOfBoundsException If the cell is outside {@code [0, getCellCount())}; nothing is added then.
     */
    public CommandBuffer draw(CommandBuffer commands, int cell)
    {
        ImageCache.checkNotNull(commands, "Commands");
        return commands.add(image.getTexture(),
                            getCellX(cell),
                            getCellY(cell),
                            getCellWidth(cell),
                            getCellHeight(cell));
    }

    /**
     * Adds a render entry drawing the pixels of a cell from another image laid out as the image of the sheet, such as
     * a variant baked by the cache, as {@link #draw(CommandBuffer, int)} does from the image of the sheet. The two
     * images are packed or not, each on its own. Allocates nothing.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param cell The cell index.
     * @param variant The image to draw from, of the size of the image of the sheet, owned by its acquirer (never
     *            {@code null}).
     * @return The commands given, to set the other fields of the entry.
     * @throws IllegalArgumentException If an argument is {@code null}, the cell has no pixel, or the cell is not
     *             inside the variant; nothing is added then.
     * @throws IllegalStateException If the variant is released; nothing is added then.
     * @throws IndexOutOfBoundsException If the cell is outside {@code [0, getCellCount())}; nothing is added then.
     */
    public CommandBuffer draw(CommandBuffer commands, int cell, Image variant)
    {
        ImageCache.checkNotNull(variant, "Variant");
        return variant.draw(commands,
                            getCellX(cell) - originX,
                            getCellY(cell) - originY,
                            getCellWidth(cell),
                            getCellHeight(cell));
    }

    /**
     * Checks a cell index.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCellCount())}.
     */
    private void checkIndex(int index)
    {
        if (index < 0 || index >= cells.size())
        {
            throw new IndexOutOfBoundsException(ERROR_CELL + id + COLON + index + " of " + cells.size());
        }
    }
}
