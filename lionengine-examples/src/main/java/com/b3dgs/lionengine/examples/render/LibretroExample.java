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
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.libretro.LibretroShaders;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A filter of two passes loaded from a libretro {@code .glslp} preset and its GLSL files, with a parameter the game
 * tunes (REQ-FILTER-003, REQ-FILTER-007, REQ-FILTER-008, REQ-DOC-001, ADR-0135, ADR-0479).
 *
 * <p>
 * The preset {@link #PRESET}, written for the project and packaged with the classes as its two shader files, makes a
 * glow: its first pass softens the logical frame at its size, its second pass adds that to the frame scaled to the
 * output, weighted by the parameter {@link #GLOW_PARAMETER}, whose default the preset sets. The game loads it with
 * {@link LibretroShaders#loadPreset(Resources, ResourceKey, OutputFilter)} as the scaling filter {@link #GLOW},
 * registers it on its render backend, and asks for the chain {@link #CHAIN}. A GPU backend runs the passes; a CPU
 * backend has no version of them, so the platform replaces the filter with {@code NONE} and reports it. A settings menu
 * that offers a preset asks the backend first whether it can run on the graphics card of the player
 * ({@link #choose(RenderBackend, Platform)}), since a driver may refuse a shader that others compile. A game that
 * uses a libretro file it did not write records its license as an asset (ADR-0023); the files of this example are the
 * project's own.
 * </p>
 *
 * @since 11.0.0
 */
public final class LibretroExample
{
    /** Identifier of the glow filter, a scaling filter of the game namespace. */
    public static final OutputFilter GLOW = new OutputFilter("game:glow", FilterKind.SCALING);
    /** The preset, packaged with the classes. */
    public static final ResourceKey PRESET = new ResourceKey("shaders/glow.glslp");
    /** The shader of the first pass, packaged with the classes. */
    public static final ResourceKey BLUR_SHADER = new ResourceKey("shaders/glow-blur.glsl");
    /** The shader of the second pass, packaged with the classes. */
    public static final ResourceKey MIX_SHADER = new ResourceKey("shaders/glow-mix.glsl");
    /** Name of the parameter of the glow: the weight of the softened frame. */
    public static final String GLOW_PARAMETER = "glow";
    /** Filter chain of the example: the glow, scaling the logical frame to the output. */
    public static final List<OutputFilter> CHAIN = List.of(GLOW);

    /**
     * Returns the resources holding the preset and its shader files, packaged with the classes.
     *
     * @return The resources holding {@link #PRESET}, {@link #BLUR_SHADER} and {@link #MIX_SHADER}.
     */
    public static Resources createResources()
    {
        return CrtFiles.createResources(PRESET, BLUR_SHADER, MIX_SHADER);
    }

    /**
     * Loads the preset and registers the filter on the backend, before the platform resolves {@link #CHAIN}: at
     * startup, before the platform starts, or before a request.
     *
     * @param backend The render backend of the platform, reading the shader files from the same resources.
     * @param resources The resources holding the preset and its shader files.
     * @return The registered filter.
     * @throws com.b3dgs.lionengine.render.libretro.LibretroException If a file is refused.
     */
    public static CustomFilter register(RenderBackend backend, Resources resources)
    {
        final CustomFilter filter = LibretroShaders.loadPreset(resources, PRESET, GLOW);
        backend.register(filter);
        return filter;
    }

    /**
     * Registers the filter, then requests {@link #CHAIN}, keeping the other settings, and observes the outcome.
     *
     * @param backend The render backend of the platform.
     * @param resources The resources holding the preset and its shader files.
     * @param platform The started platform, with the backend attached.
     * @param listener The listener told of the effective result once the request is applied.
     */
    public static void install(RenderBackend backend,
                                         Resources resources,
                                         Platform platform,
                                         DisplayListener listener)
    {
        register(backend, resources);
        platform.addDisplayListener(listener);
        platform.apply(platform.getDisplayRequest().withFilters(CHAIN));
    }

    /**
     * Chooses the glow in a settings menu, once it is registered: requests {@link #CHAIN}, keeping the other settings,
     * only if the backend can run it. A driver that refuses a shader is then an option the menu shows as not available,
     * where requesting it would end the game at its next frame.
     *
     * @param backend The render backend the glow is registered on.
     * @param platform The started platform, with the backend attached.
     * @return {@code true} if the glow is requested; {@code false} if the backend cannot run it, the filters of the
     *         player being kept.
     */
    public static boolean choose(RenderBackend backend, Platform platform)
    {
        final boolean ready = backend.prepare(GLOW);
        if (ready)
        {
            platform.apply(platform.getDisplayRequest().withFilters(CHAIN));
        }
        return ready;
    }

    /**
     * Changes the strength of the glow, at any time on the runtime thread: used from the next frame.
     *
     * @param backend The render backend the glow is registered on.
     * @param glow The strength, from {@code 0} to {@code 1}.
     * @throws IllegalArgumentException If the strength is outside its range.
     */
    public static void setGlow(RenderBackend backend, float glow)
    {
        backend.setParameter(GLOW, GLOW_PARAMETER, glow);
    }

    /**
     * Private constructor.
     */
    private LibretroExample()
    {
        throw new UnsupportedOperationException();
    }
}
