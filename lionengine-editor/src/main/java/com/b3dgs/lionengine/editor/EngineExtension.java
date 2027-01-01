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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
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
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.scenery.BackgroundLoader;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.scenery.WaterLoader;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;
import com.b3dgs.lionengine.tilemap.TilesetLoader;
import com.b3dgs.lionengine.traits.StandardTraits;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The extension of the engine modules, which the default launcher of the editor gives first (ADR-0334 decision 5).
 *
 * <p>
 * It registers:
 * </p>
 * <ul>
 * <li>the standard trait ids and their factories ({@link StandardTraits}, ADR-0032, ADR-0137):
 * {@code lionengine:transformable}, {@code lionengine:movable}, {@code lionengine:gravity},
 * {@code lionengine:jumpable}, {@code lionengine:collidable}, {@code lionengine:lifetime}, {@code lionengine:steerer},
 * {@code lionengine:depth}, {@code lionengine:track-rider}, {@code lionengine:hanger} (ADR-0426) and
 * {@code lionengine:projectile} (ADR-0428), then {@code lionengine:rigid-body};</li>
 * <li>the engine formats, each checked by its engine reader: {@value ObjectDefinition#FORMAT} (over the trait
 * factories of the registry, a game adding its own), {@value ParticleLoader#FORMAT},
 * {@value ParticleEffectLoader#FORMAT} (its particle files read from the resource root of the file, a missing one an
 * error at the member that names it, its sheets not loaded), {@value ItemCatalog#FORMAT},
 * {@value PanelLayout#FORMAT}, {@value PagesDefinition#FORMAT} (its images not loaded),
 * {@value StringTable#FORMAT}, {@value SheetLoader#FORMAT} (its image loaded from the
 * resource root of the file, {@link EditorRegistry#addRoot(String)}), {@value SkeletonLoader#FORMAT} (its sheets not
 * loaded, ADR-0501), {@value BackgroundLoader#FORMAT} (its images not loaded), {@value WaterLoader#FORMAT},
 * {@value ThemeLoader#FORMAT} (its palette image, background file and water file read from the resource root of the
 * file, a missing one an error at the member that names it, ADR-0439),
 * {@value Bindings#FORMAT} (for the actions the game gives,
 * {@link EditorRegistry#addAction(com.b3dgs.lionengine.input.Action)}) and
 * {@value AutoTileRulesLoader#FORMAT} (for the tile count of the tilesets of the project that name it, or the one the
 * game gives, {@link EditorRegistry#addTileCount(com.b3dgs.lionengine.resources.ResourceKey, int)}),
 * {@value TilesetLoader#FORMAT} (its image and its rules file loaded from the resource root of the file, as a sprite
 * sheet's), {@value TileBlocksLoader#FORMAT} (with its tileset file, read from the resource root of the file, a
 * missing one an error at the member that names it, ADR-0434) and {@value LevelReader#FORMAT} (with its tileset
 * files, its images not loaded, the schema of the level properties and the check of the values of its objects over
 * the trait factories of the registry and the object kinds the game gives,
 * {@link LevelData#setProperties(com.b3dgs.lionengine.Schema)} and
 * {@link LevelData#setObjects(com.b3dgs.lionengine.Registry)}, ADR-0384), and the operation journal
 * {@value Journal#FORMAT} of the edit documents (read by {@link Journal#read(com.b3dgs.lionengine.JsonValue)}),
 * and the playtest scripts {@code lionengine.playtest} (for the actions the game gives and the probes of its playtest
 * hook, {@link EditorRegistry#setPlaytest(PlaytestGame)}, ADR-0420).</li>
 * </ul>
 *
 * <p>
 * Each of these formats but the strings files is registered with the schema its reader publishes
 * ({@code getSchema()}), so the {@code schema} command writes one JSON Schema per format and one per trait factory that
 * declares a schema (editor-command-line.md, "Formats and traits of the engine"). The strings files have no schema
 * (their keys are data). The readers of the sprite sheets, the tilesets, the levels, the bindings and the auto-tiling
 * rules read what the game gives when they read a file, so a game extension given after this one supplies it: without
 * it, a bindings file declares actions the game does not, an auto-tiling rules file has no tile count, a sprite sheet
 * or a tileset outside its resource root misses its image, and a level misses its tileset files, refuses its properties
 * and the registry ids of its objects, each an error of the file.
 * </p>
 *
 * @since 11.0.0
 */
public final class EngineExtension implements EditorExtension
{
    /**
     * Creates the extension of the engine modules.
     */
    public EngineExtension()
    {
        super();
    }

    @Override
    public void register(EditorRegistry registry)
    {
        final TraitFactoryRegistry traits = registry.getTraits();
        StandardTraits.register(traits);
        traits.register(RigidBody.ID, registry.getWorld().register(RigidBody.TYPE), RigidBody.FACTORY);

        registry.addFormat(ObjectDefinition.FORMAT,
                           ObjectDefinition.getSchema(),
                           file -> ObjectDefinition.read(file.root(), traits));
        registry.addFormat(ParticleLoader.FORMAT,
                           ParticleLoader.getSchema(),
                           SceneryReaders::readParticles);
        registry.addFormat(ParticleEffectLoader.FORMAT,
                           ParticleEffectLoader.getSchema(),
                           SceneryReaders::readParticleEffect);
        registry.addFormat(ItemCatalog.FORMAT, ItemCatalog.getSchema(), file -> ItemCatalog.read(file.root()));
        registry.addFormat(PanelLayout.FORMAT, PanelLayout.getSchema(), file -> PanelLayout.read(file.root()));
        registry.addFormat(PagesDefinition.FORMAT,
                           PagesDefinition.getSchema(),
                           file -> PagesDefinition.read(file.root()));
        registry.addFormat(StringTable.FORMAT, file -> StringTable.read(file.root()));
        registry.addFormat(SheetLoader.FORMAT, SheetLoader.getSchema(), SheetReader.sheets());
        registry.addFormat(SkeletonLoader.FORMAT,
                           SkeletonLoader.getSchema(),
                           file -> new SkeletonLoader(file.resources()).load(file.key()));
        registry.addFormat(BackgroundLoader.FORMAT,
                           BackgroundLoader.getSchema(),
                           SceneryReaders::readBackground);
        registry.addFormat(WaterLoader.FORMAT,
                           WaterLoader.getSchema(),
                           SceneryReaders::readWater);
        registry.addFormat(ThemeLoader.FORMAT, ThemeLoader.getSchema(), SceneryReaders::readTheme);
        registry.addFormat(Bindings.FORMAT,
                           Bindings.getSchema(),
                           file -> Bindings.read(file.root(), registry.getActions()));
        registry.addFormat(AutoTileRulesLoader.FORMAT, AutoTileRulesLoader.getSchema(), new RulesReader(registry));
        registry.addFormat(TilesetLoader.FORMAT, TilesetLoader.getSchema(), SheetReader.tilesets());
        registry.addFormat(TileBlocksLoader.FORMAT, TileBlocksLoader.getSchema(), EngineExtension::readBlocks);
        registry.addFormat(LevelReader.FORMAT, LevelReader.getSchema(), new LevelFileReader(registry));
        registry.addFormat(Journal.FORMAT, Journal.getSchema(), file -> Journal.read(file.root()));
        registry.addFormat(AtlasLoader.FORMAT, AtlasLoader.getSchema(), PackingReader::readAtlas);
        registry.addFormat(PackingList.FORMAT, PackingList.SCHEMA, PackingReader::readPacking);
        registry.addFormat(PlaytestSchema.FORMAT, PlaytestSchema.SCHEMA, new PlaytestReader(registry));
        EngineFormats.describe(registry.getFormatData());
    }

    /**
     * Reads a blocks file with its tileset file, from the resource root of the file.
     *
     * @param file The data file.
     * @throws DefinitionException If the file or its tileset file is not valid, or its tileset file is missing (located
     *             at the member that names it).
     */
    private static void readBlocks(DataFile file)
    {
        try
        {
            new TileBlocksLoader(file.resources()).load(file.key());
        }
        catch (final ResourceException exception)
        {
            throw KeyErrors.of(file.root(), exception);
        }
    }
}
