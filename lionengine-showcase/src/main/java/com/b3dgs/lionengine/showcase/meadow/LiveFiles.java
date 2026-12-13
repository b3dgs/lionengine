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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.edit.live.LiveReloader;
import com.b3dgs.lionengine.edit.live.ObjectReloader;
import com.b3dgs.lionengine.edit.live.ParticleReloader;
import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.graphics.WaterLoader;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What the in-game editor of Fox Hop edits (in-game-editor.md, "The showcase game"): the three particle files, the
 * background file, the water file, the definition files of the rigid bodies of the level and the level itself
 * (level-format.md batch 14, {@link LiveLevel}), with the formats the editor opens them with, the reloaders that apply
 * a change to the living emitters, background, water and bodies, and the list of what the player can select.
 *
 * <p>
 * The three emitters (the dust of a run, the dust of a landing and the sparkles of the coins) belong to the game and
 * are registered once. The bodies belong to the world of a life, built again with each life: the reloader of the
 * bodies is bound to the world of the current actors, and bound again, to the document as the editor holds it, when the
 * stage starts over. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
final class LiveFiles implements LiveReloader
{
    /** Id of the dust of a run in the list of the effects. */
    static final long RUN = 0L;
    /** Id of the dust of a landing in the list of the effects. */
    static final long LANDING = 1L;
    /** Id of the sparkles in the list of the effects. */
    static final long SPARKLES = 2L;
    /** Id of the background in the list of the objects. */
    static final long BACKGROUND = 3L;
    /** Id of the water in the list of the objects. */
    static final long WATER = 4L;
    /** Message of a definition file the reloader could not apply. */
    private static final String NOT_APPLIED = "Body definition not applied: ";

    /** The resources of the game. */
    private final Resources resources;
    /** The log of the game. */
    private final Log log;
    /** A world of the traits of the definition files, which checks the documents; no object lives in it. */
    private final World schema = new World();
    /** The trait factories of the definition files, bound to the world of the schemas. */
    private final TraitFactoryRegistry registry = new TraitFactoryRegistry(schema);
    /** The actors the reloader of the bodies is bound to, {@code null} until the first step. */
    private Actors bound;
    /** The reloader of the bodies of {@link #bound}. */
    private ObjectReloader bodies;

    /**
     * Creates the files of the editor.
     *
     * @param resources The resources of the game.
     * @param log The log of the game, given the definition files that cannot be applied.
     */
    LiveFiles(Resources resources, Log log)
    {
        this.resources = resources;
        this.log = log;
        registry.register(Physics.RIGID_BODY, schema.register(RigidBody.TYPE), RigidBody.FACTORY);
    }

    /**
     * Returns the edit formats of the files: the particle files, the background file, the water file and the object
     * definition files, each checked by the engine reader of its format.
     *
     * @return The formats.
     */
    List<EditFormat> getFormats()
    {
        return List.of(new EditFormat(ParticleLoader.FORMAT,
                                      ParticleLoader.getSchema(),
                                      (root, files, key) -> ParticleLoader.load(files, key)),
                       new EditFormat(BackgroundLoader.FORMAT,
                                      BackgroundLoader.getSchema(),
                                      (root, files, key) -> BackgroundLoader.load(files, key)),
                       new EditFormat(WaterLoader.FORMAT,
                                      WaterLoader.getSchema(),
                                      (root, files, key) -> WaterLoader.load(files, key)),
                       new EditFormat(ObjectDefinition.FORMAT,
                                      ObjectDefinition.getSchema(),
                                      (root, files, key) -> ObjectDefinition.read(root, registry)));
    }

    /**
     * Creates the list of what the editor selects, with the registry of the traits the pages are built from.
     *
     * @return The empty list.
     */
    LiveObjects createObjects()
    {
        return new LiveObjects(registry);
    }

    /**
     * Registers the reloaders of the formats: the three emitters of the game, the background and the water of the game,
     * and this object for the bodies; the level has its own ({@link LiveLevel#register}).
     *
     * @param editor The editor.
     * @param particles The particles of the game.
     * @param background The background of the game, built from {@link Backdrop#FILE}, which stays the game's.
     * @param water The water of the game, built from {@link Raster#WATER_FILE}, which stays the game's.
     */
    void register(LiveEditor editor, Particles particles, Background background, Water water)
    {
        final ParticleReloader reloader = new ParticleReloader(resources);
        reloader.add(Dust.RUN_FILE, particles.getDust().getRunEmitter());
        reloader.add(Dust.LANDING_FILE, particles.getDust().getLandingEmitter());
        reloader.add(Sparkles.FILE, particles.getSparkles().getEmitter());
        editor.register(ParticleLoader.FORMAT, reloader);
        FileReloaders.register(editor, resources, background, water);
        editor.register(ObjectDefinition.FORMAT, this);
    }

    @Override
    public void reload(EditDocument document)
    {
        if (bodies != null)
        {
            bodies.reload(document);
        }
    }

