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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sheets of the units, the buildings, the mine, the cursor and the selection marks, and the team colors of the
 * units and the buildings baked once from the templates of their sheets (ADR-0272, "Look", REQ-SPRITE-005, ADR-0057):
 * crimson for side 1, azure for side 2. A baked image is laid out as its sheet and keeps a texture of its own.
 */
final class Sprites
{
    /** Names of the templates of the sides, side 1 first. */
    private static final String[] TEMPLATES =
    {
        "side1", "side2"
    };
    /** The sheet of the buildings of each faction, by the ordinal of the faction. */
    private static final String[] BUILDING_NAMES =
    {
        "sheets/goblin_buildings.json", "sheets/skeleton_buildings.json"
    };
    /** Start of the key of the sheet of a unit. */
    private static final String SHEETS = "sheets/";
    /** End of the key of a sheet. */
    private static final String JSON = ".json";
    /** The index of the icons among the other sheets. */
    private static final int ICONS = 3;
    /** The index of the white pixel among the other sheets. */
    private static final int SPECK_SHEET = 4;
    /** Index of the sheet of the shots among the others. */
    private static final int SHOTS_SHEET = 5;
    /** The image of the white pixel of the particles. */
    private static final ResourceKey SPECK = new ResourceKey("images/speck.png");
    /** The id of the sheet of the white pixel. */
    private static final ResourceKey SPECK_ID = new ResourceKey("images/speck");
    /** The grid of the sheet of the white pixel: one cell of one pixel. */
    private static final SheetGrid SPECK_GRID = new SheetGrid(1, 1, 1, 1, 0, 0);

    /**
     * Loads the sheets and bakes the team colors, on the thread that owns the cache.
     *
     * @param resources The resources of the game.
     * @param sheets The sheet group of the game.
     * @param cache The image cache of the game.
     * @return The sprites.
     */
    static Sprites load(Resources resources, SheetGroup sheets, ImageCache cache)
    {
        final SheetLoader loader = new SheetLoader(resources);
        final Kind[] kinds = Kind.values();
        final SpriteSheet[] units = new SpriteSheet[kinds.length];
        final Image[] unitImages = new Image[kinds.length * Side.COUNT];
        for (final Kind kind : kinds)
        {
            if (kind.isUnit())
            {
                units[kind.ordinal()] = loader.load(sheets, new ResourceKey(SHEETS + kind.getId() + JSON));
                bake(cache, units[kind.ordinal()], unitImages, kind.ordinal() * Side.COUNT);
            }
        }
        final Faction[] factions = Faction.values();
        final SpriteSheet[] buildings = new SpriteSheet[factions.length];
        final Image[] buildingImages = new Image[factions.length * Side.COUNT];
        for (final Faction faction : factions)
        {
            buildings[faction.ordinal()] = loader.load(sheets, new ResourceKey(BUILDING_NAMES[faction.ordinal()]));
            bake(cache, buildings[faction.ordinal()], buildingImages, faction.ordinal() * Side.COUNT);
        }
        final SpriteSheet[] others =
        {
            loader.load(sheets, new ResourceKey("sheets/mine.json")),
            loader.load(sheets, new ResourceKey("sheets/cursor.json")),
            loader.load(sheets, new ResourceKey("sheets/marks.json")),
            loader.load(sheets, new ResourceKey("sheets/icons.json")),
            sheets.add(SPECK_ID, SPECK, SPECK_GRID),
            loader.load(sheets, new ResourceKey("sheets/shots.json"))
        };
        return new Sprites(units, unitImages, buildings, buildingImages, others);
    }

    /**
     * Bakes the colors of each side of a sheet.
     *
     * @param cache The image cache.
     * @param sheet The sheet, with its templates.
     * @param images The images receiving the baked ones.
     * @param first The index of the image of side 1.
     */
    private static void bake(ImageCache cache, SpriteSheet sheet, Image[] images, int first)
    {
        for (int side = 0; side < Side.COUNT; side++)
        {
            images[first + side] = cache.bake(sheet.getImage(),
                                              ColorTransform.NONE.withMapping(sheet.getTemplate(TEMPLATES[side])));
        }
    }

