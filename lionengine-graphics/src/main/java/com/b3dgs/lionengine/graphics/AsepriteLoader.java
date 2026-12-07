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
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads the sprite sheets Aseprite exports, a JSON data file beside its sheet image, into a {@link SheetGroup} as
 * frame sheets with their tags as animations (ADR-0228 decision 5, ADR-0240, REQ-ATLAS-004).
 *
 * <p>
 * The data file is the JSON Aseprite writes with its sheet (Export Sprite Sheet, or {@code --data} on the command
 * line), in the hash form ({@code frames} an object whose members are the frames, keyed by file name) or the array
 * form ({@code frames} an array of frames, each with its {@code filename}). What is read:
 * </p>
 *
 * <ul>
 * <li>{@code frames}: the frames in the order of the file, at least one, cell {@code i} of the sheet being frame
 * {@code i}; each with {@code frame} ({@code x}, {@code y}, {@code w}, {@code h}: its rectangle in the image, inside
 * {@code meta.size}), {@code spriteSourceSize} ({@code x}, {@code y}: its offset in the full frame, trimmed or not;
 * {@code w}, {@code h}: equal to those of {@code frame}), {@code sourceSize} ({@code w}, {@code h}: the full frame
 * size, the same for every frame), {@code duration} (milliseconds, positive, read as seconds) and {@code rotated}
 * (optional, {@code false}: a rotated frame is refused);</li>
 * <li>{@code meta.image}: the file name of the sheet image, resolved beside the data file (required);</li>
 * <li>{@code meta.size}: the size of the image ({@code w}, {@code h}), which the loaded image must have;</li>
 * <li>{@code meta.frameTags} (optional): each tag a named animation of the sheet
 * ({@link SpriteSheet#getAnimation(String)}), its name unique and not empty, its frames {@code from} to {@code to}
 * (indices of the frames, inclusive) played with the duration of each frame; {@code direction} {@code forward} (from
 * {@code from} to {@code to}, {@link AnimationLoop#LOOP}), {@code reverse} (from {@code to} to {@code from},
 * {@link AnimationLoop#LOOP}), {@code pingpong} (from {@code from}, {@link AnimationLoop#PING_PONG}) or
 * {@code pingpong_reverse} (from {@code to}, {@link AnimationLoop#PING_PONG}); an optional {@code repeat}, the number
 * of passes Aseprite plays (a string of a positive integer as Aseprite writes it, or an integer; {@code 0} or absent:
 * endless), unrolled into the frames of one {@link AnimationLoop#ONCE} animation, a ping-pong pass not repeating the
 * frame where the previous pass turned (pingpong from 0 to 2, repeat 2: frames 0, 1, 2, 1, 0);</li>
 * <li>{@code meta.slices} (optional): the pivot of the frames is the {@code pivot} of the first slice key that has
 * one, in the order of the file, plus the top-left corner of the {@code bounds} of that key, in pixels from the
 * top-left corner of the full frame; without one the pivot is the center of the full frame.</li>
 * </ul>
 *
 * <p>
 * Any other field (the {@code filename}, {@code trimmed}, {@code meta.app}, {@code meta.version},
 * {@code meta.format}, {@code meta.scale}, {@code meta.layers}, the colors and user data of tags and slices, the
 * other slice keys) is ignored, so the exports of later Aseprite versions are read too. Every field read is checked:
 * every mistake is a {@link DefinitionException} giving the key of the file, the line, the column, the JSON path of
 * the faulty value and its field, before the sheet enters the group, so a failed load adds nothing and caches
 * nothing. The {@code .aseprite} file itself is not read (ADR-0228 decision 8).
 * </p>
 *
 * <p>
 * The sheet is added to the group under the key of its data file. Threads: {@link #load(SheetGroup, ResourceKey)}
 * runs on the runtime thread, like the group; the loader keeps no state between loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class AsepriteLoader
{
    /** The resources the data files are read from. */
    private final Resources resources;
    /** The JSON reader. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the data files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public AsepriteLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the data files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public AsepriteLoader(Resources resources, JsonReader reader)
    {
        super();

        ImageCache.checkNotNull(resources, "Resources");
        ImageCache.checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads a sheet from the data file Aseprite exported and adds it to a group, under the key of the file.
     *
     * @param group The group receiving the sheet (never {@code null}).
     * @param key The resource key of the data file, also the id of the sheet (never {@code null}).
     * @return The frame sheet, with the tags as animations, also returned by {@code group.get(key)}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the key is already an id of the group, if the group handle is released, if the
     *             image would exceed the limit of the cache, or if called on another thread than the owner of the
     *             cache.
     * @throws ResourceException If the data file or its image is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the data file is not valid: JSON, a missing or invalid field, a rotated frame, a
     *             frame outside {@code meta.size}, an unknown direction, a tag outside the frames, or an image of
     *             another size than {@code meta.size}.
     * @throws ImageDecodingException If the image cannot be decoded.
     */
    public SpriteSheet load(SheetGroup group, ResourceKey key)
    {
        ImageCache.checkNotNull(group, "Group");
        ImageCache.checkNotNull(key, "Key");
        group.checkUsable();
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        final JsonObject root = reader.read(bytes, key.path()).asObject();
        final AsepriteDefinition definition = new AsepriteDefinition(key, root);
        return group.add(key,
                         definition.getImage(),
                         definition.getFrames(),
                         definition.getPivotX(),
                         definition.getPivotY(),
                         definition);
    }
}
