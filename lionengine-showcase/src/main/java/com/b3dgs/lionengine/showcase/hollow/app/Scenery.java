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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.PropKind;

/**
 * Draws what stands on the ground of the hollow beside its tiles: the shadows, the trees, the barrels and the fires
 * (ADR-0188). The water shimmers by itself: its tiles are animated tiles of the tileset, advanced with the level in
 * game time ({@link Level#update(double)}, ADR-0268).
 *
 * <p>
 * The shadows and what is left of a broken barrel lie on the ground, under whoever walks there. A tree, a
 * barrel or a fire stands: {@link View} draws it among the fighters, from the farthest to the nearest, so that the
 * soldier walks behind the leaves of a tree and in front of its trunk. A tree in leaf the soldier stands behind is
 * drawn half clear, so that the player still sees it: it fades to and from clear in {@value #FADE} s, not at once.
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
    static final float CLEAR = 0.5F;
    /** Time a tree takes to go from solid to clear, and back, in seconds. */
    static final double FADE = 0.25;
    /** Longest time a frame moves a fade by, in seconds: a pause or a new hunt does not jump it. */
    private static final double LONGEST = 0.1;
    /** Opacity of a shadow. */
    private static final float SHADE = 0.7F;
    /** Multiplier of the column in the pick of what a cell shows. */
    private static final int MIX_X = 7;
    /** Multiplier of the row in the pick of what a cell shows. */
    private static final int MIX_Y = 13;

    /** The assets. */
    private final Assets assets;
    /** The brush. */
    private final Brush brush;
    /** The opacity of each prop, which a tree fades. */
    private float[] opacities = new float[0];
    /** The time of the last frame, in seconds. */
    private double lastClock;
    /** The time the fades move by in the frame, in seconds. */
    private double elapsed;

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
     * Draws what lies on the ground: the shadow of every standing prop and what is left of the broken barrels.
     *
     * @param field The ground of the hunt.
     */
    void renderGround(Field field)
    {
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
     * Moves the opacity of a tree toward its target by the time of a frame: it goes from solid to clear, or back, in
     * {@value #FADE} s.
     *
     * @param opacity The opacity now, from {@link #CLEAR} to {@code 1}.
     * @param clear {@code true} if the soldier stands behind the tree, which fades toward {@link #CLEAR}.
     * @param seconds The time, in seconds, not negative.
     * @return The opacity, from {@link #CLEAR} to {@code 1}.
     */
    static float fadeOpacity(float opacity, boolean clear, double seconds)
    {
        final double step = seconds / FADE * (1.0 - CLEAR);
        final double result;
        if (clear)
        {
            result = Math.max(CLEAR, opacity - step);
        }
        else
        {
            result = Math.min(1.0, opacity + step);
        }
        return (float) result;
    }

    /**
     * Starts a frame of the props: measures the time the fades of the trees move by.
     *
     * @param count The count of props.
     * @param clock The time the rules ran, in seconds.
     */
    void begin(int count, double clock)
    {
        if (opacities.length != count)
        {
            opacities = new float[count];
            Arrays.fill(opacities, 1.0F);
        }
        elapsed = clock < lastClock ? 0.0 : Math.min(LONGEST, clock - lastClock);
        lastClock = clock;
    }

    /**
     * Returns the opacity a prop is drawn with.
     *
     * @param index The prop.
     * @return The opacity, from {@link #CLEAR} to {@code 1}; {@code 1} for what is not a tree.
     */
    float getOpacity(int index)
    {
        return index < opacities.length ? opacities[index] : 1.0F;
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
                                    advance(index, soldierY > y && soldierY < y + LEAVES_HEIGHT
                                                  && Math.abs(soldierX - x) < LEAVES_WIDTH));
            default -> renderTree(x, foot, DEAD + pick, 1.0F);
        }
    }

    /**
     * Fades a tree toward or away from clear, for the time of the frame.
     *
     * @param index The prop.
     * @param clear {@code true} if the soldier stands behind it.
     * @return Its opacity, from {@link #CLEAR} to {@code 1}.
     */
    float advance(int index, boolean clear)
    {
        if (index < opacities.length)
        {
            opacities[index] = fadeOpacity(opacities[index], clear, elapsed);
            return opacities[index];
        }
        return clear ? CLEAR : 1.0F;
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
     * @param opacity Its opacity.
     */
    private void renderTree(double x, double foot, int cell, float opacity)
    {
        final SpriteSheet sheet = assets.getTrees();
        brush.draw(sheet, sheet.getImage(), cell, x, foot).alpha(opacity).layer(View.ACTOR_LAYER);
    }
}
