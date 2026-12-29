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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonPicture;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Technique;

/**
 * The light on what a soldier holds: its weapon burns in the color of its army from the start of a special blow to its
 * end, brightest at the contact; it flashes white when a counterattack starts; and a star twinkles on the shield, or on
 * the weapon, while a counterattack is open.
 *
 * <p>
 * The light is the picture of the weapon turned toward its color by {@link GameShader#FLASH}, drawn around the weapon
 * then over it (ADR-0599).
 * </p>
 */
final class Glow
{
    /** Light of a special blow at the start of its windup. */
    private static final double FIRST = 0.45;
    /** Light at the end of the windup. */
    private static final double CHARGED = 0.8;
    /** How far the light goes around the weapon, in meters, at its brightest. */
    private static final double SPREAD = 0.045;
    /** Opacity of the light around the weapon. */
    private static final double AROUND = 0.55;
    /** Opacity of the light over the weapon. */
    private static final double OVER = 0.6;
    /** Time the weapon flashes at the start of a counterattack, in seconds. */
    private static final double FLICK_TIME = 0.16;
    /** Turn of the twinkle, in degrees a second. */
    private static final double TWINKLE = 900.0;
    /** Scale of the star. */
    private static final double STAR_SCALE = 2.2;
    /** Place of the star on a weapon, from the hand, in meters. */
    private static final double ON_BLADE = 0.65;
    /** Place of the star over the middle of a shield, in meters. */
    private static final double ON_SHIELD = 0.12;
    /** Frame of the open star. */
    private static final int OPEN = 1;

    /** Lights of a special blow, by army. */
    private static final int[] LIGHTS =
    {
        0xFF5A1E, 0x46D2FF
    };
    /** Light of a counterattack. */
    private static final int WHITE = 0xFFFFFF;
    /** How much of its colors the weapon loses in a light. */
    private static final float SHARE = 0.75F;

    /** Files. */
    private final Art art;
    /** The weapon in the light of its army. */
    private final Material lit = GameShader.FLASH.createMaterial(WHITE, SHARE);
    /** The weapon in the light of a counterattack. */
    private final Material flash = GameShader.FLASH.createMaterial(WHITE, SHARE);
    /** Light of a special blow, from 0 to 1. */
    private double light;
    /** Time left to the flash of a counterattack. */
    private double flick;
    /** Light of the star, from 0 to 1. */
    private double star;
    /** Turn of the twinkle, in degrees. */
    private double turn;
    /** Special blow whose strike goes on, {@code null} for none. */
    private Combo striking;
    /** Special blow whose strike ends in this step, {@code null} for none. */
    private Combo slam;

    /**
     * Creates the light.
     *
     * @param art The files.
     */
    Glow(Art art)
    {
        this.art = art;
    }

    /**
     * Puts the light out.
     */
    void clear()
    {
        light = 0.0;
        flick = 0.0;
        star = 0.0;
        turn = 0.0;
        striking = null;
        slam = null;
    }

    /**
     * Flashes the weapon: a counterattack starts.
     */
    void flick()
    {
        flick = FLICK_TIME;
    }

    /**
     * Follows the soldier.
     *
     * @param soldier The soldier.
     * @param stopped {@code true} if a guard stopped its strike.
     * @param step The step, in seconds.
     */
    void update(Soldier soldier, boolean stopped, double step)
    {
        final Technique technique = soldier.getTechnique();
        flick = Math.max(0.0, flick - step);
        light = technique.getSpecial() == null ? 0.0 : getLight(soldier);
        slam = soldier.getMove() == Move.RECOVER && !stopped ? striking : null;
        striking = soldier.getMove() == Move.STRIKE ? technique.getSpecial() : null;
        turn = technique.isCounterReady() ? turn + TWINKLE * step : 0.0;
        star = technique.isCounterReady() ? technique.getCounterShare() * (1.0 + Angles.cos(turn)) / 2.0 : 0.0;
    }

    /**
     * Returns the light of a special blow.
     *
     * @param soldier The soldier.
     * @return The light, from 0 to 1.
     */
    private static double getLight(Soldier soldier)
    {
        final double progress = soldier.getProgress();
        return switch (soldier.getMove())
        {
            case WINDUP -> Posture.mix(FIRST, CHARGED, progress);
            case STRIKE -> 1.0;
            default -> 1.0 - progress;
        };
    }

