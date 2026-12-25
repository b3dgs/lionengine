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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonDefinition;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonPicture;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonSlot;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The files of the soldiers: their skeleton, their sheets, and the images of these sheets in the colors of each army
 * and in the white of a blow taken. Loaded once, on the thread that creates the game; released with it.
 */
final class Art
{
    /** Sheet of the blood in the air: three drops, two clots. */
    static final ResourceKey BLOOD = key("blood");
    /** Sheet of a splash of blood on the ground. */
    static final ResourceKey SPLASHES = key("splashes");
    /** Sheet of what a drop leaves on the ground. */
    static final ResourceKey SPOTS = key("spots");
    /** Sheet of the pools and of the stains. */
    static final ResourceKey POOLS = key("pools");
    /** Sheet of the glints of steel. */
    static final ResourceKey GLINTS = key("glints");
    /** Sheet of the flash of two weapons that meet. */
    static final ResourceKey BURSTS = key("bursts");
    /** Sheet of the pieces of a shield of the left army. */
    static final ResourceKey CHIPS_LEFT = key("splinters-crimson");
    /** Sheet of the pieces of a shield of the right army. */
    static final ResourceKey CHIPS_RIGHT = key("splinters-azure");
    /** Sheet of a puff of dust. */
    static final ResourceKey PUFFS = key("puffs");
    /** Sheet of the shadow of a soldier. */
    static final ResourceKey SHADOW = key("shadow");
    /** Sheet of the shields, whole and broken. */
    static final ResourceKey SHIELDS = key("shields");
    /** Sheet of the ends of the cut limbs. */
    static final ResourceKey WOUNDS = key("wounds");
    /** Weapons. */
    static final ResourceKey WEAPONS = key("weapons");

    /** Skeleton of the soldiers. */
    private static final ResourceKey SOLDIER = key("soldier");
    /** Name of the color template of the right army. */
    private static final String AZURE = "azure";
    /** Color of a soldier hit. */
    private static final int WHITE = 0xFFFFFF;
    /** Lights of a special blow, by army. */
    private static final int[] LIGHTS =
    {
        0xFF5A1E, 0x46D2FF
    };
    /** How much of its colors a soldier hit loses. */
    private static final double WHITENESS = 0.75;
    /** Sheets that no slot of the skeleton shows. */
    private static final ResourceKey[] LOOSE =
    {
        BLOOD, SPLASHES, SPOTS, POOLS, GLINTS, BURSTS, CHIPS_LEFT, CHIPS_RIGHT, PUFFS, SHADOW
    };

    /**
     * Returns the key of a definition file of the figures.
     *
     * @param name The name of the file, without its extension.
     * @return The key.
     */
    static ResourceKey key(String name)
    {
        return new ResourceKey("figures/" + name + ".json");
    }

    /**
     * Loads the files.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     * @return The files loaded.
     */
    static Art create(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        final SkeletonDefinition definition = new SkeletonLoader(resources).load(SOLDIER);
        final Art art = new Art(definition, sheets);
        for (final ResourceKey sheet : definition.getSheets())
        {
            art.loaded.put(sheet, loader.load(sheets, sheet));
        }
        for (final ResourceKey sheet : LOOSE)
        {
            art.loaded.put(sheet, loader.load(sheets, sheet));
        }
        for (final ResourceKey sheet : definition.getSheets())
        {
            art.dye(cache, sheet);
            final ColorTransform white = ColorTransform.NONE.withMask(WHITE, WHITENESS);
            art.whiteImages.put(sheet, cache.bake(sheets.get(sheet).getImage(), white));
        }
        for (final int light : LIGHTS)
        {
            final ColorTransform glow = ColorTransform.NONE.withMask(light, WHITENESS);
            art.glowImages.add(cache.bake(sheets.get(WEAPONS).getImage(), glow));
        }
        return art;
    }

    /** Skeleton of the soldiers. */
    private final SkeletonDefinition definition;
    /** Sheets. */
    private final SheetGroup sheets;
    /** The sheets by key, read while the loop runs: the group belongs to the thread that loads it. */
    private final Map<ResourceKey, SpriteSheet> loaded = new HashMap<>();
    /** Images in the colors of the right army, for the sheets that wear those of the left one. */
    private final Map<ResourceKey, Image> azureImages = new HashMap<>();
    /** Images of a soldier hit. */
    private final Map<ResourceKey, Image> whiteImages = new HashMap<>();
    /** Weapons in the light of a special blow, by army. */
    private final List<Image> glowImages = new ArrayList<>();
    /** Slots of the skeleton by name. */
    private final Map<String, SkeletonSlot> slots = new HashMap<>();

