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
package com.b3dgs.lionengine.showcase.hollow.app;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ColorTransform;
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
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Wilds;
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
    /** The sheet of each kind of monster: its cells and its animations. */
    private final Map<Kind, SpriteSheet> monsterSheets = new EnumMap<>(Kind.class);
    /** The image of each kind of monster: the one of its sheet, or the one baked with its colors. */
    private final Map<Kind, Image> monsterImages = new EnumMap<>(Kind.class);
    /** The tree sheet. */
    private final SpriteSheet treeSheet;
    /** The barrel sheet. */
    private final SpriteSheet propSheet;
    /** The fire sheet. */
    private final SpriteSheet fireSheet;
    /** The shadow sheet. */
    private final SpriteSheet shadowSheet;
    /** The image of each thing the soldier wears, by item id, laid out as the sheet of its body. */
    private final Map<String, Image> worn = new HashMap<>();
    /** The layers the random hollows are drawn in. */
    private final List<TileMap> wilds;
    /** The title image. */
    private final Image titleImage;
    /** The backdrop of the menu. */
    private final Image backdropImage;
    /** The frame of a gauge. */
    private final Image gaugeImage;
    /** The white pixel. */
    private final Image whiteImage;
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
    /** The fonts. */
    private final Lettering lettering;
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
        loadMonsters(loader);
        treeSheet = loader.load(sheets, TREES);
        propSheet = loader.load(sheets, PROPS);
        fireSheet = loader.load(sheets, FIRES);
        shadowSheet = loader.load(sheets, SHADOWS);
        for (final String id : WEARABLE)
        {
            worn.put(id, cache.load(worn(id)));
        }
        effectSheet = loader.load(sheets, EFFECTS);
        lootSheet = loader.load(sheets, LOOT);
        iconSheet = loader.load(sheets, ICONS);
        cursorSheet = loader.load(sheets, CURSOR);
        speck = sheets.add(SPECK_ID, WHITE, Particles.SPECK);
        lettering = Lettering.load(resources, sheets);
        titleImage = cache.load(TITLE);
        backdropImage = cache.load(BACKDROP);
        gaugeImage = cache.load(GAUGE);
        whiteImage = cache.load(WHITE);
        hollow = Level.load(resources, sheets);
        wilds = Wilds.layers(sheets, hollow.getThings().getTileset());
        wares = Wares.load(resources, cache, textures, lettering.text());
        flash = new ScreenFlash(textures);
    }

    /**
     * Loads the sheets of the monsters and bakes the images of the knight and the brute, drawn with the sheets of the
     * skeleton and the goblin.
     *
     * @param loader The loader of the sheets.
     */
    private void loadMonsters(SheetLoader loader)
    {
        final SpriteSheet skeleton = loader.load(sheets, SKELETON);
        final SpriteSheet goblin = loader.load(sheets, GOBLIN);
        final SpriteSheet troll = loader.load(sheets, TROLL);
        addMonster(Kind.SKELETON, skeleton, skeleton.getImage());
        addMonster(Kind.KNIGHT, skeleton, bake(skeleton, KNIGHT));
        addMonster(Kind.GOBLIN, goblin, goblin.getImage());
        addMonster(Kind.BRUTE, goblin, bake(goblin, BRUTE));
        addMonster(Kind.TROLL, troll, troll.getImage());
    }

    /**
     * Keeps the sheet and the image of a kind of monster.
     *
     * @param kind The kind.
     * @param sheet Its sheet.
     * @param image Its image, laid out as its sheet.
     */
    private void addMonster(Kind kind, SpriteSheet sheet, Image image)
    {
        monsterSheets.put(kind, sheet);
        monsterImages.put(kind, image);
    }

    /**
     * Bakes the image of a sheet with one of its color templates.
     *
     * @param sheet The sheet.
     * @param template The name of the template.
     * @return The image, which the caller releases.
     */
    private Image bake(SpriteSheet sheet, String template)
    {
        return cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(sheet.getTemplate(template)));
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
        monsterImages.get(Kind.KNIGHT).release();
        monsterImages.get(Kind.BRUTE).release();
        sheets.release();
        titleImage.release();
        backdropImage.release();
        gaugeImage.release();
        whiteImage.release();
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
        return monsterSheets.get(kind);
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
        return treeSheet;
    }

    /**
     * Returns the sheet of the barrel.
     *
     * @return The sheet: the barrel standing, then broken.
     */
    SpriteSheet getProps()
    {
        return propSheet;
    }

    /**
     * Returns the sheet of the fire.
     *
     * @return The sheet.
     */
    SpriteSheet getFire()
    {
        return fireSheet;
    }

    /**
     * Returns the sheet of the shadows.
     *
     * @return The sheet: a wide, a middle and a small shadow.
     */
    SpriteSheet getShadows()
    {
        return shadowSheet;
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
        return monsterImages.get(kind);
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
        return titleImage;
    }

    /**
     * Returns the backdrop of the menu.
     *
     * @return The image, of the size of the frame.
     */
    Image getBackdrop()
    {
        return backdropImage;
    }

    /**
     * Returns the frame of a gauge.
     *
     * @return The image.
     */
    Image getGauge()
    {
        return gaugeImage;
    }

    /**
     * Returns the white pixel, tinted and stretched into bars.
     *
     * @return The image.
     */
    Image getWhite()
    {
        return whiteImage;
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
        return lettering.text();
    }

    /**
     * Returns the font of the large messages of a hunt, drawn from its TrueType file when the game starts.
     *
     * @return The font, with the characters of the texts of the game.
     */
    BitmapFont getMessageFont()
    {
        return lettering.message();
    }
}
