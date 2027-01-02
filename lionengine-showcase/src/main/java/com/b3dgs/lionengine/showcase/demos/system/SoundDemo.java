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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SoundEmitter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Hand;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * The demo of the sound: bells that ring in turn and a motor that goes round, heard from the place of the listener, in
 * a room, a hall or a cave, and muffled under water.
 *
 * @since 11.0.0
 */
public final class SoundDemo implements Demo
{
    /** The size of a meter, in pixels. */
    private static final double SCALE = 20.0;
    /** The distance under which a sound is at its full strength, in meters. */
    private static final double NEAR = 2.0;
    /** The distance from which a sound is no longer heard, in meters. */
    private static final double FAR = 18.0;
    /** The places that echo, {@code null} for none. */
    private static final Reverb[] PLACES =
    {
        null, Reverb.ROOM, Reverb.HALL, Reverb.CAVE
    };
    /** The names of these places. */
    private static final String[] WORDS =
    {
        "none", "room", "hall", "cave"
    };
    /** The part of the sounds that echoes. */
    private static final double SEND = 0.45;
    /** The highest sound that passes under water, in hertz. */
    private static final double WATER = 500.0;
    /** The left, top, width and height of the water, in pixels. */
    private static final int[] POOL =
    {
        430, 196, 170, 90
    };
    /** The places of the bells and their pitch. */
    private static final double[][] BELL_PLACES =
    {
        {
            80.0, 90.0, 0.75
        },
        {
            250.0, 250.0, 0.84
        },
        {
            330.0, 70.0, 1.0
        },
        {
            90.0, 250.0, 1.12
        },
        {
            570.0, 90.0, 1.5
        }
    };
    /** The time between two bells, in seconds. */
    private static final double WAIT_TIME = 0.9;
    /** The time during which a bell shows that it rings, in seconds. */
    private static final double RING = 1.2;
    /** The speed of the rings drawn, in pixels per second. */
    private static final double SPREAD = 90.0;
    /** The middle of the way of the motor, in pixels. */
    private static final double WAY_X = 320.0;
    /** The middle of the way of the motor, in pixels. */
    private static final double WAY_Y = 166.0;
    /** The half width of the way of the motor, in pixels. */
    private static final double WAY_WIDTH = 220.0;
    /** The half height of the way of the motor, in pixels. */
    private static final double WAY_HEIGHT = 60.0;
    /** The speed of the motor on its way, in radians per second. */
    private static final double TURN = 1.1;
    /** The speed of the sound of the demo, in meters per second: slow, so that the pitch bends. */
    private static final double SOUND_SPEED = 60.0;
    /** The strength of the motor. */
    private static final double MOTOR_GAIN = 0.35;
    /** The color of the background. */
    private static final int BACK = 0xFF1C2A28;
    /** The color of the way. */
    private static final int WAY = 0xFF34443E;
    /** The color of the water. */
    private static final int BLUE = 0xFF2C5C8C;
    /** The color of a bell. */
    private static final int GOLD = 0xFFF8C83C;
    /** The color of the motor. */
    private static final int RED = 0xFFE05A4A;
    /** The color of the listener. */
    private static final int WHITE = 0xFFFFFFFF;
    /** The color of the rings, without its opacity. */
    private static final int WAVE = 0xFFF0B0;
    /** The radius of a bell, in pixels. */
    private static final float BELL_RADIUS = 7.0F;
    /** The radius of the listener, in pixels. */
    private static final float HEAD = 9.0F;
    /** The distance and the radius of an ear, in pixels. */
    private static final float EAR = 4.0F;
    /** The layer of what makes a sound. */
    private static final int LAYER = 3;
    /** The number of points of the way drawn. */
    private static final int POINTS = 48;
    /** The opacity of a ring that starts. */
    private static final double OPACITY = 200.0;
    /** The place of the opacity in a color. */
    private static final int ALPHA = 24;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The sound. */
    private final Audio audio;
    /** The group of the sounds. */
    private final MixerGroup group;
    /** The sound of a bell. */
    private final ShortSound bell;
    /** The places of the bells, and of the one of the listener at the end. */
    private final SoundEmitter[] bells = new SoundEmitter[BELL_PLACES.length + 1];
    /** How long ago each bell rang, in seconds. */
    private final double[] ages = new double[BELL_PLACES.length + 1];
    /** The place of the motor. */
    private final SoundEmitter motor = new SoundEmitter();
    /** The listener. */
    private final Hand hand = new Hand(WAY_X, WAY_Y);
    /** The place that echoes. */
    private int place;
    /** The next bell. */
    private int next;
    /** The time to the next bell, in seconds. */
    private double wait = WAIT_TIME;
    /** The place of the motor on its way, in radians. */
    private double angle;
    /** The distance of the motor, in meters. */
    private double distance;

