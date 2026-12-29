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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import java.util.Locale;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The pictures of what plays: the carts of each crew, their barrel, the crops, the crates, the water and the marks.
 * Loaded once, on the thread that creates the game.
 */
final class Pictures implements AutoCloseable
{
    /** The white image, stretched and tinted for the fills. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Degrees of a turn. */
    static final double TURN = 360.0;
    /** Extension of the files of data. */
    private static final String EXTENSION = ".json";

    /** Templates of the sheet of the carts, by crew. */
    private static final String[] CREWS =
    {
        "russets", "damsons"
    };

    /**
     * Returns the key of the file of a landscape.
     *
     * @param folder The folder of the files.
     * @param landscape The landscape.
     * @return The key.
     */
    static ResourceKey getKey(String folder, Landscape landscape)
    {
        return new ResourceKey(folder + landscape.name().toLowerCase(Locale.ROOT) + EXTENSION);
    }

    /** The sheets. */
    private final SheetGroup sheets;
    /** The carts in the colors of each crew. */
    private final Image[] variants = new Image[Tuning.CREWS];
    /** Draws the carts, by crew. */
    private final Sprite[] carts = new Sprite[Tuning.CREWS];
    /** Draws the barrels. */
    private final Sprite barrel;
    /** Draws the crops in flight. */
    private final Sprite shot;
    /** The crests of the water. */
    private final SpriteSheet water;
    /** The marks. */
    private final SpriteSheet marks;
    /** The gauges. */
    private final SpriteSheet gauges;
    /** The bits of the particles. */
    private final SpriteSheet bits;
    /** A round light. */
    private final Image glow;
    /** The frame of the small map. */
    private final Image frame;
    /** A crate. */
    private final Image crate;
    /** The parachute of a crate. */
    private final Image parachute;
    /** The white image. */
    private final Image whiteImage;

    /**
     * Loads the pictures.
     *
     * @param resources The resources of the game.
     * @param cache The cache of the images.
     */
    Pictures(Resources resources, ImageCache cache)
    {
        super();

        sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        final SpriteSheet cart = load(loader, "carts");
        for (int crew = 0; crew < CREWS.length; crew++)
        {
            variants[crew] = cache.bake(cart.getImage(),
                                        ColorTransform.NONE.withMapping(cart.getTemplate(CREWS[crew])));
            carts[crew] = new Sprite(cart, variants[crew]);
            carts[crew].setLayer(StageLayers.CARTS);
        }
        barrel = new Sprite(load(loader, "barrel"));
        barrel.setLayer(StageLayers.CARTS);
        shot = new Sprite(load(loader, "crops"));
        shot.setLayer(StageLayers.SHOTS);
        shot.setPivot(shot.getWidth() / 2.0, shot.getHeight() / 2.0);
        water = load(loader, "water");
        marks = load(loader, "hud");
        gauges = load(loader, "gauges");
        bits = load(loader, "bits");
        load(loader, "lights");
        glow = cache.load(new ResourceKey("images/glow.png"));
        frame = cache.load(new ResourceKey("images/map.png"));
        crate = cache.load(new ResourceKey("images/crate.png"));
        parachute = cache.load(new ResourceKey("images/parachute.png"));
        whiteImage = cache.load(WHITE);
    }

    /**
     * Loads a sheet.
     *
     * @param loader The loader.
     * @param name The name of its file.
     * @return The sheet.
     */
    private SpriteSheet load(SheetLoader loader, String name)
    {
        return loader.load(sheets, new ResourceKey("sheets/" + name + EXTENSION));
    }

    /**
     * Returns what draws the carts of a crew.
     *
     * @param crew The crew.
     * @return The sprite, shared by the carts of the crew.
     */
    Sprite getCart(int crew)
    {
        return carts[crew];
    }

    /**
     * Returns what draws the barrels.
     *
     * @return The sprite, turned about its pivot.
     */
    Sprite getBarrel()
    {
        return barrel;
    }

    /**
     * Returns what draws the crops in flight.
     *
     * @return The sprite, a frame for each crop then the berry.
     */
    Sprite getShot()
    {
        return shot;
    }

    /**
     * Returns the crests of the water.
     *
     * @return The sheet, four cells for each landscape.
     */
    SpriteSheet getWater()
    {
        return water;
    }

    /**
     * Returns the marks.
     *
     * @return The sheet of the display.
     */
    SpriteSheet getMarks()
    {
        return marks;
    }

    /**
     * Returns the gauges.
     *
     * @return The sheet, a frame then its fill for each gauge.
     */
    SpriteSheet getGauges()
    {
        return gauges;
    }

    /**
     * Returns the picture of a crate.
     *
     * @return The image.
     */
    Image getCrate()
    {
        return crate;
    }

    /**
     * Returns the picture of the parachute of a crate.
     *
     * @return The image.
     */
    Image getParachute()
    {
        return parachute;
    }

    /**
     * Returns the white image.
     *
     * @return The image, to stretch and to tint.
     */
    Image getWhite()
    {
        return whiteImage;
    }

    /**
     * Returns the sheets, the one of the lights of a blast among them, by the keys of their files.
     *
     * @return The sheets.
     */
    SheetGroup getSheets()
    {
        return sheets;
    }

    /**
     * Returns the bits of the particles.
     *
     * @return The sheet.
     */
    SpriteSheet getBits()
    {
        return bits;
    }

    /**
     * Returns the round light.
     *
     * @return The picture.
     */
    Image getGlow()
    {
        return glow;
    }

    /**
     * Returns the frame of the small map.
     *
     * @return The picture.
     */
    Image getFrame()
    {
        return frame;
    }

    @Override
    public void close()
    {
        frame.release();
        glow.release();
        whiteImage.release();
        parachute.release();
        crate.release();
        for (final Image variant : variants)
        {
            variant.release();
        }
        sheets.release();
    }
}
