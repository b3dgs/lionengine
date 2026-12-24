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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.scenery.Theme;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.scenery.ThemeView;

/**
 * The hours of the stage: a cycle of the four themes, the dawn, the day, the dusk and the night, that lasts four
 * minutes, and the palette that gives every picture of the landscape the colors of the hour, line by line.
 *
 * <p>
 * The fades take most of the time, so that the light always moves during a round: only the middle of the day and of
 * the night stay a little. The cycle starts with the dawn.
 * </p>
 */
final class Hours
{
    /** Phase of the dawn in the cycle. */
    static final int DAWN = 0;
    /** Phase of the day. */
    static final int DAY = 1;
    /** Phase of the dusk. */
    static final int DUSK = 2;
    /** Phase of the night. */
    static final int NIGHT = 3;

    /** The files of the hours, in the order of the cycle. */
    private static final ResourceKey[] FILES =
    {
        new ResourceKey("stage/dawn.json"), new ResourceKey("stage/day.json"), new ResourceKey("stage/dusk.json"),
        new ResourceKey("stage/night.json")
    };
    /** Seconds each hour is shown alone. */
    private static final double[] HOLDS =
    {
        8.0, 44.0, 12.0, 36.0
    };
    /** Seconds of the fade from each hour to the next one. */
    private static final double[] FADES =
    {
        28.0, 40.0, 36.0, 36.0
    };
    /** The colors of the pictures of the landscape. */
    private static final ResourceKey PALETTE = new ResourceKey("stage/landscape-palette.png");

    /** The themes, in the order of the cycle. */
    private final List<Theme> themes = new ArrayList<>();
    /** The sprites drawn with the colors of the hour. */
    private final List<Sprite> sprites = new ArrayList<>();
    /** The layers drawn with the colors of the hour. */
    private final List<ParallaxLayer> layers = new ArrayList<>();
    /** Whether everything has the colors of the day, under a lightning. */
    private boolean flash;
    /** The index maps baked for the pictures. */
    private final List<IndexMap> maps = new ArrayList<>();
    /** The cycle, never lit: the sky, and the tint of each group before the weather. */
    private final ThemeCycle cycle;
    /** The colors of the pictures. */
    private final RasterPalette artColors;
    /** The row of the palette each line of the frame takes. */
    private final LineProgram program;
    /** The image cache. */
    private final ImageCache cache;
    /** The same cycle under the light of the weather: the colors of the pictures of the landscape. */
    private final ThemeCycle lit;

    /**
     * Loads the hours, at the start of the dawn.
     *
     * @param resources The resources of the game.
     * @param cache The image cache over the same resources.
     * @param textures The texture store of the render backend.
     * @param lines The height of the frame, in pixels.
     */
    Hours(Resources resources, ImageCache cache, TextureStore textures, int lines)
    {
        super();

        this.cache = cache;
        final ThemeLoader loader = new ThemeLoader(resources);
        final List<ThemeCycle.Phase> phases = new ArrayList<>();
        for (int i = 0; i < FILES.length; i++)
        {
            final Theme theme = new Theme(loader.load(FILES[i]), cache, textures, lines);
            themes.add(theme);
            phases.add(new ThemeCycle.Phase(theme, HOLDS[i], FADES[i]));
        }
        cycle = new ThemeCycle(phases);
        lit = new ThemeCycle(phases);
        artColors = new RasterPaletteLoader(resources).load(PALETTE);
        program = new LineProgram(lines);
    }

    /**
     * Bakes the index map of a picture of the landscape, released with the hours.
     *
     * @param image The picture.
     * @return The index map.
     */
    IndexMap bake(Image image)
    {
        final IndexMap map = cache.bakeIndexMap(image, artColors);
        maps.add(map);
        return map;
    }

    /**
     * Gives a sprite the colors of the hour.
     *
     * @param sprite The sprite.
     * @param map The index map of its image.
     */
    void color(Sprite sprite, IndexMap map)
    {
        sprite.setRaster(map, lit.getLinePalette());
        sprites.add(sprite);
    }

    /**
     * Gives a layer the colors of the hour.
     *
     * @param layer The layer.
     */
    void color(ParallaxLayer layer)
    {
        layer.setRaster(bake(layer.getImage()), lit.getLinePalette());
        layers.add(layer);
    }

    /**
     * Gives everything the colors of the day while a lightning lights the moor, then those of the hour again.
     *
     * @param lightning Whether a lightning lights the moor.
     */
    private void setFlash(boolean lightning)
    {
        if (lightning != flash)
        {
            flash = lightning;
            final LinePalette colors = getColors().getLinePalette();
            for (int i = 0; i < sprites.size(); i++)
            {
                final Sprite sprite = sprites.get(i);
                sprite.setRaster(sprite.getIndexMap(), colors);
            }
            for (int i = 0; i < layers.size(); i++)
            {
                final ParallaxLayer layer = layers.get(i);
                layer.setRaster(layer.getIndexMap(), colors);
            }
        }
    }

    /**
     * Returns what gives the pictures of the landscape their colors.
     *
     * @return The day under a lightning, the hour otherwise.
     */
    private ThemeView getColors()
    {
        return flash ? themes.get(DAY) : lit;
    }

    /**
     * Writes the colors of the pictures of the landscape under a light, once per frame: those of the hour, or those of
     * the day while a lightning lights the moor.
     *
     * @param light The light of the weather, which multiplies them.
     * @param lightning Whether a lightning lights the moor.
     */
    void resolve(int light, boolean lightning)
    {
        setFlash(lightning);
        lit.setCycleTime(cycle.getCycleTime());
        final ThemeView colors = getColors();
        colors.setLight(light);
        program.clear();
        colors.apply(program, 0);
        colors.getLinePalette().resolve(program);
    }

    /**
     * Returns the cycle.
     *
     * @return The cycle.
     */
    ThemeCycle getCycle()
    {
        return cycle;
    }

    /**
     * Sets the hour.
     *
     * @param position The position in the cycle, in {@code [0, 1)}.
     */
    void setPosition(double position)
    {
        cycle.setCycleTime(position * cycle.getPeriod());
    }

    /**
     * Returns the hour.
     *
     * @return The position in the cycle, in {@code [0, 1)}.
     */
    double getPosition()
    {
        return cycle.getCycleTime() / cycle.getPeriod();
    }

    /**
     * Releases the index maps, the cycle and the themes. Idempotent.
     */
    void release()
    {
        if (!cycle.isClosed())
        {
            for (final IndexMap map : maps)
            {
                map.release();
            }
            lit.close();
            cycle.close();
            for (final Theme theme : themes)
            {
                theme.close();
            }
        }
    }
}
