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
package com.b3dgs.lionengine.graphics;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;

/**
 * Reading of a background file through the parameters of {@link BackgroundSchema}: each member but the name and the
 * image of a layer is optional and keeps the default of the setter of its layer (REQ-EDIT-002, REQ-DEF-001,
 * REQ-DEF-002, ADR-0032, ADR-0331, ADR-0355).
 *
 * <p>
 * The ranges, the lengths and the choices are enforced by the parameters; the reader adds the rules between members:
 * a name given twice among both lists is refused at the second one, a layer that follows a plane with
 * {@code factor.x}, or a plane the {@code perspective} list does not have, at its {@code follow}.
 * </p>
 *
 * @since 11.0.0
 */
final class BackgroundDefinitionFile
{
    /** Error start: a name given twice. */
    static final String ERROR_NAME = "Name given twice: ";
    /** Error start: a layer that follows a plane the file does not have. */
    static final String ERROR_FOLLOW = "No plane to follow named ";

    /**
     * Reads the definition of a document.
     *
     * @param root The root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, refused by its parameter or by a rule between members.
     */
    static BackgroundDefinition read(JsonObject root)
    {
        return read(new Configuration(root));
    }

    /**
     * Reads the definition of a document, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, refused by its parameter or by a rule between members.
     */
    static BackgroundDefinition read(Configuration file)
    {
        BackgroundSchema.KIND.read(file);
        BackgroundSchema.FILE_VERSION.readInt(file);
        final int horizon = BackgroundSchema.HORIZON_LINE.readInt(file);
        final List<Configuration> parallaxElements = BackgroundSchema.PARALLAX.read(file);
        final List<Configuration> planeElements = BackgroundSchema.PERSPECTIVE.read(file);
        final List<BackgroundParallax> parallax = new ArrayList<>(parallaxElements.size());
        for (int i = 0; i < parallaxElements.size(); i++)
        {
            parallax.add(new BackgroundParallax(parallaxElements.get(i)));
        }
        final List<BackgroundPlane> planes = new ArrayList<>(planeElements.size());
        for (int i = 0; i < planeElements.size(); i++)
        {
            planes.add(new BackgroundPlane(planeElements.get(i)));
        }
        final BackgroundDefinition definition = new BackgroundDefinition(horizon, parallax, planes);
        checkNames(definition, parallaxElements, planeElements);
        checkFollow(definition, parallaxElements);
        file.checkAllRead();
        return definition;
    }

    /**
     * Checks that every name is given once among both lists.
     *
     * @param definition The definition read.
     * @param parallaxElements The configurations of the parallax layers.
     * @param planeElements The configurations of the planes.
     * @throws DefinitionException At the first name given before, in the order of the lists.
     */
    private static void checkNames(BackgroundDefinition definition,
                                   List<Configuration> parallaxElements,
                                   List<Configuration> planeElements)
    {
        final int parallaxCount = definition.getParallaxCount();
        for (int i = 0; i < parallaxCount; i++)
        {
            final String name = definition.getParallax(i).name;
            if (definition.indexOfParallax(name) < i)
            {
                throw parallaxElements.get(i)
                                      .createError(BackgroundSchema.PARALLAX_NAME.getName(), ERROR_NAME + name);
            }
        }
        final int planeCount = definition.getPerspectiveCount();
        for (int i = 0; i < planeCount; i++)
        {
            final String name = definition.getPlane(i).name;
            if (definition.indexOfParallax(name) >= 0 || definition.indexOfPlane(name) < i)
            {
                throw planeElements.get(i).createError(BackgroundSchema.PLANE_NAME.getName(), ERROR_NAME + name);
            }
        }
    }

    /**
     * Checks that every layer that follows a plane names one.
     *
     * @param definition The definition read.
     * @param parallaxElements The configurations of the parallax layers.
     * @throws DefinitionException At the first {@code follow} that names no plane.
     */
    private static void checkFollow(BackgroundDefinition definition, List<Configuration> parallaxElements)
    {
        final int count = definition.getParallaxCount();
        for (int i = 0; i < count; i++)
        {
            final String follow = definition.getParallax(i).follow;
            if (follow != null && definition.indexOfPlane(follow) < 0)
            {
                throw parallaxElements.get(i).createError(BackgroundSchema.FOLLOW.getName(), ERROR_FOLLOW + follow);
            }
        }
    }

    /**
     * Private constructor.
     */
    private BackgroundDefinitionFile()
    {
        throw new UnsupportedOperationException();
    }
}
