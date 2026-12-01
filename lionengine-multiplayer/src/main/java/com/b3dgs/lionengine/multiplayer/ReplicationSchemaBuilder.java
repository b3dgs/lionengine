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
package com.b3dgs.lionengine.multiplayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;

/**
 * Builds a {@link ReplicationSchema}: the replicated traits, the replicated object types and the input action layout,
 * each in registration order (REQ-MP-005, ADR-0038, ADR-0113).
 *
 * <p>
 * Both programs register the same values in the same order: the trait ids, the object type ids, which types are
 * predicted, the action ids, names and kinds, and the order of each list, are part of the schema hash. The relative
 * order of the three lists does not matter: the schema hashes the traits, then the object types, then the actions. The
 * factories and codecs differ between the sides and are not hashed.
 * </p>
 *
 * <p>
 * Each method checks its arguments and fails at once with {@link IllegalArgumentException}; {@link #build()} copies the
 * registrations, so that the builder may be changed and built again. Not thread-safe; usually used at startup.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplicationSchemaBuilder
{
    /** The replicated traits, in registration order. */
    private final List<ReplicatedTrait<?>> traits = new ArrayList<>();
    /** The object type ids, in registration order. */
    private final List<String> typeIds = new ArrayList<>();
    /** The object type ids, to refuse an id given twice. */
    private final Set<String> typeIdSet = new HashSet<>();
    /** The factory of each object type. */
    private final List<ReplicatedTypeFactory> factories = new ArrayList<>();
    /** The predicted flag of each object type. */
    private final List<Boolean> predicted = new ArrayList<>();
    /** The input action layout. */
    private List<Action> actions = List.of();

    /**
     * Creates an empty builder: no trait, no object type, no action.
     */
    public ReplicationSchemaBuilder()
    {
        super();
    }

    /**
     * Registers the next replicated trait type.
     *
     * @param trait The replicated trait (never {@code null}), its id and its trait type not registered yet.
     * @return This builder.
     * @throws IllegalArgumentException If the trait is {@code null}, its id or its trait type is already registered,
     *             or {@value ReplicationSchema#MAX_TRAITS} traits are already registered.
     */
    public ReplicationSchemaBuilder addTrait(ReplicatedTrait<?> trait)
    {
        if (trait == null)
        {
            throw new IllegalArgumentException("Replicated trait is null");
        }
        if (traits.size() == ReplicationSchema.MAX_TRAITS)
        {
            throw new IllegalArgumentException("More than " + ReplicationSchema.MAX_TRAITS + " replicated traits");
        }
        for (int i = 0; i < traits.size(); i++)
        {
            final ReplicatedTrait<?> registered = traits.get(i);
            if (registered.id().equals(trait.id()) || registered.type() == trait.type())
            {
                throw new IllegalArgumentException("Replicated trait id or trait type already registered: " + trait);
            }
        }
        traits.add(trait);
        return this;
    }

    /**
     * Registers the next replicated object type, not predicted.
     *
     * @param id The registry id {@code namespace:name}, not registered yet.
     * @param factory The factory of this side (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the id is not a registry id or is already registered, or the factory is
     *             {@code null}.
     */
    public ReplicationSchemaBuilder addObjectType(String id, ReplicatedTypeFactory factory)
    {
        return addType(id, factory, false);
    }

    /**
     * Registers the next replicated object type, predicted: the objects of this type owned by the local player are
     * simulated ahead by their client (applied by a later batch, ADR-0038 section 5).
     *
     * @param id The registry id {@code namespace:name}, not registered yet.
     * @param factory The factory of this side (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the id is not a registry id or is already registered, or the factory is
     *             {@code null}.
     */
    public ReplicationSchemaBuilder addPredictedObjectType(String id, ReplicatedTypeFactory factory)
    {
        return addType(id, factory, true);
    }

    /**
     * Sets the input action layout: the ordered actions of the bindings, replacing the layout set before.
     *
     * @param actions The actions (never {@code null}, no {@code null} element), with distinct ids and names, at most
     *            {@value ReplicationSchema#MAX_DIGITAL_ACTIONS} digital and
     *            {@value ReplicationSchema#MAX_ANALOG_ACTIONS} analog; the list is copied.
     * @return This builder.
     * @throws IllegalArgumentException If the list is invalid.
     */
    public ReplicationSchemaBuilder setActions(List<Action> actions)
    {
        if (actions == null)
        {
            throw new IllegalArgumentException("Action list is null");
        }
        int digital = 0;
        int analog = 0;
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            checkAction(actions, i, action);
            if (action.kind() == ActionKind.DIGITAL)
            {
                digital++;
            }
            else
            {
                analog++;
            }
        }
        if (digital > ReplicationSchema.MAX_DIGITAL_ACTIONS || analog > ReplicationSchema.MAX_ANALOG_ACTIONS)
        {
            throw new IllegalArgumentException("Too many actions: " + digital + " digital, " + analog + " analog");
        }
        this.actions = List.copyOf(actions);
        return this;
    }

    /**
     * Builds the immutable schema of the registrations made so far.
     *
     * @return The schema.
     */
    public ReplicationSchema build()
    {
        final int count = typeIds.size();
        final boolean[] flags = new boolean[count];
        for (int i = 0; i < count; i++)
        {
            flags[i] = predicted.get(i).booleanValue();
        }
        return new ReplicationSchema(traits.toArray(new ReplicatedTrait<?>[traits.size()]),
                                     typeIds.toArray(new String[count]),
                                     factories.toArray(new ReplicatedTypeFactory[count]),
                                     flags,
                                     actions);
    }

    /**
     * Registers an object type.
     *
     * @param id The registry id.
     * @param factory The factory.
     * @param isPredicted {@code true} if predicted.
     * @return This builder.
     * @throws IllegalArgumentException If the id or the factory is invalid.
     */
    private ReplicationSchemaBuilder addType(String id, ReplicatedTypeFactory factory, boolean isPredicted)
    {
        if (!RegistryIds.isValid(id) || typeIdSet.contains(id))
        {
            throw new IllegalArgumentException("Object type id not a registry id namespace:name or taken: " + id);
        }
        if (factory == null)
        {
            throw new IllegalArgumentException("Factory of " + id + " is null");
        }
        typeIds.add(id);
        typeIdSet.add(id);
        factories.add(factory);
        predicted.add(Boolean.valueOf(isPredicted));
        return this;
    }

    /**
     * Checks an action of a layout against those before it.
     *
     * @param actions The layout.
     * @param index The index of the action.
     * @param action The action.
     * @throws IllegalArgumentException If the action is {@code null} or has the id or the name of an earlier action.
     */
    private static void checkAction(List<Action> actions, int index, Action action)
    {
        if (action == null)
        {
            throw new IllegalArgumentException("Missing action at index " + index);
        }
        for (int i = 0; i < index; i++)
        {
            final Action other = actions.get(i);
            if (other.id() == action.id() || other.name().equals(action.name()))
            {
                throw new IllegalArgumentException("Action id or name given twice: " + action);
            }
        }
    }
}
