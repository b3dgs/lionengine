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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Draws what stands on the ground of the hollow beside its tiles: the shimmer of the water, the shadows, the trees,
 * the barrels and the fires (ADR-0188).
 *
 * <p>
 * The shimmer, the shadows and what is left of a broken barrel lie on the ground, under whoever walks there. A tree, a
 * barrel or a fire stands: {@link View} draws it among the fighters, from the farthest to the nearest, so that the
 * soldier walks behind the leaves of a tree and in front of its trunk. A tree in leaf the soldier stands behind is
 * drawn half clear, so that the player still sees it.
 * </p>
 */
final class Scenery
{
    /** Cell of the wide shadow, of a tree. */
    static final int SHADOW_WIDE = 0;
    /** Cell of the middle shadow, of a barrel. */
    static final int SHADOW_MIDDLE = 1;
    /** Cell of the small shadow, of an item or an arrow. */
    static final int SHADOW_SMALL = 2;
    /** Animation of the shimmer of the water. */
    private static final String SHIMMER = "shimmer";
    /** Animation of a fire. */
    private static final String BURN = "burn";
    /** Cell of a standing barrel. */
    private static final int BARREL = 0;
    /** Cell of a broken barrel. */
    private static final int BROKEN = 1;
    /** First cell of the dead trees, after the trees in leaf. */
    private static final int DEAD = 2;
    /** How far out of the frame a prop is still drawn, in meters: the height of a tree. */
    private static final double MARGIN = 3.2;
    /** Half of the width of the leaves of a tree, in meters. */
    private static final double LEAVES_WIDTH = 0.95;
    /** Height of the leaves of a tree above its cell, in meters. */
    private static final double LEAVES_HEIGHT = 2.4;
    /** Opacity of a tree the soldier stands behind. */
    private static final float CLEAR = 0.5F;
    /** Opacity of a shadow. */
    private static final float SHADE = 0.7F;
    /** Middle of a cell, from its corner, in meters. */
    private static final double MIDDLE = 0.5;
    /** Multiplier of the column in the pick of what a cell shows. */
    private static final int MIX_X = 7;
    /** Multiplier of the row in the pick of what a cell shows. */
    private static final int MIX_Y = 13;

    /** The assets. */
    private final Assets assets;
    /** The brush. */
    private final Brush brush;

    /**
     * Creates the scenery.
     *
     * @param assets The assets.
     * @param brush The brush of the view.
     */
    Scenery(Assets assets, Brush brush)
    {
        this.assets = assets;
        this.brush = brush;
    }

    /**
     * Draws what lies on the ground: the shimmer of the water in the frame, then the shadow of every standing prop
     * and what is left of the broken barrels.
     *
     * @param level The level.
     * @param field The ground of the hunt.
     * @param clock The time the rules ran, in seconds.
     */
    void renderGround(Level level, Field field, double clock)
    {
        renderWater(level.getThings(), clock);
        final SpriteSheet shadows = assets.getShadows();
        final SpriteSheet props = assets.getProps();
        for (int i = 0; i < field.getCount(); i++)
        {
            final double x = field.getX(i);
            final double y = field.getY(i) - Field.FOOT;
            final PropKind kind = field.getKind(i);
            if (brush.isNear(x, y, MARGIN) && kind.isStanding())
            {
                if (field.isBroken(i))
                {
                    brush.draw(props, props.getImage(), BROKEN, x, y).layer(View.THING_LAYER);
                }
                else
                {
                    final int cell = kind == PropKind.BARREL ? SHADOW_MIDDLE : SHADOW_WIDE;
                    brush.drawCentered(shadows, cell, x, y).alpha(SHADE).layer(View.THING_LAYER);
                }
            }
        }
    }

    /**
     * Draws the shimmer over the water cells of the frame, each a moment after its neighbor.
     *
     * @param things The layer of the things, which holds the water.
     * @param clock The time the rules ran, in seconds.
     */
    private void renderWater(TileMap things, double clock)
    {
        final SpriteSheet sheet = assets.getRipples();
        final Animation shimmer = sheet.getAnimation(SHIMMER);
        final double period = shimmer.getFrameDuration(0);
        final double scale = brush.getScale();
        final int firstX = Math.max(0, (int) Math.floor(brush.getPixelX() / scale));
        final int firstY = Math.max(0, (int) Math.floor(brush.getPixelY() / scale));
        final int lastX = Math.min(things.getWidth() - 1, firstX + (int) Math.ceil(Game.WIDTH / scale));
        final int lastY = Math.min(things.getHeight() - 1, firstY + (int) Math.ceil(Game.HEIGHT / scale));
        for (int y = firstY; y <= lastY; y++)
        {
            for (int x = firstX; x <= lastX; x++)
            {
                if (!things.isEmpty(x, y) && Tiles.isWater(things.get(x, y)))
                {
                    final int cell = Brush.frame(shimmer, clock + (x * MIX_X + y * MIX_Y) * period);
                    brush.drawCentered(sheet, cell, x + MIDDLE, y + MIDDLE).layer(View.THING_LAYER);
                }
            }
        }
    }

    /**
     * Draws a standing prop: a tree, a barrel not broken, or a fire.
     *
     * @param field The ground of the hunt.
     * @param index The prop.
     * @param soldierX The horizontal coordinate of the soldier, in meters.
     * @param soldierY The vertical coordinate of the soldier, in meters.
     * @param clock The time the rules ran, in seconds.
     */
    void renderProp(Field field, int index, double soldierX, double soldierY, double clock)
    {
        final double x = field.getX(index);
        final double y = field.getY(index);
        final double foot = y - Field.FOOT;
        if (!brush.isNear(x, foot, MARGIN) || field.isBroken(index))
        {
            return;
        }
        final int pick = ((int) x * MIX_X + (int) y * MIX_Y) % 2;
        switch (field.getKind(index))
        {
            case FIRE -> renderFire(x, foot, pick, clock);
            case BARREL -> brush.draw(assets.getProps(), assets.getProps().getImage(), BARREL, x, foot)
                                .layer(View.ACTOR_LAYER);
            case TREE -> renderTree(x,
                                    foot,
                                    pick,
                                    soldierY > y && soldierY < y + LEAVES_HEIGHT
                                          && Math.abs(soldierX - x) < LEAVES_WIDTH);
            default -> renderTree(x, foot, DEAD + pick, false);
        }
    }

    /**
     * Draws a fire.
     *
     * @param x The horizontal coordinate of its foot, in meters.
     * @param foot The vertical coordinate of its foot, in meters.
     * @param pick {@code 1} for a fire that burns a frame ahead of the others.
     * @param clock The time the rules ran, in seconds.
     */
    private void renderFire(double x, double foot, int pick, double clock)
    {
        final SpriteSheet sheet = assets.getFire();
        final Animation burn = sheet.getAnimation(BURN);
        final double shift = pick * burn.getFrameDuration(0);
        brush.draw(sheet, sheet.getImage(), Brush.frame(burn, clock + shift), x, foot).layer(View.ACTOR_LAYER);
    }

    /**
     * Draws a tree.
     *
     * @param x The horizontal coordinate of its foot, in meters.
     * @param foot The vertical coordinate of its foot, in meters.
     * @param cell Its cell in the sheet of the trees.
     * @param clear {@code true} for a tree in leaf the soldier stands behind.
     */
    private void renderTree(double x, double foot, int cell, boolean clear)
    {
        final SpriteSheet sheet = assets.getTrees();
        brush.draw(sheet, sheet.getImage(), cell, x, foot).alpha(clear ? CLEAR : 1.0F).layer(View.ACTOR_LAYER);
    }
}
