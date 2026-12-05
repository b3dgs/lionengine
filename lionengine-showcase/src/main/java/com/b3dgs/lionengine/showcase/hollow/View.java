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

import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws the hollow through the camera: the ground, the things standing on it, the bodies, the loot and the fighters,
 * the tops of the tall things, then the effects.
 *
 * <p>
 * The three tile layers of the level are drawn in whole pixels from the pixel rectangle of the camera, and every
 * sprite is placed from that same rectangle, so that nothing slides against the tiles. On the layer of the fighters,
 * the bodies come first, then the loot, then the living from the farthest to the nearest, so that the one in front
 * hides the one behind; the tops layer then hides whoever walks behind a tree or a wall.
 * </p>
 */
final class View
{
    /** Layer of the ground. */
    static final int GROUND_LAYER = 1;
    /** Layer of the things standing on the ground. */
    static final int THING_LAYER = 2;
    /** Layer of the bodies, the loot and the fighters. */
    static final int ACTOR_LAYER = 3;
    /** Layer of the tops of the tall things. */
    static final int TOP_LAYER = 4;
    /** Layer of the effects. */
    static final int EFFECT_LAYER = 5;

    /** Most fighters sorted in a frame. */
    private static final int CAPACITY = 64;
    /** Animation of each effect type. */
    private static final String[] EFFECTS =
    {
        "slash", "blood", "bones"
    };
    /** Animation of the glint of the loot. */
    private static final String GLINT = "glint";
    /** Blinks of a safe soldier, per second. */
    private static final double BLINK = 14.0;
    /** Opacity of a safe soldier when dimmed. */
    private static final float DIMMED = 0.45F;
    /** Tint of a struck fighter. */
    private static final int STRUCK = 0xFFFF7068;
    /** Time a body takes to fade before it is removed, in seconds. */
    private static final double FADE = 1.0;
    /** Time the loot takes to hop when it lands, in seconds. */
    private static final double HOP_TIME = 0.3;
    /** Height of the hop of the loot, in meters. */
    private static final double HOP = 0.3;
    /** Time between two glints of an item, in seconds. */
    private static final double GLINT_PERIOD = 2.4;
    /** Delay of the glint from an item to the next, in seconds. */
    private static final double GLINT_SHIFT = 0.37;

    /** The assets. */
    private final Assets assets;
    /** The command buffer. */
    private final CommandBuffer commands;
    /** The definitions of the items, in the order of the loot sheet. */
    private final List<ItemDefinition> definitions;
    /** The living fighters of the frame, from the farthest to the nearest. */
    private final long[] sorted = new long[CAPACITY];
    /** The height of each sorted fighter, in meters. */
    private final double[] heights = new double[CAPACITY];
    /** Count of sorted fighters. */
    private int count;
    /** Pixels per meter of the frame. */
    private double scale;
    /** Left edge of the frame in map pixels. */
    private int pixelX;
    /** Bottom edge of the frame in map pixels, Y up. */
    private int pixelY;
    /** Presentation factor of the frame. */
    private double alpha;

    /**
     * Creates the view.
     *
     * @param game The game.
     */
    View(Game game)
    {
        assets = game.getAssets();
        commands = game.getCommands();
        definitions = assets.getWares().getCatalog().getDefinitions();
        final Level level = assets.getLevel();
        level.getGround().setLayer(GROUND_LAYER);
        level.getThings().setLayer(THING_LAYER);
        level.getTops().setLayer(TOP_LAYER);
    }

