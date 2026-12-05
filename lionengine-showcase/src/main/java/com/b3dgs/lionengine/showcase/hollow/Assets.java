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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ColorTransform;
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
 * The images, the level, the catalog of the items and the panels of the game, loaded once when the game is created and
 * released with it.
 *
 * <p>
 * Everything was made for the showcase by {@code src/assets/generate-hollow-assets.py} (provenance records beside the
 * files). The knight and the brute are the skeleton and the goblin sheets baked with the color template of their
 * name, so that four kinds of monsters come out of two drawings. The panels of the inventory screen are created with
 * the images ({@link Wares}), on the thread that owns the cache; the inventory screen binds the bag of each hunt to
 * them.
 * </p>
 */
final class Assets
{
    /** Sound of a swing. */
    static final ResourceKey SWING = new ResourceKey("sounds/swing.wav");
    /** Sound of a blow on a monster. */
    static final ResourceKey HIT = new ResourceKey("sounds/hit.wav");
    /** Sound of a blow on the soldier. */
    static final ResourceKey HURT = new ResourceKey("sounds/hurt.wav");
    /** Sound of a monster slain. */
    static final ResourceKey SLAIN = new ResourceKey("sounds/slain.wav");
    /** Sound of an item falling on the ground. */
    static final ResourceKey DROP = new ResourceKey("sounds/drop.wav");
    /** Sound of an item picked up. */
    static final ResourceKey PICKUP = new ResourceKey("sounds/pickup.wav");
    /** Sound of gold picked up. */
    static final ResourceKey GOLD = new ResourceKey("sounds/gold.wav");
    /** Sound of a thing worn or taken off. */
    static final ResourceKey EQUIP = new ResourceKey("sounds/equip.wav");
    /** Sound of a flask drunk. */
    static final ResourceKey DRINK = new ResourceKey("sounds/drink.wav");
    /** Sound of the backpack opened. */
    static final ResourceKey OPEN = new ResourceKey("sounds/open.wav");
    /** Sound of the backpack closed. */
    static final ResourceKey CLOSE = new ResourceKey("sounds/close.wav");
    /** Sound of the soldier out of breath. */
    static final ResourceKey TIRED = new ResourceKey("sounds/tired.wav");
    /** Sound of an action refused. */
    static final ResourceKey REFUSE = new ResourceKey("sounds/refuse.wav");
    /** Sound of a monster seeing the soldier. */
    static final ResourceKey GROWL = new ResourceKey("sounds/growl.wav");
    /** Sound of a hunt starting. */
    static final ResourceKey START = new ResourceKey("sounds/start.wav");
    /** Sound of the hollow cleansed. */
    static final ResourceKey VICTORY = new ResourceKey("sounds/victory.wav");
    /** Sound of the soldier fallen. */
    static final ResourceKey DEFEAT = new ResourceKey("sounds/defeat.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Layer of the texts and of the display. */
    static final int TEXT_LAYER = 10;

    /** Sheet of the soldier. */
    private static final ResourceKey SOLDIER = new ResourceKey("sheets/soldier.json");
    /** Sheet of the skeleton and, with a template, of the knight. */
    private static final ResourceKey SKELETON = new ResourceKey("sheets/skeleton.json");
    /** Sheet of the goblin and, with a template, of the brute. */
    private static final ResourceKey GOBLIN = new ResourceKey("sheets/goblin.json");
    /** Sheet of the effects. */
    private static final ResourceKey EFFECTS = new ResourceKey("sheets/effects.json");
    /** Sheet of the items lying on the ground. */
    private static final ResourceKey LOOT = new ResourceKey("sheets/loot.json");
    /** Sheet of the icons of the display. */
    private static final ResourceKey ICONS = new ResourceKey("sheets/icons.json");
    /** Sheet of the font. */
    private static final ResourceKey FONT = new ResourceKey("sheets/font.json");
    /** Title image. */
    private static final ResourceKey TITLE = new ResourceKey("images/title.png");
    /** Backdrop of the menu. */
    private static final ResourceKey BACKDROP = new ResourceKey("images/backdrop.png");
    /** Frame of a gauge. */
    private static final ResourceKey GAUGE = new ResourceKey("images/gauge.png");
    /** White pixel. */
    private static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Color template of the knight, in the skeleton sheet. */
    private static final String KNIGHT = "knight";
    /** Color template of the brute, in the goblin sheet. */
    private static final String BRUTE = "brute";
    /** Characters of the font, in sheet order. */
    private static final String FONT_CHARACTERS = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_";
    /** Advance of a font character, in pixels. */
    private static final int FONT_ADVANCE = 7;

    /**
     * Creates the resources of the game: the files packaged beside this class.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /** The sheets. */
    private final SheetGroup sheets;
    /** The skeleton sheet. */
    private final SpriteSheet skeletonSheet;
    /** The goblin sheet. */
    private final SpriteSheet goblinSheet;
    /** The baked images: the knight and the brute. */
    private final Image[] variants;
    /** The images that are not sheets: the title, the backdrop, the gauge and the white pixel. */
    private final Image[] images;
    /** The soldier sheet. */
    private final SpriteSheet soldierSheet;
    /** The effect sheet. */
    private final SpriteSheet effectSheet;
    /** The loot sheet. */
    private final SpriteSheet lootSheet;
    /** The icon sheet. */
    private final SpriteSheet iconSheet;
    /** The font. */
    private final BitmapFont bitmapFont;
    /** The level. */
    private final Level hollow;
    /** The catalog of the items and the panels of the inventory screen. */
    private final Wares wares;
    /** The flash of the screen. */
    private final ScreenFlash flash;

    /**
     * Loads everything.
     *
     * @param resources The resources.
     * @param textures The texture store of the renderer.
     */
    Assets(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        soldierSheet = loader.load(sheets, SOLDIER);
        skeletonSheet = loader.load(sheets, SKELETON);
        goblinSheet = loader.load(sheets, GOBLIN);
        effectSheet = loader.load(sheets, EFFECTS);
        lootSheet = loader.load(sheets, LOOT);
        iconSheet = loader.load(sheets, ICONS);
        variants = new Image[]
        {
            cache.bake(skeletonSheet.getImage(), ColorTransform.NONE.withMapping(skeletonSheet.getTemplate(KNIGHT))),
            cache.bake(goblinSheet.getImage(), ColorTransform.NONE.withMapping(goblinSheet.getTemplate(BRUTE)))
        };
        bitmapFont = new BitmapFont(loader.load(sheets, FONT), FONT_CHARACTERS, FONT_ADVANCE);
        bitmapFont.setLayer(TEXT_LAYER);
        images = new Image[]
        {
            cache.load(TITLE), cache.load(BACKDROP), cache.load(GAUGE), cache.load(WHITE)
        };
        hollow = Level.load(resources, sheets);
        wares = Wares.load(resources, cache, bitmapFont);
        flash = new ScreenFlash(textures);
    }

    /**
     * Releases everything.
     */
    void release()
    {
        wares.release();
        hollow.close();
        for (final Image variant : variants)
        {
            variant.release();
        }
        sheets.release();
        for (final Image image : images)
        {
            image.release();
        }
        flash.close();
    }

    /**
     * Returns the soldier sheet.
     *
     * @return The sheet.
     */
    SpriteSheet getSoldier()
    {
        return soldierSheet;
    }

    /**
     * Returns the sheet of a kind of monster: its cells and its animations.
     *
     * @param kind The kind.
     * @return The sheet.
     */
    SpriteSheet getMonsterSheet(Kind kind)
    {
        return kind.isBony() ? skeletonSheet : goblinSheet;
    }

    /**
     * Returns the image of a kind of monster: the image of its sheet, or the one baked with its colors.
     *
     * @param kind The kind.
     * @return The image.
     */
    Image getMonsterImage(Kind kind)
    {
        return switch (kind)
        {
            case SKELETON -> skeletonSheet.getImage();
            case KNIGHT -> variants[0];
            case GOBLIN -> goblinSheet.getImage();
            case BRUTE -> variants[1];
        };
    }

    /**
     * Returns the effect sheet.
     *
     * @return The sheet.
     */
    SpriteSheet getEffects()
    {
        return effectSheet;
    }

    /**
     * Returns the sheet of the items lying on the ground, one cell for each item of the catalog, in its order.
     *
     * @return The sheet.
     */
    SpriteSheet getLoot()
    {
        return lootSheet;
    }

    /**
     * Returns the sheet of the icons of the display.
     *
     * @return The sheet.
     */
    SpriteSheet getIcons()
    {
        return iconSheet;
    }

    /**
     * Returns the title image.
     *
     * @return The image.
     */
    Image getTitle()
    {
        return images[0];
    }

    /**
     * Returns the backdrop of the menu.
     *
     * @return The image, of the size of the frame.
     */
    Image getBackdrop()
    {
        return images[1];
    }

    /**
     * Returns the frame of a gauge.
     *
     * @return The image.
     */
    Image getGauge()
    {
        return images[2];
    }

    /**
     * Returns the white pixel, tinted and stretched into bars.
     *
     * @return The image.
     */
    Image getWhite()
    {
        return images[images.length - 1];
    }

    /**
     * Returns the level.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return hollow;
    }

    /**
     * Returns the catalog of the items and the panels of the inventory screen.
     *
     * @return The wares.
     */
    Wares getWares()
    {
        return wares;
    }

    /**
     * Returns the flash of the screen.
     *
     * @return The flash.
     */
    ScreenFlash getFlash()
    {
        return flash;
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
