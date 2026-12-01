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
package com.b3dgs.lionengine.examples.render;

import java.util.List;

import com.b3dgs.lionengine.platform.DisplayListener;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A CRT look tuned by the game, with a custom filter of its own that has a vertex stage, a parameter and uses the frame
 * count (REQ-FILTER-001, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-006, ADR-0127, ADR-0131).
 *
 * <p>
 * The game tunes the parameters of the standard CRT ({@link FilterParameter#CRT_SCANLINE},
 * {@link FilterParameter#CRT_MASK}, {@link FilterParameter#CRT_CURVATURE}) on its render backend, registers its
 * interlace post filter ({@link #INTERLACE}), and asks for the chain {@link #CHAIN}: {@code NONE}, the interlace, then
 * the CRT. The interlace darkens every other row of the presented frame, alternating at each frame like an interlaced
 * television, by its parameter {@link #STRENGTH}. On a GPU backend it runs as two shaders packaged with the classes,
 * {@code shaders/interlace.vert}, which reads the frame count {@code u_frameCount}, and {@code shaders/interlace.frag},
 * which reads {@code strength}; on a CPU backend it runs as a {@link CpuFilter} that counts its own calls. A game may
 * change a value at any time, {@link #setStrength(RenderBackend, float)}: it is used from the next frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class CrtExample implements CustomFilter
{
    /** Identifier of the interlace filter, a post filter of the game namespace. */
    public static final OutputFilter INTERLACE = new OutputFilter("game:interlace", FilterKind.POST);
    /** Strength of the interlace: the light the rows of the other field lose. */
    public static final FilterParameter STRENGTH = new FilterParameter("strength", 0.25F, 0.0F, 1.0F);
    /** Vertex shader of the interlace, packaged with the classes. */
    public static final ResourceKey VERTEX_SHADER = new ResourceKey("shaders/interlace.vert");
    /** Fragment shader of the interlace, packaged with the classes. */
    public static final ResourceKey FRAGMENT_SHADER = new ResourceKey("shaders/interlace.frag");
    /** Filter chain of the example: no smoothing, the interlace, then the CRT. */
    public static final List<OutputFilter> CHAIN = List.of(OutputFilter.NONE, INTERLACE, OutputFilter.CRT);
    /** Strength of the CRT scanlines chosen by the game. */
    public static final float SCANLINE = 0.45F;
    /** Strength of the CRT aperture grille chosen by the game. */
    public static final float MASK = 0.3F;
    /** Curvature of the CRT chosen by the game. */
    public static final float CURVATURE = 0.08F;

    /**
     * Returns the resources holding the shaders of the interlace, packaged with the classes.
     *
     * @return The resources holding {@link #VERTEX_SHADER} and {@link #FRAGMENT_SHADER}.
     */
    public static Resources createResources()
    {
        return CrtFiles.createResources(VERTEX_SHADER, FRAGMENT_SHADER);
    }

    /**
     * Registers the interlace on the backend and tunes the CRT, before the platform resolves {@link #CHAIN}: at
     * startup, before the platform starts, or before a request.
     *
     * @param backend The render backend of the platform.
     */
    public static void register(RenderBackend backend)
    {
        backend.register(new CrtExample());
        backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_SCANLINE.name(), SCANLINE);
        backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name(), MASK);
        backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_CURVATURE.name(), CURVATURE);
    }

    /**
     * Registers the filters, then requests {@link #CHAIN}, keeping the other settings, and observes the outcome.
     *
     * @param backend The render backend of the platform.
     * @param platform The started platform, with the backend attached.
     * @param listener The listener told of the effective result once the request is applied.
     * @return The accepted request.
     */
    public static DisplayRequest install(RenderBackend backend, Platform platform, DisplayListener listener)
    {
        register(backend);
        platform.addDisplayListener(listener);
        final DisplayRequest current = platform.getEffectiveResult().requested();
        return platform.apply(new DisplayRequest(current.screenMode(),
                                                 current.displayMode(),
                                                 null,
                                                 current.scalingPolicy(),
                                                 CHAIN));
    }

    /**
     * Changes the strength of the interlace, at any time on the runtime thread: used from the next frame.
     *
     * @param backend The render backend the interlace is registered on.
     * @param strength The strength, from {@code 0} to {@code 1}.
     * @throws IllegalArgumentException If the strength is outside its range.
     */
    public static void setStrength(RenderBackend backend, float strength)
    {
        backend.setParameter(INTERLACE, STRENGTH.name(), strength);
    }

    /**
     * Creates the filter.
     */
    public CrtExample()
    {
        super();
    }

    @Override
    public OutputFilter getFilter()
    {
        return INTERLACE;
    }

    @Override
    public ResourceKey getFragmentShader()
    {
        return FRAGMENT_SHADER;
    }

    @Override
    public ResourceKey getVertexShader()
    {
        return VERTEX_SHADER;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return List.of(STRENGTH);
    }

    @Override
    public CpuFilter getCpuFilter()
    {
        return new CrtInterlace();
    }
}
