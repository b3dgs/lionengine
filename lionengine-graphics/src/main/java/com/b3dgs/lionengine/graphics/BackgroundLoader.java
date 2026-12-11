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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads a background definition from its file (REQ-EDIT-002, REQ-DEF-001, REQ-DEF-002, ADR-0032, ADR-0355).
 *
 * <p>
 * A background is a strict JSON file of format {@value #FORMAT}, version {@value #VERSION}, one background per file.
 * Every member but {@code format}, {@code version}, and the {@code name} and {@code image} of a layer is optional
 * and keeps the default of the setter of its layer when missing. Pixels are pixels of the logical frame, Y down on
 * screen, as the setters of the layers take them:
 * </p>
 *
 * <ul>
 * <li>{@code horizon}: a whole number of pixels, at least {@code 0}, default {@code 0}: the screen row the layers
 * anchored to the horizon are placed from;</li>
 * <li>{@code parallax}: a list of {@link ParallaxLayer}s, drawn in order, each an object of {@code name} (text of
 * {@code 1} to {@code 32} characters, unique in the file among both lists), {@code image} (a resource key),
 * {@code factor} ({@code x} and {@code y} in {@code [0, 2]}, default {@code 1}), {@code follow} (the name of a plane
 * whose far edge the layer follows horizontally, its horizontal factor then being
 * {@code factor.near * scale.far / scale.near} of the plane; not with {@code factor.x}), {@code x} and {@code y} (the
 * offset, default {@code 0}), {@code anchor} ({@code TOP}: {@code y} from the top of the frame, the default;
 * {@code HORIZON}: from {@code horizon}), {@code align} ({@code TOP}: {@code y} places the top edge of the image, the
 * default; {@code BOTTOM}: its bottom edge), {@code drift} ({@code x} and {@code y} in pixels per second, default
 * {@code 0}), {@code repeat} ({@code x} and {@code y}, defaults {@code true} and {@code false}) and {@code layer} (the
 * render layer, default {@code 0});</li>
 * <li>{@code perspective}: a list of {@link PerspectiveLayer}s, drawn after the parallax layers, in order, each an
 * object of {@code name}, {@code image}, {@code orientation} ({@code FLOOR}, the default, or {@code CEILING}),
 * {@code factor} ({@code near} and {@code y} in {@code [0, 2]}, default {@code 1}), {@code scale} ({@code far} and
 * {@code near}, frame pixels per texel above {@code 0}, default {@code 1}), {@code x}, {@code y} and {@code anchor}
 * (as above; a plane is placed by its top row), {@code drift} (pixels per second of the near edge, default
 * {@code 0}), {@code vanishing} (pixels from the left edge of the plane, default the center of its width),
 * {@code width} (pixels, at least {@code 1}, default the width of the frame of each render) and {@code layer};</li>
 * <li>{@code comment}: documentation, at any level.</li>
 * </ul>
 *
 * <p>
 * Any other field is an error. Every error is a {@link DefinitionException} giving the key of the file, the line, the
 * column and the JSON path of the faulty value and the field ({@code parallax.factor.x}): a value out of its range, an
 * unknown member, a name missing or given twice, a {@code follow} with {@code factor.x} or naming no plane, a missing
 * image. Threads: any thread; the loader keeps no state, holds no stream once it returns and returns an immutable
 * definition. The images are loaded by the {@link Background} built from it.
 * </p>
 *
 * @since 11.0.0
 */
public final class BackgroundLoader
{
    /** Format of a background file. */
    public static final String FORMAT = "lionengine.background";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /**
     * Returns the schema of the root of a background file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return BackgroundSchema.SCHEMA;
    }

    /**
     * Loads a definition with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the definition is read from (never {@code null}).
     * @param key The resource key of the background file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is not valid: JSON, format, version, an unknown, wrongly typed or refused
     *             field, or a rule between members.
     */
    public static BackgroundDefinition load(Resources resources, ResourceKey key)
    {
        return load(resources, key, new JsonReader());
    }

    /**
     * Loads a definition with a JSON reader of chosen limits.
     *
     * @param resources The resources the definition is read from (never {@code null}).
     * @param key The resource key of the background file (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is not valid: JSON, format, version, an unknown, wrongly typed or refused
     *             field, or a rule between members.
     */
    public static BackgroundDefinition load(Resources resources, ResourceKey key, JsonReader reader)
    {
        ImageCache.checkNotNull(resources, "Resources");
        ImageCache.checkNotNull(key, "Key");
        ImageCache.checkNotNull(reader, "Reader");
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        final JsonObject root = reader.read(bytes, key.path()).asObject();
        return BackgroundDefinitionFile.read(root);
    }

    /**
     * Private constructor.
     */
    private BackgroundLoader()
    {
        throw new UnsupportedOperationException();
    }
}
