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
package com.b3dgs.lionengine.showcase.nebula.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ColorTransform;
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

/**
 * The images of the game, loaded once and shared by its scenes, and the resources they come from.
 *
 * <p>
 * The files are packaged with the classes, next to this one ({@link PackagedResources}). The moth, the foes, the
 * rocks, and the effects are sheets described by definition files of the engine ({@code sheets/*.json}, read
 * by a {@link SheetLoader}): the grid of each image, its named animations, and for the foes the template {@code wasp},
 * which maps the three shell colors of the drone. From them the image cache bakes the variants the game draws
 * without any other file: the wasp, a drone in the colors of its template, and the white silhouettes of the foes and
 * of the rocks, shown for a moment when a bolt hits. The font is the proportional file {@code fonts/proportional.fnt}
 * (ADR-0195); the nebula and the two layers of stars are the background.
 * </p>
 *
 * <p>
 * The image cache belongs to the thread that loads the assets (ADR-0018): on the desktop the loop runs on its own
 * thread, so everything the cache checks is done here, at the load and at the release, never while the game runs.
 * </p>
 */
final class Assets
{
    /** Sheet definition of the moth. */
    static final ResourceKey MOTH = new ResourceKey("sheets/moth.json");
    /** Sheet definition of the foes. */
    static final ResourceKey FOES = new ResourceKey("sheets/foes.json");
    /** Sheet definition of the rocks. */
    static final ResourceKey ROCKS = new ResourceKey("sheets/rocks.json");
    /** Sheet definition of the effects. */
    static final ResourceKey EFFECTS = new ResourceKey("sheets/effects.json");
    /** Nebula, the farthest layer of the background. */
    static final ResourceKey NEBULA = new ResourceKey("images/nebula.png");
    /** Far stars. */
    static final ResourceKey STARS_FAR = new ResourceKey("images/stars-far.png");
    /** Near stars. */
    static final ResourceKey STARS_NEAR = new ResourceKey("images/stars-near.png");
    /** White, tinted for the bar of the display. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Font file, a proportional BMFont (ADR-0195). */
    static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Sound of a shot. */
    static final ResourceKey SHOT = new ResourceKey("sounds/shot.wav");
    /** Sound of a foe hit. */
    static final ResourceKey HIT = new ResourceKey("sounds/hit.wav");
    /** Sound of a foe bursting. */
    static final ResourceKey BURST = new ResourceKey("sounds/burst.wav");
    /** Sound of a shield lost. */
    static final ResourceKey HURT = new ResourceKey("sounds/hurt.wav");
    /** Sound of a spark taken. */
    static final ResourceKey SPARK = new ResourceKey("sounds/spark.wav");
    /** Jingle of a flight starting. */
    static final ResourceKey START = new ResourceKey("sounds/start.wav");
    /** Jingle of the nebula crossed. */
    static final ResourceKey CROSSED = new ResourceKey("sounds/clear.wav");
    /** Jingle of the flight lost. */
    static final ResourceKey LOST = new ResourceKey("sounds/over.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music, OGG Vorbis. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Animation of the moth: its wings beating. */
    static final String FLY = "fly";
    /** Animation of a drone or a wasp: its fins beating. */
    static final String DRONE = "drone";
    /** Animation of an explosion, played once. */
    static final String BURSTING = "burst";
    /** Animation of an orb. */
    static final String ORB = "orb";
    /** Animation of a spark. */
    static final String TWINKLE = "spark";

    /** Template of the foes sheet mapping the colors of the drone to those of the wasp. */
    private static final String WASP = "wasp";
    /** Color of the silhouette of a foe hit. */
    private static final int SILHOUETTE = 0xFFFFFF;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /** Image cache of the game, owned by the thread that loaded it. */
    private final ImageCache cache;
    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background layers, from the farthest: nebula, far stars, near stars. */
    private final Image[] layers;
    /** The foes in the colors of the wasp, baked by the image cache. */
    private final Image waspImage;
    /** White silhouette of the foes, baked by the image cache. */
    private final Image foeFlash;
    /** White silhouette of the rocks, baked by the image cache. */
    private final Image rockFlash;
    /** Flash of the screen. */
    private final ScreenFlash flash;
    /** White. */
    private final Image whiteImage;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** Moth. */
    private final SpriteSheet mothSheet;
    /** Foes. */
    private final SpriteSheet foeSheet;
    /** Rocks. */
    private final SpriteSheet rockSheet;
    /** Effects. */
    private final SpriteSheet effectSheet;

    /**
     * Loads the images.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        mothSheet = loader.load(sheets, MOTH);
        foeSheet = loader.load(sheets, FOES);
        rockSheet = loader.load(sheets, ROCKS);
        effectSheet = loader.load(sheets, EFFECTS);
        final ColorTransform silhouette = ColorTransform.NONE.withMask(SILHOUETTE, 1.0);
        waspImage = cache.bake(foeSheet.getImage(), ColorTransform.NONE.withMapping(foeSheet.getTemplate(WASP)));
        foeFlash = cache.bake(foeSheet.getImage(), silhouette);
        rockFlash = cache.bake(rockSheet.getImage(), silhouette);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        bitmapFont.setLayer(Layers.TEXT);
        layers = new Image[]
        {
            cache.load(NEBULA), cache.load(STARS_FAR), cache.load(STARS_NEAR)
        };
        whiteImage = cache.load(WHITE);
        flash = new ScreenFlash(textures);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        waspImage.release();
        foeFlash.release();
        rockFlash.release();
        sheets.release();
        for (final Image layer : layers)
        {
            layer.release();
        }
        whiteImage.release();
        flash.close();
    }

    /**
     * Returns the moth: four frames of 48 by 32 pixels, the animation {@link #FLY}.
     *
     * @return The sheet.
     */
    SpriteSheet getMoth()
    {
        return mothSheet;
    }

    /**
     * Returns the foes: four frames of the drone, the animation {@link #DRONE}.
     *
     * @return The sheet.
     */
    SpriteSheet getFoes()
    {
        return foeSheet;
    }

    /**
     * Returns the rocks: the rock, then the pebble, in cells of 64 by 64 pixels.
     *
     * @return The sheet.
     */
    SpriteSheet getRocks()
    {
        return rockSheet;
    }

    /**
     * Returns the effects: six frames of explosion, two of orb, four of spark, the bolt, a held shield and a lost
     * one; the animations {@link #BURSTING}, {@link #ORB} and {@link #TWINKLE}, the other cells being in {@link Cells}.
     *
     * @return The sheet.
     */
    SpriteSheet getEffects()
    {
        return effectSheet;
    }

    /**
     * Returns the wasp: the image of the foes in the colors of the template of their sheet.
     *
     * @return The image, laid out as the foes sheet.
     */
    Image getWasp()
    {
        return waspImage;
    }

    /**
     * Returns the white silhouette of the foes.
     *
     * @return The image, laid out as the foes sheet.
     */
    Image getFoeFlash()
    {
        return foeFlash;
    }

    /**
     * Returns the white silhouette of the rocks.
     *
     * @return The image, laid out as the rocks sheet.
     */
    Image getRockFlash()
    {
        return rockFlash;
    }

    /**
     * Returns a layer of the background.
     *
     * @param index {@code 0} the nebula, {@code 1} the far stars, {@code 2} the near stars.
     * @return The image.
     */
    Image getLayer(int index)
    {
        return layers[index];
    }

    /**
     * Returns the white image.
     *
     * @return The image.
     */
    Image getWhite()
    {
        return whiteImage;
    }

    /**
     * Returns the flash of the screen.
     *
     * @return The flash, closed with the assets.
     */
    ScreenFlash getFlash()
    {
        return flash;
    }

    /**
     * Returns the image cache, for the screens of the menus created with the assets.
     *
     * @return The image cache.
     */
    ImageCache getCache()
    {
        return cache;
    }

    /**
     * Returns the font.
     *
     * @return The font, on the text layer.
     */
    BitmapFont getFont()
    {
        return bitmapFont;
    }
}
