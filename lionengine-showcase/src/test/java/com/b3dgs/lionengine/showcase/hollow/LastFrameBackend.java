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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.List;

import com.b3dgs.lionengine.render.ColorEffect;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Render backend of a test that keeps the last frame only.
 *
 * <p>
 * The recording backend keeps every frame it presents. A test that plays twenty minutes of the game kept over a
 * gigabyte of them, more than the heap of a 32-bit JVM can hold (ADR-0394). This backend gives the recording backend
 * everything but the frames: its textures, its filters and their parameters. It records each frame with a recorder of
 * its own, dropped at the next frame.
 * </p>
 */
final class LastFrameBackend implements RenderBackend
{
    /** The backend asked for everything but the frames. */
    private final RecordingBackend backend;
    /** The recorder of the last frame, {@code null} before the first one. */
    private RecordingBackend last;

    /**
     * Creates the backend.
     *
     * @param backend The backend asked for everything but the frames.
     */
    LastFrameBackend(RecordingBackend backend)
    {
        super();

        this.backend = backend;
    }

    /**
     * Gets the last frame presented.
     *
     * @return The commands of the last frame in presentation order, unmodifiable.
     * @throws IllegalStateException If no frame was presented.
     */
    List<RecordedCommand> getLastFrame()
    {
        if (last == null)
        {
            throw new IllegalStateException("No frame presented");
        }
        return last.getLastFrame();
    }

    @Override
    public TextureStore getTextureStore()
    {
        return backend.getTextureStore();
    }

    @Override
    public boolean isSupported(ColorEffect effect)
    {
        return backend.isSupported(effect);
    }

    @Override
    public boolean isSupported(OutputFilter filter)
    {
        return backend.isSupported(filter);
    }

    @Override
    public void register(CustomFilter filter)
    {
        backend.register(filter);
    }

    @Override
    public List<FilterParameter> getParameters(OutputFilter filter)
    {
        return backend.getParameters(filter);
    }

    @Override
    public void setParameter(OutputFilter filter, String name, float value)
    {
        backend.setParameter(filter, name, value);
    }

    @Override
    public float getParameter(OutputFilter filter, String name)
    {
        return backend.getParameter(filter, name);
    }

    @Override
    public void present(CommandBuffer commands)
    {
        final RecordingBackend recorder = new RecordingBackend();
        recorder.present(commands);
        last = recorder;
    }
}
