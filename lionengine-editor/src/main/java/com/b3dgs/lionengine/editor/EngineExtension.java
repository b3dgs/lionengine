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
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ui.PanelLayout;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Steerer;
import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The extension of the engine modules, which the default launcher of the editor gives first (ADR-0334 decision 5).
 *
 * <p>
 * It registers:
 * </p>
 * <ul>
 * <li>the standard trait ids and their factories (ADR-0032, ADR-0137): {@code lionengine:transformable},
 * {@code lionengine:movable}, {@code lionengine:gravity}, {@code lionengine:jumpable}, {@code lionengine:collidable},
 * {@code lionengine:lifetime}, {@code lionengine:steerer}, {@code lionengine:depth}, {@code lionengine:track-rider}
 * and {@code lionengine:rigid-body};</li>
 * <li>the engine formats whose reader needs nothing but the file, each checked by its engine reader:
 * {@value ObjectDefinition#FORMAT} (over the trait factories of the registry, a game adding its own),
 * {@value ParticleLoader#FORMAT}, {@value ItemCatalog#FORMAT}, {@value PanelLayout#FORMAT} and
 * {@value StringTable#FORMAT}.</li>
 * </ul>
 *
 * <p>
 * Each of these formats but the strings files is registered with the schema its reader publishes
 * ({@code getSchema()}), so the {@code schema} command writes one JSON Schema per format and one per trait factory that
 * declares a schema (editor-command-line.md, batch 2). The strings files have no schema (their keys are data). The
 * formats whose reader needs what the game gives (the sprite sheets their image, the bindings the actions of the game,
 * the auto-tiling rules the tile count of their tileset) come, with their schema, with the game registries of a later
 * batch.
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
        final World world = registry.getWorld();
        final TraitFactoryRegistry traits = registry.getTraits();
        traits.register("lionengine:transformable", world.register(Transformable.TYPE), Transformable.FACTORY);
        traits.register("lionengine:movable", world.register(Movable.TYPE), Movable.FACTORY);
        traits.register("lionengine:gravity", world.register(Gravity.TYPE), Gravity.FACTORY);
        traits.register("lionengine:jumpable", world.register(Jumpable.TYPE), Jumpable.FACTORY);
        traits.register("lionengine:collidable", world.register(Collidable.TYPE), Collidable.FACTORY);
        traits.register("lionengine:lifetime", world.register(Lifetime.TYPE), Lifetime.FACTORY);
        traits.register("lionengine:steerer", world.register(Steerer.TYPE), Steerer.FACTORY);
        traits.register("lionengine:depth", world.register(Depth.TYPE), Depth.FACTORY);
        traits.register("lionengine:track-rider", world.register(TrackRider.TYPE), TrackRider.FACTORY);
        traits.register("lionengine:rigid-body", world.register(RigidBody.TYPE), RigidBody.FACTORY);

        registry.addFormat(ObjectDefinition.FORMAT,
                           ObjectDefinition.getSchema(),
                           file -> ObjectDefinition.read(file.root(), traits));
        registry.addFormat(ParticleLoader.FORMAT,
                           ParticleLoader.getSchema(),
                           file -> ParticleLoader.load(file.resources(), file.key()));
        registry.addFormat(ItemCatalog.FORMAT, ItemCatalog.getSchema(), file -> ItemCatalog.read(file.root()));
        registry.addFormat(PanelLayout.FORMAT, PanelLayout.getSchema(), file -> PanelLayout.read(file.root()));
        registry.addFormat(StringTable.FORMAT, file -> StringTable.read(file.root()));
    }
}
