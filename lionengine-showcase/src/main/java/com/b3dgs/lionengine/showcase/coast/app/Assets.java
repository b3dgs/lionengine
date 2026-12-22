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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.coast.Prop;

/**
 * The files of the game, packaged with its classes: the images and the sheets, loaded once and shared by the scenes,
 * and the keys of the sounds (ADR-0455).
 *
 * <p>
 * The images are drawn by the script {@code src/assets/generate-coast-assets.py} and the sounds by
 * {@code src/assets/coast_audio.py}. Created and released on the thread that creates the game.
 * </p>
 */
final class Assets
{
    /** Sheet of the roadster: straight, left, hard left, right, hard right, then the same with the brake lights. */
    static final ResourceKey ROADSTER = new ResourceKey("sheets/roadster.json");
    /** Sheet of the traffic: eight vehicles. */
    static final ResourceKey TRAFFIC = new ResourceKey("sheets/traffic.json");
    /** Sheet of the heads-up display: the turbo charges and the marks of the progress bar. */
    static final ResourceKey HUD = new ResourceKey("sheets/hud.json");
    /** The road, a top-down strip of three blocks of rows, one per stretch. */
    static final ResourceKey ROAD = new ResourceKey("images/road.png");
    /** A soft glow, tinted and added over the lights. */
    static final ResourceKey GLOW = new ResourceKey("images/glow.png");
    /** The light of the headlights on the road. */
    static final ResourceKey BEAM = new ResourceKey("images/beam.png");
    /** A white square, for the fills. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Font of the game. */
    static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Loop of the engine. */
    static final ResourceKey ENGINE = new ResourceKey("sounds/engine.wav");
    /** Loop of the tyres. */
    static final ResourceKey SKID = new ResourceKey("sounds/skid.wav");
    /** Sound of a count of the start. */
    static final ResourceKey BEEP = new ResourceKey("sounds/beep.wav");
    /** Sound of the start. */
    static final ResourceKey GO = new ResourceKey("sounds/go.wav");
    /** Sound of a vehicle touched. */
    static final ResourceKey BUMP = new ResourceKey("sounds/bump.wav");
    /** Sound of a roadside object hit. */
    static final ResourceKey CRASH = new ResourceKey("sounds/crash.wav");
    /** Sound of a checkpoint. */
    static final ResourceKey CHECKPOINT = new ResourceKey("sounds/checkpoint.wav");
    /** Sound of a close pass. */
    static final ResourceKey PASS = new ResourceKey("sounds/pass.wav");
    /** Sound of a vehicle going by. */
    static final ResourceKey WHOOSH = new ResourceKey("sounds/whoosh.wav");
    /** Sound of the turbo. */
    static final ResourceKey TURBO = new ResourceKey("sounds/turbo.wav");
    /** Sound of the last seconds. */
    static final ResourceKey WARN = new ResourceKey("sounds/warn.wav");
    /** Sound of the clock at zero. */
    static final ResourceKey TIME_UP = new ResourceKey("sounds/timeup.wav");
    /** Sound of the run lost. */
    static final ResourceKey OVER = new ResourceKey("sounds/over.wav");
    /** Sound of the goal. */
    static final ResourceKey GOAL = new ResourceKey("sounds/goal.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Layer of the text. */
    static final int TEXT_LAYER = 12;
    /** Number of stretches of the road, each with its sky, its far scenery and its clouds. */
    static final int STAGES = 3;
    /** Names of the stretches in the image files. */
    private static final String[] NAMES =
    {
        "seaside", "canyon", "harbor"
    };
    /** Start of the name of a sky image. */
    private static final String SKY = "images/sky-";
    /** Start of the name of a far scenery image. */
    private static final String FAR = "images/far-";
    /** Start of the name of a clouds image. */
    private static final String CLOUDS = "images/clouds-";
    /** Extension of the images. */
    private static final String EXTENSION = ".png";

    /**
     * Creates the resources of the files packaged with the game.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /** Image cache. */
    private final ImageCache cache;
    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Skies, far sceneries and clouds, by stretch in each third. */
    private final Image[] scenery = new Image[STAGES * STAGES];
    /** Images of the roadside objects, by ordinal. */
    private final Image[] props = new Image[Prop.values().length];
    /** The road, the glow, the beam and the white square. */
    private final Image[] others;
    /** The screen flash. */
    private final ScreenFlash flash;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** Sheet of the roadster. */
    private final SpriteSheet roadsterSheet;
    /** Sheet of the traffic. */
    private final SpriteSheet trafficSheet;
    /** Sheet of the heads-up display. */
    private final SpriteSheet hudSheet;
    /** Particles around the roadster. */
    private final Effects effects;

    /**
     * Loads the images.
     *
     * @param resources The resources of the files.
     * @param textures The texture store of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        roadsterSheet = loader.load(sheets, ROADSTER);
        trafficSheet = loader.load(sheets, TRAFFIC);
        hudSheet = loader.load(sheets, HUD);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        bitmapFont.setLayer(TEXT_LAYER);
        for (int stage = 0; stage < STAGES; stage++)
        {
            scenery[stage] = cache.load(new ResourceKey(SKY + NAMES[stage] + EXTENSION));
            scenery[STAGES + stage] = cache.load(new ResourceKey(FAR + NAMES[stage] + EXTENSION));
            scenery[2 * STAGES + stage] = cache.load(new ResourceKey(CLOUDS + NAMES[stage] + EXTENSION));
        }
        for (final Prop prop : Prop.values())
        {
            props[prop.ordinal()] = cache.load(prop.getKey());
        }
        others = new Image[]
        {
            cache.load(ROAD), cache.load(GLOW), cache.load(BEAM), cache.load(WHITE)
        };
        flash = new ScreenFlash(textures);
        effects = Effects.create(resources, textures);
    }

    /**
     * Releases the images.
     */
    void release()
    {
        sheets.release();
        release(scenery);
        release(props);
        release(others);
        flash.close();
        effects.release();
    }

    /**
     * Releases images.
     *
     * @param images The images.
     */
    private static void release(Image... images)
    {
        for (final Image image : images)
        {
            image.release();
        }
    }

    /**
     * Returns the sheet of the roadster.
     *
     * @return The sheet.
     */
    SpriteSheet getRoadster()
    {
        return roadsterSheet;
    }

    /**
     * Returns the sheet of the traffic.
     *
     * @return The sheet.
     */
    SpriteSheet getTraffic()
    {
        return trafficSheet;
    }

    /**
     * Returns the sheet of the heads-up display.
     *
     * @return The sheet.
     */
    SpriteSheet getHud()
    {
        return hudSheet;
    }

    /**
     * Returns the sky of a stretch.
     *
     * @param stage The stretch, from {@code 0}.
     * @return The image.
     */
    Image getSky(int stage)
    {
        return scenery[stage];
    }

    /**
     * Returns the far scenery of a stretch.
     *
     * @param stage The stretch, from {@code 0}.
     * @return The image.
     */
    Image getFar(int stage)
    {
        return scenery[STAGES + stage];
    }

    /**
     * Returns the clouds of a stretch.
     *
     * @param stage The stretch, from {@code 0}.
     * @return The image.
     */
    Image getClouds(int stage)
    {
        return scenery[2 * STAGES + stage];
    }

    /**
     * Returns the image of a roadside object.
     *
     * @param prop The object.
     * @return The image.
     */
    Image getProp(Prop prop)
    {
        return props[prop.ordinal()];
    }

    /**
     * Returns the road.
     *
     * @return The image.
     */
    Image getRoad()
    {
        return others[0];
    }

    /**
     * Returns the glow.
     *
     * @return The image.
     */
    Image getGlow()
    {
        return others[1];
    }

    /**
     * Returns the light of the headlights.
     *
     * @return The image.
     */
    Image getBeam()
    {
        return others[2];
    }

    /**
     * Returns the white square.
     *
     * @return The image.
     */
    Image getWhite()
    {
        return others[others.length - 1];
    }

    /**
     * Returns the screen flash.
     *
     * @return The flash.
     */
    ScreenFlash getFlash()
    {
        return flash;
    }

    /**
     * Returns the particles around the roadster.
     *
     * @return The effects.
     */
    Effects getEffects()
    {
        return effects;
    }

    /**
     * Returns the image cache.
     *
     * @return The cache.
     */
    ImageCache getCache()
    {
        return cache;
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    BitmapFont getFont()
    {
        return bitmapFont;
    }
}
