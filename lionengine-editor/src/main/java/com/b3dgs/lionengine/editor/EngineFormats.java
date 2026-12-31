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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.graphics.AtlasLoader;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ui.PanelLayout;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.TileBlocksLoader;
import com.b3dgs.lionengine.scenery.BackgroundLoader;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.scenery.WaterLoader;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;
import com.b3dgs.lionengine.tilemap.TilesetLoader;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The kinds and the names of the formats of the engine, given to the registry by the {@link EngineExtension}
 * (desktop-editor.md, "Kinds of files", ADR-0630).
 */
final class EngineFormats
{
    /**
     * Describes the formats of the engine.
     *
     * @param formats What the editor shows the formats as.
     */
    static void describe(FormatData formats)
    {
        formats.describe(LevelReader.FORMAT, FormatKind.LEVEL, "Level");
        formats.describe(TilesetLoader.FORMAT, FormatKind.TILES, "Tileset");
        formats.describe(AutoTileRulesLoader.FORMAT, FormatKind.TILES, "Auto-tiling rules");
        formats.describe(TileBlocksLoader.FORMAT, FormatKind.TILES, "Tile blocks");
        formats.describe(SheetLoader.FORMAT, FormatKind.SPRITE, "Sprite sheet");
        formats.describe(SkeletonLoader.FORMAT, FormatKind.SPRITE, "Skeleton");
        formats.describe(ObjectDefinition.FORMAT, FormatKind.OBJECT, "Object");
        formats.describe(ItemCatalog.FORMAT, FormatKind.OBJECT, "Items");
        formats.describe(ParticleLoader.FORMAT, FormatKind.EFFECT, "Particles");
        formats.describe(ParticleEffectLoader.FORMAT, FormatKind.EFFECT, "Particle effect");
        formats.describe(BackgroundLoader.FORMAT, FormatKind.SCENERY, "Background");
        formats.describe(WaterLoader.FORMAT, FormatKind.SCENERY, "Water");
        formats.describe(ThemeLoader.FORMAT, FormatKind.SCENERY, "Theme");
        formats.describe(PanelLayout.FORMAT, FormatKind.INTERFACE, "Panel");
        formats.describe(PagesDefinition.FORMAT, FormatKind.INTERFACE, "Interface pages");
        formats.describe(StringTable.FORMAT, FormatKind.TEXT, "Texts");
        formats.describe(Bindings.FORMAT, FormatKind.CONTROL, "Bindings");
        formats.describe(PlaytestSchema.FORMAT, FormatKind.TEST, "Playtest");
        formats.describe(Journal.FORMAT, FormatKind.TECHNICAL, "Journal");
        formats.describe(AtlasLoader.FORMAT, FormatKind.TECHNICAL, "Atlas");
        formats.describe(PackingList.FORMAT, FormatKind.TECHNICAL, "Packing list");
    }

    /**
     * Private constructor.
     */
    private EngineFormats()
    {
        throw new UnsupportedOperationException();
    }
}
