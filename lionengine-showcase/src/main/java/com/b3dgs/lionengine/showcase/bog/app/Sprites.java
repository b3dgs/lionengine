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

import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Side;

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
    /** The name of the sheet of the buildings of each faction, by the ordinal of the faction. */
    private static final String[] BUILDING_NAMES =
    {
        "goblin_buildings", "skeleton_buildings"
    };
    /** Start of the key of a sheet. */
    private static final String SHEETS = "sheets/";
    /** End of the key of a sheet. */
    private static final String JSON = ".json";
    /** The image of the white pixel of the particles. */
    private static final ResourceKey SPECK = new ResourceKey("images/speck.png");
    /** The id of the sheet of the white pixel. */
    private static final ResourceKey SPECK_ID = new ResourceKey("images/speck");
    /** The grid of the sheet of the white pixel: one cell of one pixel. */
    private static final SheetGrid SPECK_GRID = new SheetGrid(1, 1, 1, 1, 0, 0);

    /**
     * Loads a sheet.
     *
     * @param loader The loader.
     * @param sheets The sheet group of the game.
     * @param name The name of its file.
     * @return The sheet.
     */
    private static SpriteSheet load(SheetLoader loader, SheetGroup sheets, String name)
    {
        return loader.load(sheets, new ResourceKey(SHEETS + name + JSON));
    }

    /**
     * Adds a cell of a sheet, read in an image laid out as the sheet, such as its image in the colors of a side.
     *
     * @param commands The command buffer.
     * @param sheet The sheet.
     * @param image The image.
     * @param cell The cell.
     * @return The command buffer, on the cell added.
     */
    static CommandBuffer draw(CommandBuffer commands, SpriteSheet sheet, Image image, int cell)
    {
        final Image laid = sheet.getImage();
        return commands.add(image.getTexture(),
                            sheet.getCellX(cell) - laid.getTextureX() + image.getTextureX(),
                            sheet.getCellY(cell) - laid.getTextureY() + image.getTextureY(),
                            sheet.getCellWidth(),
                            sheet.getCellHeight());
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
    private final SpriteSheet[] units = new SpriteSheet[Kind.values().length];
    /** The baked images of each unit, by the ordinal of its kind, then its side. */
    private final Image[] unitImages = new Image[units.length * Side.COUNT];
    /** The name of the sheet of the buildings of each faction. */
    private final SpriteSheet[] buildings = new SpriteSheet[BUILDING_NAMES.length];
    /** The baked images of the buildings of each faction, then the side. */
    private final Image[] buildingImages = new Image[buildings.length * Side.COUNT];
    /** The mine. */
    private final SpriteSheet mine;
    /** The cursor. */
    private final SpriteSheet cursor;
    /** The selection marks. */
    private final SpriteSheet marks;
    /** The white pixel of the particles. */
    private final SpriteSheet speckSheet;
    /** The shots. */
    private final SpriteSheet shots;

    /**
     * Loads the sheets and bakes the team colors, on the thread that owns the cache.
     *
     * @param resources The resources of the game.
     * @param sheets The sheet group of the game.
     * @param cache The image cache of the game.
     */
    Sprites(Resources resources, SheetGroup sheets, ImageCache cache)
    {
        final SheetLoader loader = new SheetLoader(resources);
        for (final Kind kind : Kind.values())
        {
            if (kind.isUnit())
            {
                units[kind.ordinal()] = load(loader, sheets, kind.getId());
                bake(cache, units[kind.ordinal()], unitImages, kind.ordinal() * Side.COUNT);
            }
        }
        for (final Faction faction : Faction.values())
        {
            buildings[faction.ordinal()] = load(loader, sheets, BUILDING_NAMES[faction.ordinal()]);
            bake(cache, buildings[faction.ordinal()], buildingImages, faction.ordinal() * Side.COUNT);
        }
        mine = load(loader, sheets, "mine");
        cursor = load(loader, sheets, "cursor");
        marks = load(loader, sheets, "marks");
        speckSheet = sheets.add(SPECK_ID, SPECK, SPECK_GRID);
        shots = load(loader, sheets, "shots");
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
        return mine;
    }

    /**
     * Returns the sheet of the cursor.
     *
     * @return The sheet.
     */
    SpriteSheet getCursor()
    {
        return cursor;
    }

    /**
     * Returns the sheet of the selection marks.
     *
     * @return The sheet: rows unit, 2 by 2 and 3 by 3 building; columns own, other side, mine.
     */
    SpriteSheet getMarks()
    {
        return marks;
    }

    /**
     * Returns the sheet of the white pixel the particles are drawn with.
     *
     * @return The sheet.
     */
    SpriteSheet getSpeck()
    {
        return speckSheet;
    }

    /**
     * Returns the sheet of the shots: an arrow pointing right, a sling stone and their shadow (ADR-0286).
     *
     * @return The sheet.
     */
    SpriteSheet getShots()
    {
        return shots;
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
