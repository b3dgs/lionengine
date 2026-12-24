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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The theme of a level, built from a {@link ThemeDefinition} (REQ-RASTER-006, ADR-0439, features/themes.md): its sky,
 * the colors of its tiles by level line, its tints, its background and its water.
 *
 * <p>
 * A frame is drawn by {@link #render(CommandBuffer, double, double, int, int)}: the sky first, bands of colors in the
 * layer {@link #SKY_LAYER} under every other layer, one tinted rectangle of the width of the frame per band, then the
 * background. The colors of the tiles are written by {@link #apply(LineProgram, int)} into the line program of the
 * tiles, anchored to the world: the line palette of the theme ({@link #getLinePalette()}) holds one row per band of
 * the gradation, from the level line {@code 0} to the band of its last stop, and the lines under the last band keep
 * its row; the owner of the program resolves the line palette with it, and gives the line palette to the tile map
 * (ADR-0249). {@link #getTint(String)} gives the color transform of a group of drawn objects.
 * </p>
 *
 * <p>
 * The theme owns its background (and its images), its water, the line palette of its gradation and the texture of
 * its sky; {@link #close()} releases them. Drawing, applying, tinting and updating allocate nothing once the buffer
 * fits the frame. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Theme implements ThemeView
{
    /** Render layer of the sky: under every other layer. */
    public static final int SKY_LAYER = Integer.MIN_VALUE;

    /** Error: a use after the close. */
    private static final String ERROR_CLOSED = "Theme is closed";

    /**
     * Checks the arguments of a rendering.
     *
     * @param commands The render commands.
     * @param scrollX The left edge of the view.
     * @param scrollY The bottom edge of the view.
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     */
    static void checkFrame(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        Checks.notNull(commands, "Commands");
        Checks.finite(scrollX, scrollY, "Scroll");
        Checks.positive(width, height, "Frame size");
    }

    /**
     * Writes the bands of a gradation into a line program anchored to the world: the band {@code i} takes the row
     * {@code firstRow + i}, the lines under the last band its row.
     *
     * @param program The line program.
     * @param cameraY The level line shown by the line {@code 0} of the frame.
     * @param band The height of a band, in level lines.
     * @param count The number of bands.
     * @param firstRow The row of the first band.
     */
    static void writeBands(LineProgram program, int cameraY, int band, int count, int firstRow)
    {
        program.setCameraY(cameraY);
        program.bands(0, band, firstRow, count);
        final long end = (long) band * count;
        program.split((int) Math.min(end, Integer.MAX_VALUE), firstRow + count - 1);
    }

    /** The definition. */
    private final ThemeDefinition definition;
    /** The texture store of the line palettes. */
    private final TextureStore textures;
    /** Number of lines of the frame. */
    private final int lines;
    /** The shapes drawing the sky and the water. */
    private final Shapes shapes;
    /** The bands of the sky, {@code null} for none. */
    private final ThemeSkyBands sky;
    /** The background, {@code null} for none. */
    private final Background background;
    /** The water, drawn with the shapes of the theme, {@code null} for none. */
    private final Water water;
    /** The line palette of the gradation, {@code null} for none. */
    private final ThemeLines colors;
    /** The color transform of each group of the tints, in their order. */
    private final ColorTransform[] tints;
    /** Seconds advanced since the theme was made. */
    private double time;
    /** The light, opaque. */
    private int light = CommandBuffer.NO_TINT;
    /** Whether the theme is closed. */
    private boolean closed;

    /**
     * Creates a theme: loads the images of its background through the image cache, and creates the texture of its
     * sky and the line palette of its gradation in the texture store. If the theme cannot be built, whatever the
     * failure, everything created so far is released.
     *
     * @param definition The definition (never {@code null}).
     * @param cache The image cache of the game, on the thread that owns it (never {@code null}).
     * @param textures The texture store of the render backend (never {@code null}).
     * @param lines The number of lines of the logical frame: its height in pixels (positive), the lines of the line
     *            program of the tiles and of the water.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code lines} is not positive.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an image of the background is missing or cannot be
     *             read.
     * @throws ImageDecodingException If an image of the background cannot be decoded.
     * @throws IllegalStateException If called on another thread than the owner of the cache, or an image of the
     *             background would exceed the limit of the cache.
     * @throws UnsupportedOperationException If the theme has a gradation and the texture store holds no raster
     *             resource.
     */
    public Theme(ThemeDefinition definition, ImageCache cache, TextureStore textures, int lines)
    {
        Checks.notNull(definition, "Definition");
        Checks.notNull(cache, "Cache");
        Checks.notNull(textures, "Textures");
        Checks.positive(lines, "Lines");
        this.definition = definition;
        this.textures = textures;
        this.lines = lines;
        sky = ThemeSkyBands.of(definition, lines);
        tints = createTints(definition.getTints());
        shapes = new Shapes(textures);
        water = definition.getWater() == null ? null : new Water(definition.getWater(), lines, shapes);
        Background loaded = null;
        ThemeLines created = null;
        boolean built = false;
        try
        {
            loaded = createBackground(definition, cache);
            created = createColors(definition, textures, lines);
            built = true;
        }
        finally
        {
            if (!built)
            {
                release(loaded);
            }
        }
        background = loaded;
        colors = created;
    }

    /**
     * Releases what the constructor created when it fails.
     *
     * @param loaded The background created so far, {@code null} for none.
     */
    private void release(Background loaded)
    {
        shapes.close();
        if (loaded != null)
        {
            loaded.close();
        }
    }

    /**
     * Creates the background, owned and closed by the theme.
     *
     * @param definition The definition.
     * @param cache The image cache.
     * @return The background, {@code null} if the theme has none.
     */
    private static Background createBackground(ThemeDefinition definition, ImageCache cache)
    {
        final BackgroundDefinition source = definition.getBackground();
        return source == null ? null : new Background(source, cache);
    }

    /**
     * Creates the color transforms of the tints.
     *
     * @param source The tints of the definition.
     * @return The transforms, in the order of the tints.
     */
    private static ColorTransform[] createTints(ThemeTints source)
    {
        final ColorTransform[] transforms = new ColorTransform[source.getCount()];
        for (int i = 0; i < transforms.length; i++)
        {
            transforms[i] = ColorTransform.NONE.withMask(source.getColor(i), source.getAmount(i));
        }
        return transforms;
    }

    /**
     * Creates the line palette of a gradation: a raster palette whose rows are the bands of the gradation.
     *
     * @param definition The definition.
     * @param textures The texture store.
     * @param lines The number of lines of the frame.
     * @return The line palette, {@code null} if the theme has no gradation.
     */
    private static ThemeLines createColors(ThemeDefinition definition, TextureStore textures, int lines)
    {
        final ThemeGradation gradation = definition.getGradation();
        ThemeLines created = null;
        if (gradation != null)
        {
            final PixelBuffer pixels = new PixelBuffer(gradation.getPalette().getColorCount(),
                                                       1 + gradation.getBandCount());
            gradation.writeSources(pixels);
            gradation.writeRows(pixels, 1, definition.getColorDepth());
            created = ThemeLines.create(textures, pixels, lines, false);
        }
        return created;
    }

    /**
     * Advances the drift of the background and the time of the water ({@link #getTime()}).
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite.
     * @throws IllegalStateException If the theme is closed.
     */
    @Override
    public void update(double seconds)
    {
        checkOpen();
        Checks.notNegative(seconds, "Elapsed time");
        if (background != null)
        {
            background.update(seconds);
        }
        time += seconds;
    }

    /**
     * Draws the sky, then the background.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     * @throws IllegalStateException If the theme is closed.
     */
    @Override
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        checkOpen();
        checkFrame(commands, scrollX, scrollY, width, height);
        if (sky != null)
        {
            sky.render(commands, shapes, 0, light, width, height);
        }
        showLight();
        renderBackground(commands, scrollX, scrollY, width, height, 1.0F);
    }

    /**
     * Writes the bands of the gradation into the line program of the tiles, anchored to the world from the camera
     * line: the band {@code i} takes the row {@code 1 + i} of the line palette, the lines under the last band its row,
     * the lines above the level line {@code 0} are left as they are. Nothing is written without gradation.
     *
     * @param program The line program of the tiles, of {@link #getLineCount()} lines (never {@code null}).
     * @param cameraY The level line shown by the line {@code 0} of the frame, Y down.
     * @throws IllegalArgumentException If the program is {@code null}.
     * @throws IllegalStateException If the theme is closed.
     */
    @Override
    public void apply(LineProgram program, int cameraY)
    {
        checkOpen();
        Checks.notNull(program, "Program");
        final ThemeGradation gradation = definition.getGradation();
        if (gradation != null)
        {
            writeBands(program, cameraY, gradation.getBand(), gradation.getBandCount(), 1);
        }
        showLight();
    }

    /**
     * Returns the tint of a group of drawn objects. Allocates nothing.
     *
     * @param group The group, as the theme file names it.
     * @return The color transform {@code ColorTransform.NONE.withMask(color, amount)} of the group, or
     *         {@link ColorTransform#NONE} for a group the theme does not list.
     * @throws IllegalStateException If the theme is closed.
     */
    @Override
    public ColorTransform getTint(String group)
    {
        checkOpen();
        final int index = definition.getTints().indexOf(group);
        return index < 0 ? ColorTransform.NONE : tints[index];
    }

    @Override
    public void setLight(int argb)
    {
        checkOpen();
        light = Argb.OPAQUE | argb;
    }

    @Override
    public int getLight()
    {
        return light;
    }

    /**
     * Returns the line palette of the gradation, for the opt-in of a tile map (ADR-0249): resolved by its owner with
     * the line program {@link #apply(LineProgram, int)} wrote.
     *
     * @return The line palette, owned by the theme; {@code null} if the theme has no gradation.
     * @throws IllegalStateException If the theme is closed.
     */
    @Override
    public LinePalette getLinePalette()
    {
        checkOpen();
        return colors == null ? null : colors.getPalette();
    }

    /**
     * Returns the water, resolved by the game with {@link #getTime()}.
     *
     * @return The water, owned by the theme; {@code null} if the theme has no water.
     * @throws IllegalStateException If the theme is closed.
     */
    @Override
    public Water getWater()
    {
        checkOpen();
        return water;
    }

    /**
     * Returns the background.
     *
     * @return The background, owned by the theme; {@code null} if the theme has no background.
     * @throws IllegalStateException If the theme is closed.
     */
    public Background getBackground()
    {
        checkOpen();
        return background;
    }

    /**
     * Returns the time advanced: the time to resolve the water with.
     *
     * @return The sum of the times given to {@link #update(double)}, in seconds.
     */
    @Override
    public double getTime()
    {
        return time;
    }

    /**
     * Returns the definition.
     *
     * @return The definition (never {@code null}).
     */
    public ThemeDefinition getDefinition()
    {
        return definition;
    }

    /**
     * Returns the number of lines of the frame.
     *
     * @return The number of lines the theme was made for.
     */
    public int getLineCount()
    {
        return lines;
    }

    /**
     * Tells whether the theme is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    @Override
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Releases the background and its images, the water, the line palette and the texture of the sky. Idempotent.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            shapes.close();
            if (background != null)
            {
                background.close();
            }
            if (water != null)
            {
                water.close();
            }
            if (colors != null)
            {
                colors.getPalette().close();
            }
        }
    }

    /**
     * Shows the light in the line palette, nothing without gradation.
     */
    private void showLight()
    {
        if (colors != null)
        {
            colors.show(light, definition.getColorDepth(), false);
        }
    }

    /**
     * Draws the background at an opacity; nothing at the opacity {@code 0}.
     *
     * @param commands The render commands.
     * @param scrollX The left edge of the view.
     * @param scrollY The bottom edge of the view.
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @param alpha The opacity, in {@code [0, 1]}.
     */
    void renderBackground(CommandBuffer commands, double scrollX, double scrollY, int width, int height, float alpha)
    {
        if (background != null && alpha > 0.0F)
        {
            background.setAlpha(alpha);
            background.render(commands, scrollX, scrollY, width, height);
            background.setAlpha(1.0F);
        }
    }

    /**
     * Returns the shapes drawing the sky and the water.
     *
     * @return The shapes.
     */
    Shapes getShapes()
    {
        return shapes;
    }

    /**
     * Returns the texture store.
     *
     * @return The texture store of the line palettes.
     */
    TextureStore getTextures()
    {
        return textures;
    }

    /**
     * Checks that the theme is open.
     *
     * @throws IllegalStateException If the theme is closed.
     */
    void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
