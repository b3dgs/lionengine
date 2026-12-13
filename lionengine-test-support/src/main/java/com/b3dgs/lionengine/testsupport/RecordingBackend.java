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
package com.b3dgs.lionengine.testsupport;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.render.ColorEffect;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.FilterValues;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Render backend that records the frames it presents, for headless tests of rendering code (ADR-0045, ADR-0056,
 * ADR-0131, ADR-0196, ADR-0199, ADR-0209, ADR-0245, ADR-0396, REQ-TEST-001, REQ-SPRITE-004, REQ-SPRITE-010,
 * REQ-SPRITE-014, REQ-FILTER-005, REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017, REQ-RASTER-001).
 *
 * <p>
 * Each {@link #present(CommandBuffer)} records one frame: the list of the commands in presentation order (ascending
 * layer, then submission order), copied as {@link RecordedCommand}s with their blend modes and their normal maps, and
 * its stages copied as {@link RecordedStage}s, the effects with their filters and the lightings with their
 * {@link RecordedLight}s and their heights (ADR-0209); it draws no pixel, so it
 * keeps the default {@link RenderBackend#capture(com.b3dgs.lionengine.render.FrameSource, int[])}, which throws {@link
 * UnsupportedOperationException} (ADR-0199). Textures are kept with their pixels, so a test can check what was created,
 * prepared and released; so are the index maps and the line palettes of the rasters (ADR-0245), with the number of
 * updates of each line palette, and each recorded command gives the raster of its entry. The line table of an entry
 * and of a line scroll is copied as it is at the present, as a {@link RecordedLineTable} (ADR-0256). The test chooses
 * the output
 * filters it implements; {@link OutputFilter#NONE} always is, and a registered custom filter is when it has a fragment
 * shader, as on a GPU backend (ADR-0064); its shaders are not read.
 * It keeps the values of the parameters of the standard CRT and of the registered custom filters, which a test reads
 * back with {@link #getParameter(OutputFilter, String)} (ADR-0131). It applies every color effect per frame until the
 * test switches one off with {@link #setSupported(ColorEffect, boolean)}, to check the CPU fallback of the rendering
 * code (ADR-0056); the commands are recorded as written either way. Not thread-safe: the test drives it from one
 * thread.
 * </p>
 *
 * <p>
 * It keeps every frame it records until the test bounds them with {@link #keepLastFrames(int)} (ADR-0396): a test
 * that presents many frames and reads the last ones only, a long play of a game, would else keep them all in memory
 * for the life of the backend. Bounded or not, a frame keeps its index, its rank among the frames presented.
 * </p>
 *
 * @since 11.0.0
 */
public final class RecordingBackend implements RenderBackend, TextureStore
{
    /**
     * Checks a filter.
     *
     * @param filter The filter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    private static void checkFilter(OutputFilter filter)
    {
        if (filter == null)
        {
            throw new IllegalArgumentException("Filter must not be null");
        }
    }

    /**
     * Checks a color effect.
     *
     * @param effect The effect.
     * @throws IllegalArgumentException If {@code effect} is {@code null}.
     */
    private static void checkEffect(ColorEffect effect)
    {
        if (effect == null)
        {
            throw new IllegalArgumentException("Effect must not be null");
        }
    }

    /** Filters implemented. */
    private final Set<OutputFilter> filters = new HashSet<>();
    /** Registered custom filters by registry id. */
    private final Map<String, CustomFilter> custom = new HashMap<>();
    /** Values of the parameters of the standard CRT and of the registered custom filters, by identifier and kind. */
    private final Map<OutputFilter, FilterValues> values = new HashMap<>();
    /** Color effects applied per frame, by ordinal. */
    private final boolean[] effects = new boolean[ColorEffect.values().length];
    /** Recorded frames kept, oldest first. */
    private final List<List<RecordedCommand>> frames = new ArrayList<>();
    /** Stages of the recorded frames kept, oldest first. */
    private final List<List<RecordedStage>> stages = new ArrayList<>();
    /** Holder of the stages read. */
    private final RenderStage stage = new RenderStage();
    /** Pixels of the live textures by handle. */
    private final Map<Integer, int[]> textures = new HashMap<>();
    /** Sizes of the live textures by handle: width, then height. */
    private final Map<Integer, int[]> sizes = new HashMap<>();
    /** Prepared textures and raster resources. */
    private final Set<Integer> prepared = new HashSet<>();
    /** Index maps and line palettes. */
    private final RecordingRasters rasters = new RecordingRasters();
    /** Entry read as a backend reads it. */
    private final RenderCommand read = new RenderCommand();
    /** Last texture handle. */
    private int lastHandle;
    /** Number of frames kept at most. */
    private int kept = Integer.MAX_VALUE;
    /** Number of frames dropped: the index of the oldest frame kept. */
    private int dropped;

    /**
     * Creates a backend implementing {@link OutputFilter#NONE} and the given filters.
     *
     * @param supported The other filters it implements.
     * @throws IllegalArgumentException If {@code supported} or one of the filters is {@code null}.
     */
    public RecordingBackend(OutputFilter... supported)
    {
        if (supported == null)
        {
            throw new IllegalArgumentException("Filters must not be null");
        }
        Arrays.fill(effects, true);
        values.put(OutputFilter.CRT, new FilterValues(FilterParameter.standard(OutputFilter.CRT)));
        filters.add(OutputFilter.NONE);
        for (final OutputFilter filter : supported)
        {
            checkFilter(filter);
            filters.add(filter);
        }
    }

    /**
     * Keeps the last frames only, from now on (ADR-0396). By default every frame is kept.
     *
     * <p>
     * The frames presented before the last {@code count} ones are dropped, now and at each
     * {@link #present(CommandBuffer)}: their commands and their stages are released. The frames keep their indexes:
     * {@link #getFrameCount()} still counts every frame presented, and the frames kept are the last ones, from the
     * index {@code getFrameCount() - count} when more than {@code count} frames were presented. The textures and
     * the other records are not concerned. A bound cannot be removed: only a new backend keeps every frame.
     * </p>
     *
     * @param count The number of frames kept at most, the last ones (at least {@code 1}).
     * @throws IllegalArgumentException If {@code count} is less than {@code 1}.
     * @since 11.0.0
     */
    public void keepLastFrames(int count)
    {
        if (count < 1)
        {
            throw new IllegalArgumentException("Invalid number of frames kept: " + count);
        }
        kept = count;
        drop();
    }

    /**
     * Returns the number of frames presented.
     *
     * @return The number of recorded frames, those dropped after {@link #keepLastFrames(int)} included.
     */
    public int getFrameCount()
    {
        return dropped + frames.size();
    }

    /**
     * Returns a recorded frame.
     *
     * @param index The frame index, from {@code 0} for the first presented frame.
     * @return The commands of the frame in presentation order, unmodifiable.
     * @throws IndexOutOfBoundsException If no frame has this index, or if the frame is no longer kept
     *             ({@link #keepLastFrames(int)}).
     */
    public List<RecordedCommand> getFrame(int index)
    {
        return frames.get(rank(index));
    }

    /**
     * Returns the last recorded frame.
     *
     * @return The commands of the last frame in presentation order, unmodifiable.
     * @throws IllegalStateException If no frame was presented.
     */
    public List<RecordedCommand> getLastFrame()
    {
        if (frames.isEmpty())
        {
            throw new IllegalStateException("No frame presented");
        }
        return frames.get(frames.size() - 1);
    }

    /**
     * Returns the stages of a recorded frame (ADR-0209).
     *
     * @param index The frame index, from {@code 0} for the first presented frame.
     * @return The stages of the frame in running order (by ascending layer, then in the order added), unmodifiable.
     * @throws IndexOutOfBoundsException If no frame has this index, or if the frame is no longer kept
     *             ({@link #keepLastFrames(int)}).
     */
    public List<RecordedStage> getStages(int index)
    {
        return stages.get(rank(index));
    }

    /**
     * Returns the rank of a frame among the frames kept.
     *
     * @param index The frame index, from {@code 0} for the first presented frame.
     * @return The rank in the lists of the frames kept.
     * @throws IndexOutOfBoundsException If no frame has this index, or if the frame is no longer kept.
     */
    private int rank(int index)
    {
        if (index < 0 || index >= getFrameCount())
        {
            throw new IndexOutOfBoundsException("No frame " + index + ": " + getFrameCount() + " presented");
        }
        if (index < dropped)
        {
            throw new IndexOutOfBoundsException("Frame " + index + " no longer kept: the last " + kept + " are");
        }
        return index - dropped;
    }

    /**
     * Drops the oldest frames beyond the number kept.
     */
    private void drop()
    {
        final int excess = frames.size() - kept;
        if (excess > 0)
        {
            frames.subList(0, excess).clear();
            stages.subList(0, excess).clear();
            dropped += excess;
        }
    }

    /**
     * Tells whether a texture is created and not released.
     *
     * @param texture The texture handle.
     * @return {@code true} if the texture is alive.
     */
    public boolean isAlive(int texture)
    {
        return textures.containsKey(Integer.valueOf(texture));
    }

    /**
     * Tells whether a live texture, index map or line palette was prepared.
     *
     * @param texture The handle.
     * @return {@code true} if the resource is alive and was prepared.
     */
    public boolean isPrepared(int texture)
    {
        return prepared.contains(Integer.valueOf(texture));
    }

    /**
     * Returns the pixels of a live texture, as given at its creation.
     *
     * @param texture The texture handle.
     * @return The shared pixels, {@code null} if the texture is not alive.
     */
    public int[] getPixels(int texture)
    {
        return textures.get(Integer.valueOf(texture));
    }

    /**
     * Returns the width of a live texture.
     *
     * @param texture The texture handle.
     * @return The width in pixels.
     * @throws IllegalArgumentException If the texture is not alive.
     */
    public int getTextureWidth(int texture)
    {
        return size(texture)[0];
    }

    /**
     * Returns the height of a live texture.
     *
     * @param texture The texture handle.
     * @return The height in pixels.
     * @throws IllegalArgumentException If the texture is not alive.
     */
    public int getTextureHeight(int texture)
    {
        return size(texture)[1];
    }

    /**
     * Returns the description of a live index map (ADR-0245).
     *
     * @param indexMap The index-map handle.
     * @return Its rectangle and its number of colors, {@code null} if the handle is not a living index map.
     */
    public RecordedIndexMap getIndexMap(int indexMap)
    {
        return rasters.getIndexMap(indexMap);
    }

    /**
     * Returns the slots of a live index map, as given at its creation.
     *
     * @param indexMap The index-map handle.
     * @return The shared slots, {@code null} if the handle is not a living index map.
     */
    public byte[] getSlots(int indexMap)
    {
        return rasters.getSlots(indexMap);
    }

    /**
     * Returns the description of a live line palette (ADR-0245).
     *
     * @param linePalette The line-palette handle.
     * @return Its sizes and the number of its updates so far, {@code null} if the handle is not a living line palette.
     */
    public RecordedLinePalette getLinePalette(int linePalette)
    {
        return rasters.getLinePalette(linePalette);
    }

    /**
     * Returns the colors of a live line palette: the array given at its creation, which its owner rewrites.
     *
     * @param linePalette The line-palette handle.
     * @return The shared colors, {@code null} if the handle is not a living line palette.
     */
    public int[] getLineColors(int linePalette)
    {
        return rasters.getColors(linePalette);
    }

    /**
     * Returns the size of a live texture.
     *
     * @param texture The texture handle.
     * @return The width and the height.
     * @throws IllegalArgumentException If the texture is not alive.
     */
    private int[] size(int texture)
    {
        final int[] size = sizes.get(Integer.valueOf(texture));
        if (size == null)
        {
            throw new IllegalArgumentException("Texture not alive: " + texture);
        }
        return size;
    }

    /**
     * Tells whether the backend reports a color effect as applied per frame, from now on.
     *
     * @param effect The effect (never {@code null}).
     * @param supported {@code true} to report it as applied per frame (the default), {@code false} as not applied.
     * @throws IllegalArgumentException If {@code effect} is {@code null}.
     */
    public void setSupported(ColorEffect effect, boolean supported)
    {
        checkEffect(effect);
        effects[effect.ordinal()] = supported;
    }

    @Override
    public TextureStore getTextureStore()
    {
        return this;
    }

    @Override
    public boolean isSupported(ColorEffect effect)
    {
        checkEffect(effect);
        return effects[effect.ordinal()];
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * This backend acts as a GPU backend (ADR-0064): a registered filter is supported when it has a fragment shader or
     * passes (ADR-0135), which are never run.
     * </p>
     */
    @Override
    public void register(CustomFilter filter)
    {
        final OutputFilter id = filter == null ? null : filter.getFilter();
        if (id == null || id.isStandard() || custom.containsKey(id.id()))
        {
            throw new IllegalArgumentException("Invalid custom filter: " + id);
        }
        final FilterValues parameters = new FilterValues(filter.getParameters());
        final List<FilterPass> passes = FilterPass.check(filter);
        custom.put(id.id(), filter);
        values.put(id, parameters);
        if (filter.getFragmentShader() != null || !passes.isEmpty())
        {
            filters.add(id);
        }
    }

    @Override
    public List<FilterParameter> getParameters(OutputFilter filter)
    {
        return valuesOf(filter).getParameters();
    }

    @Override
    public void setParameter(OutputFilter filter, String name, float value)
    {
        valuesOf(filter).setValue(name, value);
    }

    @Override
    public float getParameter(OutputFilter filter, String name)
    {
        return valuesOf(filter).getValue(name);
    }

    /**
     * Returns the values of the parameters of a filter.
     *
     * @param filter The filter.
     * @return The values of the CRT or of the registered custom filter of the same identifier and kind,
     *         {@link FilterValues#NONE} otherwise.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    private FilterValues valuesOf(OutputFilter filter)
    {
        checkFilter(filter);
        return values.getOrDefault(filter, FilterValues.NONE);
    }

    @Override
    public boolean isSupported(OutputFilter filter)
    {
        checkFilter(filter);
        return filters.contains(filter);
    }

    @Override
    public void present(CommandBuffer commands)
    {
        if (commands == null)
        {
            throw new IllegalArgumentException("Commands must not be null");
        }
        final List<RecordedCommand> frame = new ArrayList<>(commands.size());
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, read);
            frame.add(new RecordedCommand(commands, commands.getEntry(rank), read));
        }
        frames.add(Collections.unmodifiableList(frame));
        final List<RecordedStage> frameStages = new ArrayList<>(commands.getStageCount());
        for (int rank = 0; rank < commands.getStageCount(); rank++)
        {
            frameStages.add(RecordedStage.of(commands, rank, stage));
        }
        stages.add(Collections.unmodifiableList(frameStages));
        drop();
    }

    @Override
    public int create(int width, int height, int[] argb)
    {
        if (width <= 0 || height <= 0 || argb == null || argb.length < (long) width * height)
        {
            throw new IllegalArgumentException("Invalid texture: " + width + 'x' + height);
        }
        lastHandle++;
        final Integer handle = Integer.valueOf(lastHandle);
        textures.put(handle, argb);
        sizes.put(handle, new int[]
        {
            width, height
        });
        return lastHandle;
    }

    @Override
    public int createIndexMap(int x, int y, int width, int height, int colors, byte[] slots)
    {
        rasters.addIndexMap(lastHandle + 1, new RecordedIndexMap(x, y, width, height, colors), slots);
        lastHandle++;
        return lastHandle;
    }

    @Override
    public int createLinePalette(int colors, int lines, int[] rgb)
    {
        rasters.addLinePalette(lastHandle + 1, colors, lines, rgb);
        lastHandle++;
        return lastHandle;
    }

    @Override
    public void update(int linePalette)
    {
        rasters.update(linePalette);
    }

    @Override
    public void prepare(int texture)
    {
        if (!rasters.has(texture))
        {
            size(texture);
        }
        prepared.add(Integer.valueOf(texture));
    }

    @Override
    public void release(int texture)
    {
        final Integer handle = Integer.valueOf(texture);
        textures.remove(handle);
        sizes.remove(handle);
        prepared.remove(handle);
        rasters.release(texture);
    }
}