    /**
     * Creates the demo.
     *
     * @param kit What the demo is given.
     */
    public SoundDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        audio = kit.getAudio();
        group = audio.getGroup(MixerGroup.EFFECTS);
        final ShortSoundCache cache = new ShortSoundCache(kit.getResources());
        bell = cache.load(new ResourceKey("sounds/bell.wav"));
        kit.own(bell::release);
        final ShortSound engine = cache.load(new ResourceKey("sounds/motor.wav"));
        kit.own(engine::release);
        engine.setLooping(true);
        engine.setGain(MOTOR_GAIN);
        for (int i = 0; i < bells.length; i++)
        {
            bells[i] = new SoundEmitter();
            ages[i] = RING;
        }
        for (int i = 0; i < BELL_PLACES.length; i++)
        {
            bells[i].setPosition(BELL_PLACES[i][0] / SCALE, BELL_PLACES[i][1] / SCALE);
            bells[i].setPitch(BELL_PLACES[i][2]);
        }
        final double near = audio.getNearDistance();
        final double far = audio.getFarDistance();
        audio.setSpatialRange(NEAR, FAR);
        kit.own(() -> restore(near, far));
        moveMotor(0.0);
        audio.play(engine, Audio.MAX_PRIORITY, motor);
    }

    /**
     * Gives the sound of the game back as it was.
     *
     * @param near The distance of full strength before the demo, in meters.
     * @param far The distance of silence before the demo, in meters.
     */
    private void restore(double near, double far)
    {
        audio.stopAll();
        audio.setSpatialRange(near, far);
        group.setLowPass(Audio.NO_LOW_PASS);
        group.setReverbSend(Audio.MIN_REVERB_SEND);
    }

    /**
     * Tells whether the listener is under water.
     *
     * @return {@code true} if it is.
     */
    boolean isUnderWater()
    {
        final double x = hand.getX() - POOL[0];
        final double y = hand.getY() - POOL[1];
        return x >= 0.0 && y >= 0.0 && x < POOL[2] && y < POOL[2 + 1];
    }

    /**
     * Moves the motor and bends its pitch with its speed towards the listener.
     *
     * @param seconds The time of the step, in seconds.
     */
    private void moveMotor(double seconds)
    {
        angle = (angle + TURN * seconds) % Math.TAU;
        motor.setPosition(getWayX(angle) / SCALE, getWayY(angle) / SCALE);
        final double before = distance;
        distance = Math.hypot(motor.getX() - hand.getX() / SCALE, motor.getY() - hand.getY() / SCALE);
        if (seconds > 0.0)
        {
            final double away = (distance - before) / seconds;
            motor.setPitch(Math.clamp(SOUND_SPEED / (SOUND_SPEED + away), 1.0 / 2.0, 2.0));
        }
    }

    /**
     * Returns a place of the way of the motor.
     *
     * @param turn The place on the way, in radians.
     * @return The horizontal place, in pixels.
     */
    private static double getWayX(double turn)
    {
        return WAY_X + WAY_WIDTH * Turn.cos(turn);
    }

    /**
     * Returns a place of the way of the motor.
     *
     * @param turn The place on the way, in radians.
     * @return The vertical place, in pixels.
     */
    private static double getWayY(double turn)
    {
        return WAY_Y + WAY_HEIGHT * Turn.sin(turn);
    }

    /**
     * Rings a bell.
     *
     * @param index The bell.
     */
    private void ring(int index)
    {
        audio.play(bell, bells[index]);
        ages[index] = 0.0;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        hand.update(controls, seconds);
        audio.setListener(hand.getX() / SCALE, hand.getY() / SCALE);
        if (controls.wasPressed(DemoControls.SECOND))
        {
            place = (place + 1) % PLACES.length;
            if (PLACES[place] == null)
            {
                group.setReverbSend(Audio.MIN_REVERB_SEND);
            }
            else
            {
                audio.setReverb(PLACES[place]);
                group.setReverbSend(SEND);
            }
        }
        final boolean water = isUnderWater();
        group.setLowPass(water ? WATER : Audio.NO_LOW_PASS);
        for (int i = 0; i < ages.length; i++)
        {
            ages[i] = Math.min(RING, ages[i] + seconds);
        }
        moveMotor(seconds);
        if (controls.wasPressed(DemoControls.FIRST))
        {
            bells[BELL_PLACES.length].setPosition(hand.getX() / SCALE, hand.getY() / SCALE);
            ring(BELL_PLACES.length);
        }
        wait -= seconds;
        if (wait <= 0.0)
        {
            wait += WAIT_TIME;
            ring(next);
            next = (next + 1) % BELL_PLACES.length;
        }
        final Report report = kit.getReport();
        report.set(0, "place", WORDS[place]);
        report.set(1, "voices", audio.getPlayingCount());
        report.set(2, "water", water ? "yes" : "no");
    }

    /**
     * Draws the ring of a bell that rings, and the bell.
     *
     * @param commands The commands of the frame.
     * @param index The bell.
     */
    private void renderBell(CommandBuffer commands, int index)
    {
        final Shapes pen = kit.getShapes();
        final float x = (float) (bells[index].getX() * SCALE);
        final float y = (float) (bells[index].getY() * SCALE);
        if (ages[index] < RING)
        {
            final int opacity = (int) (OPACITY * (1.0 - ages[index] / RING));
            pen.layer(2).color(opacity << ALPHA | WAVE);
            pen.circle(commands, x, y, (float) (BELL_RADIUS + ages[index] * SPREAD));
        }
        if (index < BELL_PLACES.length)
        {
            pen.layer(LAYER).color(GOLD).fillCircle(commands, x, y, BELL_RADIUS);
        }
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        kit.fill(commands, 1, BLUE, POOL[0], POOL[1], POOL[2], POOL[2 + 1]);
        final Shapes pen = kit.getShapes();
        pen.layer(1).color(WAY).width(2.0F);
        for (int i = 0; i < POINTS; i++)
        {
            final double from = Math.TAU * i / POINTS;
            final double to = Math.TAU * (i + 1) / POINTS;
            pen.line(commands, (float) getWayX(from), (float) getWayY(from), (float) getWayX(to), (float) getWayY(to));
        }
        for (int i = 0; i < bells.length; i++)
        {
            renderBell(commands, i);
        }
        pen.width(1.0F).layer(LAYER).color(RED);
        pen.fillCircle(commands, (float) getWayX(angle), (float) getWayY(angle), BELL_RADIUS);
        final double x = hand.getX();
        final double y = hand.getY();
        pen.layer(LAYER + 1).color(WHITE).fillCircle(commands, (float) x, (float) y, HEAD);
        pen.fillCircle(commands, (float) (x - HEAD), (float) y, EAR);
        pen.fillCircle(commands, (float) (x + HEAD), (float) y, EAR);
    }
}
