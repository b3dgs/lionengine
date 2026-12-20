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
 * Render commands of one frame, in preallocated parallel primitive arrays (ADR-0026, ADR-0031, ADR-0033, ADR-0196,
 * ADR-0209, ADR-0245, ADR-0256, ADR-0351, REQ-SPRITE-008, REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-016,
 * REQ-SPRITE-017, REQ-SPRITE-018, REQ-FILTER-009, REQ-RASTER-001, REQ-RASTER-002, REQ-FLOOR-002).
 *
 * <p>
 * Each frame, the render code clears the buffer, then adds one entry per draw with
 * {@link #add(int, int, int, int, int)} and completes the entry just added with the chained setters, for example
 * {@code commands.add(texture, 0, 0, 16, 16).position(x, y).layer(2)}. Each setter changes one field of the last entry
 * added and nothing else: the setters can be called in any order, a second call to the same setter replaces the first
 * value, and no setter applies to the entries added later. Unset fields keep their defaults: position
 * {@code (0, 0)}, scale {@code 1}, rotation {@code 0}, pivot {@code (0, 0)}, no tint ({@link #NO_TINT}), alpha
 * {@code 1}, layer {@code 0}, blend mode {@link BlendMode#NORMAL}, no normal map ({@link #NO_NORMAL_MAP}), no raster
 * ({@link #NO_RASTER}).
 * Positions are logical-frame pixels relative to the viewport, and give where the pivot is drawn; the pivot is in
 * pixels from the top-left of the source rectangle; rotations are degrees, counter-clockwise on screen. An entry is
 * scaled, then rotated, then translated to its position, all about its pivot (ADR-0026). The render backend then
 * presents the entries by ascending layer, then submission order, each combined with the frame under it by its blend
 * mode, without modifying the buffer.
 * </p>
 *
 * <p>
 * A viewport set with {@link #setViewport(Viewport)} clips and offsets the entries added after it, until the next
 * viewport or {@link #resetViewport()}; the default viewport is the whole logical frame. A viewport with a zoom
 * ({@link Viewport#zoom()}, ADR-0351) draws those entries with their position and their size multiplied by its zoom
 * from its top-left corner, and the lights of the lighting stages added under it too, while the entries added after
 * {@link #resetViewport()} (a heads-up display, a menu, a cursor) are drawn at their own size: the getters of the
 * buffer give the values as set, and a backend reads the zoom of an entry with {@link RenderCommand#getViewportZoom()}
 * after {@link #read(int, RenderCommand)}, and the zoom of a stage with {@link RenderStage#getViewportZoom()}; the
 * buffer has no checked getter for it. When full, the buffer doubles its capacity at the next
 * {@link #add(int, int, int, int, int)}; once it fits the busiest frame, it allocates nothing
 * (ADR-0019). Thread: the runtime thread writes it in the render phase and the backend reads it in
 * {@code present}; not thread-safe.
 * </p>
 *
 * <p>
 * Between the entries of two layers, the backend runs the stages of the buffer (ADR-0209): an effect added with
 * {@link #effect(int, OutputFilter)} runs a custom post filter on the logical frame drawn so far, inside the viewport
 * current when it was added, after every entry of a layer up to its own and before every entry of a higher layer; a
 * lighting added with {@link #lighting(int, int)}, and its lights added with
 * {@link #light(float, float, float, int, float)}, multiplies the frame drawn so far by a light map at the same place
 * (REQ-SPRITE-016), each light lighting the pixels where an entry with a normal map set by {@link #normalMap(int)}
 * was drawn by their direction, from the height set by {@link #lightHeight(float)} (REQ-SPRITE-017). The stages of
 * one layer run in the order added. The stages and lights grow like the entries and are removed by {@link #clear()}.
 * </p>
 *
 * <p>
 * Line tables (ADR-0256): an entry given a {@link LineTable} by {@link #lines(LineTable, int, WrapMode)} is drawn line
 * by line, each line at its own position and step in its source rectangle, instead of as a quad (REQ-FLOOR-002); a
 * line scroll added with {@link #lineScroll(int, LineTable)} is a stage that walks the lines of the frame drawn so
 * far the same way (REQ-RASTER-002). An entry has no line table by default.
 * </p>
 *
 * <p>
 * Guard band (ADR-0452): {@link #setGuard(int)} widens the drawing target of the backend by a number of columns
 * left and right of the logical frame, never presented. A viewport that reaches beyond the logical frame then has its
 * entries and stages drawn into the band instead of being cut at the edge of the frame, and a line scroll whose
 * viewport covers the band shifts the real pixels of the band into the frame instead of repeating the edge pixel. The
 * logical frame, its presentation, its capture and the mapping of the pointer are unchanged. The buffer has no guard
 * by default.
 * </p>
 *
 * <p>
 * Raster effects (ADR-0245): an entry given a raster by {@link #raster(int, int)} takes, line by line of the logical
 * frame, the colors of a line palette in place of the few colors of its texture (REQ-RASTER-001). A line is a row of
 * pixels of the logical frame, {@code 0} at the top, whatever the viewport.
 * </p>
 *
 * @since 11.0.0
 */
public final class CommandBuffer
{
    /** Tint of an entry without tint: opaque white, which leaves the colors unchanged. */
    public static final int NO_TINT = 0xFFFFFFFF;
    /**
     * No normal-map texture: the entry writes no normal (ADR-0209, REQ-SPRITE-017); texture handles are positive
     * ({@link TextureStore#create(int, int, int[])}).
     */
    public static final int NO_NORMAL_MAP = 0;
    /**
     * No index map or no line palette: the entry is drawn without raster (ADR-0245, REQ-RASTER-001); the handles of a
     * {@link TextureStore} are positive.
     */
    public static final int NO_RASTER = 0;
    /** Mask of a handle in the low half of a raster. */
    private static final long HANDLE_MASK = 0xFFFFFFFFL;

    /** Capacity growth factor. */
    private static final int GROWTH = 2;
    /** Color channels of a {@code 0xRRGGBB} value. */
    private static final int RGB = 0xFFFFFF;
    /** Name of a line table, for the message of a refusal. */
    private static final String NAME_TABLE = "Line table";
    /** Error message of a {@code null} holder. */
    private static final String ERROR_TARGET = "Target must not be null";

    /** Texture handles. */
    private int[] textures;
    /** Source rectangle left edges. */
    private int[] sourceX;
    /** Source rectangle top edges. */
    private int[] sourceY;
    /** Source rectangle widths. */
    private int[] sourceWidth;
    /** Source rectangle heights. */
    private int[] sourceHeight;
    /** Horizontal positions. */
    private float[] positionX;
    /** Vertical positions. */
    private float[] positionY;
    /** Horizontal scales. */
    private float[] scaleX;
    /** Vertical scales. */
    private float[] scaleY;
    /** Rotations in degrees. */
    private float[] rotations;
    /** Horizontal pivots. */
    private float[] pivotX;
    /** Vertical pivots. */
    private float[] pivotY;
    /** Tints. */
    private int[] tints;
    /** Alphas. */
    private float[] alphas;
    /** Layers. */
    private int[] layers;
    /** Ordinals of the blend modes. */
    private byte[] blends;
    /** Normal-map texture handles, {@link #NO_NORMAL_MAP} for none. */
    private int[] normalMaps;
    /** Rasters: the index-map handle in the high half, the line-palette handle in the low half, {@code 0} for none. */
    private long[] rasters;
    /** Viewport index of each entry in {@link #viewports}. */
    private int[] entryViewports;
    /** Number of entries. */
    private int size;
    /** Viewports: the whole logical frame, those set since the last clear, and the one of the next entries. */
    private final CommandViewports viewports;
    /** Line tables of the entries drawn through one. */
    private final CommandLines lines = new CommandLines();
    /** Entries in presentation order, computed at the first read after a change. */
    private final EntryOrder order = new EntryOrder();
    /** Stages run between the entries of two layers. */
    private final CommandStages stages = new CommandStages();
    /** Columns of the guard band left and right of the logical frame, {@code 0} for none (ADR-0452). */
    private int guard;

    /**
     * Creates an empty buffer.
     *
     * @param logicalWidth The logical frame width in pixels, the width of the default viewport (positive).
     * @param logicalHeight The logical frame height in pixels, the height of the default viewport (positive).
     * @param capacity The initial number of entries (positive).
     * @throws IllegalArgumentException If an argument is not positive.
     */
    public CommandBuffer(int logicalWidth, int logicalHeight, int capacity)
    {
        viewports = new CommandViewports(logicalWidth, logicalHeight);
        CommandChecks.positive(capacity, "Capacity");
        allocate(capacity);
    }

    /**
     * Removes every entry, stage and viewport; the next entries use the whole logical frame. Call it at the start of
     * each frame. The capacity is kept.
     */
    public void clear()
    {
        stages.clear();
        size = 0;
        viewports.clear();
        lines.clear();
        order.invalidate();
    }

    /**
     * Sets the logical frame size of the buffer, the size of its default viewport and the height its line tables must
     * cover, after a switch of the logical frame of the platform between two scenes (ADR-0451, REQ-DISPLAY-012); then
     * removes every entry, stage and viewport, as {@link #clear()}. The size given at creation, or to the last resize,
     * is the width and height of the viewport of an entry added without one ({@link #getViewportWidth(int)}). The
     * capacity is kept, and nothing is allocated.
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing changes then.
     * @since 11.0.0
     */
    public void resize(int logicalWidth, int logicalHeight)
    {
        viewports.resize(logicalWidth, logicalHeight);
        guard = Math.min(guard, logicalWidth);
        clear();
    }

    /**
     * Sets the guard band of the frame (ADR-0452): the backend draws on a target wider than the logical frame by this
     * number of columns on its left and on its right, the column {@code x} of the logical frame being the column
     * {@code x + columns} of the target, and presents only the logical frame. An entry or a stage is clipped to its
     * viewport kept inside the target instead of inside the logical frame: a viewport from {@code -columns} to
     * {@code width + columns} draws the band, a line scroll in it reads the band, and the whole-frame viewport of
     * {@link #resetViewport()} stays the logical frame. The presentation, the output filters, the capture and the
     * mapping of the pointer see the logical frame only; an effect stage runs its filter on the whole target. The
     * guard is kept by {@link #clear()}, lowered to the new width by {@link #resize(int, int)}, and read by the backend
     * at each present; {@code 0}, the default, draws on the logical frame alone, as before.
     *
     * @param columns The number of columns of the band on each side, in logical pixels, in {@code [0, width]} of the
     *            logical frame.
     * @throws IllegalArgumentException If {@code columns} is negative or larger than the logical frame width; the
     *             guard is unchanged.
     * @since 11.0.0
     */
    public void setGuard(int columns)
    {
        if (columns < 0 || columns > viewports.getFrameWidth())
        {
            throw new IllegalArgumentException("Guard outside [0, " + viewports.getFrameWidth()
                                               + "]: "
                                               + columns);
        }
        guard = columns;
    }

    /**
     * Returns the guard band of the frame (ADR-0452): the number of columns the drawing target has left and right of
     * the logical frame, which {@link #read(int, RenderCommand)} and {@link #readStage(int, RenderStage)} add to the
     * left edge of each viewport.
     *
     * @return The number of columns on each side, {@code 0} for none.
     * @since 11.0.0
     */
    public int getGuard()
    {
        return guard;
    }

    /**
     * Sets the viewport of the entries added from now on, and of the stages: the rectangle that clips and offsets them,
     * and the zoom they are drawn at ({@link Viewport}, ADR-0351).
     *
     * @param viewport The viewport, in logical-frame pixels (never {@code null}).
     * @throws IllegalArgumentException If {@code viewport} is {@code null}.
     */
    public void setViewport(Viewport viewport)
    {
        viewports.set(viewport);
    }

    /**
     * Sets the whole logical frame, without zoom, as the viewport of the entries added from now on.
     */
    public void resetViewport()
    {
        viewports.reset();
    }

    /**
     * Adds an entry with the default values, drawing a rectangle of a texture.
     *
     * @param texture The texture handle of the backend's {@link TextureStore}.
     * @param x The left edge of the source rectangle in texture pixels.
     * @param y The top edge of the source rectangle in texture pixels.
     * @param width The width of the source rectangle in pixels (positive).
     * @param height The height of the source rectangle in pixels (positive).
     * @return This buffer, to set the other fields of the entry.
     * @throws IllegalArgumentException If {@code width} or {@code height} is not positive.
     */
    public CommandBuffer add(int texture, int x, int y, int width, int height)
    {
        CommandChecks.positive(width, "Source width");
        CommandChecks.positive(height, "Source height");
        if (size == textures.length)
        {
            allocate(size * GROWTH);
        }
        final int entry = size;
        textures[entry] = texture;
        sourceX[entry] = x;
        sourceY[entry] = y;
        sourceWidth[entry] = width;
        sourceHeight[entry] = height;
        positionX[entry] = 0.0F;
        positionY[entry] = 0.0F;
        scaleX[entry] = 1.0F;
        scaleY[entry] = 1.0F;
        rotations[entry] = 0.0F;
        pivotX[entry] = 0.0F;
        pivotY[entry] = 0.0F;
        tints[entry] = NO_TINT;
        alphas[entry] = 1.0F;
        layers[entry] = 0;
        blends[entry] = (byte) BlendMode.NORMAL.ordinal();
        normalMaps[entry] = NO_NORMAL_MAP;
        rasters[entry] = NO_RASTER;
        entryViewports[entry] = viewports.getCurrent();
        lines.reset(entry);
        size++;
        order.invalidate();
        return this;
    }

    /**
     * Sets where the pivot of the last entry is drawn.
     *
     * @param x The horizontal position in logical-frame pixels, relative to the viewport.
     * @param y The vertical position in logical-frame pixels, relative to the viewport.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer position(float x, float y)
    {
        final int entry = CommandChecks.last(size);
        positionX[entry] = x;
        positionY[entry] = y;
        return this;
    }

    /**
     * Sets the scale of the last entry, around its pivot.
     *
     * @param x The horizontal scale ({@code 1} for none, negative to mirror).
     * @param y The vertical scale ({@code 1} for none, negative to flip).
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer scale(float x, float y)
    {
        final int entry = CommandChecks.last(size);
        scaleX[entry] = x;
        scaleY[entry] = y;
        return this;
    }

    /**
     * Sets the rotation of the last entry, around its pivot.
     *
     * @param degrees The rotation in degrees, counter-clockwise on screen.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer rotation(float degrees)
    {
        rotations[CommandChecks.last(size)] = degrees;
        return this;
    }

    /**
     * Sets the pivot of the last entry: the point of the source rectangle drawn at the position, scaled and rotated
     * around.
     *
     * @param x The horizontal pivot in pixels from the left edge of the source rectangle.
     * @param y The vertical pivot in pixels from the top edge of the source rectangle.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer pivot(float x, float y)
    {
        final int entry = CommandChecks.last(size);
        pivotX[entry] = x;
        pivotY[entry] = y;
        return this;
    }

    /**
     * Sets the tint of the last entry, multiplied with the texture colors and opacity, by a backend that supports
     * {@link ColorEffect#TINT}; another backend draws the entry without tint.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link #NO_TINT} for none.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer tint(int argb)
    {
        tints[CommandChecks.last(size)] = argb;
        return this;
    }

    /**
     * Sets the opacity of the last entry, multiplied with the texture opacity, by a backend that supports
     * {@link ColorEffect#ALPHA}; another backend draws the entry with the opacity of the texture alone.
     *
     * @param alpha The opacity in {@code [0, 1]}, {@code 1} for opaque.
     * @return This buffer.
     * @throws IllegalArgumentException If {@code alpha} is outside {@code [0, 1]} or not a number.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer alpha(float alpha)
    {
        if (Float.isNaN(alpha) || alpha < 0.0F || alpha > 1.0F)
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
        alphas[CommandChecks.last(size)] = alpha;
        return this;
    }

    /**
     * Sets the layer of the last entry: entries are presented by ascending layer, then submission order.
     *
     * @param layer The layer.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer layer(int layer)
    {
        layers[CommandChecks.last(size)] = layer;
        order.invalidate();
        return this;
    }

    /**
     * Sets how the last entry is combined with the frame under it. The mode never changes the drawing order (ADR-0196).
     *
     * @param mode The blend mode, {@link BlendMode#NORMAL} by default (never {@code null}).
     * @return This buffer.
     * @throws IllegalArgumentException If {@code mode} is {@code null}; the entry is left unchanged.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer blend(BlendMode mode)
    {
        if (mode == null)
        {
            throw new IllegalArgumentException("Blend mode must not be null");
        }
        blends[CommandChecks.last(size)] = (byte) mode.ordinal();
        return this;
    }

    /**
     * Sets the normal map of the last entry (ADR-0209, REQ-SPRITE-017): a texture of the backend's
     * {@link TextureStore} read with the source rectangle, the transform and the sampling of the texture of the entry,
     * holding tangent-space normals in the OpenGL convention: red to the right, green up, blue toward the viewer, each
     * channel {@code (n + 1) / 2 * 255}, the alpha ignored; a texel decoding to a zero vector is no normal. In a frame
     * with a lighting stage, each {@link BlendMode#NORMAL} entry writes to each pixel it covers with an opacity of at
     * least one half (texel alpha times tint alpha times alpha), in the presentation order, its normal, rotated and
     * flipped with the entry, or no normal when it has no normal map; the lighting stages after it light a pixel with
     * a normal by its direction (see {@link #lightHeight(float)}). An entry of another blend mode writes no normal. A
     * normal map that is not alive is no normal map.
     *
     * @param texture The normal-map texture handle, {@link #NO_NORMAL_MAP} (the default of each entry) for none.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer normalMap(int texture)
    {
        normalMaps[CommandChecks.last(size)] = texture;
        return this;
    }

    /**
     * Sets the raster of the last entry (ADR-0245, REQ-RASTER-001): an index map and a line palette of the backend's
     * {@link TextureStore}, created by {@link TextureStore#createIndexMap(int, int, int, int, int, byte[])} and
     * {@link TextureStore#createLinePalette(int, int, int[])}. The index map gives each texel of its rectangle of the
     * texture of the entry a slot, {@code 0} or {@code 1} to the number of colors; the line palette gives that many
     * colors for each line of the logical frame. At a pixel of the frame line {@code y} drawn from a texel of slot
     * {@code s} of at least {@code 1}, the red, green and blue of the texel become the color {@code s - 1} of the line
     * {@code min(y, lines - 1)} of the palette, its alpha kept; then the tint, the alpha and the blend mode of the
     * entry apply as for every entry. A texel of slot {@code 0}, or outside the rectangle of the index map, is drawn
     * unchanged. The line is the one of the pixel on the logical frame, {@code 0} at the top, whatever the viewport,
     * the scale and the rotation of the entry. An entry whose index map or line palette is not alive, or whose two
     * resources do not have the same number of colors, is drawn without raster. The normal map of the entry is
     * unchanged by its raster. A backend reads the raster of an entry with {@link RenderCommand#getIndexMap()} and
     * {@link RenderCommand#getLinePalette()} after {@link #read(int, RenderCommand)}; the buffer has no checked getter
     * for it.
     *
     * @param indexMap The index-map handle, {@link #NO_RASTER} (the default of each entry) for none.
     * @param linePalette The line-palette handle, {@link #NO_RASTER} (the default of each entry) for none.
     * @return This buffer.
     * @throws IllegalStateException If no entry was added since the last clear.
     */
    public CommandBuffer raster(int indexMap, int linePalette)
    {
        final int entry = CommandChecks.last(size);
        rasters[entry] = ((long) indexMap << Integer.SIZE) | (linePalette & HANDLE_MASK);
        return this;
    }

    /**
     * Draws the last entry through a line table instead of as a quad (ADR-0256, REQ-FLOOR-002): the entry covers
     * {@code width} pixels from the left edge of its position and one row of pixels per line of the table from its
     * top edge, both rounded down. The line {@code r} shows the row {@link LineTable#getSourceRow(int)} of the source
     * rectangle of the entry, walked from {@link LineTable#getStart(int)} with {@link LineTable#getStep(int)}: the
     * pixel {@code x} of the line shows the source column {@code floor((start + x * step) / LineTable.ONE)}, taken
     * modulo the width of the source rectangle ({@link WrapMode#REPEAT}) or kept between its first and its last
     * column ({@link WrapMode#CLAMP}). A line whose source row is outside the source rectangle draws nothing.
     *
     * <p>
     * The entry is ordered by its layer, clipped to its viewport, tinted, faded and blended as every entry (ADR-0026,
     * ADR-0196). Its scale, its rotation, its pivot, its normal map and its raster are not used. The buffer refers to
     * the table until the next {@link #clear()}: its owner writes it before the present and not during it.
     * </p>
     *
     * @param table The line table (never {@code null}).
     * @param width The width drawn, in pixels of the logical frame (positive).
     * @param wrap What a line shows beyond the source rectangle (never {@code null}).
     * @return This buffer.
     * @throws IllegalArgumentException If {@code table} or {@code wrap} is {@code null}, or {@code width} is not
     *             positive.
     * @throws IllegalStateException If no entry was added since the last {@link #clear()}.
     */
    public CommandBuffer lines(LineTable table, int width, WrapMode wrap)
    {
        CommandChecks.given(table, NAME_TABLE);
        CommandChecks.given(wrap, "Wrap mode");
        CommandChecks.positive(width, "Line width");
        lines.set(CommandChecks.last(size), table, width, wrap);
        return this;
    }

    /**
     * Adds an effect stage (ADR-0209, REQ-FILTER-009): after every entry of a layer lower than or equal to
     * {@code layer} is drawn, and before every entry of a higher layer, the backend runs the filter on the logical
     * frame drawn so far, at the logical size, and its output replaces the frame inside the current viewport, clipped
     * to the frame; the pixels outside it are unchanged, and the entries of the higher layers are drawn over the
     * result unchanged. The stages of one layer run in the order added. The filter runs as in the output chain: its
     * shader or its passes on a GPU backend, the logical size being the size of its source and of its output, its
     * {@link CpuFilter} on a CPU backend, with the values of its parameters set on the backend. A backend that does
     * not support the filter ({@link RenderBackend#isSupported(OutputFilter)}, for example a filter not registered on
     * it) skips the stage. The stage does not change the entries, and is not a setter of the last entry.
     *
     * @param layer The layer after which the effect runs.
     * @param filter A custom post filter (never {@code null}, of kind {@link FilterKind#POST}, not standard).
     * @throws IllegalArgumentException If {@code filter} is {@code null}, standard or a scaling filter.
     */
    public void effect(int layer, OutputFilter filter)
    {
        if (filter == null || filter.isStandard() || filter.kind() != FilterKind.POST)
        {
            throw new IllegalArgumentException("Not a custom post filter: " + filter);
        }
        stages.addEffect(layer, filter, viewports.getCurrent());
    }

    /**
     * Adds a lighting stage (ADR-0209, REQ-SPRITE-016): after every entry of a layer lower than or equal to
     * {@code layer} is drawn, and before every entry of a higher layer, the backend multiplies the frame inside the
     * current viewport, clipped to the frame, by a light map: the ambient color plus the lights added to the stage by
     * {@link #light(float, float, float, int, float)}, clamped to {@code 255} per channel. Each channel of the frame
     * becomes {@code d * L / 255}, rounded half up on the CPU, within 2 units on a GPU; the frame stays opaque, the
     * pixels outside the viewport are unchanged, and the entries of the higher layers are drawn over the result unlit.
     * The stages of one layer run in the order added, effects and lightings mixed. Each lighting stage has its own
     * lights. The stage does not change the entries, and is not a setter of the last entry.
     *
     * @param layer The layer after which the lighting runs.
     * @param ambient The ambient color, {@code 0xRRGGBB}, the alpha byte ignored: {@code 0xFFFFFF} leaves the frame
     *            unchanged where no light reaches, {@code 0x000000} is total darkness.
     */
    public void lighting(int layer, int ambient)
    {
        stages.addLighting(layer, ambient & RGB, viewports.getCurrent());
    }

    /**
     * Adds a point light to the last lighting stage added since the last {@link #clear()} (ADR-0209, REQ-SPRITE-016).
     * At a pixel whose center {@code p} is at the distance {@code d} of the light, each channel {@code c} of the light
     * map gains {@code round(C_c * intensity * f(d / radius))}, with {@code f(t) = (1 - t) * (1 - t)} below
     * {@code 1} and {@code 0} beyond, {@code C} the color of the light in {@code [0, 255]}. The number of lights is not
     * limited.
     *
     * @param x The horizontal position of the light in logical-frame pixels, relative to the viewport of the stage.
     * @param y The vertical position of the light in logical-frame pixels, relative to the viewport of the stage.
     * @param radius The radius in pixels, beyond which the light adds nothing (finite and positive).
     * @param color The color, {@code 0xRRGGBB}, the alpha byte ignored.
     * @param intensity The intensity (finite, not negative): {@code 1} for the color as given, more to saturate.
     * @return This buffer, to set the height of the light with {@link #lightHeight(float)}.
     * @throws IllegalArgumentException If {@code radius} or {@code intensity} is out of range; nothing is added.
     * @throws IllegalStateException If no lighting stage was added since the last clear; nothing is added.
     */
    public CommandBuffer light(float x, float y, float radius, int color, float intensity)
    {
        if (Float.isNaN(radius) || radius <= 0.0F || Float.isInfinite(radius))
        {
            throw new IllegalArgumentException("Radius not finite and positive: " + radius);
        }
        if (Float.isNaN(intensity) || intensity < 0.0F || Float.isInfinite(intensity))
        {
            throw new IllegalArgumentException("Intensity not finite and not negative: " + intensity);
        }
        stages.addLight(x, y, radius, color & RGB, intensity);
        return this;
    }

    /**
     * Sets the height of the last light added since the last {@link #clear()} (ADR-0209, REQ-SPRITE-017): its distance
     * above the frame plane, half its radius by default. At a pixel center {@code p} where an entry drawn before the
     * stage wrote a normal {@code n} (see {@link #normalMap(int)}), each channel the light adds is multiplied by the
     * diffuse factor {@code max(0, n . normalize(x - p_x, p_y - y, height))}, the vertical axis turned up, {@code 1}
     * when the light is at the pixel center itself; where no normal was written, the factor is {@code 1}. A low light
     * grazes the surfaces, a high one lights them from the front.
     *
     * @param height The height in pixels above the frame plane (finite, not negative).
     * @return This buffer.
     * @throws IllegalArgumentException If {@code height} is out of range; the light is unchanged.
     * @throws IllegalStateException If no light was added since the last clear.
     */
    public CommandBuffer lightHeight(float height)
    {
        if (Float.isNaN(height) || height < 0.0F || Float.isInfinite(height))
        {
            throw new IllegalArgumentException("Height not finite and not negative: " + height);
        }
        stages.setLightHeight(height);
        return this;
    }

    /**
     * Adds a line scroll run after the entries of a layer, inside the viewport of the next entries (ADR-0245, ADR-0256,
     * REQ-RASTER-002): each line of the logical frame drawn so far is replaced, inside the viewport, by the line of the
     * frame its row of the table names, walked from the start with the step of that row. The line {@code r} of the
     * table is the line {@code r} of the logical frame, whatever the viewport, and the pixel {@code x} of its walk is
     * the column {@code x} of the logical frame; its source row is a line of the frame and its positions are columns of
     * the frame, both kept inside the viewport clipped to the drawing target: the edge pixel is repeated. With a guard
     * ({@link #setGuard(int)}, ADR-0452), a viewport that reaches into the band reads the columns of the band drawn by
     * the layers below, so that a line shifted to the right shows them at the left edge of the logical frame. The
     * table has at least as many lines as the logical frame. A shift of a line by {@code o} whole pixels to the right
     * is the start {@code -o * LineTable.ONE} with the step {@link LineTable#ONE}.
     *
     * <p>
     * The stage runs once the entries of the layers up to {@code layer} are drawn, and the entries of the layers
     * above it are drawn over its result, untouched: a heads-up display, for example. The buffer refers to the table
     * until the next {@link #clear()}.
     * </p>
     *
     * @param layer The layer after which the stage runs.
     * @param table The line table (never {@code null}), of at least the height of the logical frame in lines.
     * @throws IllegalArgumentException If {@code table} is {@code null} or has fewer lines than the logical frame;
     *             nothing is added.
     */
    public void lineScroll(int layer, LineTable table)
    {
        CommandChecks.given(table, NAME_TABLE);
        if (table.getLineCount() < viewports.getFrameHeight())
        {
            throw new IllegalArgumentException("Line table of " + table.getLineCount()
                                               + " lines for a frame of "
                                               + viewports.getFrameHeight());
        }
        stages.addLineScroll(layer, table, viewports.getCurrent());
    }

    /**
     * Returns the number of stages.
     *
     * @return The number of stages since the last clear.
     */
    public int getStageCount()
    {
        return stages.size();
    }

    /**
     * Reads the stage running at a rank into a holder: stages by ascending layer, then in the order added; the order
     * is computed once after each change, without allocation (ADR-0209). The left edge of its viewport is moved right
     * by the guard ({@link #getGuard()}, ADR-0452): a column of the drawing target.
     *
     * @param rank The rank in running order, in {@code [0, getStageCount())}.
     * @param target The holder to fill (never {@code null}).
     * @throws IllegalArgumentException If {@code target} is {@code null}.
     * @throws IndexOutOfBoundsException If {@code rank} is outside {@code [0, getStageCount())}.
     */
    public void readStage(int rank, RenderStage target)
    {
        if (target == null)
        {
            throw new IllegalArgumentException(ERROR_TARGET);
        }
        final int stage = stages.get(rank);
        stages.read(stage, target);
        final int viewport = stages.getViewport(stage);
        target.viewportX = viewports.getX(viewport, guard);
        target.viewportY = viewports.getY(viewport);
        target.viewportWidth = viewports.getWidth(viewport);
        target.viewportHeight = viewports.getHeight(viewport);
        target.viewportZoom = viewports.getZoom(viewport);
    }

    /**
     * Returns the number of entries.
     *
     * @return The number of entries since the last clear.
     */
    public int size()
    {
        return size;
    }

    /**
     * Returns the number of entries the buffer holds without growing.
     *
     * @return The capacity.
     */
    public int getCapacity()
    {
        return textures.length;
    }

    /**
     * Returns the entry presented at a rank: entries by ascending layer, then submission order. The order is computed
     * once after each change, without allocation.
     *
     * @param rank The rank in presentation order, in {@code [0, size())}.
     * @return The entry index, for the getters.
     * @throws IndexOutOfBoundsException If {@code rank} is outside {@code [0, size())}.
     */
    public int getEntry(int rank)
    {
        CommandChecks.entry(rank, size);
        return order.get(layers, size, rank);
    }

    /**
     * Returns the texture handle of an entry.
     *
     * @param entry The entry index, in submission order.
     * @return The texture handle.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getTexture(int entry)
    {
        CommandChecks.entry(entry, size);
        return textures[entry];
    }

    /**
     * Returns the left edge of the source rectangle of an entry.
     *
     * @param entry The entry index.
     * @return The left edge in texture pixels.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getSourceX(int entry)
    {
        CommandChecks.entry(entry, size);
        return sourceX[entry];
    }

    /**
     * Returns the top edge of the source rectangle of an entry.
     *
     * @param entry The entry index.
     * @return The top edge in texture pixels.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getSourceY(int entry)
    {
        CommandChecks.entry(entry, size);
        return sourceY[entry];
    }

    /**
     * Returns the width of the source rectangle of an entry.
     *
     * @param entry The entry index.
     * @return The width in pixels.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getSourceWidth(int entry)
    {
        CommandChecks.entry(entry, size);
        return sourceWidth[entry];
    }

    /**
     * Returns the height of the source rectangle of an entry.
     *
     * @param entry The entry index.
     * @return The height in pixels.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getSourceHeight(int entry)
    {
        CommandChecks.entry(entry, size);
        return sourceHeight[entry];
    }

    /**
     * Returns the horizontal position of an entry.
     *
     * @param entry The entry index.
     * @return The position of the pivot in logical-frame pixels, relative to the viewport.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getX(int entry)
    {
        CommandChecks.entry(entry, size);
        return positionX[entry];
    }

    /**
     * Returns the vertical position of an entry.
     *
     * @param entry The entry index.
     * @return The position of the pivot in logical-frame pixels, relative to the viewport.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getY(int entry)
    {
        CommandChecks.entry(entry, size);
        return positionY[entry];
    }

    /**
     * Returns the horizontal scale of an entry.
     *
     * @param entry The entry index.
     * @return The horizontal scale.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getScaleX(int entry)
    {
        CommandChecks.entry(entry, size);
        return scaleX[entry];
    }

    /**
     * Returns the vertical scale of an entry.
     *
     * @param entry The entry index.
     * @return The vertical scale.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getScaleY(int entry)
    {
        CommandChecks.entry(entry, size);
        return scaleY[entry];
    }

    /**
     * Returns the rotation of an entry.
     *
     * @param entry The entry index.
     * @return The rotation in degrees, counter-clockwise on screen.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getRotation(int entry)
    {
        CommandChecks.entry(entry, size);
        return rotations[entry];
    }

    /**
     * Returns the horizontal pivot of an entry.
     *
     * @param entry The entry index.
     * @return The pivot in pixels from the left edge of the source rectangle.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getPivotX(int entry)
    {
        CommandChecks.entry(entry, size);
        return pivotX[entry];
    }

    /**
     * Returns the vertical pivot of an entry.
     *
     * @param entry The entry index.
     * @return The pivot in pixels from the top edge of the source rectangle.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getPivotY(int entry)
    {
        CommandChecks.entry(entry, size);
        return pivotY[entry];
    }

    /**
     * Returns the tint of an entry.
     *
     * @param entry The entry index.
     * @return The tint, packed {@code 0xAARRGGBB}, {@link #NO_TINT} for none.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getTint(int entry)
    {
        CommandChecks.entry(entry, size);
        return tints[entry];
    }

    /**
     * Returns the opacity of an entry.
     *
     * @param entry The entry index.
     * @return The opacity in {@code [0, 1]}.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public float getAlpha(int entry)
    {
        CommandChecks.entry(entry, size);
        return alphas[entry];
    }

    /**
     * Returns the layer of an entry.
     *
     * @param entry The entry index.
     * @return The layer.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getLayer(int entry)
    {
        CommandChecks.entry(entry, size);
        return layers[entry];
    }

    /**
     * Returns the blend mode of an entry.
     *
     * @param entry The entry index.
     * @return The blend mode, {@link BlendMode#NORMAL} unless set.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public BlendMode getBlend(int entry)
    {
        CommandChecks.entry(entry, size);
        return BlendMode.of(blends[entry]);
    }

    /**
     * Returns the normal-map texture handle of an entry (ADR-0209, REQ-SPRITE-017).
     *
     * @param entry The entry index, in submission order.
     * @return The normal-map texture handle, {@link #NO_NORMAL_MAP} for none.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getNormalMap(int entry)
    {
        CommandChecks.entry(entry, size);
        return normalMaps[entry];
    }

    /**
     * Returns the left edge of the viewport of an entry.
     *
     * @param entry The entry index.
     * @return The left edge in logical-frame pixels, {@code 0} for the whole frame.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getViewportX(int entry)
    {
        CommandChecks.entry(entry, size);
        return viewports.getX(entryViewports[entry]);
    }

    /**
     * Returns the top edge of the viewport of an entry.
     *
     * @param entry The entry index.
     * @return The top edge in logical-frame pixels, {@code 0} for the whole frame.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getViewportY(int entry)
    {
        CommandChecks.entry(entry, size);
        return viewports.getY(entryViewports[entry]);
    }

    /**
     * Returns the width of the viewport of an entry.
     *
     * @param entry The entry index.
     * @return The width in pixels, the logical frame width for the whole frame.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getViewportWidth(int entry)
    {
        CommandChecks.entry(entry, size);
        return viewports.getWidth(entryViewports[entry]);
    }

    /**
     * Returns the height of the viewport of an entry.
     *
     * @param entry The entry index.
     * @return The height in pixels, the logical frame height for the whole frame.
     * @throws IndexOutOfBoundsException If {@code entry} is outside {@code [0, size())}.
     */
    public int getViewportHeight(int entry)
    {
        CommandChecks.entry(entry, size);
        return viewports.getHeight(entryViewports[entry]);
    }

    /**
     * Reads every value of the entry at a rank of the drawing order into a holder, with one check of the rank: the
     * read path of a render backend, which calls it once per entry instead of one checked getter per value (ADR-0156).
     * The values are those the getters return for {@link #getEntry(int)} of the same rank, but the left edge of the
     * viewport, which is moved right by the guard ({@link #getGuard()}, ADR-0452): a column of the drawing target.
     *
     * @param rank The rank in drawing order, in {@code [0, size())}.
     * @param target The holder to fill (never {@code null}).
     * @throws IllegalArgumentException If {@code target} is {@code null}.
     * @throws IndexOutOfBoundsException If {@code rank} is outside {@code [0, size())}.
     */
    public void read(int rank, RenderCommand target)
    {
        if (target == null)
        {
            throw new IllegalArgumentException(ERROR_TARGET);
        }
        final int entry = getEntry(rank);
        target.texture = textures[entry];
        target.sourceX = sourceX[entry];
        target.sourceY = sourceY[entry];
        target.sourceWidth = sourceWidth[entry];
        target.sourceHeight = sourceHeight[entry];
        target.x = positionX[entry];
        target.y = positionY[entry];
        target.scaleX = scaleX[entry];
        target.scaleY = scaleY[entry];
        target.rotation = rotations[entry];
        target.pivotX = pivotX[entry];
        target.pivotY = pivotY[entry];
        target.tint = tints[entry];
        target.alpha = alphas[entry];
        target.layer = layers[entry];
        target.blend = BlendMode.of(blends[entry]);
        target.normalMap = normalMaps[entry];
        target.raster = rasters[entry];
        final int viewport = entryViewports[entry];
        target.readViewport(viewports, viewport, guard);
        lines.read(entry, target);
    }

    /**
     * Allocates the arrays for a capacity, keeping the entries.
     *
     * @param capacity The new capacity.
     */
    private void allocate(int capacity)
    {
        textures = ArrayGrowth.grow(textures, capacity);
        sourceX = ArrayGrowth.grow(sourceX, capacity);
        sourceY = ArrayGrowth.grow(sourceY, capacity);
        sourceWidth = ArrayGrowth.grow(sourceWidth, capacity);
        sourceHeight = ArrayGrowth.grow(sourceHeight, capacity);
        positionX = ArrayGrowth.grow(positionX, capacity);
        positionY = ArrayGrowth.grow(positionY, capacity);
        scaleX = ArrayGrowth.grow(scaleX, capacity);
        scaleY = ArrayGrowth.grow(scaleY, capacity);
        rotations = ArrayGrowth.grow(rotations, capacity);
        pivotX = ArrayGrowth.grow(pivotX, capacity);
        pivotY = ArrayGrowth.grow(pivotY, capacity);
        tints = ArrayGrowth.grow(tints, capacity);
        alphas = ArrayGrowth.grow(alphas, capacity);
        layers = ArrayGrowth.grow(layers, capacity);
        blends = ArrayGrowth.grow(blends, capacity);
        normalMaps = ArrayGrowth.grow(normalMaps, capacity);
        rasters = ArrayGrowth.grow(rasters, capacity);
        entryViewports = ArrayGrowth.grow(entryViewports, capacity);
        lines.allocate(capacity);
        order.allocate(capacity);
    }
}
