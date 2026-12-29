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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The night over the hollow: the moon dims the world, the lantern of the soldier and the fires light it, and the walls,
 * the cliffs, the trees, the barrels and the walkers cast their shadows (ADR-0619).
 *
 * <p>
 * It is one lighting stage under the zoomed viewport of the world, after its last layer: the weather, the display and
 * the inventory screen are drawn over it, unlit. A lightning shows the whole hollow for its time.
 * </p>
 *
 * <p>
 * The hollow is seen from above and from the south, its walls and its props drawn upright. A shape that stops the light
 * therefore covers the whole picture of a thing, not only its foot: a solid is lit itself and its shadow starts behind
 * it, so no picture is cut by its own shadow. The lantern hangs inside the shape of the soldier, which casts a shadow
 * from the fires only. The borders of the walls and the cliffs are read once a level; what is low, a rock, a grave or a
 * fence, casts none.
 * </p>
 */
final class Night
{
    /** Light of the moon. */
    static final int MOON = 0x6674A6;
    /** Color of the lantern. */
    private static final int LANTERN = 0xFFD8A0;
    /** Radius of the light of the lantern, in meters. */
    private static final double LANTERN_RADIUS = 7.5;
    /** Strength of the lantern. */
    private static final float LANTERN_STRENGTH = 1.2F;
    /** Height of the lantern over the feet of the soldier, in meters. */
    private static final double LANTERN_HEIGHT = 0.5;
    /** Color of a fire. */
    private static final int FLAME = 0xFF8C3C;
    /** Radius of the light of a fire, in meters. */
    private static final double FLAME_RADIUS = 6.0;
    /** Mean strength of a fire. */
    private static final double FLAME_STRENGTH = 1.3;
    /** Height of the light of a fire over its foot, in meters. */
    private static final double FLAME_HEIGHT = 0.4;
    /** Half of the length of the flames, in meters: the softness of the shadows. */
    private static final double FLAME_SIZE = 0.12;
    /** Largest change of the strength of a fire by each of its two waves. */
    private static final double FLICKER = 0.07;
    /** Speed of the slow wave of a fire, in radians per second. */
    private static final double SLOW = 7.3;
    /** Speed of the fast wave of a fire, in radians per second. */
    private static final double FAST = 17.9;
    /** Shift between two fires, in radians. */
    private static final double SHIFT = 1.7;
    /** How far out of the frame a shape still casts a shadow in it, in meters: the reach of the farthest light. */
    private static final double MARGIN = 7.5;
    /** Number of bits of a color channel. */
    private static final int CHANNEL = 8;
    /** Number of bits of the red channel shift. */
    private static final int RED = 16;
    /** Largest value of a color channel. */
    private static final int WHITE = 0xFF;

    /** Outline of a tree from its foot, in pixels, Y down: its trunk, then its top. */
    private static final double[] TREE_OUTLINE =
    {
        -5.0, 2.0, -5.0, -26.0, -26.0, -34.0, -28.0, -62.0, -12.0, -84.0, 12.0, -84.0, 28.0, -62.0, 26.0, -34.0,
        5.0, -26.0, 5.0, 2.0
    };
    /** Outline of a barrel from its foot, in pixels, Y down. */
    private static final double[] BARREL_OUTLINE =
    {
        -8.0, 2.0, -8.0, -18.0, 8.0, -18.0, 8.0, 2.0
    };
    /** Outline of a walker from its feet, in pixels, Y down. */
    private static final double[] WALKER_OUTLINE =
    {
        -6.0, 1.0, -9.0, -18.0, -6.0, -33.0, 6.0, -33.0, 9.0, -18.0, 6.0, 1.0
    };
    /** Outline of a troll from its feet, in pixels, Y down. */
    private static final double[] TROLL_OUTLINE =
    {
        -10.0, 1.0, -17.0, -26.0, -10.0, -47.0, 10.0, -47.0, 17.0, -26.0, 10.0, 1.0
    };

    /** The command buffer. */
    private final CommandBuffer commands;
    /** The brush of the view. */
    private final Brush brush;
    /** The border of the walls and the cliffs, from the bottom-left corner of the map. */
    private final Occluder walls = new Occluder();
    /** A tree, from its foot. */
    private final Occluder tree = new Occluder();
    /** A barrel, from its foot. */
    private final Occluder barrel = new Occluder();
    /** A walker, from its feet. */
    private final Occluder walker = new Occluder();
    /** A troll, from its feet. */
    private final Occluder troll = new Occluder();
    /** The level whose borders are read, {@code null} before the first one. */
    private Level bounded;

    /**
     * Creates the night.
     *
     * @param commands The command buffer.
     * @param brush The brush of the view.
     */
    Night(CommandBuffer commands, Brush brush)
    {
        this.commands = commands;
        this.brush = brush;
        tree.addOutline(TREE_OUTLINE);
        barrel.addOutline(BARREL_OUTLINE);
        walker.addOutline(WALKER_OUTLINE);
        troll.addOutline(TROLL_OUTLINE);
    }

