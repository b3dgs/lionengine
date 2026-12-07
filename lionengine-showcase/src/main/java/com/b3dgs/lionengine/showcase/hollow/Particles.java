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

import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The particles of the hollow, kept together: the blood, the bone shards and the splinters ({@link Gore}), the smoke
 * and the embers of the fires ({@link Fumes}), the splashes of the rain ({@link Drizzle}) and the dust under the feet
 * of the soldier ({@link Dust}) (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * Each is advanced by the scene with the update steps, and drawn here in one call. Every emitter draws the white
 * pixel of {@link Assets#getSpeck()}, packed with the other images of the game, so the particles draw from the
 * same texture as the sprites (ADR-0228). Runtime thread only.
 * </p>
 */
final class Particles
{
    /** The cell every particle draws: the top left pixel of the white image, the sheet of {@link Assets#getSpeck()}. */
    static final SheetGrid SPECK = new SheetGrid(1, 1, 1, 1, 0, 0);

    /**
     * Loads the definitions and creates the emitters.
     *
     * @param resources The resources of the game.
     * @param speck The sheet of one white pixel the particles are drawn with, packed with the images of the game.
     * @return The particles.
     */
    static Particles create(Resources resources, SpriteSheet speck)
    {
        return new Particles(Gore.create(resources, speck),
                             Fumes.create(resources, speck),
                             Drizzle.create(resources, speck),
                             Dust.create(resources, speck));
    }

    /** The blood, the bone shards and the splinters. */
    private final Gore gore;
    /** The smoke and the embers of the fires. */
    private final Fumes fumes;
    /** The splashes of the rain. */
    private final Drizzle drizzle;
    /** The dust under the feet of the soldier. */
    private final Dust dust;

    /**
     * Creates the particles.
     *
     * @param gore The blood, the bone shards and the splinters.
     * @param fumes The smoke and the embers of the fires.
     * @param drizzle The splashes of the rain.
     * @param dust The dust under the feet of the soldier.
     */
    private Particles(Gore gore, Fumes fumes, Drizzle drizzle, Dust dust)
    {
        this.gore = gore;
        this.fumes = fumes;
        this.drizzle = drizzle;
        this.dust = dust;
    }

    /**
     * Removes every particle, before a hunt.
     */
    void reset()
    {
        gore.reset();
        fumes.reset();
        drizzle.reset();
        dust.reset();
    }

    /**
     * Adds every particle to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param scale The pixels per meter of the frame.
     * @param offsetX The horizontal pixel of the world origin.
     * @param offsetY The vertical pixel of the world origin, from the top of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, double scale, double offsetX, double offsetY, double alpha)
    {
        gore.render(commands, scale, offsetX, offsetY, alpha);
        fumes.render(commands, scale, offsetX, offsetY, alpha);
        drizzle.render(commands, scale, offsetX, offsetY, alpha);
        dust.render(commands, scale, offsetX, offsetY, alpha);
    }

    /**
     * Returns the blood, the bone shards and the splinters.
     *
     * @return The gore.
     */
    Gore getGore()
    {
        return gore;
    }

    /**
     * Returns the smoke and the embers of the fires.
     *
     * @return The fumes.
     */
    Fumes getFumes()
    {
        return fumes;
    }

    /**
     * Returns the splashes of the rain.
     *
     * @return The drizzle.
     */
    Drizzle getDrizzle()
    {
        return drizzle;
    }

    /**
     * Returns the dust under the feet of the soldier.
     *
     * @return The dust.
     */
    Dust getDust()
    {
        return dust;
    }

    /**
     * Releases every emitter; the white pixel belongs to the sheets of the game.
     */
    void release()
    {
        gore.release();
        fumes.release();
        drizzle.release();
        dust.release();
    }
}