    /**
     * Binds the reloader of the bodies to the world of the actors when they changed (the stage started over): the
     * bodies of the new life are built from the files of the game, so the documents the editor opened are applied to
     * them at once.
     *
     * @param editor The editor, which holds the documents.
     * @param actors The actors of the stage.
     */
    void bind(LiveEditor editor, Actors actors)
    {
        if (actors != bound)
        {
            bound = actors;
            final Physics physics = actors.getPhysics();
            bodies = new ObjectReloader(resources, physics.getRegistry(), actors.getWorld());
            for (int i = 0; i < physics.getPlacedCount(); i++)
            {
                bodies.add(physics.getPlacedFile(i), physics.getPlacedId(i));
            }
            for (int i = 0; i < physics.getPlacedCount(); i++)
            {
                final ResourceKey file = physics.getPlacedFile(i);
                if (editor.isOpened(file))
                {
                    apply(editor.getDocument(file));
                }
            }
        }
    }

    /**
     * Has the reloader of the bodies bound again at the next step: the level built its bodies again.
     */
    void rebind()
    {
        bound = null;
    }

    /**
     * Applies a document to the bodies, a refusal logged.
     *
     * @param document The document of a body definition file.
     */
    private void apply(EditDocument document)
    {
        try
        {
            bodies.reload(document);
        }
        catch (final DefinitionException | ResourceException exception)
        {
            log.log(LogLevel.WARNING, NOT_APPLIED + document.getKey().path(), exception);
        }
    }

    /**
     * Returns the definition the living emitter of a particle file runs with.
     *
     * @param file The particle file of the game.
     * @param particles The particles of the game.
     * @return The definition, {@code null} for a file no emitter of the game is built from.
     */
    static ParticleDefinition getDefinition(ResourceKey file, Particles particles)
    {
        ParticleDefinition definition = null;
        if (Dust.RUN_FILE.equals(file))
        {
            definition = particles.getDust().getRunEmitter().getDefinition();
        }
        else if (Dust.LANDING_FILE.equals(file))
        {
            definition = particles.getDust().getLandingEmitter().getDefinition();
        }
        else if (Sparkles.FILE.equals(file))
        {
            definition = particles.getSparkles().getEmitter().getDefinition();
        }
        return definition;
    }

    /**
     * Lists what the player can select, from the last step: the background first, as an object whose box is the whole
     * view (the pointer selects the last listed entry that holds it, so every other entry wins over the background, and
     * a press on the sky or on any place without an object opens its page), then the water, as an object whose box
     * goes from its surface to the bottom of the view (a press in the water opens its page, any object listed after it
     * wins over it), then the living rigid bodies with their boxes, then the monsters of the level with the key of the
     * level ({@link LiveLevel#expose}), then the three effects at the place of their
     * emitter, the dust of a run at the feet of the fox and listed last: the pointer selects the last entry that holds
     * it, so the dust of a run wins over the puff of the landing that put the fox on the ground. The list is cleared
     * first.
     *
     * @param objects The list.
     * @param level The follower of the level of the game, which lists its monsters.
     * @param actors The actors of the stage.
     * @param particles The particles of the game.
     * @param raster The raster effects, which give the surface of the water.
     * @param view The view of the camera, which gives the box of the background and of the water.
     */
    static void expose(LiveObjects objects,
                       LiveLevel level,
                       Actors actors,
                       Particles particles,
                       Raster raster,
                       ViewTransform view)
    {
        objects.clear();
        final double left = view.toWorldX(0.0);
        final double right = view.toWorldX(Game.WIDTH);
        final double top = view.toWorldY(0.0);
        final double bottom = view.toWorldY(Game.HEIGHT);
        objects.addObject(Backdrop.FILE,
                          BACKGROUND,
                          (left + right) / 2.0,
                          (top + bottom) / 2.0,
                          Math.abs(right - left),
                          Math.abs(top - bottom));
        final double surface = Math.max(raster.getSurfaceHeight(), bottom);
        objects.addObject(Raster.WATER_FILE,
                          WATER,
                          (left + right) / 2.0,
                          (surface + bottom) / 2.0,
                          Math.abs(right - left),
                          surface - bottom);
        final Physics physics = actors.getPhysics();
        for (int i = 0; i < physics.getPlacedCount(); i++)
        {
            final long id = physics.getPlacedId(i);
            final boolean alive = actors.getWorld().isAlive(id);
            if (alive && physics.getBodies().get(id).getConvexShape() instanceof OrientedBox box)
            {
                final Transformable position = actors.getTransformables().get(id);
                objects.addObject(physics.getPlacedFile(i),
                                  id,
                                  position.getX(),
                                  position.getY(),
                                  2.0 * box.getHalfWidth(),
                                  2.0 * box.getHalfHeight());
            }
        }
        level.expose(objects, actors);
        objects.addEffect(Dust.LANDING_FILE,
                          LANDING,
                          particles.getDust().getLandingEmitter().getX(),
                          particles.getDust().getLandingEmitter().getY());
        objects.addEffect(Sparkles.FILE,
                          SPARKLES,
                          particles.getSparkles().getEmitter().getX(),
                          particles.getSparkles().getEmitter().getY());
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        objects.addEffect(Dust.RUN_FILE, RUN, fox.getX(), fox.getY() - fox.getHeight() / 2.0);
    }
}
