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
package com.b3dgs.lionengine.examples.raster;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Theme;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.scenery.ThemeLoader;

/**
 * The day and the night of {@link RasterBackgroundExample}: a {@link ThemeCycle} of two themes whose gradation gives
 * the colors of the art by the lines of the frame, and the index maps of the images drawn with its line palette
 * (REQ-RASTER-010, REQ-DOC-001, ADR-0505).
 *
 * <p>
 * The palette image {@code raster/hours/palette.png} lists the colors of the art; both theme files name it. The index
 * map of an image depends on those colors only, not on the hour: it is baked once. The line palette is resolved once
 * per frame, by {@link #resolve()}, for everything drawn with it. {@link #close()} releases the index maps, the cycle
 * and the themes.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterHours implements AutoCloseable
{
    /** Seconds of each hour alone. */
    public static final double HOLD = 10.0;
    /** Seconds of each fade. */
    public static final double FADE = 20.0;

    /** The day, then the night. */
    private final List<Theme> themes;
    /** The cycle. */
    private final ThemeCycle cycle;
    /** The line palette of the cycle, the same until it is closed: both themes have a gradation. */
    private final LinePalette colors;
    /** The colors of the art. */
    private final RasterPalette palette;
    /** The row of the line palette each line of the frame takes. */
    private final LineProgram program;
    /** The index maps of the images, to release. */
    private final List<IndexMap> maps = new ArrayList<>();

    /**
     * Creates the cycle at the start of the day.
     *
     * @param resources The resources of the files and the images, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game over the same resources, on the thread that owns it (never
     *            {@code null}).
     * @param textures The texture store of the render backend (never {@code null}).
     * @param lines The height of the logical frame, in pixels.
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     */
    public RasterHours(Resources resources, ImageCache cache, TextureStore textures, int lines)
    {
        super();

        final ThemeLoader loader = new ThemeLoader(resources);
        final Theme day = new Theme(loader.load(new ResourceKey("raster/hours/day.json")), cache, textures, lines);
        final Theme night = new Theme(loader.load(new ResourceKey("raster/hours/night.json")), cache, textures, lines);
        themes = List.of(day, night);
        cycle = new ThemeCycle(List.of(new ThemeCycle.Phase(day, HOLD, FADE),
                                       new ThemeCycle.Phase(night, HOLD, FADE)));
        colors = Objects.requireNonNull(cycle.getLinePalette());
        palette = new RasterPaletteLoader(resources).load(new ResourceKey("raster/hours/palette.png"));
        program = new LineProgram(lines);
    }

    /**
     * Bakes the index map of an image drawn with the colors of the hour.
     *
     * @param cache The image cache the image comes from.
     * @param image The image.
     * @return The index map, released by {@link #close()}.
     */
    public IndexMap bake(ImageCache cache, Image image)
    {
        final IndexMap map = cache.bakeIndexMap(image, palette);
        maps.add(map);
        return map;
    }

    /**
     * Writes the colors of the hour on every line of the frame, once per frame, before the present.
     */
    public void resolve()
    {
        program.clear();
        cycle.apply(program, 0);
        colors.resolve(program);
    }

    /**
     * Returns the cycle.
     *
     * @return The cycle: its background, its line palette, its tints and its time.
     */
    public ThemeCycle getCycle()
    {
        return cycle;
    }

    /**
     * Releases the index maps, the cycle, then the themes. Idempotent.
     */
    @Override
    public void close()
    {
        if (!cycle.isClosed())
        {
            for (final IndexMap map : maps)
            {
                map.release();
            }
            cycle.close();
            for (final Theme theme : themes)
            {
                theme.close();
            }
        }
    }
}
