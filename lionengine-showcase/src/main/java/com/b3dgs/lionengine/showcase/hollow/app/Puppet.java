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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Facing;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Pose;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Soldier;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws the soldier as it is equipped: its body, then what it wears, each an image laid out as the sheet of the body
 * (ADR-0188).
 *
 * <p>
 * The layers are the body, the armor, the helm, the shield and the weapon (the bare fist when no weapon is worn).
 * Their order follows the side faced, so that the shield hides the body it is held in front of and is hidden by it
 * when the soldier shows its back. The frames of a swing are spread over the time of the swing of the weapon worn: a
 * slow axe is shown slow. The sheet has no pose of a raised shield: a raised shield is drawn
 * {@value #GUARD_LIFT} m higher and {@value #GUARD_SHIFT} m toward the side it is raised toward.
 * </p>
 */
final class Puppet
{
    /** Layer: the body. */
    private static final int BODY = 0;
    /** Layer: the armor. */
    private static final int ARMOR = 1;
    /** Layer: the helm. */
    private static final int HEAD = 2;
    /** Layer: the shield. */
    private static final int SHIELD = 3;
    /** Layer: the weapon. */
    private static final int WEAPON = 4;
    /** Layer order when the soldier shows its front. */
    private static final int[] FRONT =
    {
        BODY, ARMOR, HEAD, SHIELD, WEAPON
    };
    /** The right arm is nearer when facing east. */
    private static final int[] EAST =
    {
        SHIELD, BODY, ARMOR, HEAD, WEAPON
    };
    /** The shield arm is nearer when facing west. */
    private static final int[] WEST =
    {
        WEAPON, BODY, ARMOR, HEAD, SHIELD
    };
    /** Both hands are beyond the torso when facing north. */
    private static final int[] NORTH =
    {
        WEAPON, SHIELD, BODY, ARMOR, HEAD
    };
    /** Blinks of a safe soldier, per second. */
    private static final double BLINK = 14.0;
    /** Opacity of a safe soldier when dimmed. */
    private static final float DIMMED = 0.45F;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Lift of a raised shield, in meters. */
    private static final double GUARD_LIFT = 0.12;
    /** Shift of a raised shield toward the side it is raised toward, in meters. */
    private static final double GUARD_SHIFT = 0.1;

    /** The assets. */
    private final Assets assets;
    /** The brush. */
    private final Brush brush;
    /** The flash of a struck soldier. */
    private final Material struck = View.createStruck();
    /** The image of each layer for the frame, {@code null} for a layer not worn. */
    private final Image[] images = new Image[WEAPON + 1];

    /**
     * Creates the puppet.
     *
     * @param assets The assets.
     * @param brush The brush of the view.
     */
    Puppet(Assets assets, Brush brush)
    {
        this.assets = assets;
        this.brush = brush;
    }

    /**
     * Draws the soldier.
     *
     * @param stage The rules.
     */
    void render(Stage stage)
    {
        final Realm realm = stage.getRealm();
        final Fighter fighter = realm.getFighter(realm.getSoldier());
        final Transformable position = realm.getPosition(realm.getSoldier());
        final SpriteSheet sheet = assets.getSoldier();
        final Facing facing = fighter.getFacing();
        final Animation animation = sheet.getAnimation(fighter.getPose().getAnimation(facing));
        final Soldier soldier = stage.getSoldier();
        final int cell = cell(animation, fighter, soldier);
        dress(stage.getBag().getEquipment(), sheet);
        final double x = position.getX(brush.getAlpha());
        final double feet = position.getY(brush.getAlpha()) - Tuning.BODY_HEIGHT * HALF;
        final boolean dimmed = isDimmed(fighter);
        for (final int layer : layers(facing))
        {
            if (images[layer] != null)
            {
                final double shift = shift(layer, soldier);
                final double lift = shift > 0.0 ? GUARD_LIFT : 0.0;
                final CommandBuffer commands = brush.draw(sheet,
                                                          images[layer],
                                                          cell,
                                                          x + soldier.getGuardX() * shift,
                                                          feet + soldier.getGuardY() * shift + lift);
                commands.scale(facing.isMirrored() ? -1.0F : 1.0F, 1.0F)
                        .alpha(dimmed ? DIMMED : 1.0F)
                        .layer(View.ACTOR_LAYER);
                if (fighter.isStruck())
                {
                    commands.material(struck);
                }
            }
        }
    }

    /**
     * Orders the equipment according to which arm is nearest the viewer.
     *
     * @param facing The direction of the soldier.
     * @return The layers from back to front.
     */
    private static int[] layers(Facing facing)
    {
        return switch (facing)
        {
            case DOWN -> FRONT;
            case UP -> NORTH;
            case RIGHT, DOWN_RIGHT, UP_RIGHT -> EAST;
            case LEFT, DOWN_LEFT, UP_LEFT -> WEST;
        };
    }

    /**
     * Tells whether the soldier is drawn dimmed: it blinks while it is safe after a hit.
     *
     * @param fighter The body of the soldier.
     * @return {@code true} for the dimmed half of the blink.
     */
    private static boolean isDimmed(Fighter fighter)
    {
        return !fighter.isDead() && fighter.isSafe() && (int) (fighter.getSafe() * BLINK) % 2 == 0;
    }

    /**
     * Returns the shift of a layer toward the side the shield is raised toward.
     *
     * @param layer The layer.
     * @param soldier The soldier.
     * @return The shift, in meters: {@value #GUARD_SHIFT} for the raised shield, {@code 0} otherwise.
     */
    private static double shift(int layer, Soldier soldier)
    {
        return layer == SHIELD && soldier.isGuarding() ? GUARD_SHIFT : 0.0;
    }

    /**
     * Returns the cell of the sheet to draw: the one of the swing while the soldier swings, as far as the swing went,
     * else the one of the time of the pose.
     *
     * @param animation The animation of the pose.
     * @param fighter The body of the soldier.
     * @param soldier The soldier.
     * @return The cell.
     */
    private static int cell(Animation animation, Fighter fighter, Soldier soldier)
    {
        final int cell;
        if (fighter.getPose() == Pose.ATTACK && soldier.isSwinging())
        {
            final int frames = animation.getFrameCount();
            cell = animation.getFrame(Math.min(frames - 1, (int) (soldier.getSwingPart() * frames)));
        }
        else
        {
            cell = animation.getFrameAt(fighter.getPoseTime());
        }
        return cell;
    }

    /**
     * Picks the image of each layer from what the soldier wears.
     *
     * @param worn The equipment.
     * @param sheet The sheet of the body.
     */
    private void dress(Equipment worn, SpriteSheet sheet)
    {
        images[BODY] = sheet.getImage();
        images[ARMOR] = image(worn.getItem(Bag.ARMOR), null);
        images[HEAD] = image(worn.getItem(Bag.HEAD), null);
        images[SHIELD] = image(worn.getItem(Bag.SHIELD), null);
        images[WEAPON] = image(worn.getItem(Bag.WEAPON), assets.getFist());
    }

    /**
     * Returns the image of an item worn.
     *
     * @param item The item, {@code null} for an empty slot.
     * @param none The image of an empty slot, {@code null} for nothing.
     * @return The image, {@code null} for nothing to draw.
     */
    private Image image(Item item, Image none)
    {
        return item == null ? none : assets.getWorn(item.getDefinition().getId());
    }
}
