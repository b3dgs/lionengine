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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.JsonReader;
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
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What the in-game editor of Fox Hop does with its level, the file {@code levels/meadow.json} (level-format.md batch
 * 14, decisions 25 and 26, ADR-0385, ADR-0392): the {@link LevelReloader} registered for the level format, bound to the
 * world of each life, the callbacks it asks of the game ({@link LevelGame}), the objects of the level the interface
 * lists, and the definitions it offers to place.
 *
 * <p>
 * A cell changed in the level is set in the map of the life. The objects the level creates, the monsters and the
 * rigid bodies, are built again by the builder of the game, in the world of the life, the objects of the last build
 * removed and no other object touched; the level then becomes the one the game follows ({@link Level#follow}), so that
 * the next life is built from it, the shapes (the start, the den, the coins, the hearts, the props and the loops)
 * taking effect then. A change of the size, the layers or the tileset is refused by the reloader and reported. The
 * level the editor changed is the editor's, never written in the project: leaving the play scene gives the game the
 * level of the file back ({@link #close()}). The interface lists the monsters (the bodies are listed by their
 * definition files, {@link LiveFiles#expose}) with the key of the level and their index in it, and offers the four
 * kinds of monster and the two rigid bodies to place. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
final class LiveLevel implements LiveReloader, LevelGame
{
    /** Definition files of the rigid bodies the level may place, {@code levels/<name>.json}. */
    private static final String[] BODIES =
    {
        "post", "light-crate"
    };

    /**
     * Creates the definitions the interface offers to place in the level: a monster of each kind, named after its kind
     * so that the buttons tell them apart, then a rigid body of each definition file.
     *
     * @return The definitions, placed at the point chosen.
     */
    static List<LevelObject> createDefinitions()
    {
        final List<LevelObject> definitions = new ArrayList<>();
        for (final Kind kind : Kind.values())
        {
            final String values = "{\"" + LevelKinds.KIND + "\":\"" + LevelKinds.getName(kind) + "\"}";
            definitions.add(new LevelObject(null,
                                            LevelKinds.MONSTER,
                                            LevelKinds.getName(kind),
                                            0.0,
                                            0.0,
                                            new JsonReader().read(values, LevelKinds.MONSTER).asObject()));
        }
        for (final String body : BODIES)
        {
            definitions.add(new LevelObject(new ResourceKey("levels/" + body + ".json"), null, null, 0.0, 0.0, null));
        }
        return definitions;
    }

    /** The level of the game. */
    private final Level level;
    /** The key of the level file the editor changes. */
    private final ResourceKey key;
    /** The level as the file gave it, which the game takes back when the editor closes. */
    private final com.b3dgs.lionengine.level.Level original;
    /** The files of the editor, whose reloader of the bodies follows the bodies built again. */
    private final LiveFiles files;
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
     * @param files The files of the editor, {@code null} for the editor of a player, which edits no definition file.
     * @param resources The resources of the game, which the check reads the definition files of the bodies from.
     */
    LiveLevel(Level level, ResourceKey key, LiveFiles files, Resources resources)
    {
        this.level = level;
        this.key = key;
        this.files = files;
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
     * Registers this follower for the level format.
     *
     * @param editor The editor.
     */
    void register(LiveEditor editor)
    {
        editor.register(LevelReader.FORMAT, this);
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
     * Lists the monsters of the level for the interface: each at the place of its object in the world of the life, its
     * box that of the object, with the key of the level and its index in the level as id. A monster defeated or gone is
     * not listed. The list is not cleared.
     *
     * @param objects The list.
     * @param actors The actors of the stage.
     */
    void expose(LiveObjects objects, Actors actors)
    {
        final List<LevelObject> placed = level.getObjects();
        final long[] ids = actors.getPhysics().getLevelIds();
        for (int i = 0; i < placed.size() && i < ids.length; i++)
        {
            if (placed.get(i).file() == null && actors.getWorld().isAlive(ids[i]))
            {
                final Transformable position = actors.getTransformables().get(ids[i]);
                objects.addObject(key,
                                  i,
                                  position.getX(),
                                  position.getY(),
                                  position.getWidth(),
                                  position.getHeight());
            }
        }
    }

    /**
     * Lists every object of the level for the editor of a player, the monsters and the rigid bodies, each at the place
     * of its object in the world of the life, its box that of the object, with the key of the level and its index in
     * the level as id; an object defeated or gone is not listed. The list is cleared first.
     *
     * @param objects The list.
     * @param actors The actors of the stage.
     */
    void exposeAll(LiveObjects objects, Actors actors)
    {
        objects.clear();
        final long[] ids = actors.getPhysics().getLevelIds();
        for (int i = 0; i < level.getObjects().size() && i < ids.length; i++)
        {
            if (actors.getWorld().isAlive(ids[i]))
            {
                final Transformable position = actors.getTransformables().get(ids[i]);
                final TraitStorage<RigidBody> bodies = actors.getPhysics().getBodies();
                if (bodies.has(ids[i]) && bodies.get(ids[i]).getConvexShape() instanceof OrientedBox box)
                {
                    objects.addObject(key,
                                      i,
                                      position.getX(),
                                      position.getY(),
                                      2.0 * box.getHalfWidth(),
                                      2.0 * box.getHalfHeight());
                }
                else
                {
                    objects.addObject(key,
                                      i,
                                      position.getX(),
                                      position.getY(),
                                      position.getWidth(),
                                      position.getHeight());
                }
            }
        }
    }

    /**
     * Gives the game the level of the file back, when the play scene ends and the editor closes.
     */
    void close()
    {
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
            physics.replace(level, objects);
            if (files != null)
            {
                files.rebind();
            }
        }
    }
}
