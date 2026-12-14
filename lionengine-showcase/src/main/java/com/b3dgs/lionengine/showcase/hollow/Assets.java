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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.tilemap.TileMap;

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
 *
 * <p>
 * Every image the game loads is packed into shared pages first (ADR-0228, REQ-ATLAS-001), so that the sheets, the
 * font, the tiles, the pictures and the panels acquired next share them, and a layer of mixed sprites is drawn from
 * one texture: the knight and the brute, baked from packed images, keep a texture of their own. The particles draw
 * the white pixel of the pages ({@link #getSpeck()}). The game draws a picture from its place in its page
 * ({@link Image#getTextureX()}, {@link Image#getTextureY()}).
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
    /** Sound of an arrow leaving a bow. */
    static final ResourceKey SHOOT = new ResourceKey("sounds/shoot.wav");
    /** Sound of a barrel broken. */
    static final ResourceKey BREAK = new ResourceKey("sounds/break.wav");
    /** Sound of the soldier burnt. */
    static final ResourceKey BURN = new ResourceKey("sounds/burn.wav");
    /** Sound of the rain. */
    static final ResourceKey RAIN = new ResourceKey("sounds/rain.wav");
    /** Sound of the thunder. */
    static final ResourceKey THUNDER = new ResourceKey("sounds/thunder.wav");
    /** Sound of the wind. */
    static final ResourceKey WIND = new ResourceKey("sounds/wind.wav");
    /** Sound of a fire. */
    static final ResourceKey FIRE = new ResourceKey("sounds/fire.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Layer of the texts and of the display. */
    static final int TEXT_LAYER = 10;
    /** Maximum page side in pixels to pack all eight views and equipment layers together. */
    private static final int ATLAS_SIZE = 2560;

    /** Sheet of the soldier. */
    private static final ResourceKey SOLDIER = new ResourceKey("sheets/soldier.json");
    /** Sheet of the skeleton and, with a template, of the knight. */
    private static final ResourceKey SKELETON = new ResourceKey("sheets/skeleton.json");
    /** Sheet of the goblin and, with a template, of the brute. */
    private static final ResourceKey GOBLIN = new ResourceKey("sheets/goblin.json");
    /** Sheet of the troll. */
    private static final ResourceKey TROLL = new ResourceKey("sheets/troll.json");
    /** Sheet of the trees. */
    private static final ResourceKey TREES = new ResourceKey("sheets/trees.json");
    /** Sheet of the barrel, standing and broken. */
    private static final ResourceKey PROPS = new ResourceKey("sheets/props.json");
    /** Sheet of the fire. */
    private static final ResourceKey FIRES = new ResourceKey("sheets/fire.json");
    /** Sheet of the shadows. */
    private static final ResourceKey SHADOWS = new ResourceKey("sheets/shadows.json");
    /** Sheet of the effects. */
    private static final ResourceKey EFFECTS = new ResourceKey("sheets/effects.json");
    /** Sheet of the items lying on the ground. */
    private static final ResourceKey LOOT = new ResourceKey("sheets/loot.json");
    /** Sheet of the icons of the display. */
    private static final ResourceKey ICONS = new ResourceKey("sheets/icons.json");
    /** Sheet of the cursor. */
    private static final ResourceKey CURSOR = new ResourceKey("sheets/cursor.json");
    /** Font file, a proportional BMFont (ADR-0195). */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Title image. */
    private static final ResourceKey TITLE = new ResourceKey("images/title.png");
    /** Backdrop of the menu. */
    private static final ResourceKey BACKDROP = new ResourceKey("images/backdrop.png");
    /** Frame of a gauge. */
    private static final ResourceKey GAUGE = new ResourceKey("images/gauge.png");
    /** White pixel. */
    private static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Id of the sheet of one white pixel, the particle of every emitter. */
    private static final ResourceKey SPECK_ID = new ResourceKey("images/speck");
    /**
     * The images loaded by the sheets, the font, the level and the panels, packed before them; the pictures and the
     * images of the things worn follow ({@link #listPacked()}).
     */
    private static final String[] PACKED =
    {
        "images/soldier.png", "images/skeleton.png", "images/goblin.png", "images/troll.png", "images/trees.png",
        "images/props.png", "images/fire.png", "images/shadows.png", "images/effects.png",
        "images/loot.png", "images/icons.png", "images/cursor.png", "images/tiles.png",
        "fonts/proportional.png",
        "inventory/backpack_panel.png", "inventory/bag_panel.png", "inventory/belt_panel.png", "inventory/cell.png",
        "inventory/arrow.png", "inventory/bolt.png", "inventory/bone.png", "inventory/gold.png",
        "inventory/health_potion.png", "inventory/stamina_draught.png", "inventory/rusty_sword.png",
        "inventory/iron_sword.png", "inventory/hatchet.png", "inventory/battle_axe.png", "inventory/great_axe.png",
        "inventory/short_bow.png", "inventory/crossbow.png", "inventory/wooden_shield.png",
        "inventory/iron_shield.png", "inventory/leather_armor.png", "inventory/chain_mail.png",
        "inventory/iron_helm.png"
    };
    /** Color template of the knight, in the skeleton sheet. */
    private static final String KNIGHT = "knight";
    /** Color template of the brute, in the goblin sheet. */
    private static final String BRUTE = "brute";
    /** Start of the name of the image of a thing worn, before its id. */
    private static final String WORN_PATH = "images/worn_";
    /** End of the name of an image. */
    private static final String PNG = ".png";
    /** The bare fist, the weapon layer of a soldier without weapon. */
    private static final String FIST = "fist";
    /** The ids of the items with an image worn by the soldier, then the bare fist. */
    private static final String[] WEARABLE =
    {
        Bag.RUSTY_SWORD, "iron_sword", "hatchet", "battle_axe", "great_axe", "short_bow", "crossbow", "wooden_shield",
        "iron_shield", "leather_armor", "chain_mail", "iron_helm", FIST
    };

    /**
     * Creates the resources of the game: the files packaged beside this class.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /**
     * Lists the images of the game, in the order they are packed: every image it loads.
     *
     * @return The keys of the images.
     */
    static List<ResourceKey> listPacked()
    {
        final List<ResourceKey> keys = new ArrayList<>();
        for (final String path : PACKED)
        {
            keys.add(new ResourceKey(path));
        }
        for (final String id : WEARABLE)
        {
            keys.add(worn(id));
        }
        keys.addAll(List.of(TITLE, BACKDROP, GAUGE, WHITE));
        return keys;
    }

    /**
     * Returns the key of the image of a thing worn.
     *
     * @param id The id of the item, or the bare fist.
     * @return The key of its image.
     */
    private static ResourceKey worn(String id)
    {
        return new ResourceKey(WORN_PATH + id + PNG);
    }

    /** The sheets. */
    private final SheetGroup sheets;
    /** The skeleton sheet. */
    private final SpriteSheet skeletonSheet;
    /** The goblin sheet. */
    private final SpriteSheet goblinSheet;
    /** The troll sheet. */
    private final SpriteSheet trollSheet;
    /** The sheets of the scenery: the trees, the barrel, the fire and the shadows. */
    private final List<SpriteSheet> scenery;
    /** The image of each thing the soldier wears, by item id, laid out as the sheet of its body. */
    private final Map<String, Image> worn = new HashMap<>();
    /** The layers the random hollows are drawn in. */
    private final List<TileMap> wilds;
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
    /** The cursor sheet. */
    private final SpriteSheet cursorSheet;
    /** The font. */
    private final BitmapFont bitmapFont;
    /** The level. */
    private final Level hollow;
    /** The catalog of the items and the panels of the inventory screen. */
    private final Wares wares;
    /** The flash of the screen. */
    private final ScreenFlash flash;
    /** Image cache of the game, owned by the thread that loaded it. */
    private final ImageCache cache;
    /** The pages every image of the game is packed in, holding one handle on each. */
    private final ImageAtlas atlas;
    /** The sheet of one white pixel the particles are drawn with. */
    private final SpriteSheet speck;

    /**
     * Packs the images of the game, then loads everything: the loads share the packed images.
     *
     * @param resources The resources.
     * @param textures The texture store of the renderer.
     */
    Assets(Resources resources, TextureStore textures)
    {
        cache = new ImageCache(resources, textures);
        atlas = cache.pack(listPacked(), ATLAS_SIZE);
        sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        soldierSheet = loader.load(sheets, SOLDIER);
        skeletonSheet = loader.load(sheets, SKELETON);
        goblinSheet = loader.load(sheets, GOBLIN);
        trollSheet = loader.load(sheets, TROLL);
        scenery = List.of(loader.load(sheets, TREES),
                          loader.load(sheets, PROPS),
                          loader.load(sheets, FIRES),
                          loader.load(sheets, SHADOWS));
        for (final String id : WEARABLE)
        {
            worn.put(id, cache.load(worn(id)));
        }
        effectSheet = loader.load(sheets, EFFECTS);
        lootSheet = loader.load(sheets, LOOT);
        iconSheet = loader.load(sheets, ICONS);
        cursorSheet = loader.load(sheets, CURSOR);
        variants = new Image[]
        {
            cache.bake(skeletonSheet.getImage(), ColorTransform.NONE.withMapping(skeletonSheet.getTemplate(KNIGHT))),
            cache.bake(goblinSheet.getImage(), ColorTransform.NONE.withMapping(goblinSheet.getTemplate(BRUTE)))
        };
        speck = sheets.add(SPECK_ID, WHITE, Particles.SPECK);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        bitmapFont.setLayer(TEXT_LAYER);
        images = new Image[]
        {
            cache.load(TITLE), cache.load(BACKDROP), cache.load(GAUGE), cache.load(WHITE)
        };
        hollow = Level.load(resources, sheets);
        wilds = Wilds.layers(sheets, hollow.getThings().getTileset());
        wares = Wares.load(resources, cache, bitmapFont);
        flash = new ScreenFlash(textures);
    }

    /**
     * Releases everything.
     */
    void release()
    {
        wares.release();
        for (final TileMap map : wilds)
        {
            map.close();
        }
        hollow.close();
        for (final Image image : worn.values())
        {
            image.release();
        }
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
        atlas.release();
    }

    /**
     * Returns the sheet of one white pixel the particles are drawn with, packed with the other images.
     *
     * @return The speck.
     */
    SpriteSheet getSpeck()
    {
        return speck;
    }

    /**
     * Returns the pages every image of the game is packed in.
     *
     * @return The atlas.
     */
    ImageAtlas getAtlas()
    {
        return atlas;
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
        final SpriteSheet sheet;
        if (kind == Kind.TROLL)
        {
            sheet = trollSheet;
        }
        else
        {
            sheet = kind.isBony() ? skeletonSheet : goblinSheet;
        }
        return sheet;
    }

    /**
     * Returns the image of a thing the soldier wears.
     *
     * @param id The id of the item.
     * @return The image, laid out as the sheet of the soldier; {@code null} for an item that is not worn.
     */
    Image getWorn(String id)
    {
        return worn.get(id);
    }

    /**
     * Returns the image of the bare fist.
     *
     * @return The weapon layer of a soldier without weapon, laid out as the sheet of the soldier.
     */
    Image getFist()
    {
        return worn.get(FIST);
    }

    /**
     * Returns the sheet of the trees.
     *
     * @return The sheet: two trees in leaf, then two dead trees.
     */
    SpriteSheet getTrees()
    {
        return scenery.get(0);
    }

    /**
     * Returns the sheet of the barrel.
     *
     * @return The sheet: the barrel standing, then broken.
     */
    SpriteSheet getProps()
    {
        return scenery.get(1);
    }

    /**
     * Returns the sheet of the fire.
     *
     * @return The sheet.
     */
    SpriteSheet getFire()
    {
        return scenery.get(2);
    }

    /**
     * Returns the sheet of the shadows.
     *
     * @return The sheet: a wide, a middle and a small shadow.
     */
    SpriteSheet getShadows()
    {
        return scenery.get(scenery.size() - 1);
    }

    /**
     * Makes the level of a hunt in a random hollow, drawn over the one made for the previous hunt.
     *
     * @param seed The seed: the same seed gives the same level.
     * @return The level, which the assets own; the level drawn for the game if no random one could be made.
     */
    Level createWilds(long seed)
    {
        final Level level = Wilds.create(wilds, seed);
        return level == null ? hollow : level;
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
            case TROLL -> trollSheet.getImage();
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
     * Returns the sheet of the cursor: the arrow, then the sight.
     *
     * @return The sheet.
     */
    SpriteSheet getCursor()
    {
        return cursorSheet;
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
     * @return The font.
     */
    BitmapFont getFont()
    {
        return bitmapFont;
    }
}
