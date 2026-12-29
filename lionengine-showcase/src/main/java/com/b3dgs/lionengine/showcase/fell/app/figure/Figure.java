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

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * A body of the match: its skeleton, its army and its place. The same ones serve the soldiers that fight, those that
 * leave the arena and those that lie on it.
 */
final class Figure
{
    /** Color of a soldier hit. */
    private static final int WHITE = 0xFFFFFF;
    /** How much of its colors a soldier hit loses. */
    private static final float WHITENESS = 0.75F;
    /** Height a shadow is gone at, in meters. */
    private static final double SHADOW_HEIGHT = 2.0;

    /** Files. */
    private final Art art;
    /** Skeleton, its origin on the ground, in pixels of the pictures. */
    private final Skeleton skeleton;
    /** Army. */
    private Side side = Side.LEFT;
    /** Place along the ground, in meters. */
    private double x;
    /** Place before the last step. */
    private double previousX;
    /** Height of the feet, in meters. */
    private double height;
    /** Height before the last step. */
    private double previousHeight;
    /** Opacity. */
    private double opacity = 1.0;
    /** The white of a blow taken. */
    private final Material flash = GameShader.FLASH.createMaterial(WHITE, WHITENESS);
    /** {@code true} while it is white. */
    private boolean white;

    /**
     * Creates a body.
     *
     * @param art The files.
     */
    Figure(Art art)
    {
        this.art = art;
        skeleton = art.createSkeleton();
    }

    /**
     * Becomes a fresh soldier.
     *
     * @param army Its army.
     * @param loadout What it carries.
     */
    void enter(Side army, Loadout loadout)
    {
        side = army;
        opacity = 1.0;
        Dress.dress(skeleton, loadout);
        skeleton.setMirrored(army.getFacing() < 0);
        art.color(skeleton, side);
        setWhite(false);
    }

    /**
     * Advances the pose, and shows the side of the chest it turns to the viewer.
     *
     * @param step The step, in seconds.
     */
    void pose(double step)
    {
        skeleton.update(step);
        Turn.of(skeleton).show(skeleton);
    }

    /**
     * Turns white for a blow, or takes the colors of its army back.
     *
     * @param value {@code true} for white.
     */
    void setWhite(boolean value)
    {
        white = value;
        skeleton.setMaterial(value ? flash : null);
    }

    /**
     * Puts the body at a place, without a motion to it.
     *
     * @param newX The place along the ground, in meters.
     * @param newHeight The height of the feet, in meters.
     */
    void place(double newX, double newHeight)
    {
        x = newX;
        previousX = newX;
        height = newHeight;
        previousHeight = newHeight;
    }

    /**
     * Moves the body.
     *
     * @param newX The place along the ground, in meters.
     * @param newHeight The height of the feet, in meters.
     */
    void move(double newX, double newHeight)
    {
        previousX = x;
        previousHeight = height;
        x = newX;
        height = newHeight;
    }

    /**
     * Fades the body.
     *
     * @param value The opacity, in {@code [0, 1]}.
     */
    void setOpacity(double value)
    {
        opacity = value;
    }

    /**
     * Returns the opacity.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    double getOpacity()
    {
        return opacity;
    }

    /**
     * Returns the skeleton.
     *
     * @return The skeleton.
     */
    Skeleton getSkeleton()
    {
        return skeleton;
    }

    /**
     * Returns the army.
     *
     * @return The side.
     */
    Side getSide()
    {
        return side;
    }

    /**
     * Returns the place along the ground.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the height of the feet.
     *
     * @return The height, in meters.
     */
    double getHeight()
    {
        return height;
    }

    /**
     * Returns the place of a bone along the ground.
     *
     * @param bone The name of the bone.
     * @return The place, in meters.
     */
    double getBoneX(String bone)
    {
        return x + skeleton.getBoneX(bone) / View.ART;
    }

    /**
     * Returns the height of a bone.
     *
     * @param bone The name of the bone.
     * @return The height above the ground, in meters.
     */
    double getBoneHeight(String bone)
    {
        return height - skeleton.getBoneY(bone) / View.ART;
    }

    /**
     * Returns the place to draw at.
     *
     * @param alpha The position of the frame between two steps.
     * @return The place along the ground, in meters.
     */
    double getX(double alpha)
    {
        return Posture.mix(previousX, x, alpha);
    }

    /**
     * Returns the height to draw at.
     *
     * @param alpha The position of the frame between two steps.
     * @return The height, in meters.
     */
    double getHeight(double alpha)
    {
        return Posture.mix(previousHeight, height, alpha);
    }

    /**
     * Draws the body.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param jolt How far a blow shakes it, in meters.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, double jolt, int layer)
    {
        skeleton.setLayer(layer);
        skeleton.setAlpha(opacity);
        skeleton.setTint(white ? CommandBuffer.NO_TINT : view.getTint());
        skeleton.render(commands,
                        view.getColumn(getX(alpha) + jolt),
                        view.getLine(getHeight(alpha)),
                        view.getFactor());
    }

    /**
     * Draws the shadow of the body on the ground.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void renderShadow(CommandBuffer commands, View view, double alpha, int layer)
    {
        final SpriteSheet sheet = art.getSheet(Art.SHADOW);
        final double share = Math.max(0.0, 1.0 - getHeight(alpha) / SHADOW_HEIGHT);
        final double middle = getX(alpha) + skeleton.getBoneX(Bones.HIPS) / View.ART;
        view.stamp(commands, sheet, 0, sheet.getImage(), middle, 0.0)
            .scale((float) (view.getFactor() * share), (float) (view.getFactor() * share))
            .alpha((float) (opacity * share))
            .layer(layer);
    }
}