    /**
     * Draws the light around the weapon, before the soldier.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param figure The soldier.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void renderBehind(CommandBuffer commands, View view, Figure figure, double alpha, int layer)
    {
        if (light > 0.0)
        {
            GameShader.setColor(lit, getColor(figure.getSide()));
            final double spread = SPREAD * light;
            for (int i = -1; i <= 1; i += 2)
            {
                stamp(commands, view, figure, lit, alpha, i * spread, 0.0).alpha((float) (AROUND * light))
                                                                            .layer(layer);
                stamp(commands, view, figure, lit, alpha, 0.0, i * spread).alpha((float) (AROUND * light))
                                                                            .layer(layer);
            }
        }
    }

    /**
     * Draws the light over the weapon and the star, after the soldier.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param figure The soldier.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void renderOver(CommandBuffer commands, View view, Figure figure, double alpha, int layer)
    {
        if (light > 0.0)
        {
            GameShader.setColor(lit, getColor(figure.getSide()));
            stamp(commands, view, figure, lit, alpha, 0.0, 0.0).alpha((float) (OVER * light)).layer(layer);
        }
        if (flick > 0.0)
        {
            final float shown = (float) (flick / FLICK_TIME);
            stamp(commands, view, figure, flash, alpha, 0.0, 0.0).alpha(shown).layer(layer);
        }
        if (star > 0.0)
        {
            twinkle(commands, view, figure, alpha, layer);
        }
    }

    /**
     * Draws the weapon in a light.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param figure The soldier.
     * @param material The light.
     * @param alpha The position of the frame between two steps.
     * @param x The move to the right, in meters.
     * @param height The move up, in meters.
     * @return The entry, to be completed.
     */
    private CommandBuffer stamp(CommandBuffer commands,
                                View view,
                                Figure figure,
                                Material material,
                                double alpha,
                                double x,
                                double height)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final SkeletonPicture weapon = art.getPicture(Dress.WEAPON, skeleton.getAttachment(Dress.WEAPON));
        final SpriteSheet sheet = art.getSheet(Art.WEAPONS);
        final double factor = view.getFactor();
        return view.stamp(commands,
                          sheet,
                          weapon.frame(),
                          sheet.getImage(),
                          figure.getBoneX(Bones.WEAPON_HAND) + figure.getX(alpha) - figure.getX() + x,
                          figure.getBoneHeight(Bones.WEAPON_HAND) + figure.getHeight(alpha) - figure.getHeight()
                                                                                                  + height)
                   .scale((float) (skeleton.isMirrored() ? -factor : factor), (float) factor)
                   .rotation((float) skeleton.getBoneRotation(Bones.WEAPON_HAND))
                   .tint(CommandBuffer.NO_TINT)
                   .material(material);
    }

    /**
     * Draws the star of an open counterattack.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param figure The soldier.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    private void twinkle(CommandBuffer commands, View view, Figure figure, double alpha, int layer)
    {
        final boolean shield = Dress.getShield(figure.getSkeleton()) != null;
        final double x = shield ? figure.getBoneX(Bones.SHIELD_HAND) : getBladeX(figure);
        final double height = shield ? figure.getBoneHeight(Bones.SHIELD_HAND) + ON_SHIELD : getBladeHeight(figure);
        final SpriteSheet sheet = art.getSheet(Art.GLINTS);
        final float scale = (float) (view.getFactor() * STAR_SCALE * star);
        view.stamp(commands,
                   sheet,
                   OPEN,
                   sheet.getImage(),
                   x - figure.getX() + figure.getX(alpha),
                   height - figure.getHeight() + figure.getHeight(alpha))
            .scale(scale, scale)
            .tint(CommandBuffer.NO_TINT)
            .layer(layer);
    }

    /**
     * Returns the place of the middle of the weapon.
     *
     * @param figure The soldier.
     * @return The place along X, in meters.
     */
    static double getBladeX(Figure figure)
    {
        final double angle = figure.getSkeleton().getBoneRotation(Bones.WEAPON_HAND);
        return figure.getBoneX(Bones.WEAPON_HAND) - Angles.sin(angle) * ON_BLADE;
    }

    /**
     * Returns the height of the middle of the weapon.
     *
     * @param figure The soldier.
     * @return The height, in meters.
     */
    static double getBladeHeight(Figure figure)
    {
        final double angle = figure.getSkeleton().getBoneRotation(Bones.WEAPON_HAND);
        return figure.getBoneHeight(Bones.WEAPON_HAND) + Angles.cos(angle) * ON_BLADE;
    }

    /**
     * Returns the light of a special blow.
     *
     * @return The light, from 0 to 1.
     */
    double getLight()
    {
        return light;
    }

    /**
     * Returns the color of the light of a special blow.
     *
     * @param side The army.
     * @return The color, packed {@code 0xRRGGBB}.
     */
    static int getColor(Side side)
    {
        return LIGHTS[side.ordinal()];
    }

    /**
     * Returns the special blow whose strike ends in this step, all its weight thrown.
     *
     * @return The combination, {@code null} for none or for one that a guard stopped.
     */
    Combo getSlam()
    {
        return slam;
    }

    /**
     * Returns the light of the star of an open counterattack.
     *
     * @return The light, from 0 to 1.
     */
    double getStar()
    {
        return star;
    }

    /**
     * Tells whether the weapon flashes.
     *
     * @return {@code true} at the start of a counterattack.
     */
    boolean isFlicking()
    {
        return flick > 0.0;
    }
}