    /**
     * Lights the world drawn so far, as the frame of the brush shows it.
     *
     * @param stage The rules.
     * @param flash The light of a lightning, from {@code 0} to {@code 1}.
     */
    void render(Stage stage, double flash)
    {
        final Level level = stage.getLevel();
        final Realm realm = stage.getRealm();
        final Field field = realm.getField();
        if (level != bounded)
        {
            bound(level);
            bounded = level;
        }
        commands.setViewport(brush.getViewport());
        commands.lighting(View.EFFECT_LAYER, brighten(MOON, flash));
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        final double feet = View.getFeet(soldier, brush.getAlpha());
        commands.light(brush.screenX(soldier.getX(brush.getAlpha())),
                       brush.screenY(feet + LANTERN_HEIGHT),
                       pixels(LANTERN_RADIUS),
                       LANTERN,
                       LANTERN_STRENGTH);
        commands.occluder(walls, brush.screenX(0.0), brush.screenY(0.0));
        for (int i = 0; i < field.getCount(); i++)
        {
            renderProp(field, i, stage.getClock());
        }
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            shade(realm, id, realm.getMonster(id).getKind() == Kind.TROLL ? troll : walker);
        }
        shade(realm, realm.getSoldier(), walker);
        commands.resetViewport();
    }

    /**
     * Gives the light of a fire, or the shape of a prop which stands.
     *
     * @param field The ground of the hunt.
     * @param index The prop.
     * @param clock The time the rules ran, in seconds.
     */
    private void renderProp(Field field, int index, double clock)
    {
        final double x = field.getX(index);
        final double foot = field.getY(index) - Field.FOOT;
        if (brush.isNear(x, foot, MARGIN) && !field.isBroken(index))
        {
            if (field.getKind(index) == PropKind.FIRE)
            {
                final double wave = Math.sin(clock * SLOW + index * SHIFT) + Math.sin(clock * FAST + index * SHIFT);
                commands.light(brush.screenX(x),
                               brush.screenY(foot + FLAME_HEIGHT),
                               pixels(FLAME_RADIUS),
                               FLAME,
                               (float) (FLAME_STRENGTH + wave * FLICKER))
                        .lightSize(pixels(FLAME_SIZE));
            }
            else
            {
                final Occluder shape = field.getKind(index) == PropKind.BARREL ? barrel : tree;
                commands.occluder(shape, brush.screenX(x), brush.screenY(foot));
            }
        }
    }

    /**
     * Gives the shape of a walker, unless it is dead.
     *
     * @param realm The objects.
     * @param id The walker.
     * @param shape Its shape.
     */
    private void shade(Realm realm, long id, Occluder shape)
    {
        final Transformable position = realm.getPosition(id);
        final double x = position.getX(brush.getAlpha());
        final double feet = View.getFeet(position, brush.getAlpha());
        if (!realm.getFighter(id).isDead() && brush.isNear(x, feet, MARGIN))
        {
            commands.occluder(shape, brush.screenX(x), brush.screenY(feet));
        }
    }

    /**
     * Turns a length into pixels of the map.
     *
     * @param meters The length, in meters.
     * @return The length, in pixels.
     */
    private float pixels(double meters)
    {
        return (float) (meters * brush.getScale());
    }

    /**
     * Brings a color toward white.
     *
     * @param color The color, {@code 0xRRGGBB}.
     * @param part How far, from {@code 0} to {@code 1}.
     * @return The color.
     */
    static int brighten(int color, double part)
    {
        int result = 0;
        for (int shift = RED; shift >= 0; shift -= CHANNEL)
        {
            final int channel = color >> shift & WHITE;
            result |= channel + (int) ((WHITE - channel) * part) << shift;
        }
        return result;
    }

    /**
     * Reads the borders of the walls and the cliffs of a level: a border has the wall on its right.
     *
     * @param level The level.
     */
    private void bound(Level level)
    {
        walls.clear();
        final double size = brush.getScale();
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                if (level.isWall(x, y))
                {
                    border(level, x, y, size);
                }
            }
        }
    }

    /**
     * Adds the borders of a wall with the cells beside it that hold none.
     *
     * @param level The level.
     * @param x The column.
     * @param y The row, from the bottom.
     * @param size The side of a tile, in pixels.
     */
    private void border(Level level, int x, int y, double size)
    {
        final double left = x * size;
        final double right = left + size;
        final double bottom = -y * size;
        final double top = bottom - size;
        if (!level.isWall(x, y + 1))
        {
            walls.addFace(left, top, right, top);
        }
        if (!level.isWall(x, y - 1))
        {
            walls.addFace(right, bottom, left, bottom);
        }
        if (!level.isWall(x + 1, y))
        {
            walls.addFace(right, top, right, bottom);
        }
        if (!level.isWall(x - 1, y))
        {
            walls.addFace(left, bottom, left, top);
        }
    }
}
