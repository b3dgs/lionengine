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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The packaged files of {@link PlatformGameExample}: its level and images, and the sounds of the audio examples.
 */
final class HillsFiles
{
    /** The level. */
    static final ResourceKey LEVEL = new ResourceKey("composition/hills/hills.tmj");
    /** The sky image. */
    static final ResourceKey SKY = new ResourceKey("composition/hills/sky.png");
    /** The ridge image. */
    static final ResourceKey RIDGE = new ResourceKey("composition/hills/ridge.png");
    /** The hero image. */
    static final ResourceKey HERO = new ResourceKey("composition/hills/hero.png");
    /** The jump sound. */
    static final ResourceKey JUMP = new ResourceKey("audio/sounds/chime.wav");
    /** The music. */
    static final ResourceKey MUSIC = new ResourceKey("audio/sounds/music.ogg");
    /** The root of the keys: the package of the examples. */
    private static final String ROOT = "com/b3dgs/lionengine/examples";

    /**
     * Creates the resources over the class path.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return new Resources(new ClassPathProvider(HillsFiles.class.getClassLoader(), ROOT));
    }

    /**
     * Private constructor.
     */
    private HillsFiles()
    {
        throw new UnsupportedOperationException();
    }
}
