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
package com.b3dgs.lionengine.render.opengl;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.LogSink;

/**
 * Fake {@link GlContext} over a {@link FakeGl}, for the JVM tests (ADR-0045, ADR-0114, ADR-0124): current on every
 * thread with the generation {@code 1} at first; {@link #lose()} loses every object and starts a new generation, and
 * {@link #setCurrent(boolean)} makes no context current. Its log sink keeps the messages ({@link #getMessages()}). Its
 * shading language version is {@code 100} (OpenGL ES 2.0) unless given.
 *
 * @since 11.0.0
 */
public final class FakeGlContext implements GlContext
{
    /** Binding. */
    private final FakeGl gl = new FakeGl();
    /** Generation of the context. */
    private int generation = 1;
    /** Shading language version. */
    private final int version;
    /** Messages written to the log, in order, each after its level: {@code WARNING: text}. */
    private final List<String> messages = new ArrayList<>();
    /** Whether the context is current. */
    private boolean current = true;
    /** Whether the context reduces the textures of any size. */
    private boolean anySize;

    /**
     * Creates a current context of OpenGL ES 2.0, shading language version {@code 100}.
     */
    public FakeGlContext()
    {
        this(GlShaders.ES_100);
    }

    /**
     * Creates a current context with a shading language version.
     *
     * @param version The shading language version, {@code 100} or {@code 120}, or another value to check a refusal.
     */
    public FakeGlContext(int version)
    {
        this.version = version;
    }

    /**
     * Returns the fake binding.
     *
     * @return The binding.
     */
    public FakeGl getFakeGl()
    {
        return gl;
    }

    /**
     * Loses the context and creates a new one: every object is gone and the generation increases.
     */
    public void lose()
    {
        gl.lose();
        generation++;
    }

    /**
     * Returns the messages the renderer wrote to the log.
     *
     * @return The messages, in order, each after its level: {@code WARNING: text}.
     */
    public List<String> getMessages()
    {
        return List.copyOf(messages);
    }

    /**
     * Makes the context current or not.
     *
     * @param value {@code true} to make it current.
     */
    public void setCurrent(boolean value)
    {
        current = value;
    }

    /**
     * Makes the context reduce the textures of any size or not, as at first.
     *
     * @param value {@code true} for any size.
     */
    public void setMipmapsOfAnySize(boolean value)
    {
        anySize = value;
    }

    @Override
    public boolean hasMipmapsOfAnySize()
    {
        return anySize;
    }

    @Override
    public Gl getGl()
    {
        return getFakeGl();
    }

    @Override
    public int getGeneration()
    {
        return current ? generation : 0;
    }

    @Override
    public int getShadingLanguageVersion()
    {
        return version;
    }

    @Override
    public LogSink getLogSink()
    {
        return (level, message, error) -> messages.add(level + ": " + message);
    }
}
