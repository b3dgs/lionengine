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
 * Entries of a frame whose normals its lighting stages read, for a render backend that draws normal maps (ADR-0209,
 * ADR-0460, REQ-SPRITE-017).
 *
 * <p>
 * A frame has some when it has a {@link StageKind#LIGHTING} stage and an entry with a normal map at a layer up to the
 * one of its last lighting stage; an entry given a line table does not use its normal map (ADR-0256). In such a frame,
 * each entry up to that layer in the {@link BlendMode#NORMAL} mode is one of them, with or without a normal map, as an
 * entry without one covers the normals under it. A backend keeps one instance and reads each frame into it before
 * drawing it: a frame without any needs no normal image. A read allocates nothing. Not thread-safe: owned by the
 * backend that reads the frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class LitEntries
{
    /** Holder of the stages read. */
    private final RenderStage stage = new RenderStage();
    /** Holder of the entries read. */
    private final RenderCommand command = new RenderCommand();
    /** Whether the frame has a lighting stage and a normal map it reads. */
    private boolean lit;
    /** Layer of the last lighting stage of the frame. */
    private int last;

    /**
     * Creates the entries of no frame: empty until the first read.
     */
    public LitEntries()
    {
        super();
    }

    /**
     * Reads the stages of a frame, then its entries up to the first one whose normal map a lighting stage reads.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @throws IllegalArgumentException If {@code commands} is {@code null}.
     */
    public void read(CommandBuffer commands)
    {
        if (commands == null)
        {
            throw new IllegalArgumentException("Commands must not be null");
        }
        lit = false;
        if (readLast(commands))
        {
            for (int rank = 0; !lit && rank < commands.size(); rank++)
            {
                final int entry = commands.getEntry(rank);
                if (commands.getNormalMap(entry) != CommandBuffer.NO_NORMAL_MAP && commands.getLayer(entry) <= last)
                {
                    commands.read(rank, command);
                    lit = command.getLineTable() == null;
                }
            }
        }
    }

    /**
     * Reads the layer of the last lighting stage of a frame.
     *
     * @param commands The render commands of the frame.
     * @return {@code true} if the frame has a lighting stage.
     */
    private boolean readLast(CommandBuffer commands)
    {
        boolean found = false;
        for (int rank = commands.getStageCount() - 1; rank >= 0 && !found; rank--)
        {
            commands.readStage(rank, stage);
            if (stage.getKind() == StageKind.LIGHTING)
            {
                last = stage.getLayer();
                found = true;
            }
        }
        return found;
    }

    /**
     * Tells whether the frame read has no normal a lighting stage reads: its lightings then use a diffuse factor of
     * {@code 1} everywhere, and no normal is drawn.
     *
     * @return {@code true} if it has none, and before the first read.
     */
    public boolean isEmpty()
    {
        return !lit;
    }

    /**
     * Tells whether an entry of the frame read writes its normals, or covers those under it when it has no normal map.
     *
     * @param entry The entry, read from the same frame (never {@code null}).
     * @return {@code true} if it does, always {@code false} when {@link #isEmpty()}.
     */
    public boolean contains(RenderCommand entry)
    {
        return lit && entry.getBlend() == BlendMode.NORMAL && entry.getLayer() <= last;
    }
}
