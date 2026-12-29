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
package com.b3dgs.lionengine.examples.material;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * Shader that dissolves a sprite (REQ-DOC-001, REQ-SPRITE-020, ADR-0581): a pixel goes when the noise of the second
 * texture of the {@link Material} is below {@link #AMOUNT}, burning just before. The file {@link #FILE} runs on the
 * renderers that draw with the graphics card, {@link #burn(ShaderInput)} computes the same on the processor.
 *
 * @since 11.0.0
 */
public final class DissolveShader implements CustomShader
{
    /** File of the fragment shader. */
    public static final ResourceKey FILE = new ResourceKey("dissolve.frag");
    /** Part of the sprite that is gone, from {@code 0} to {@code 1}. */
    public static final FilterParameter AMOUNT = new FilterParameter("amount", 0.0F, 0.0F, 1.0F);
    /** Side of the noise texture in texels: one texel of noise by pixel of the sprite. */
    public static final int NOISE_SIDE = 16;

    /** Noise over the amount below which a pixel burns. */
    private static final float BURNING = 0.1F;
    /** Color of a burning pixel, without its opacity. */
    private static final int FIRE = 0xFF9933;
    /** Mask of the opacity. */
    private static final int OPACITY = 0xFF000000;
    /** Shift of the red. */
    private static final int RED = 16;
    /** Largest value of a channel. */
    private static final int CHANNEL = 0xFF;

    /**
     * Creates the resources that serve the packaged file of the shader, for a renderer that reads it: a game gives its
     * own resources to its launcher instead.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        final StreamProvider files = new StreamProvider();
        files.register(FILE, DissolveShader::open);
        return new Resources(files);
    }

    /**
     * Opens the packaged file.
     *
     * @return The stream, owned by the caller.
     * @throws IOException If the file is not packaged.
     */
    private static InputStream open() throws IOException
    {
        final InputStream stream = DissolveShader.class.getResourceAsStream(FILE.path());
        if (stream == null)
        {
            throw new IOException("Packaged shader not found: " + FILE.path());
        }
        return stream;
    }

    /**
     * Computes a pixel as the fragment shader does.
     *
     * @param input The pixel.
     * @return Its color, straight {@code 0xAARRGGBB}.
     */
    private static int burn(ShaderInput input)
    {
        final double amount = input.getValue(0);
        final double u = (double) input.getX() / NOISE_SIDE;
        final double v = (double) input.getY() / NOISE_SIDE;
        final int noise = input.getDetail((float) u, (float) v) >> RED & CHANNEL;
        final float left = (float) ((double) noise / CHANNEL - amount);
        final int color;
        if (amount <= 0.0 || left >= BURNING)
        {
            color = input.getColor();
        }
        else
        {
            color = left < 0.0F ? 0 : input.getColor() & OPACITY | FIRE;
        }
        return color;
    }

    /**
     * Creates the shader.
     */
    public DissolveShader()
    {
        super();
    }

    @Override
    public ResourceKey getFragmentShader()
    {
        return FILE;
    }

    @Override
    public CpuShader getCpuShader()
    {
        return DissolveShader::burn;
    }

    @Override
    public List<FilterParameter> getParameters()
    {
        return List.of(AMOUNT);
    }
}
