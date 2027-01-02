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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * What a developer sees: the shapes of the collisions over the images, the time of each frame and of each system.
 *
 * @since 11.0.0
 */
public final class DebugDemo implements Demo
{
    /** Pixels of a meter. */
    private static final double SCALE = 20.0;
    /** The families of shapes shown, one after the other. */
    private static final int[] FAMILIES =
    {
        CollisionBoxes.ALL, CollisionBoxes.SOLIDS, CollisionBoxes.TRIGGERS, 0
    };
    /** Names of the texts of the families. */
    private static final String[] WORDS =
    {
        "all", "solids", "zones", "none"
    };
    /** Color of the background. */
    private static final int BACK = 0xFF283450;
    /** Color of a box. */
    private static final int BOX = 0xFF9A7048;
    /** Color of a ball. */
    private static final int BALL = 0xFF5088C0;
    /** Layer of the shapes of the collisions. */
    private static final int LAYER_SHAPES = 2;
    /** Seed of the objects. */
    private static final long SEED = 3L;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The objects. */
    private final Arena arena = new Arena(DemoKit.WIDTH / SCALE, DemoKit.BOTTOM / SCALE, new RandomSource(SEED));
    /** What the camera sees. */
    private final CameraView view = new CameraView();
    /** The shapes of the collisions. */
    private final CollisionBoxes boxes;
    /** The time of each frame and system. */
    private final Measures measures;
    /** The families shown. */
    private int family;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public DebugDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        final Camera camera = new Camera(DemoKit.WIDTH, DemoKit.HEIGHT, DemoKit.WIDTH / SCALE);
        camera.setPosition(DemoKit.WIDTH / SCALE / 2.0, (DemoKit.BOTTOM - DemoKit.HEIGHT / 2.0) / SCALE);
        camera.capture();
        view.sample(camera, 1.0);
        boxes = arena.createBoxes(kit.getShapes());
        measures = new Measures(kit);
        arena.listen(measures.getProfiler());
    }

    /**
     * Returns the objects.
     *
     * @return The objects.
     */
    Arena getArena()
    {
        return arena;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            family = (family + 1) % FAMILIES.length;
            boxes.setFamilies(FAMILIES[family]);
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            measures.toggle();
        }
        measures.getProfiler().begin("update");
        arena.push(controls.getSteerX() * seconds, controls.getSteerY() * seconds);
        arena.update(seconds);
        measures.getProfiler().end();
        measures.step();
        final Report report = kit.getReport();
        report.set(0, "shapes", WORDS[family]);
        report.set(1, "contacts", arena.getContacts());
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        measures.getProfiler().begin("draw");
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        final Shapes pen = kit.getShapes();
        pen.layer(1);
        for (int i = 0; i < Arena.getCount(); i++)
        {
            final double x = view.toScreenX(arena.getX(i, alpha));
            final double y = view.toScreenY(arena.getY(i, alpha));
            final double size = arena.getSize(i) * SCALE;
            if (Arena.isBall(i))
            {
                pen.color(BALL).fillCircle(commands, (float) x, (float) y, (float) (size / 2.0));
            }
            else
            {
                kit.fill(commands, 1, BOX, x - size / 2.0, y - size / 2.0, size, size);
            }
        }
        pen.layer(LAYER_SHAPES).width(1.0F);
        if (FAMILIES[family] != 0)
        {
            boxes.draw(commands, view, DemoKit.WIDTH, DemoKit.HEIGHT, alpha);
        }
        measures.getProfiler().end();
        measures.render(commands);
    }
}
