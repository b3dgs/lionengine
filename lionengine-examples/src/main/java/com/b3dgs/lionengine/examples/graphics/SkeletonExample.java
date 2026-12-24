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
package com.b3dgs.lionengine.examples.graphics;

import java.util.List;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonDefinition;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a robot made of parts that move by their joints: it walks, greets while it walks, looks up, wears a cap, holds
 * a wrench, and loses its forearm (REQ-SKEL-001 to REQ-SKEL-007, ADR-0501).
 *
 * <p>
 * A definition is a JSON file of format {@code lionengine.skeleton}, version 1: the bones, a parent before its
 * children, the slots that show the pictures on them, from the back to the front, and the animations. That of the
 * robot, {@link #ROBOT}, has twelve bones and twelve slots; a part of it:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.skeleton",
 *   "version": 1,
 *   "sheet": "sheets/robot-parts.json",
 *   "bones": [
 *     {"name": "hips", "y": -24},
 *     {"name": "torso", "parent": "hips"},
 *     {"name": "head", "parent": "torso", "y": -16},
 *     {"name": "arm", "parent": "torso", "y": -14},
 *     {"name": "forearm", "parent": "arm", "y": 9}
 *   ],
 *   "slots": [
 *     {"name": "torso", "bone": "torso", "attachments": {"steel": {"frame": 0, "pivotY": 20}}},
 *     {"name": "head", "bone": "head", "attachments": {"steel": {"frame": 1, "pivotY": 20}}},
 *     {"name": "hat", "bone": "head", "empty": true, "attachments": {"cap": {"frame": 6, "pivotY": 20}}},
 *     {"name": "forearm", "bone": "forearm", "attachments": {"steel": {"frame": 3}}},
 *     {"name": "arm", "bone": "arm", "attachments": {"steel": {"frame": 2}}}
 *   ],
 *   "animations": {
 *     "walk": {
 *       "duration": 0.8,
 *       "loop": "loop",
 *       "bones": {
 *         "arm": [
 *           {"time": 0, "rotation": -30, "easing": "SINE_IN_OUT"},
 *           {"time": 0.4, "rotation": 30, "easing": "SINE_IN_OUT"},
 *           {"time": 0.8, "rotation": -30}
 *         ]
 *       }
 *     }
 *   }
 * }
 * </pre>
 *
 * <p>
 * The skeleton names its sheets by their id, the key of their definition file: the game loads those of
 * {@link SkeletonDefinition#getSheets()} into a group before it creates its figures. One definition serves any number
 * of {@link Skeleton}s.
 * </p>
 *
 * <p>
 * Each step advances the figure; each frame adds one render command per part, from the back to the front. The robot is
 * drawn looking to the right: mirrored, it looks to the left. The animation {@link #GREET} has keys for the front arm
 * only: played on the overlay, it leaves the legs to the walk under it. The bone {@code hand} shows the tool, and its
 * place on the frame is where a game would throw sparks. The forearm that comes off is hidden with what follows it, and
 * a sprite made from its slot takes its place, for the game to move.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonExample
{
    /** Key of the skeleton. */
    public static final ResourceKey ROBOT = new ResourceKey("skeletons/robot.json");
    /** Animation of the whole robot, a loop of 0.8 second. */
    public static final String WALK = "walk";
    /** Animation of the front arm, played once in 0.6 second. */
    public static final String GREET = "greet";
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 160;
    /** Update step, in seconds. */
    public static final double STEP = 1.0 / 60.0;
    /** Steps run. */
    public static final int STEPS = 30;

    /** Horizontal position of the robot: the middle of the frame. */
    private static final double X = 80.0;
    /** Vertical position of the robot: its feet, near the bottom of the frame. */
    private static final double Y = 150.0;
    /** Pixels of the frame in a pixel of the art. */
    private static final double SCALE = 2.0;
    /** Duration of the blend of the greeting, in seconds. */
    private static final double BLEND = 0.1;
    /** Turn of the head, in degrees: up, for a robot that looks to the right as it is drawn. */
    private static final double LOOK_UP = 20.0;
    /** The bone of the head. */
    private static final String HEAD = "head";
    /** The bone at the end of the front arm, which has the tool. */
    private static final String HAND = "hand";
    /** The bone that comes off, and its slot. */
    private static final String FOREARM = "forearm";
    /** Capacity of the command buffer: the slots of the robot, and the part that comes off. */
    private static final int CAPACITY = 13;

    /**
     * Private constructor.
     */
    private SkeletonExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads the robot, plays its two animations during {@link #STEPS} steps with a frame after each, then takes its
     * forearm off and draws a last frame.
     *
     * @param resources The resources holding {@link #ROBOT}, its sheet and its image.
     * @param sheets The group the sheets are loaded into, owned by the caller.
     * @param backend The render backend, which presents each frame.
     * @return What was read from the robot at the last step.
     */
    public static Result run(Resources resources, SheetGroup sheets, RenderBackend backend)
    {
        final SkeletonDefinition definition = new SkeletonLoader(resources).load(ROBOT);
        final SheetLoader loader = new SheetLoader(resources);
        for (final ResourceKey sheet : definition.getSheets())
        {
            loader.load(sheets, sheet);
        }

        final Skeleton robot = new Skeleton(definition, sheets);
        robot.setPosition(X, Y);
        robot.setScale(SCALE);
        robot.setMirrored(true);
        robot.setAttachment("hat", "cap");
        robot.setAttachment("tool", "wrench");
        robot.setBoneOffset(HEAD, LOOK_UP);
        robot.getBase().play(WALK);
        robot.getOverlay().play(GREET, BLEND);

        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        for (int i = 0; i < STEPS; i++)
        {
            robot.update(STEP);
            commands.clear();
            robot.render(commands);
            backend.present(commands);
        }

        final Sprite forearm = robot.createSprite(FOREARM);
        robot.setBoneVisible(FOREARM, false);
        commands.clear();
        robot.render(commands);
        final int left = commands.size();
        forearm.render(commands);
        backend.present(commands);
        return new Result(definition.getAnimationNames(),
                          robot.getBase().getTime(),
                          robot.getBoneX(HAND),
                          robot.getBoneY(HAND),
                          robot.getBoneRotation(HEAD),
                          left);
    }

    /**
     * Result of the example.
     *
     * @param animations The names of the animations of the skeleton, in the order of the file.
     * @param walkTime The time in the walk, in seconds.
     * @param handX The horizontal position of the hand on the frame, in pixels.
     * @param handY The vertical position of the hand on the frame, in pixels, Y down.
     * @param headRotation The rotation of the head on the frame, in degrees, counter-clockwise.
     * @param partsLeft The parts drawn once the forearm and what it held are gone.
     * @since 11.0.0
     */
    public record Result(List<String> animations,
                         double walkTime,
                         double handX,
                         double handY,
                         double headRotation,
                         int partsLeft)
    {
        // Value type of the example.
    }
}
