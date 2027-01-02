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
package com.b3dgs.lionengine.showcase.demos.sprite;

import java.util.List;

import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonBone;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonDefinition;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * A figure of eight small images held by bones, and its bones alone beside it.
 *
 * @since 11.0.0
 */
public final class SkeletonDemo implements Demo
{
    /** The bones, the parts and the movements. */
    private static final ResourceKey WALKER_FILE = new ResourceKey("skeletons/walker.json");
    /** The movements, as named in the file and in the texts. */
    private static final String[] MOVES =
    {
        "walk", "run", "dance"
    };
    /** Speed of the ground of each movement, in pixels per second. */
    private static final double[] SPEEDS =
    {
        90.0, 300.0, 0.0
    };
    /** The movement of the arm alone. */
    private static final String STRIKE = "strike";
    /** The bone that looks at the pointer. */
    private static final String HEAD = "head";
    /** Blend between two movements, in seconds. */
    private static final double BLEND = 0.25;
    /** Blend of the arm, in seconds. */
    private static final double QUICK = 0.06;
    /** Size of the figure. */
    private static final double SCALE = 1.25;
    /** Place of the figure, in pixels. */
    private static final double X = 220.0;
    /** Ground under the figure, in pixels. */
    private static final double GROUND_Y = 276.0;
    /** From the figure to its bones, in pixels. */
    private static final float TWIN = 200.0F;
    /** Color of the background. */
    private static final int BACK = 0xFF243048;
    /** Color of the ground. */
    private static final int SOIL = 0xFF3C5068;
    /** Color of the marks of the ground. */
    private static final int STRIPE = 0xFF54708C;
    /** Color of the bones. */
    private static final int BONE = 0xFFF4F0E0;
    /** Color of the joints. */
    private static final int JOINT = 0xFFFF9A2E;
    /** Width of a bone, in pixels. */
    private static final float BONE_WIDTH = 4.0F;
    /** Radius of a joint, in pixels. */
    private static final float JOINT_RADIUS = 4.0F;
    /** Distance between two marks of the ground, in pixels. */
    private static final double GAP = 80.0;
    /** Width of a mark of the ground, in pixels. */
    private static final double MARK = 40.0;
    /** Height of a mark of the ground, in pixels. */
    private static final double MARK_HEIGHT = 6.0;
    /** Turn of the head asked by the arrows, in degrees. */
    private static final double TURN = 35.0;
    /** Layer of the figure. */
    private static final int LAYER_FIGURE = 2;
    /** Layer of the bones. */
    private static final int LAYER_BONES = 3;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The figure. */
    private final Skeleton walker;
    /** The bones, a parent before its children. */
    private final List<SkeletonBone> bones;
    /** The movement. */
    private int move;
    /** Place of the ground, in pixels. */
    private double ground;
    /** Speed of the ground, in pixels per second. */
    private double speed = SPEEDS[0];

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public SkeletonDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final SkeletonDefinition definition = new SkeletonLoader(kit.getResources()).load(WALKER_FILE);
        final SheetLoader loader = new SheetLoader(kit.getResources());
        for (final ResourceKey sheet : definition.getSheets())
        {
            loader.load(kit.getSheets(), sheet);
        }
        bones = definition.getBones();
        walker = new Skeleton(definition, kit.getSheets());
        walker.setPosition(X, GROUND_Y);
        walker.setScale(SCALE);
        walker.setLayer(LAYER_FIGURE);
        walker.getBase().play(MOVES[0]);
    }

    /**
     * Returns the figure.
     *
     * @return The figure.
     */
    Skeleton getWalker()
    {
        return walker;
    }

    /**
     * Turns the head up or down.
     *
     * @param controls What the player does.
     */
    private void look(DemoControls controls)
    {
        double turn = controls.getMoveY() * TURN;
        if (controls.isPointing())
        {
            final double dx = Math.max(1.0, controls.getPointerX() - walker.getBoneX(HEAD));
            final double dy = walker.getBoneY(HEAD) - controls.getPointerY();
            turn = Math.clamp(Math.toDegrees(Math.atan2(dy, dx)), -TURN, TURN);
        }
        walker.setBoneOffset(HEAD, turn);
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            move = (move + 1) % MOVES.length;
            walker.getBase().play(MOVES[move], BLEND);
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            walker.getOverlay().stop();
            walker.getOverlay().play(STRIKE, QUICK);
        }
        else if (walker.getOverlay().isFinished())
        {
            walker.getOverlay().stop(BLEND);
        }
        look(controls);
        walker.update(seconds);
        speed += (SPEEDS[move] - speed) * Math.min(1.0, seconds / BLEND);
        ground = (ground + speed * seconds) % GAP;
        final Report report = kit.getReport();
        report.set(0, "move", MOVES[move]);
        report.set(1, "parts", walker.getDefinition().getSlots().size());
    }

    /**
     * Draws the bones.
     *
     * @param commands The commands of the frame.
     */
    private void renderBones(CommandBuffer commands)
    {
        final Shapes pen = kit.getShapes();
        pen.layer(LAYER_BONES).width(BONE_WIDTH);
        for (int i = 0; i < bones.size(); i++)
        {
            final String name = bones.get(i).name();
            final String parent = bones.get(i).parent();
            final float x = (float) (walker.getBoneX(name) + TWIN);
            final float y = (float) walker.getBoneY(name);
            if (parent != null)
            {
                final float parentX = (float) (walker.getBoneX(parent) + TWIN);
                pen.color(BONE).line(commands, parentX, (float) walker.getBoneY(parent), x, y);
            }
            pen.color(JOINT).fillCircle(commands, x, y, JOINT_RADIUS);
        }
        pen.width(1.0F);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, GROUND_Y);
        kit.fill(commands, 0, SOIL, 0.0, GROUND_Y, DemoKit.WIDTH, DemoKit.HEIGHT - GROUND_Y);
        for (double x = -ground; x < DemoKit.WIDTH; x += GAP)
        {
            kit.fill(commands, 1, STRIPE, x, GROUND_Y, MARK, MARK_HEIGHT);
        }
        walker.render(commands);
        renderBones(commands);
    }
}
