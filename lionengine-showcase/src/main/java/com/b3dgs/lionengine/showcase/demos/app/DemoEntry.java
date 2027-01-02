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
package com.b3dgs.lionengine.showcase.demos.app;

import java.util.Locale;

import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoFactory;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.background.Backgrounds;
import com.b3dgs.lionengine.showcase.demos.colonnade.ColonnadeDemo;
import com.b3dgs.lionengine.showcase.demos.effect.Effects;
import com.b3dgs.lionengine.showcase.demos.physics.Movements;
import com.b3dgs.lionengine.showcase.demos.sprite.Sprites;
import com.b3dgs.lionengine.showcase.demos.system.Systems;
import com.b3dgs.lionengine.showcase.demos.world.Worlds;

/**
 * The demos, in the order of the menu: one capability of the engine each (ADR-0642).
 *
 * <p>
 * A new demo is a constant here, its class in the package of its family, and its texts in the strings files: its name,
 * its explanation and, when it has them, the names of its two actions.
 * </p>
 */
public enum DemoEntry
{
    /** Layers that follow parts of the scroll. */
    PARALLAX(DemoFamily.BACKGROUNDS, Backgrounds.PARALLAX),
    /** Colors that change at each line. */
    COPPER(DemoFamily.BACKGROUNDS, Backgrounds.COPPER),
    /** Lines moved and mirrored. */
    WATER(DemoFamily.BACKGROUNDS, Backgrounds.WATER),
    /** Planes whose rows have their own scale. */
    PERSPECTIVE(DemoFamily.BACKGROUNDS, Backgrounds.PERSPECTIVE),
    /** Moonlit Colonnade: sprites in depth. */
    COLONNADE(DemoFamily.BACKGROUNDS, ColonnadeDemo::new),
    /** The cycle of the day. */
    DAYTIME(DemoFamily.BACKGROUNDS, Backgrounds.DAYTIME),
    /** Lights and cast shadows. */
    LIGHTS(DemoFamily.EFFECTS, Effects.LIGHTS),
    /** Normal maps. */
    RELIEF(DemoFamily.EFFECTS, Effects.RELIEF),
    /** Particle emitters. */
    PARTICLES(DemoFamily.EFFECTS, Effects.PARTICLES),
    /** Rain and snow. */
    WEATHER(DemoFamily.EFFECTS, Effects.WEATHER),
    /** Shaders on one sprite. */
    SHADERS(DemoFamily.EFFECTS, Effects.SHADERS),
    /** Filters on a part of the frame and on the output. */
    FILTERS(DemoFamily.EFFECTS, Effects.FILTERS),
    /** Two thousand walkers. */
    CROWD(DemoFamily.SPRITES, Sprites.CROWD),
    /** A figure held by bones. */
    SKELETON(DemoFamily.SPRITES, Sprites.SKELETON),
    /** One image in many colors. */
    COLORS(DemoFamily.SPRITES, Sprites.COLORS),
    /** Images bent by triangles. */
    MESHES(DemoFamily.SPRITES, Sprites.MESHES),
    /** A texture drawn into. */
    TARGET(DemoFamily.SPRITES, Sprites.TARGET),
    /** Fonts and scripts. */
    TEXT(DemoFamily.SPRITES, Sprites.TEXT),
    /** Tiles that join. */
    TILES(DemoFamily.WORLD, Worlds.TILES),
    /** A map seen from a corner. */
    ISOMETRIC(DemoFamily.WORLD, Worlds.ISOMETRIC),
    /** A map of hexagons. */
    HEXAGONS(DemoFamily.WORLD, Worlds.HEXAGONS),
    /** Zoom, turn and shake. */
    CAMERA(DemoFamily.WORLD, Worlds.CAMERA),
    /** Several views of one map. */
    SPLIT(DemoFamily.WORLD, Worlds.SPLIT),
    /** The view of a developer. */
    DEBUG(DemoFamily.WORLD, Worlds.DEBUG),
    /** Slopes, lifts and crates. */
    PLATFORMS(DemoFamily.PHYSICS, Movements.PLATFORMS),
    /** Bodies with a weight. */
    BODIES(DemoFamily.PHYSICS, Movements.BODIES),
    /** Hinges, a spring and a motor. */
    ROPES(DemoFamily.PHYSICS, Movements.ROPES),
    /** The way of a crowd. */
    PATHS(DemoFamily.PHYSICS, Movements.PATHS),
    /** A school of fish. */
    FLOCK(DemoFamily.PHYSICS, Movements.FLOCK),
    /** The rays of an eye. */
    SIGHT(DemoFamily.PHYSICS, Movements.SIGHT),
    /** The widgets of a menu. */
    WIDGETS(DemoFamily.SYSTEMS, Systems.WIDGETS),
    /** The keys and the gamepads. */
    INPUT(DemoFamily.SYSTEMS, Systems.INPUT),
    /** Sounds with a place. */
    SOUND(DemoFamily.SYSTEMS, Systems.SOUND),
    /** Moves over a time. */
    TWEENS(DemoFamily.SYSTEMS, Systems.TWEENS),
    /** A flight played again. */
    REPLAY(DemoFamily.SYSTEMS, Systems.REPLAY),
    /** Two computers. */
    NETWORK(DemoFamily.SYSTEMS, Systems.NETWORK);

    /** Key of the name of the demo. */
    private final String key = "demo." + name().toLowerCase(Locale.ROOT);
    /** Key of the explanation. */
    private final String textKey = key + ".text";
    /** Key of the first action. */
    private final String firstKey = key + ".first";
    /** Key of the second action. */
    private final String secondKey = key + ".second";
    /** The family. */
    private final DemoFamily family;
    /** What creates the demo. */
    private final DemoFactory factory;

    /**
     * Creates an entry.
     *
     * @param family The family.
     * @param factory What creates the demo.
     */
    DemoEntry(DemoFamily family, DemoFactory factory)
    {
        this.family = family;
        this.factory = factory;
    }

    /**
     * Returns the family.
     *
     * @return The family.
     */
    DemoFamily getFamily()
    {
        return family;
    }

    /**
     * Returns the key of the name of the demo.
     *
     * @return The key.
     */
    String getKey()
    {
        return key;
    }

    /**
     * Returns the key of the explanation.
     *
     * @return The key.
     */
    String getTextKey()
    {
        return textKey;
    }

    /**
     * Returns the key of the first action, which the strings files have when the demo has the action.
     *
     * @return The key.
     */
    String getFirstKey()
    {
        return firstKey;
    }

    /**
     * Returns the key of the second action, which the strings files have when the demo has the action.
     *
     * @return The key.
     */
    String getSecondKey()
    {
        return secondKey;
    }

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     * @return The demo.
     */
    Demo create(DemoKit kit)
    {
        return factory.create(kit);
    }
}