    /**
     * Draws the hollow.
     *
     * @param stage The rules.
     * @param camera The camera.
     * @param factor The presentation factor of the frame.
     */
    void render(Stage stage, Camera camera, double factor)
    {
        alpha = factor;
        scale = camera.getPixelsPerMeter();
        pixelX = camera.getPixelX(factor);
        pixelY = camera.getPixelY(factor);
        final Level level = assets.getLevel();
        level.getGround().render(commands, pixelX, pixelY, Game.WIDTH, Game.HEIGHT);
        level.getThings().render(commands, pixelX, pixelY, Game.WIDTH, Game.HEIGHT);
        level.getTops().render(commands, pixelX, pixelY, Game.WIDTH, Game.HEIGHT);
        final Realm realm = stage.getRealm();
        count = 0;
        renderBodies(realm);
        renderLoot(realm);
        for (int i = 0; i < count; i++)
        {
            renderFighter(realm, sorted[i]);
        }
        renderEffects(stage.getEffects());
    }

    /**
     * Draws the bodies and sorts the living.
     *
     * @param realm The objects.
     */
    private void renderBodies(Realm realm)
    {
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            place(realm, query.getId(i));
        }
        place(realm, realm.getSoldier());
    }

    /**
     * Draws a fighter now if it is a body, else sorts it among the living.
     *
     * @param realm The objects.
     * @param id The fighter.
     */
    private void place(Realm realm, long id)
    {
        if (realm.getFighter(id).isDead())
        {
            renderFighter(realm, id);
        }
        else if (count < CAPACITY)
        {
            final double height = realm.getPosition(id).getY();
            int index = count;
            while (index > 0 && heights[index - 1] < height)
            {
                heights[index] = heights[index - 1];
                sorted[index] = sorted[index - 1];
                index--;
            }
            heights[index] = height;
            sorted[index] = id;
            count++;
        }
    }

    /**
     * Draws a fighter: the frame of its pose, mirrored when it faces left, its feet at its place.
     *
     * @param realm The objects.
     * @param id The fighter.
     */
    private void renderFighter(Realm realm, long id)
    {
        final boolean soldier = id == realm.getSoldier();
        final Fighter fighter = realm.getFighter(id);
        final SpriteSheet sheet;
        final Image image;
        if (soldier)
        {
            sheet = assets.getSoldier();
            image = sheet.getImage();
        }
        else
        {
            final Kind kind = realm.getMonster(id).getKind();
            sheet = assets.getMonsterSheet(kind);
            image = assets.getMonsterImage(kind);
        }
        final Transformable position = realm.getPosition(id);
        final Facing facing = fighter.getFacing();
        final int cell = frame(sheet.getAnimation(fighter.getPose().getAnimation(facing)), fighter.getPoseTime());
        final double x = interpolate(position.getPreviousX(), position.getX());
        final double feet = interpolate(position.getPreviousY(), position.getY()) - Tuning.BODY_HEIGHT / 2.0;
        commands.add(image.getTexture(),
                     sheet.getCellX(cell),
                     sheet.getCellY(cell),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position(screenX(x), screenY(feet))
                .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY())
                .scale(facing.isMirrored() ? -1.0F : 1.0F, 1.0F)
                .alpha(opacity(fighter, soldier))
                .layer(ACTOR_LAYER);
        if (fighter.getPose() == Pose.HURT)
        {
            commands.tint(STRUCK);
        }
    }

    /**
     * Returns the opacity of a fighter: a soldier that was just struck blinks, a body of a monster fades away.
     *
     * @param fighter The fighter.
     * @param soldier {@code true} for the soldier.
     * @return The opacity, from {@code 0} to {@code 1}.
     */
    private static float opacity(Fighter fighter, boolean soldier)
    {
        float opacity = 1.0F;
        if (soldier)
        {
            if (!fighter.isDead() && fighter.isSafe() && (int) (fighter.getSafe() * BLINK) % 2 == 0)
            {
                opacity = DIMMED;
            }
        }
        else if (fighter.isDead())
        {
            opacity = (float) Math.clamp((Tuning.CORPSE_TIME - fighter.getPoseTime()) / FADE, 0.0, 1.0);
        }
        return opacity;
    }

    /**
     * Draws the loot: each item hops when it lands, then glints now and then.
     *
     * @param realm The objects.
     */
    private void renderLoot(Realm realm)
    {
        final SpriteSheet sheet = assets.getLoot();
        final SpriteSheet effects = assets.getEffects();
        final Animation glint = effects.getAnimation(GLINT);
        final double glintTime = glint.getFrameCount() * glint.getFrameDuration(0);
        final Query query = realm.getLootQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Loot loot = realm.getLoot(id);
            final Transformable position = realm.getPosition(id);
            final double age = loot.getAge();
            final double hop = age < HOP_TIME ? Math.sin(age / HOP_TIME * Math.PI) * HOP : 0.0;
            final float x = screenX(position.getX());
            final float y = screenY(position.getY() + hop);
            drawCentered(sheet, cellOf(loot.getItem().getDefinition()), x, y);
            commands.layer(ACTOR_LAYER);
            final double phase = (age + i * GLINT_SHIFT) % GLINT_PERIOD;
            if (phase < glintTime)
            {
                drawCentered(effects, frame(glint, phase), x, y);
                commands.layer(ACTOR_LAYER);
            }
        }
    }

    /**
     * Returns the cell of an item in the loot sheet.
     *
     * @param definition The definition of the item.
     * @return The cell: the index of the definition in the catalog.
     */
    private int cellOf(ItemDefinition definition)
    {
        int cell = 0;
        for (int i = 0; i < definitions.size(); i++)
        {
            if (definitions.get(i) == definition)
            {
                cell = i;
            }
        }
        return cell;
    }

    /**
     * Draws the effects, the trail of a swing turned toward its aim.
     *
     * @param effects The effects.
     */
    private void renderEffects(Effects effects)
    {
        final SpriteSheet sheet = assets.getEffects();
        for (int i = 0; i < Effects.COUNT; i++)
        {
            if (effects.isActive(i))
            {
                final Animation animation = sheet.getAnimation(EFFECTS[effects.getType(i)]);
                drawCentered(sheet,
                             frame(animation, effects.getAge(i)),
                             screenX(effects.getX(i)),
                             screenY(effects.getY(i)));
                commands.rotation((float) effects.getAngle(i)).layer(EFFECT_LAYER);
            }
        }
    }

    /**
     * Adds a cell of a sheet, its middle at a place of the screen.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void drawCentered(SpriteSheet sheet, int cell, float x, float y)
    {
        commands.add(sheet.getImage().getTexture(),
                     sheet.getCellX(cell),
                     sheet.getCellY(cell),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position(x, y)
                .pivot((float) (sheet.getCellWidth() / 2.0), (float) (sheet.getCellHeight() / 2.0));
    }

    /**
     * Returns the cell an animation shows at a time, every frame lasting as long as the first one.
     *
     * @param animation The animation.
     * @param time The time since its start, in seconds.
     * @return The cell.
     */
    private static int frame(Animation animation, double time)
    {
        final int frames = animation.getFrameCount();
        final int index = (int) (Math.max(0.0, time) / animation.getFrameDuration(0));
        final boolean loop = animation.getLoop() == AnimationLoop.LOOP;
        return animation.getFrame(loop ? index % frames : Math.min(index, frames - 1));
    }

    /**
     * Interpolates a coordinate for the frame.
     *
     * @param previous The value at the step start.
     * @param current The current value.
     * @return The value drawn.
     */
    private double interpolate(double previous, double current)
    {
        return previous + (current - previous) * alpha;
    }

    /**
     * Converts a horizontal coordinate to the screen.
     *
     * @param x The coordinate, in meters.
     * @return The position, in whole pixels of the frame.
     */
    private float screenX(double x)
    {
        return (float) (Math.floor(x * scale) - pixelX);
    }

    /**
     * Converts a vertical coordinate to the screen.
     *
     * @param y The coordinate, in meters, Y up.
     * @return The position, in whole pixels of the frame, Y down.
     */
    private float screenY(double y)
    {
        return (float) (Game.HEIGHT - (Math.floor(y * scale) - pixelY));
    }
}
