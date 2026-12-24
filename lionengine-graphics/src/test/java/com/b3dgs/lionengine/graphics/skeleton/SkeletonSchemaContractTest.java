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
package com.b3dgs.lionengine.graphics.skeleton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the skeleton definition format: a format read by a loader is not a registry, so
 * the binding names the file and each object it holds, and creates each as the loader does (REQ-SKEL-007, REQ-EDIT-002,
 * ADR-0331, ADR-0339).
 *
 * <p>
 * The suite writes names that match nothing: the file is given its lists, and what refers to a bone, a parent or the
 * bone of a slot, is checked by the reader of the file, not by the one of the object.
 * </p>
 */
final class SkeletonSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String FILE = "skeleton";
    /** Id of a bone. */
    private static final String BONE = "skeleton-bone";
    /** Id of a slot. */
    private static final String SLOT = "skeleton-slot";
    /** Id of an attachment. */
    private static final String ATTACHMENT = "skeleton-attachment";
    /** Id of an animation, with its keys. */
    private static final String ANIMATION = "skeleton-animation";

    @Override
    protected List<String> getIds()
    {
        return List.of(FILE, BONE, SLOT, ATTACHMENT, ANIMATION);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return switch (id)
        {
            case BONE -> SkeletonSchema.BONE;
            case SLOT -> SkeletonSchema.SLOT;
            case ATTACHMENT -> SkeletonSchema.ATTACHMENT;
            case ANIMATION -> SkeletonSchema.ANIMATION;
            default -> SkeletonSchema.SCHEMA;
        };
    }

    @Override
    protected String getValues(String id)
    {
        return switch (id)
        {
            case FILE -> "{\"bones\": [{\"name\": \"text\"}]}";
            // A key at the start of an animation of the shortest duration.
            case ANIMATION -> "{\"bones\": {\"text\": [{\"time\": 0, \"rotation\": 1, \"x\": 1, \"y\": 1,"
                              + " \"scaleX\": 1, \"scaleY\": 1, \"easing\": \"LINEAR\", \"turn\": \"SHORTEST\"}]}}";
            default -> "{}";
        };
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        switch (id)
        {
            case BONE -> SkeletonFile.readBone(parameters);
            case SLOT -> SkeletonFile.readSlot(parameters, null);
            case ATTACHMENT -> SkeletonFile.readPicture(parameters, null);
            case ANIMATION -> SkeletonFile.readAnimation(parameters);
            default -> SkeletonFile.read(parameters);
        }
        parameters.checkAllRead();
    }

    /**
     * The loader publishes the schema of its reader, the same at every call, with the header of the file.
     */
    @Test
    void testPublished()
    {
        final Schema schema = SkeletonLoader.getSchema();

        assertSame(SkeletonSchema.SCHEMA, schema);
        assertSame(schema, SkeletonLoader.getSchema());
        assertEquals(Configuration.FORMAT, schema.get(0).getName());
        assertEquals(Configuration.VERSION, schema.get(1).getName());
    }
}
