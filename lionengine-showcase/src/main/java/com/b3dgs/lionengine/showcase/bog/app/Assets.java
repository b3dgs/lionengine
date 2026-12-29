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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.bog.Maps;
import com.b3dgs.lionengine.ui.file.PagesDefinition;
import com.b3dgs.lionengine.ui.file.PagesLoader;

/**
 * The images, the sheets and the maps of the game, loaded once when the game is created and released with it
 * (real-time-strategy.md, "Files and formats" and "Lifecycle and threads").
 *
 * <p>
 * Everything was made for the showcase by {@code src/assets/generate-bog-assets.py} (provenance records beside the
 * files), the particle definitions included ({@link Effects}). Every image the game loads is packed into shared pages
 * first (ADR-0228, REQ-ATLAS-001), so that the sheets, the font, the tileset and the pictures acquired next share them;
 * the team colors baked from the packed images keep a texture of their own ({@link Sprites}). The maps and the layers
 * of the random maps are created here, on the thread that owns the cache ({@link Maps}).
 * </p>
 */
final class Assets
{

    /** Font file, a proportional BMFont (ADR-0195). */
    private static final ResourceKey FONT_KEY = new ResourceKey("fonts/proportional.fnt");
    /** Title image. */
    private static final ResourceKey TITLE = new ResourceKey("images/title.png");
    /** Backdrop of the menu. */
    private static final ResourceKey BACKDROP = new ResourceKey("images/backdrop.png");
    /** Texture of the HUD, drawn over the frame of the top bar and of the side panel. */
    private static final ResourceKey HUD = new ResourceKey("images/hud.png");
    /** The images loaded by the sheets, the font and the maps, packed before them. */
    private static final String[] PACKED =
    {
        "images/goblin_digger.png", "images/goblin_raider.png", "images/goblin_slinger.png", "images/bone_thrall.png",
        "images/skeleton_guard.png", "images/skeleton_archer.png", "images/goblin_buildings.png",
        "images/skeleton_buildings.png", "images/mine.png", "images/cursor.png", "images/marks.png",
        "images/speck.png", "images/shots.png",
        "levels/ground.png", "levels/water.png", "levels/mountains.png", "levels/forest.png",
        "levels/shroud.png", "levels/veil.png", "fonts/proportional.png"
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
     * Loads the font of the game.
     *
     * @param sheets The sheets to load it into.
     * @param resources The resources of the game.
     * @return The font.
     */
    static BitmapFont loadFont(SheetGroup sheets, Resources resources)
    {
        return new FontLoader(resources).load(sheets, FONT_KEY);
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
        keys.add(TITLE);
        keys.add(BACKDROP);
        keys.add(HUD);
        return keys;
    }

    /** Image cache of the game, owned by the thread that loaded it. */
    private final ImageCache cache;
    /** The pages every image of the game is packed in, holding one handle on each. */
    private final ImageAtlas atlas;
    /** The sheets. */
    private final SheetGroup sheets;
    /** The sheets of the units, the buildings, the mine, the cursor and the marks. */
    private final Sprites sprites;
    /** The font. */
    private final BitmapFont font;
    /** The title. */
    private final Image titleImage;
    /** The backdrop of the menu. */
    private final Image backdropImage;
    /** The texture of the HUD. */
    private final Image hudImage;
    /** The maps. */
    private final Maps maps;
    /** The two layers of the fog. */
    private final Veil veil;
    /** The particles of the world. */
    private final Effects effects;
    /** The resources, for the cache of the panel and the page files. */
    private final Resources resources;
    /** The texture store of the renderer, for the cache of the panel. */
    private final TextureStore textures;
    /** The cache of the images of the panel, from its first opening. */
    private ImageCache panelCache;
    /** The images of the panel packed, from its first opening. */
    private ImageAtlas panelAtlas;

    /**
     * Packs the images of the game, then loads everything: the loads share the packed images.
     *
     * @param resources The resources.
     * @param textures The texture store of the renderer.
     */
    Assets(Resources resources, TextureStore textures)
    {
        this.resources = resources;
        this.textures = textures;
        cache = new ImageCache(resources, textures);
        atlas = cache.pack(listPacked());
        sheets = new SheetGroup(cache);
        sprites = new Sprites(resources, sheets, cache);
        font = loadFont(sheets, resources);
        titleImage = cache.load(TITLE);
        backdropImage = cache.load(BACKDROP);
        hudImage = cache.load(HUD);
        maps = new Maps(resources, sheets);
        veil = Veil.create(resources, sheets);
        effects = Effects.create(resources, sprites.getSpeck());
    }

    /**
     * Releases everything.
     */
    void release()
    {
        if (panelAtlas != null)
        {
            panelAtlas.release();
            panelAtlas = null;
        }
        effects.release();
        maps.close();
        veil.close();
        sprites.release();
        sheets.release();
        titleImage.release();
        backdropImage.release();
        hudImage.release();
        atlas.release();
    }

    /**
     * Loads a page file of the game.
     *
     * @param key The key of the file.
     * @return The pages.
     */
    PagesDefinition loadPages(ResourceKey key)
    {
        return new PagesLoader(resources).load(key);
    }

    /**
     * Returns the sheets of the units, the buildings, the mine, the cursor and the marks.
     *
     * @return The sprites.
     */
    Sprites getSprites()
    {
        return sprites;
    }

    /**
     * Returns the particles of the world.
     *
     * @return The effects.
     */
    Effects getEffects()
    {
        return effects;
    }

    /**
     * Returns the maps.
     *
     * @return The maps.
     */
    Maps getMaps()
    {
        return maps;
    }

    /**
     * Returns the two layers of the fog, reused by every match.
     *
     * @return The fog.
     */
    Veil getVeil()
    {
        return veil;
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
     * Returns the texture of the HUD: the masonry of the top bar and of the side panel, transparent elsewhere.
     *
     * @return The image, of the size of the frame.
     */
    Image getHud()
    {
        return hudImage;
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
     * Returns the image cache, for the screens of the menus.
     *
     * @return The image cache.
     */
    ImageCache getCache()
    {
        return cache;
    }

    /**
     * Returns the cache of the images of the panel (ADR-0285): the frame, the looks of the buttons and the icons,
     * packed into pages of their own at the first call. The screens of the panel load their images when a match
     * opens and draw their icons in the frames, on the runtime thread, while the cache of the game belongs to the
     * thread that created the game, alive during the loop of a desktop platform (ADR-0018): this cache belongs to the
     * thread of its first call, and passes to the thread that releases the game once the loop has ended (ADR-0119).
     *
     * @return The cache.
     */
    ImageCache getPanelCache()
    {
        if (panelCache == null)
        {
            panelCache = new ImageCache(resources, textures);
            final List<ResourceKey> keys = new ArrayList<>(List.of(Looks.FRAME, Looks.COMMANDS, Looks.BADGES));
            keys.add(Looks.RESOURCES);
            keys.addAll(List.of(Looks.BUTTONS));
            panelAtlas = panelCache.pack(keys);
        }
        return panelCache;
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    BitmapFont getFont()
    {
        return font;
    }
}
