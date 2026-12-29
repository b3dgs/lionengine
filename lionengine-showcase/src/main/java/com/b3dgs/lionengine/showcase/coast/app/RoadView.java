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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.coast.Prop;
import com.b3dgs.lionengine.showcase.coast.Race;
import com.b3dgs.lionengine.showcase.coast.Roadside;
import com.b3dgs.lionengine.showcase.coast.Traffic;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Draws a run: the road, what stands beside it, the traffic and the roadster (ADR-0455).
 *
 * <p>
 * The road is one render command: the road texture shown through the line table of the {@link Projector}
 * ({@link CommandBuffer#lines}), clamped, so that its outer columns run to the edges of the frame as the sea and the
 * land. The roadside objects and the vehicles are drawn from the farthest to the nearest, each scaled by its distance,
 * its feet on the road, cut at the row from which a nearer rise hides it, and fading in at the far end. The roadster is
 * drawn at its own size in the middle of the frame, turned by its steering, on a {@link Mesh} which leans its body on
 * its wheels, out of the bends and over the bumps (ADR-0599); what is nearer than it is drawn over it.
 * At night the lamps, the tail lights and the headlights are glows added to the picture. The camera is placed between
 * the last two steps, so the motion is smooth at any frame rate. Nothing is allocated per frame.
 * </p>
 */
final class RoadView
{
    /** Layer of the road. */
    static final int ROAD_LAYER = 3;
    /** Layer of what is farther than the roadster. */
    static final int FAR_LAYER = 4;
    /** Layer of the roadster. */
    static final int CAR_LAYER = 5;
    /** Layer of what is nearer than the roadster. */
    static final int NEAR_LAYER = 6;

    /** Pixels of a vehicle image for a meter of the world. */
    private static final double TRAFFIC_PIXELS = 48.0;
    /** Distance from which an object starts to fade out, in meters. */
    private static final double FADE_START = Projector.DRAW * Tuning.SEGMENT - 70.0;
    /** Distance over which an object fades out, in meters. */
    private static final double FADE_LENGTH = 60.0;
    /** Steering from which the roadster is drawn turned. */
    private static final double TURNED = 0.2;
    /** Steering from which the roadster is drawn turned hard. */
    private static final double TURNED_HARD = 0.65;
    /** First cell of the roadster turned to the right. */
    private static final int RIGHT_CELLS = 3;
    /** First cell of the roadster with its brake lights. */
    private static final int BRAKE_CELLS = 5;
    /** Rows of the cell of the roadster under its wheels, for its shadow. */
    private static final int CAR_FOOT = 4;
    /** First vertex of the row of the wheels of the roadster. */
    private static final int WHEELS_LEFT = 4;
    /** Row of the cell of the roadster where its body ends and its wheels start. */
    private static final int CAR_WHEELS = 84;
    /** Rows a side of the body goes down, and the other one up, at full steering. */
    private static final double CAR_ROLL = 3.0;
    /** Columns the top of the body goes out at full steering. */
    private static final double CAR_LEAN = 4.0;
    /** Length of road between two bounces of the roadster, in meters. */
    private static final double BOUNCE_LENGTH = 1.5;
    /** Speed from which the roadster bounces. */
    private static final double BOUNCE_SPEED = 8.0;
    /** The stretch driven at night. */
    private static final int NIGHT_STAGE = 2;
    /** Color of a tail light. */
    private static final int TAIL = 0xFFFF3020;
    /** Color of a lamp. */
    private static final int LAMP = 0xFFFFD890;
    /** Color of the headlights. */
    private static final int BEAM = 0xFFFFF0C8;
    /** Distance of the tail lights from the axis of their vehicle, by kind, in meters. */
    private static final double[] TAIL_X =
    {
        0.75, 0.75, 0.56, 0.56, 0.81, 0.83, 0.85, 1.04
    };
    /** Height of the tail lights of a vehicle, by kind, in meters. */
    private static final double[] TAIL_Y =
    {
        0.83, 0.83, 0.6, 0.6, 0.73, 0.79, 0.71, 0.52
    };
    /** Size of the glow of a tail light, in meters. */
    private static final double TAIL_SIZE = 0.9;
    /** Opacity of the glow of a tail light. */
    private static final float TAIL_ALPHA = 0.85F;
    /** Distance of the head of a lamp from its post, toward the road, in meters. */
    private static final double LAMP_X = 0.64;
    /** Height of the head of a lamp, in meters. */
    private static final double LAMP_Y = 6.55;
    /** Size of the glow of a lamp, in meters. */
    private static final double LAMP_SIZE = 3.2;
    /** Opacity of the glow of a lamp. */
    private static final float LAMP_ALPHA = 0.6F;
    /** Rows between the wheels of the roadster and the near edge of the light of its headlights. */
    private static final int BEAM_RISE = 58;
    /** Width of the light of the headlights, in pixels. */
    private static final double BEAM_WIDTH = 330.0;
    /** Height of the light of the headlights, in pixels. */
    private static final double BEAM_HEIGHT = 78.0;
    /** Opacity of the light of the headlights. */
    private static final float BEAM_ALPHA = 0.55F;
    /** Distance of a tail light of the roadster from the middle of its cell, in pixels. */
    private static final int CAR_TAIL_X = 41;
    /** Height of the tail lights of the roadster above the bottom of its cell, in pixels. */
    private static final int CAR_TAIL_Y = 30;
    /** Scale of the glow of a tail light of the roadster. */
    private static final float CAR_TAIL_SCALE = 0.55F;
    /** Opacity of the glow of a tail light of the roadster. */
    private static final float CAR_TAIL_ALPHA = 0.5F;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The images. */
    private final Assets assets;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The run drawn. */
    private final Race race;
    /** The view of the road. */
    private final Projector projector;
    /** The roadster: a row of vertices for its top, one for the foot of its body, one for its wheels. */
    private final Mesh body;
    /** First vehicle of each segment drawn, {@code -1} for none. */
    private final int[] heads = new int[Projector.DRAW];
    /** Vehicle that follows each vehicle in its segment, {@code -1} for none. */
    private final int[] nexts;
    /** Row of the wheels of the roadster in the last frame. */
    private double carRow;
    /** {@code true} while the stretch drawn is the night one. */
    private boolean night;

    /**
     * Creates the view of a run.
     *
     * @param assets The images.
     * @param commands The render commands of the frame.
     * @param race The run drawn.
     * @param capacity The largest number of vehicles of the traffic.
     */
    RoadView(Assets assets, CommandBuffer commands, Race race, int capacity)
    {
        this.assets = assets;
        this.commands = commands;
        this.race = race;
        projector = new Projector(race.getCourse(), Game.WIDTH, Game.HEIGHT);
        nexts = new int[capacity];
        final int width = assets.getRoadster().getCellWidth();
        final int height = assets.getRoadster().getCellHeight();
        body = new Mesh(WHEELS_LEFT + 2, WHEELS_LEFT);
        body.addVertex(0.0, 0.0, 0.0, 0.0);
        body.addVertex(width, 0.0, width, 0.0);
        body.addVertex(0.0, CAR_WHEELS, 0.0, CAR_WHEELS);
        body.addVertex(width, CAR_WHEELS, width, CAR_WHEELS);
        body.addVertex(0.0, height, 0.0, height);
        body.addVertex(width, height, width, height);
        for (int left = 0; left < WHEELS_LEFT; left += 2)
        {
            body.addTriangle(left, left + 1, left + 1 + 2);
            body.addTriangle(left, left + 1 + 2, left + 2);
        }
    }

    /**
     * Draws the frame of the run.
     *
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     * @param roadster {@code true} to draw the roadster.
     */
    void render(double alpha, boolean roadster)
    {
        final double carZ = race.getPreviousZ() + (race.getZ() - race.getPreviousZ()) * alpha;
        final double carX = race.getPreviousX() + (race.getX() - race.getPreviousX()) * alpha;
        night = race.getCourse().getStage(carZ) == NIGHT_STAGE;
        projector.project(carZ, carX);
        final Image road = assets.getRoad();
        road.draw(commands).layer(ROAD_LAYER).lines(projector.getTable(), Game.WIDTH, WrapMode.CLAMP);
        sort(alpha);
        for (int i = Projector.DRAW - 1; i >= 0; i--)
        {
            renderTraffic(i, alpha);
            renderRoadside(projector.getBase() + i);
        }
        carRow = projector.locate(carZ, carX) ? projector.getScreenY() : carRow;
        if (roadster)
        {
            renderRoadster(carZ);
        }
    }

    /**
     * Sorts the vehicles of the traffic by the segment they are drawn in.
     *
     * @param alpha The position of the frame between the last two steps.
     */
    private void sort(double alpha)
    {
        final Traffic traffic = race.getTraffic();
        for (int i = 0; i < heads.length; i++)
        {
            heads[i] = -1;
        }
        for (int vehicle = 0; vehicle < traffic.getCount(); vehicle++)
        {
            final int index = (int) Math.floor(getZ(traffic, vehicle, alpha) / Tuning.SEGMENT) - projector.getBase();
            if (index >= 0 && index < heads.length)
            {
                nexts[vehicle] = heads[index];
                heads[index] = vehicle;
            }
        }
    }

    /**
     * Returns the distance of a vehicle along the road in the frame.
     *
     * @param traffic The traffic.
     * @param vehicle The vehicle.
     * @param alpha The position of the frame between the last two steps.
     * @return The distance, between its distances before and after the last step.
     */
    private static double getZ(Traffic traffic, int vehicle, double alpha)
    {
        final double before = traffic.getPreviousZ(vehicle);
        return before + (traffic.getZ(vehicle) - before) * alpha;
    }

    /**
     * Draws the vehicles of a segment.
     *
     * @param index The segment, from the camera.
     * @param alpha The position of the frame between the last two steps.
     */
    private void renderTraffic(int index, double alpha)
    {
        final Traffic traffic = race.getTraffic();
        final SpriteSheet sheet = assets.getTraffic();
        final int texture = sheet.getImage().getTexture();
        for (int vehicle = heads[index]; vehicle >= 0; vehicle = nexts[vehicle])
        {
            if (projector.locate(getZ(traffic, vehicle, alpha), traffic.getX(vehicle)))
            {
                final int cell = traffic.getKind(vehicle);
                draw(texture, sheet.getCellX(cell), sheet.getCellY(cell), sheet.getCellWidth(), sheet.getCellHeight(),
                     TRAFFIC_PIXELS);
                if (night)
                {
                    glow(-TAIL_X[cell], TAIL_Y[cell], TAIL_SIZE, TAIL, TAIL_ALPHA);
                    glow(TAIL_X[cell], TAIL_Y[cell], TAIL_SIZE, TAIL, TAIL_ALPHA);
                }
            }
        }
    }

    /**
     * Draws what stands at the start of a segment: its gantry and the object of each of its sides.
     *
     * @param segment The segment of the road.
     */
    private void renderRoadside(int segment)
    {
        final Roadside roadside = race.getRoadside();
        final double z = segment * Tuning.SEGMENT;
        final Prop gantry = roadside.getGantry(segment);
        if (gantry != null && projector.locate(z, 0.0))
        {
            draw(gantry);
        }
        for (int side = Roadside.LEFT; side <= Roadside.RIGHT; side++)
        {
            final Prop prop = roadside.getProp(segment, side);
            if (prop != null && projector.locate(z, roadside.getX(segment, side)))
            {
                draw(prop);
                if (prop == Prop.LAMP_LEFT || prop == Prop.LAMP_RIGHT)
                {
                    glow(prop == Prop.LAMP_LEFT ? LAMP_X : -LAMP_X, LAMP_Y, LAMP_SIZE, LAMP, LAMP_ALPHA);
                }
            }
        }
    }

    /**
     * Draws a roadside object at the point last located.
     *
     * @param prop The object.
     */
    private void draw(Prop prop)
    {
        final Image image = assets.getProp(prop);
        draw(image.getTexture(), 0, 0, image.getWidth(), image.getHeight(), Prop.PIXELS_PER_METER);
    }

    /**
     * Draws a picture standing at the point last located: the middle of its bottom edge on the point, scaled by the
     * distance, cut at the row from which the ground hides it.
     *
     * @param texture The texture of the picture.
     * @param sourceX The left edge of the picture in its texture.
     * @param sourceY The top edge of the picture in its texture.
     * @param sourceWidth The width of the picture, in pixels.
     * @param sourceHeight The height of the picture, in pixels.
     * @param pixels The pixels of the picture for a meter of the world.
     */
    private void draw(int texture, int sourceX, int sourceY, int sourceWidth, int sourceHeight, double pixels)
    {
        final double scale = projector.getScale() / pixels;
        final double width = sourceWidth * scale;
        final double top = projector.getScreenY() - sourceHeight * scale;
        final double left = projector.getScreenX() - width * HALF;
        final int rows = (int) Math.min(sourceHeight, Math.ceil((projector.getClip() - top) / scale));
        final boolean inside = left < Game.WIDTH && left + width > 0.0;
        if (inside && rows > 0)
        {
            commands.add(texture, sourceX, sourceY, sourceWidth, rows)
                    .position((float) projector.getScreenX(), (float) top)
                    .pivot((float) (sourceWidth * HALF), 0.0F)
                    .scale((float) scale, (float) scale)
                    .alpha((float) getFade())
                    .layer(getLayer());
        }
    }

    /**
     * Adds a glow above the point last located.
     *
     * @param x The distance of the glow to the right of the point, in meters.
     * @param y The height of the glow above the point, in meters.
     * @param size The size of the glow, in meters.
     * @param color The color of the glow.
     * @param opacity The opacity of the glow.
     */
    private void glow(double x, double y, double size, int color, float opacity)
    {
        final Image image = assets.getGlow();
        final double pixels = projector.getScale();
        final double row = projector.getScreenY() - y * pixels;
        if (row < projector.getClip())
        {
            final float scale = (float) (size * pixels / image.getWidth());
            image.draw(commands)
                 .position((float) (projector.getScreenX() + x * pixels), (float) row)
                 .pivot((float) (image.getWidth() * HALF), (float) (image.getHeight() * HALF))
                 .scale(scale, scale)
                 .tint(color)
                 .alpha((float) (opacity * getFade()))
                 .blend(BlendMode.ADDITIVE)
                 .layer(getLayer());
        }
    }

    /**
     * Returns the opacity of what stands at the point last located: it fades out at the far end of the road drawn.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    private double getFade()
    {
        final double depth = Projector.FOCAL / projector.getScale();
        return Math.clamp(1.0 - (depth - FADE_START) / FADE_LENGTH, 0.0, 1.0);
    }

    /**
     * Returns the layer of what stands at the point last located.
     *
     * @return The layer of what is nearer than the roadster, or of what is farther.
     */
    private int getLayer()
    {
        return Projector.FOCAL / projector.getScale() < Projector.CAR_DISTANCE ? NEAR_LAYER : FAR_LAYER;
    }

    /**
     * Draws the roadster in the middle of the frame, turned by its steering, with its lights at night.
     *
     * @param carZ The distance of the roadster along the road in the frame.
     */
    private void renderRoadster(double carZ)
    {
        final SpriteSheet sheet = assets.getRoadster();
        final int cell = getCell();
        final boolean bouncing = race.getSpeed() > BOUNCE_SPEED && ((long) (carZ / BOUNCE_LENGTH) & 1L) == 0L;
        final int bounce = (bouncing ? 1 : 0) + (bouncing && race.isOffRoad() ? 2 : 0);
        final int row = (int) Math.round(carRow) + CAR_FOOT;
        final double steer = race.getSteer();
        final double roll = steer * CAR_ROLL;
        lean(sheet.getCellWidth(), roll, steer * CAR_LEAN, bounce);
        final int middle = Game.WIDTH / 2;
        if (night)
        {
            final Image beam = assets.getBeam();
            final int far = row - BEAM_RISE;
            beam.draw(commands)
                .position((float) middle, (float) far)
                .pivot((float) (beam.getWidth() * HALF), (float) beam.getHeight())
                .scale((float) (BEAM_WIDTH / beam.getWidth()), (float) (BEAM_HEIGHT / beam.getHeight()))
                .tint(BEAM)
                .alpha(BEAM_ALPHA)
                .blend(BlendMode.ADDITIVE)
                .layer(FAR_LAYER);
        }
        sheet.draw(commands, cell)
             .position((float) middle, (float) row)
             .pivot((float) (sheet.getCellWidth() * HALF), (float) sheet.getCellHeight())
             .mesh(body, WrapMode.CLAMP)
             .layer(CAR_LAYER);
        if (night)
        {
            final int lights = row - CAR_TAIL_Y - bounce;
            final int side = (int) Math.round(roll * CAR_TAIL_X / (sheet.getCellWidth() * HALF));
            final float opacity = race.isBraking() ? 1.0F : CAR_TAIL_ALPHA;
            addTailLight(middle - CAR_TAIL_X, lights + side, opacity);
            addTailLight(middle + CAR_TAIL_X, lights - side, opacity);
        }
    }

    /**
     * Leans the body of the roadster on its wheels, which stay on the road.
     *
     * @param width The width of its cell, in pixels.
     * @param roll The rows its left side goes down and its right side goes up, in a bend to the right.
     * @param out The columns its top goes to the left.
     * @param rise The rows its body goes up over a bump.
     */
    private void lean(int width, double roll, double out, int rise)
    {
        body.setPosition(0, -out, roll - rise);
        body.setPosition(1, width - out, -roll - rise);
        body.setPosition(2, 0.0, CAR_WHEELS + roll - rise);
        body.setPosition(WHEELS_LEFT - 1, width, CAR_WHEELS - roll - rise);
    }

    /**
     * Returns the cell of the roadster: straight or turned by its steering, with its brake lights while it brakes.
     *
     * @return The cell of its sheet.
     */
    private int getCell()
    {
        final double steer = race.getSteer();
        final double turn = Math.abs(steer);
        int cell = 0;
        if (turn >= TURNED)
        {
            cell = (steer > 0.0 ? RIGHT_CELLS : 1) + (turn >= TURNED_HARD ? 1 : 0);
        }
        if (race.isBraking())
        {
            cell += BRAKE_CELLS;
        }
        return cell;
    }

    /**
     * Adds the glow of a tail light of the roadster.
     *
     * @param x The horizontal position of the light, in pixels of the frame.
     * @param y The vertical position of the light, in pixels of the frame.
     * @param opacity The opacity of the glow.
     */
    private void addTailLight(int x, int y, float opacity)
    {
        final Image image = assets.getGlow();
        image.draw(commands)
             .position((float) x, (float) y)
             .pivot((float) (image.getWidth() * HALF), (float) (image.getHeight() * HALF))
             .scale(CAR_TAIL_SCALE, CAR_TAIL_SCALE)
             .tint(TAIL)
             .alpha(opacity)
             .blend(BlendMode.ADDITIVE)
             .layer(CAR_LAYER);
    }

    /**
     * Returns the row of the wheels of the roadster in the last frame.
     *
     * @return The row, in pixels of the frame.
     */
    double getCarRow()
    {
        return carRow;
    }

    /**
     * Returns the view of the road.
     *
     * @return The projector.
     */
    Projector getProjector()
    {
        return projector;
    }
}