    /**
     * Creates the files.
     *
     * @param definition The skeleton of the soldiers.
     * @param sheets The sheets, owned by this object.
     */
    private Art(SkeletonDefinition definition, SheetGroup sheets)
    {
        this.definition = definition;
        this.sheets = sheets;
        for (final SkeletonSlot slot : definition.getSlots())
        {
            slots.put(slot.name(), slot);
        }
    }

    /**
     * Bakes a sheet in the colors of the right army, if it wears those of an army.
     *
     * @param cache The cache.
     * @param key The sheet.
     */
    private void dye(ImageCache cache, ResourceKey key)
    {
        final SpriteSheet sheet = sheets.get(key);
        if (sheet.hasTemplate(AZURE))
        {
            final ColorTransform tint = ColorTransform.NONE.withMapping(sheet.getTemplate(AZURE));
            azureImages.put(key, cache.bake(sheet.getImage(), tint));
        }
    }

    /**
     * Creates a soldier without army nor gear.
     *
     * @return The skeleton.
     */
    Skeleton createSkeleton()
    {
        return new Skeleton(definition, sheets);
    }

    /**
     * Returns the length of an animation of the soldiers.
     *
     * @param name The name of the animation.
     * @return The length, in seconds.
     */
    double getDuration(String name)
    {
        return definition.getAnimation(name).getDuration();
    }

    /**
     * Returns a sheet.
     *
     * @param key The key.
     * @return The sheet.
     */
    SpriteSheet getSheet(ResourceKey key)
    {
        return loaded.get(key);
    }

    /**
     * Returns the image of a sheet in the colors of an army.
     *
     * @param key The sheet.
     * @param side The army.
     * @return The image, owned by this object.
     */
    Image getImage(ResourceKey key, Side side)
    {
        final Image dyed = side == Side.RIGHT ? azureImages.get(key) : null;
        return dyed == null ? loaded.get(key).getImage() : dyed;
    }

    /**
     * Returns the image of a sheet all in white.
     *
     * @param key The sheet, one of the skeleton.
     * @return The image, owned by this object.
     */
    Image getWhite(ResourceKey key)
    {
        return whiteImages.get(key);
    }

    /**
     * Returns the weapons in the light of an army, for a special blow.
     *
     * @param side The army.
     * @return The image of the sheet of the weapons.
     */
    Image getGlow(Side side)
    {
        return glowImages.get(side.ordinal());
    }

    /**
     * Returns what a slot shows.
     *
     * @param slot The slot.
     * @param attachment The name of what it shows.
     * @return The picture.
     */
    SkeletonPicture getPicture(String slot, String attachment)
    {
        return slots.get(slot).attachments().get(attachment);
    }

    /**
     * Returns the bone a slot follows.
     *
     * @param slot The slot.
     * @return The name of the bone.
     */
    String getBone(String slot)
    {
        return slots.get(slot).bone();
    }

    /**
     * Gives a soldier the colors of its army.
     *
     * @param skeleton The soldier.
     * @param side The army.
     */
    void color(Skeleton skeleton, Side side)
    {
        for (int i = 0; i < definition.getSheets().size(); i++)
        {
            final ResourceKey sheet = definition.getSheets().get(i);
            skeleton.setVariant(sheet, getImage(sheet, side));
        }
    }

    /**
     * Turns a soldier white.
     *
     * @param skeleton The soldier.
     */
    void whiten(Skeleton skeleton)
    {
        for (int i = 0; i < definition.getSheets().size(); i++)
        {
            final ResourceKey sheet = definition.getSheets().get(i);
            skeleton.setVariant(sheet, whiteImages.get(sheet));
        }
    }

    /**
     * Releases the images.
     */
    void release()
    {
        for (final Image image : azureImages.values())
        {
            image.release();
        }
        for (final Image image : whiteImages.values())
        {
            image.release();
        }
        for (final Image image : glowImages)
        {
            image.release();
        }
        sheets.release();
    }
}
