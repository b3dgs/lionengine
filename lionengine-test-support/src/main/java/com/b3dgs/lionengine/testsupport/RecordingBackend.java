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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterRegistry;
import com.b3dgs.lionengine.render.FilterValues;
import com.b3dgs.lionengine.render.HqxRules;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;
import com.b3dgs.lionengine.render.ShaderRegistry;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Render backend that records the frames it presents, for headless tests of rendering code (ADR-0045, ADR-0056,
 * ADR-0131, ADR-0196, ADR-0199, ADR-0209, ADR-0245, ADR-0396, ADR-0479, REQ-TEST-001, REQ-SPRITE-004, REQ-SPRITE-010,
 * REQ-SPRITE-014, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017, REQ-RASTER-001).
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
 * back with {@link #getParameter(OutputFilter, String)} (ADR-0131). {@link #prepare(OutputFilter)} accepts every filter
 * it implements, but those the test refuses with {@link #refuse(OutputFilter)}, as a graphics driver does with a shader
 * it does not compile (ADR-0479). Not thread-safe: the test drives it from one thread.
 * </p>
 *
 * <p>
 * It keeps every frame it records until the test bounds them with {@link #keepLastFrames(int)} (ADR-0396): a test
 * that presents many frames and reads the last ones only, a long play of a game, would else keep them all in memory
 * for the life of the backend. Bounded or not, a frame keeps its index, its rank among the frames presented.
 * </p>
 *
 * <p>
 * An entry is recorded with its mesh and its material (ADR-0581, ADR-0582, REQ-SPRITE-020, REQ-SPRITE-021). The entries
 * drawn into a texture are recorded with the texture, never as a frame: {@link #getDrawing(int)} gives those it shows
 * (ADR-0583, REQ-SPRITE-022).
 * </p>
 *
 * @since 11.0.0
 */
public final class RecordingBackend extends RecordingTextures implements RenderBackend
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

    /** Filters implemented. */
    private final Set<OutputFilter> filters = new HashSet<>();
    /** Registered custom filters, with the values of their parameters and of those of the standard CRT. */
    private final FilterRegistry registry = new FilterRegistry();
    /** Filters refused at their preparation. */
    private final Set<OutputFilter> refused = new HashSet<>();
    /** Registered shaders. */
    private final ShaderRegistry shaders = new ShaderRegistry();
    /** Shaders refused at their preparation. */
    private final Set<CustomShader> refusedShaders = new HashSet<>();
    /** Recorded frames kept, oldest first. */
    private final List<List<RecordedCommand>> frames = new ArrayList<>();
    /** Stages of the recorded frames kept, oldest first. */
    private final List<List<RecordedStage>> stages = new ArrayList<>();
    /** Holder of the stages read. */
    private final RenderStage stage = new RenderStage();
    /** Entry read as a backend reads it. */
    private final RenderCommand read = new RenderCommand();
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
     * Refuses a filter at its preparation, from now on (ADR-0479): {@link #prepare(OutputFilter)} answers
     * {@code false}, as a GPU backend whose graphics driver does not compile its shaders, while
     * {@link #isSupported(OutputFilter)} still answers as before.
     *
     * @param filter The filter (never {@code null}).
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    public void refuse(OutputFilter filter)
    {
        checkFilter(filter);
        refused.add(filter);
    }

    @Override
    public TextureStore getTextureStore()
    {
        return this;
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
        final FilterValues parameters = registry.check(filter);
        registry.add(filter, parameters);
        if (filter.getFragmentShader() != null || !filter.getPasses().isEmpty())
        {
            filters.add(filter.getFilter());
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * This backend then implements {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X}; the rules are never read.
     * </p>
     */
    @Override
    public void registerHqx(HqxRules rules)
    {
        registry.addHqx(rules);
        filters.add(OutputFilter.HQ2X);
        filters.add(OutputFilter.HQ3X);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Nothing is compiled: the answer is {@code true} for every filter implemented but those given to
     * {@link #refuse(OutputFilter)}.
     * </p>
     */
    @Override
    public boolean prepare(OutputFilter filter)
    {
        return isSupported(filter) && !refused.contains(filter);
    }

    @Override
    public List<FilterParameter> getParameters(OutputFilter filter)
    {
        return registry.getValues(filter).getParameters();
    }

    @Override
    public void setParameter(OutputFilter filter, String name, float value)
    {
        registry.getValues(filter).setValue(name, value);
    }

    @Override
    public float getParameter(OutputFilter filter, String name)
    {
        return registry.getValues(filter).getValue(name);
    }

    @Override
    public boolean isSupported(OutputFilter filter)
    {
        checkFilter(filter);
        return filters.contains(filter);
    }

    @Override
    public void registerShader(CustomShader shader)
    {
        shaders.add(shader);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Nothing is compiled: the answer is {@code true} for every registered shader but those given to
     * {@link #refuseShader(CustomShader)}.
     * </p>
     */
    @Override
    public boolean prepareShader(CustomShader shader)
    {
        return shaders.contains(shader) && !refusedShaders.contains(shader);
    }

    /**
     * Refuses a shader at its preparation, from now on (ADR-0581), as a graphics driver that does not compile it.
     *
     * @param shader The shader (never {@code null}).
     * @throws IllegalArgumentException If {@code shader} is {@code null}.
     */
    public void refuseShader(CustomShader shader)
    {
        Checks.notNull(shader, "Shader");
        refusedShaders.add(shader);
    }

    @Override
    public void draw(int target, CommandBuffer commands)
    {
        addDrawing(target, commands, false);
    }

    @Override
    public void drawOver(int target, CommandBuffer commands)
    {
        addDrawing(target, commands, true);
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
            frame.add(new RecordedCommand(read, commands.getGuard()));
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

}
