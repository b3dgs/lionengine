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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * Flat images bent by a mesh of triangles: a flag, a planet and a soft face.
 *
 * @since 11.0.0
 */
public final class MeshesDemo implements Demo
{
    /** Middle of the view, in pixels. */
    static final double MIDDLE_Y = 167.0;

    /** The images, as named in the files and in the texts. */
    private static final String[] NAMES =
    {
        "flag", "planet", "face"
    };
    /** Color of the background. */
    private static final int BACK = 0xFF18203A;
    /** Color of the triangles. */
    private static final int WIRE = 0xFFFFE060;
    /** Color of the pole of the flag. */
    private static final int POLE = 0xFFB08850;
    /** Width of the pole of the flag, in pixels. */
    private static final double POLE_WIDTH = 8.0;
    /** Left edge of the pole of the flag, in pixels. */
    private static final double POLE_X = 132.0;
    /** Top of the pole of the flag, in pixels. */
    private static final double POLE_Y = 40.0;
    /** Layer of the triangles. */
    private static final int LAYER_WIRE = 2;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The flat images. */
    private final Image[] images = new Image[NAMES.length];
    /** The meshes. */
    private final Bend[] bends;
    /** The index of the image. */
    private int shown;
    /** Whether the triangles are drawn. */
    private boolean wired;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public MeshesDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        for (int i = 0; i < NAMES.length; i++)
        {
            images[i] = kit.loadImage("meshes-" + NAMES[i]);
        }
        bends = new Bend[]
        {
            new Flag(images[0].getWidth(), images[0].getHeight()),
            new Planet(images[1].getWidth(), images[1].getHeight()),
            new Jelly(images[2].getWidth())
        };
    }

    /**
     * Returns the mesh drawn.
     *
     * @return The mesh.
     */
    Mesh getMesh()
    {
        return bends[shown].getMesh();
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            shown = (shown + 1) % bends.length;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            wired = !wired;
        }
        bends[shown].update(controls, seconds);
        final Report report = kit.getReport();
        report.set(0, "picture", NAMES[shown]);
        report.set(1, "triangles", getMesh().getTriangleCount());
    }

    /**
     * Draws the sides of the triangles.
     *
     * @param commands The commands of the frame.
     */
    private void renderWire(CommandBuffer commands)
    {
        final Shapes pen = kit.getShapes();
        final Mesh mesh = getMesh();
        pen.layer(LAYER_WIRE).color(WIRE);
        for (int i = 0; i < mesh.getTriangleCount(); i++)
        {
            for (int corner = 0; corner < Mesh.CORNERS; corner++)
            {
                final int from = mesh.getVertex(i, corner);
                final int to = mesh.getVertex(i, (corner + 1) % Mesh.CORNERS);
                if (from < to)
                {
                    pen.line(commands,
                             (float) (DemoKit.WIDTH / 2.0 + mesh.getX(from)),
                             (float) (MIDDLE_Y + mesh.getY(from)),
                             (float) (DemoKit.WIDTH / 2.0 + mesh.getX(to)),
                             (float) (MIDDLE_Y + mesh.getY(to)));
                }
            }
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        if (shown == 0)
        {
            kit.fill(commands, 0, POLE, POLE_X, POLE_Y, POLE_WIDTH, DemoKit.HEIGHT - POLE_Y);
        }
        images[shown].draw(commands)
                     .position((float) (DemoKit.WIDTH / 2.0), (float) MIDDLE_Y)
                     .mesh(getMesh(), WrapMode.REPEAT)
                     .layer(1);
        if (wired)
        {
            renderWire(commands);
        }
    }
}
