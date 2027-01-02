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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TargetCommands;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Textures of the {@link RecordingBackend}, kept with their pixels or with the entries drawn into them.
 */
abstract class RecordingTextures implements TextureStore
{
    /** Pixels of the live textures by handle. */
    private final Map<Integer, int[]> textures = new HashMap<>();
    /** Sizes of the live textures by handle: width, then height. */
    private final Map<Integer, int[]> sizes = new HashMap<>();
    /** Prepared textures and raster resources. */
    private final Set<Integer> prepared = new HashSet<>();
    /** Index maps and line palettes. */
    private final RecordingRasters rasters = new RecordingRasters();
    /** Last texture handle. */
    private int lastHandle;
    /** Entries drawn into the textures by handle. */
    private final Map<Integer, List<RecordedCommand>> drawings = new HashMap<>();
    /** Textures made to be drawn into. */
    private final Set<Integer> targets = new HashSet<>();
    /** Smooth textures. */
    private final Set<Integer> smooth = new HashSet<>();
    /** Check of the commands drawn into a texture. */
    private final TargetCommands targetCommands = new TargetCommands();
    /** Entry read as a backend reads it. */
    private final RenderCommand drawn = new RenderCommand();

    /**
     * Creates the textures.
     */
    RecordingTextures()
    {
        super();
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
     * Returns the sampling of a live texture, as given at its creation (ADR-0643, REQ-SPRITE-025).
     *
     * @param texture The texture handle.
     * @return The sampling (never {@code null}).
     * @throws IllegalArgumentException If the texture is not alive.
     */
    public TextureSampling getSampling(int texture)
    {
        size(texture);
        return smooth.contains(Integer.valueOf(texture)) ? TextureSampling.SMOOTH : TextureSampling.SHARP;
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
     * Returns the entries a texture shows: those of the last {@link RecordingBackend#draw(int, CommandBuffer)}, then
     * those of each {@link RecordingBackend#drawOver(int, CommandBuffer)} (ADR-0583, REQ-SPRITE-022).
     *
     * @param target The texture handle.
     * @return The entries in presentation order, an unmodifiable copy, empty before the first drawing.
     */
    public List<RecordedCommand> getDrawing(int target)
    {
        return List.copyOf(drawings.getOrDefault(Integer.valueOf(target), Collections.emptyList()));
    }

    /**
     * Tells whether commands were drawn into a texture.
     *
     * @param target The texture handle.
     * @return {@code true} if they were.
     */
    public boolean isDrawn(int target)
    {
        return drawings.containsKey(Integer.valueOf(target));
    }

    /**
     * Records the commands drawn into a texture.
     *
     * @param target The texture handle.
     * @param commands The commands.
     * @param over {@code true} to add them to the previous ones.
     * @throws IllegalArgumentException If the texture or the commands are refused.
     */
    void addDrawing(int target, CommandBuffer commands, boolean over)
    {
        final Integer handle = Integer.valueOf(target);
        if (!targets.contains(handle))
        {
            throw new IllegalArgumentException("Not a texture to draw into: " + target);
        }
        targetCommands.check(commands, getTextureWidth(target), getTextureHeight(target));
        final List<RecordedCommand> entries = new ArrayList<>();
        if (over)
        {
            entries.addAll(getDrawing(target));
        }
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, drawn);
            entries.add(new RecordedCommand(drawn, 0));
        }
        drawings.put(handle, entries);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Its pixels stay transparent: the entries drawn are recorded, never drawn.
     * </p>
     */
    @Override
    public int createTarget(int width, int height)
    {
        final int target = create(width, height, new int[Math.multiplyExact(width, height)]);
        targets.add(Integer.valueOf(target));
        return target;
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
    public int create(int width, int height, int[] argb, TextureSampling sampling)
    {
        Checks.notNull(sampling, "Sampling");
        return setSampling(create(width, height, argb), sampling);
    }

    @Override
    public int createTarget(int width, int height, TextureSampling sampling)
    {
        Checks.notNull(sampling, "Sampling of the target");
        return setSampling(createTarget(width, height), sampling);
    }

    /**
     * Records the sampling of a texture just created.
     *
     * @param texture The texture handle.
     * @param sampling The sampling.
     * @return The texture handle.
     */
    private int setSampling(int texture, TextureSampling sampling)
    {
        if (sampling == TextureSampling.SMOOTH)
        {
            smooth.add(Integer.valueOf(texture));
        }
        return texture;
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
        targets.remove(handle);
        smooth.remove(handle);
        drawings.remove(handle);
        rasters.release(texture);
    }
}
