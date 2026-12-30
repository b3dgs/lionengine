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
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.composition.level.LevelObjectKind;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The object kinds the level places by registry id, with the schemas of their values (level-format.md, "Objects",
 * ADR-0390): the monsters, {@value #MONSTER}, whose value {@value #KIND} is the name of a {@link Kind}, a choice of
 * {@code hedgehog}, {@code beetle}, {@code bee} and {@code bat}, which a player may change in their meadow. The
 * builder of the objects of the level ({@link com.b3dgs.lionengine.composition.level.LevelObjects}) reads the values of
 * each monster through the factory of its id and creates it through the {@link Spawner} of the life; the editors read
 * the ids and the schemas, and offer the definitions of {@link #createDefinitions()} to place.
 *
 * @since 11.0.0
 */
public final class LevelKinds
{
    /** Registry id of a monster. */
    public static final String MONSTER = "foxhop:monster";
    /** Value of the kind of a monster. */
    static final String KIND = "kind";
    /** Key of the label of the kind of a monster, a value a player changes in their meadow (player-editor.md). */
    static final String KIND_LABEL = "level.monster.kind";
    /** The spawner of the editor and of the check of the values, which never creates an object. */
    public static final Spawner NOT_BUILT = LevelKinds::notBuilt;

    /** Definition files of the rigid bodies the level may place, {@code levels/<name>.json}. */
    private static final String[] BODIES =
    {
        "post", "light-crate", "bench"
    };
    /** The schema of the values of a monster. */
    private static final Schema MONSTER_SCHEMA = new Schema();
    /** The kind of a monster. */
    private static final Parameter<String> MONSTER_KIND = MONSTER_SCHEMA.choice(KIND, names())
                                                                        .description("Kind of the monster: how it "
                                                                                     + "moves and how fast.")
                                                                        .playerEditable(KIND_LABEL)
                                                                        .required();

    static
    {
        MONSTER_SCHEMA.close();
    }

    /**
     * Creates the object kinds of the level.
     *
     * @param spawner The creator of the monsters in the world of the builder.
     * @return The object kinds, by registry id.
     */
    public static Registry<LevelObjectKind> create(Spawner spawner)
    {
        final Registry<LevelObjectKind> kinds = new Registry<>();
        kinds.register(MONSTER, MONSTER_SCHEMA, values -> readMonster(values, spawner));
        return kinds;
    }

    /**
     * Reads the values of a monster, creating nothing.
     *
     * @param values The values of the monster in the level.
     * @param spawner The creator of the monsters.
     * @return The kind creating the monster at its place.
     */
    private static LevelObjectKind readMonster(Configuration values, Spawner spawner)
    {
        final Kind kind = Kind.of(MONSTER_KIND.read(values));
        return (x, y) -> spawner.spawn(kind, x, y);
    }

    /**
     * Creates the definitions an editor offers to place in the level: a monster of each kind, named after its kind so
     * that the buttons tell them apart, then a rigid body of each definition file.
     *
     * @return The definitions, placed at the point chosen.
     */
    public static List<LevelObject> createDefinitions()
    {
        final List<LevelObject> definitions = new ArrayList<>();
        for (final Kind kind : Kind.values())
        {
            final String values = "{\"" + KIND + "\":\"" + getName(kind) + "\"}";
            definitions.add(new LevelObject(null,
                                            MONSTER,
                                            getName(kind),
                                            0.0,
                                            0.0,
                                            new JsonReader().read(values, MONSTER).asObject()));
        }
        for (final String body : BODIES)
        {
            definitions.add(new LevelObject(new ResourceKey("levels/" + body + ".json"), null, null, 0.0, 0.0, null));
        }
        return definitions;
    }

    /**
     * Returns the name of a kind of monster, as the level gives it.
     *
     * @param kind The kind.
     * @return The name of the kind in lower case.
     */
    static String getName(Kind kind)
    {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the names of the kinds of monsters, as the level gives them.
     *
     * @return The names, in the order of {@link Kind}, in lower case.
     */
    private static String[] names()
    {
        final Kind[] kinds = Kind.values();
        final String[] names = new String[kinds.length];
        for (int i = 0; i < kinds.length; i++)
        {
            names[i] = getName(kinds[i]);
        }
        return names;
    }

    /**
     * Refuses to create a monster: the kinds of the editor and of the check are read, never built.
     *
     * @param kind The kind.
     * @param x The horizontal center.
     * @param y The bottom.
     * @return Never.
     * @throws UnsupportedOperationException Always.
     */
    private static long notBuilt(Kind kind, double x, double y)
    {
        throw new UnsupportedOperationException("The object kinds of the editor are read, never built: " + kind);
    }

    /**
     * Private constructor.
     */
    private LevelKinds()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The creator of the monsters of a life, in its world.
     *
     * @since 11.0.0
     */
    @FunctionalInterface
    public interface Spawner
    {
        /**
         * Creates a monster, at the next flush.
         *
         * @param kind The kind.
         * @param x The horizontal center, in meters.
         * @param y The bottom, in meters.
         * @return The ID of the monster, pending.
         */
        long spawn(Kind kind, double x, double y);
    }
}
