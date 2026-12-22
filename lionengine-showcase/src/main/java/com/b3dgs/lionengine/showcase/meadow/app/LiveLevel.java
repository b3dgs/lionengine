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
package com.b3dgs.lionengine.showcase.meadow.app;

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.LevelGame;
import com.b3dgs.lionengine.edit.live.LevelReloader;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.edit.live.LiveReloader;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.LevelKinds;
import com.b3dgs.lionengine.showcase.meadow.Physics;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What the in-game editor of Fox Hop does with its level, the file {@code levels/meadow.json} (level-format.md batch
 * 14, decisions 25 and 26, ADR-0385, ADR-0392): the {@link LevelReloader} registered for the level format, bound to the
 * world of each life, the callbacks it asks of the game ({@link LevelGame}), the objects of the level the interface
 * lists.
 *
 * <p>
 * A cell changed in the level is set in the map of the life. The objects the level creates, the monsters and the
 * rigid bodies, are built again by the builder of the game, in the world of the life, the objects of the last build
 * removed and no other object touched; the level then becomes the one the game follows ({@link Level#follow}), so that
 * the next life is built from it, the shapes (the start, the den, the coins, the hearts, the props and the loops)
 * taking effect then. A change of the size, the layers or the tileset is refused by the reloader and reported. The
 * level the editor changed is the editor's, never written in the project: leaving the play scene gives the game the
 * level of the file back ({@link #close()}). The interface lists the monsters (the bodies are listed by their
 * definition files, {@link #exposeBodies}) with the key of the level and their index in it. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
final class LiveLevel implements LiveReloader, LevelGame
{
    /** The level of the game. */
    private final Level level;
    /** The key of the level file the editor changes. */
    private final ResourceKey key;
    /** The level as the file gave it, which the game takes back when the editor closes. */
    private final com.b3dgs.lionengine.level.Level original;
    /** The resources of the game. */
    private final Resources resources;
    /** Told when the objects of the level were built again. */
    private final Runnable rebuilt;
    /** The check of the values of the objects of the level, which the level format reads with. */
    private final ValuesCheck check;
    /** The actors the reloader is bound to, {@code null} until the first step. */
    private Actors bound;
    /** The reloader of the level in the world of {@link #bound}. */
    private LevelReloader reloader;

    /**
     * Creates the follower of the level of a game.
     *
     * @param level The level of the game, as the file gave it.
     * @param key The key of the level file the editor changes: {@link Level#MEADOW}, or {@link MyMeadow#KEY} for the
     *            editor of a player.
     * @param resources The resources of the game, which the check reads the definition files of the bodies from.
     * @param rebuilt Run when the objects of the level were built again.
     */
    LiveLevel(Level level, ResourceKey key, Resources resources, Runnable rebuilt)
    {
        this.level = level;
        this.key = key;
        this.resources = resources;
        this.rebuilt = rebuilt;
        check = Physics.check(resources);
        original = level.getModel();
    }

    /**
     * Returns the edit format of the level file: read by the engine with the check of the values of its objects, the
     * kinds and the bodies of the game.
     *
     * @return The format.
     */
    EditFormat getFormat()
    {
        return createFormat(check);
    }

    /**
     * Creates the edit format of the level file, read by the engine with a check of the values of its objects.
     *
     * @param check The check of the values: the kinds and the bodies of the game.
     * @return The format.
     */
    static EditFormat createFormat(ValuesCheck check)
    {
        return new EditFormat(LevelReader.FORMAT,
                              LevelReader.getSchema(),
                              (root, resources, file) -> LevelReader.read(root, null, check));
    }

    /**
     * Registers this follower for the level format; the bodies of the next lives are built from the definition files as
     * edited.
     *
     * @param editor The editor.
     */
    void register(LiveEditor editor)
    {
        editor.register(LevelReader.FORMAT, this);
        level.setResources(edited(editor, resources));
    }

    /**
     * Returns the files of the game as an editor changed them.
     *
     * @param editor The editor.
     * @param resources The resources of the game.
     * @return The resources: the documents the editor opened, then the files of the game.
     */
    static Resources edited(LiveEditor editor, Resources resources)
    {
        return new Resources(editor.getProvider(), new ReadOnlyFiles(resources));
    }

    /**
     * Binds the reloader to the actors when they changed (the stage started over): the objects of the new life are
     * built from the level the game follows, so the reloader starts from it.
     *
     * @param actors The actors of the stage.
     */
    void bind(Actors actors)
    {
        if (actors != bound)
        {
            bound = actors;
            reloader = new LevelReloader(key,
                                         level.getModel(),
                                         actors.getPhysics().getLevelIds(),
                                         null,
                                         actors.getWorld(),
                                         this);
        }
    }

    /**
     * Lists the objects of the level for the interface: each at the place of its object in the world of the life, with
     * the key of the level and its index in the level as id. An object defeated or gone is not listed. The list is not
     * cleared.
     *
     * @param objects The list.
     * @param actors The actors of the stage.
     * @param bodies {@code true} to list the monsters and the rigid bodies, {@code false} for the monsters only.
     */
    void expose(LiveObjects objects, Actors actors, boolean bodies)
    {
        final List<LevelObject> placed = level.getObjects();
        final long[] ids = actors.getPhysics().getLevelIds();
        for (int i = 0; i < placed.size() && i < ids.length; i++)
        {
            if ((bodies || placed.get(i).file() == null) && actors.getWorld().isAlive(ids[i]))
            {
                addBox(objects, key, i, actors, ids[i]);
            }
        }
    }

    /**
     * Lists the living rigid bodies of the level with the keys of their definition files and their ids in the world of
     * the life; a body whose shape is no box is not listed. The list is not cleared.
     *
     * @param objects The list.
     * @param actors The actors of the stage.
     */
    void exposeBodies(LiveObjects objects, Actors actors)
    {
        final List<LevelObject> placed = level.getObjects();
        final long[] ids = actors.getPhysics().getLevelIds();
        for (int i = 0; i < placed.size() && i < ids.length; i++)
        {
            final ResourceKey file = placed.get(i).file();
            if (file != null && actors.getWorld().isAlive(ids[i]) && getBox(actors, ids[i]) != null)
            {
                addBox(objects, file, ids[i], actors, ids[i]);
            }
        }
    }

    /**
     * Adds an object of the level to a list, at its place in the world of the life: its box is that of its rigid body,
     * or of its position for a monster.
     *
     * @param objects The list.
     * @param file The file to list the object with.
     * @param id The id to list the object with.
     * @param actors The actors of the stage.
     * @param object The object, alive.
     */
    private static void addBox(LiveObjects objects, ResourceKey file, long id, Actors actors, long object)
    {
        final Transformable position = actors.getTransformables().get(object);
        final OrientedBox box = getBox(actors, object);
        objects.addObject(file,
                          id,
                          position.getX(),
                          position.getY(),
                          box == null ? position.getWidth() : 2.0 * box.getHalfWidth(),
                          box == null ? position.getHeight() : 2.0 * box.getHalfHeight());
    }

    /**
     * Returns the box of a rigid body.
     *
     * @param actors The actors of the stage.
     * @param object The object, alive.
     * @return The box, {@code null} for an object without rigid body, or whose shape is no box.
     */
    private static OrientedBox getBox(Actors actors, long object)
    {
        final TraitStorage<RigidBody> bodies = actors.getPhysics().getBodies();
        return bodies.has(object) && bodies.get(object).getConvexShape() instanceof OrientedBox box ? box : null;
    }

    /**
     * Gives the game the level and the definition files of the game back, when the play scene ends and the editor
     * closes.
     */
    void close()
    {
        level.setResources(resources);
        if (level.getModel() != original)
        {
            level.follow(original);
        }
        bound = null;
        reloader = null;
    }

    @Override
    public void reload(EditDocument document)
    {
        if (reloader != null)
        {
            reloader.reload(document);
        }
    }

    @Override
    public void setCell(String layer, int tx, int ty, int tile, int orientation)
    {
        if (!Level.TILES.equals(layer))
        {
            throw new IllegalArgumentException("Not a tile layer of the game: " + layer);
        }
        level.getMap().set(tx, ty, tile, orientation);
    }

    @Override
    public long[] build(com.b3dgs.lionengine.level.Level other)
    {
        level.follow(other);
        final Physics physics = bound.getPhysics();
        return level.build(other, bound.getWorld(), physics.getRegistry(), LevelKinds.create(bound::addMonster));
    }

    @Override
    public void setLevel(com.b3dgs.lionengine.level.Level other, long[] objects)
    {
        if (!other.equals(level.getModel()))
        {
            level.follow(other);
        }
        final Physics physics = bound.getPhysics();
        if (!Arrays.equals(physics.getLevelIds(), objects))
        {
            physics.setLevelIds(objects);
            rebuilt.run();
        }
    }
}