    /** The sheet of each unit, by the ordinal of its kind. */
    private final SpriteSheet[] units;
    /** The baked images of each unit, by the ordinal of its kind, then its side. */
    private final Image[] unitImages;
    /** The sheet of the buildings of each faction. */
    private final SpriteSheet[] buildings;
    /** The baked images of the buildings of each faction, then the side. */
    private final Image[] buildingImages;
    /** The mine, the cursor and the marks. */
    private final SpriteSheet[] others;

    /**
     * Creates the sprites.
     *
     * @param units The sheet of each unit.
     * @param unitImages The baked images of each unit.
     * @param buildings The sheet of the buildings of each faction.
     * @param buildingImages The baked images of the buildings.
     * @param others The mine, the cursor and the marks.
     */
    private Sprites(SpriteSheet[] units,
                    Image[] unitImages,
                    SpriteSheet[] buildings,
                    Image[] buildingImages,
                    SpriteSheet[] others)
    {
        this.units = units;
        this.unitImages = unitImages;
        this.buildings = buildings;
        this.buildingImages = buildingImages;
        this.others = others;
    }

    /**
     * Returns the sheet of a unit.
     *
     * @param kind The kind of the unit.
     * @return The sheet.
     */
    SpriteSheet getUnit(Kind kind)
    {
        return units[kind.ordinal()];
    }

    /**
     * Returns the image of a unit in the colors of a side.
     *
     * @param kind The kind of the unit.
     * @param side The side, {@code 1} or {@code 2}.
     * @return The baked image, laid out as the sheet.
     */
    Image getUnitImage(Kind kind, int side)
    {
        return unitImages[kind.ordinal() * Side.COUNT + side - 1];
    }

    /**
     * Returns the sheet of the buildings of a faction.
     *
     * @param faction The faction.
     * @return The sheet: the town hall first.
     */
    SpriteSheet getBuildings(Faction faction)
    {
        return buildings[faction.ordinal()];
    }

    /**
     * Returns the image of the buildings of a faction in the colors of a side.
     *
     * @param faction The faction.
     * @param side The side, {@code 1} or {@code 2}.
     * @return The baked image, laid out as the sheet.
     */
    Image getBuildingImage(Faction faction, int side)
    {
        return buildingImages[faction.ordinal() * Side.COUNT + side - 1];
    }

    /**
     * Returns the sheet of the mine.
     *
     * @return The sheet.
     */
    SpriteSheet getMine()
    {
        return others[0];
    }

    /**
     * Returns the sheet of the cursor.
     *
     * @return The sheet.
     */
    SpriteSheet getCursor()
    {
        return others[1];
    }

    /**
     * Returns the sheet of the selection marks.
     *
     * @return The sheet: rows unit, 2 by 2 and 3 by 3 building; columns own, other side, mine.
     */
    SpriteSheet getMarks()
    {
        return others[2];
    }

    /**
     * Returns the sheet of the resource icons: gold, wood, food.
     *
     * @return The sheet.
     */
    SpriteSheet getIcons()
    {
        return others[ICONS];
    }

    /**
     * Returns the sheet of the white pixel the particles are drawn with.
     *
     * @return The sheet.
     */
    SpriteSheet getSpeck()
    {
        return others[SPECK_SHEET];
    }

    /**
     * Returns the sheet of the shots: an arrow pointing right, a sling stone and their shadow (ADR-0286).
     *
     * @return The sheet.
     */
    SpriteSheet getShots()
    {
        return others[SHOTS_SHEET];
    }

    /**
     * Releases the baked images; the sheets are released with their group.
     */
    void release()
    {
        for (final Image image : unitImages)
        {
            if (image != null)
            {
                image.release();
            }
        }
        for (final Image image : buildingImages)
        {
            image.release();
        }
    }
}
