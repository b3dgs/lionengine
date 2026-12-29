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
package com.b3dgs.lionengine.graphics.skeleton;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * One figure of a {@link SkeletonDefinition}: posed by its animations and by the game, placed on the frame, and drawn
 * slot by slot (REQ-SKEL-003 to REQ-SKEL-006, ADR-0501).
 *
 * <p>
 * Pose: two {@link SkeletonPlayer}s, the base ({@link #getBase()}) that moves the whole figure and the overlay
 * ({@link #getOverlay()}) that takes some bones from it, advanced by {@link #update(double)} in the update step only.
 * Over them, the game adds a turn to a bone ({@link #setBoneOffset(String, double)}) or imposes its angle
 * ({@link #setBoneAim(String, double)}).
 * </p>
 *
 * <p>
 * Place: the origin of the figure, the point its bones without parent are placed from, is drawn at the position, in
 * pixels of the logical frame, Y down. The figure is mirrored about its vertical axis, then scaled, then turned, then
 * moved, all about its origin. The scale is one number for both axes, the pixels of the frame in a pixel of the art, so
 * that every part stays a scaled and turned rectangle. On a mirrored figure the angles of the bones are reversed with
 * their pictures.
 * </p>
 *
 * <p>
 * Slots: each shows one of its attachments, or none ({@link #setAttachment(String, String)}). A slot is hidden alone,
 * or with every slot of a bone and of the bones under it ({@link #setBoneVisible(String, boolean)}): a limb that is
 * gone. A hidden bone goes on moving: its place can be asked.
 * </p>
 *
 * <p>
 * Drawing: {@link #render(CommandBuffer)} adds one entry per slot that shows something, in the order of the slots, all
 * at the layer, with the tint and the alpha of the figure. The images belong to the {@link SheetGroup} given at the
 * creation, whose handle is not kept: once it is released the figure can no longer be drawn. A figure releases nothing.
 * </p>
 *
 * <p>
 * Runtime thread only (ADR-0018). The setters belong to the update phase; rendering changes nothing of the figure. The
 * place of a bone always follows the last call, before or after {@link #update(double)}: the pose is computed again
 * when something changed. Nothing allocates but the creation and {@link #createSprite(String)}. A name the skeleton
 * does not have is an {@link IllegalStateException} that names it, and changes nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Skeleton
{
    /** Name of the position, for the messages. */
    private static final String NAME_POSITION = "Position";
    /** Name of the scale, for the messages. */
    private static final String NAME_SCALE = "Scale";

    /** The definition. */
    private final SkeletonDefinition definition;
    /** The player of the whole figure. */
    private final SkeletonPlayer base;
    /** The player over the base. */
    private final SkeletonPlayer overlay;
    /** The joints, in the axes of the figure. */
    private final SkeletonJoints joints;
    /** What the slots show. */
    private final SkeletonSlots slots;
    /** {@code true} when the game changed a bone since the joints were placed, or they never were. */
    private boolean moved = true;
    /** The revision of the pose the joints were placed with. */
    private int placed;
    /** Horizontal position of the origin, in pixels of the frame. */
    private double x;
    /** Vertical position of the origin, in pixels of the frame. */
    private double y;
    /** Rotation about the origin, in degrees. */
    private double rotation;
    /** Cosine of the rotation. */
    private double cos = 1.0;
    /** Sine of the rotation. */
    private double sin;
    /** Pixels of the frame in a pixel of the art. */
    private double scale = 1.0;
    /** {@code true} if the left and the right of the figure are exchanged. */
    private boolean flipped;
    /** Tint of the entries, {@code 0xAARRGGBB}. */
    private int tint = CommandBuffer.NO_TINT;
    /** Alpha of the entries, in {@code [0, 1]}. */
    private double alpha = 1.0;
    /** Layer of the entries. */
    private int layer;
    /** Material of every attachment, {@code null} for none. */
    private Material material;

    /**
     * Creates a figure at rest, its origin at {@code (0, 0)}, each slot showing its first attachment unless it is
     * declared empty.
     *
     * @param definition The definition (never {@code null}).
     * @param sheets The sheets of the pictures, those of {@link SkeletonDefinition#getSheets()} at least, which keep
     *            the ownership of their images (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or a frame is not a cell of its sheet.
     * @throws IllegalStateException If a sheet is not in the group, the handle of the group is released, or called on
     *             another thread than the owner of its cache.
     */
    public Skeleton(SkeletonDefinition definition, SheetGroup sheets)
    {
        super();

        Checks.notNull(definition, "Definition");
        Checks.notNull(sheets, "Sheets");
        this.definition = definition;
        slots = new SkeletonSlots(definition.getSlots(), sheets);
        joints = new SkeletonJoints(definition);
        base = new SkeletonPlayer(definition, null);
        overlay = new SkeletonPlayer(definition, base);
    }

    /**
     * Returns the definition.
     *
     * @return The definition.
     */
    public SkeletonDefinition getDefinition()
    {
        return definition;
    }

    /**
     * Returns the player of the whole figure.
     *
     * @return The player, the same at every call.
     */
    public SkeletonPlayer getBase()
    {
        return base;
    }

    /**
     * Returns the player over the base: the bones its animation has a track for follow it instead of the base.
     *
     * @return The player, the same at every call.
     */
    public SkeletonPlayer getOverlay()
    {
        return overlay;
    }

    /**
     * Advances the two players, their animations and their blends. Allocates nothing.
     *
     * @param step The update step, in seconds, zero or positive and finite.
     * @throws IllegalArgumentException If the step is negative or not finite; nothing is changed.
     */
    public void update(double step)
    {
        Checks.notNegative(step, "Step");
        base.startBlend();
        overlay.startBlend();
        base.update(step);
        overlay.update(step);
    }

    /**
     * Returns the horizontal position.
     *
     * @return The position of the origin, in pixels of the logical frame, {@code 0} by default.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position.
     *
     * @return The position of the origin, in pixels of the logical frame, Y down, {@code 0} by default.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Sets where the origin of the figure is.
     *
     * @param newX The horizontal position, in pixels of the logical frame (finite).
     * @param newY The vertical position, in pixels of the logical frame, Y down (finite).
     * @throws IllegalArgumentException If a value is not finite.
     */
    public void setPosition(double newX, double newY)
    {
        Checks.finite(newX, newY, NAME_POSITION);
        x = newX;
        y = newY;
    }

    /**
     * Returns the rotation of the figure.
     *
     * @return The rotation, in degrees, counter-clockwise on the screen, as given; {@code 0} by default.
     */
    public double getRotation()
    {
        return rotation;
    }

    /**
     * Sets the rotation of the whole figure about its origin, applied after the mirror.
     *
     * @param degrees The rotation, in degrees, counter-clockwise as seen on the screen (finite).
     * @throws IllegalArgumentException If the value is not finite.
     */
    public void setRotation(double degrees)
    {
        rotation = Checks.finite(degrees, "Rotation");
        cos = Angles.cos(degrees);
        sin = Angles.sin(degrees);
    }

    /**
     * Returns the scale.
     *
     * @return The pixels of the frame in a pixel of the art, {@code 1} by default.
     */
    public double getScale()
    {
        return scale;
    }

    /**
     * Sets the scale of the figure about its origin, on both axes.
     *
     * @param value The pixels of the frame in a pixel of the art, positive and finite.
     * @throws IllegalArgumentException If the value is not positive and finite.
     */
    public void setScale(double value)
    {
        scale = Checks.positive(value, NAME_SCALE);
    }

    /**
     * Tells whether the figure is mirrored.
     *
     * @return {@code true} if its left and its right are exchanged, {@code false} by default.
     */
    public boolean isMirrored()
    {
        return flipped;
    }

    /**
     * Mirrors the figure about the vertical axis of its origin: a figure drawn looking to the right looks to the left.
     *
     * @param mirrored {@code true} to exchange its left and its right.
     */
    public void setMirrored(boolean mirrored)
    {
        flipped = mirrored;
    }

    /**
     * Returns the tint.
     *
     * @return The tint, packed {@code 0xAARRGGBB}, {@link CommandBuffer#NO_TINT} by default.
     */
    public int getTint()
    {
        return tint;
    }

    /**
     * Sets the tint of every part, multiplied with its colors by the backend.
     *
     * @param argb The tint, packed {@code 0xAARRGGBB}; {@link CommandBuffer#NO_TINT} for none.
     */
    public void setTint(int argb)
    {
        tint = argb;
    }

    /**
     * Returns the alpha.
     *
     * @return The alpha in {@code [0, 1]}, {@code 1} by default.
     */
    public double getAlpha()
    {
        return alpha;
    }

    /**
     * Sets the alpha of every part. Each part is faded on its own: where two of them overlap, the one behind is seen
     * through the other.
     *
     * @param value The alpha in {@code [0, 1]}: {@code 1} opaque, {@code 0} invisible.
     * @throws IllegalArgumentException If the value is outside {@code [0, 1]} or not a number.
     */
    public void setAlpha(double value)
    {
        alpha = Checks.unit(value, "Alpha");
    }

    /**
     * Returns the layer.
     *
     * @return The layer of the entries, {@code 0} by default.
     */
    public int getLayer()
    {
        return layer;
    }

    /**
     * Sets the layer of the entries: they are presented by ascending layer, then in the order added.
     *
     * @param value The layer.
     */
    public void setLayer(int value)
    {
        layer = value;
    }

    /**
     * Returns the material every attachment is drawn with.
     *
     * @return The material, {@code null} for none.
     */
    public Material getMaterial()
    {
        return material;
    }

    /**
     * Sets the material every attachment is drawn with: a shader of the game computes their colors, for example a
     * flash or a dissolve of the whole character (ADR-0581, REQ-SPRITE-020). The skeleton keeps the material and
     * gives it to each entry it draws, with the values it has then ({@link CommandBuffer#material(Material)}). Each
     * attachment is its own entry: the shader reads the pixels of one attachment.
     *
     * @param value The material, {@code null} for none.
     */
    public void setMaterial(Material value)
    {
        material = value;
    }

    /**
     * Draws the pictures of a sheet from another image laid out as its own, such as a variant baked by the cache: the
     * colors of a team, or a white figure during a hit. Allocates nothing.
     *
     * @param sheet The id of the sheet (never {@code null}).
     * @param variant The image, of the size of the one of the sheet, owned by its acquirer; {@code null} for the image
     *            of the sheet, the default.
     * @throws IllegalArgumentException If the sheet is {@code null}, or the image is not of the size of the one of the
     *             sheet; nothing is changed.
     * @throws IllegalStateException If no attachment of the skeleton is of this sheet, or an image is released; nothing
     *             is changed.
     */
    public void setVariant(ResourceKey sheet, Image variant)
    {
        Checks.notNull(sheet, "Sheet");
        slots.setVariant(sheet, variant);
    }

    /**
     * Returns the attachment of a slot.
     *
     * @param slot The name of the slot.
     * @return The name of the attachment, {@code null} for none.
     * @throws IllegalStateException If the skeleton has no slot of this name.
     */
    public String getAttachment(String slot)
    {
        final SlotPicture picture = slots.get(definition.getSlotIndex(slot));
        return picture == null ? null : picture.getName();
    }

    /**
     * Changes the picture a slot shows.
     *
     * @param slot The name of the slot.
     * @param attachment The name of one of its attachments, {@code null} for none.
     * @throws IllegalStateException If the skeleton has no slot of this name, or the slot no attachment of this name;
     *             nothing is changed.
     */
    public void setAttachment(String slot, String attachment)
    {
        slots.set(definition.getSlotIndex(slot), attachment);
    }

    /**
     * Tells whether a slot is drawn: it is not hidden, it has an attachment, and neither its bone nor one above it is
     * hidden.
     *
     * @param slot The name of the slot.
     * @return {@code true} if drawn.
     * @throws IllegalStateException If the skeleton has no slot of this name.
     */
    public boolean isSlotVisible(String slot)
    {
        return isDrawn(definition.getSlotIndex(slot));
    }

    /**
     * Hides a slot, or shows it again with the attachment it has.
     *
     * @param slot The name of the slot.
     * @param visible {@code false} to hide it.
     * @throws IllegalStateException If the skeleton has no slot of this name.
     */
    public void setSlotVisible(String slot, boolean visible)
    {
        slots.setVisible(definition.getSlotIndex(slot), visible);
    }

    /**
     * Tells whether a bone is shown: neither the bone nor one above it is hidden.
     *
     * @param bone The name of the bone.
     * @return {@code true} if shown.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public boolean isBoneVisible(String bone)
    {
        return joints.isShown(definition.getBoneIndex(bone));
    }

    /**
     * Hides the slots of a bone and those of every bone under it, or shows them again; what is hidden on its own under
     * it stays hidden.
     *
     * @param bone The name of the bone.
     * @param visible {@code false} to hide it.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public void setBoneVisible(String bone, boolean visible)
    {
        joints.setVisible(definition.getBoneIndex(bone), visible);
    }

    /**
     * Adds a turn to a bone, over its animations: a head that looks up, a hand that shakes. What follows the bone turns
     * with it.
     *
     * @param bone The name of the bone.
     * @param degrees The turn, in degrees, counter-clockwise on the screen before the mirror (finite); {@code 0}, the
     *            default, for none.
     * @throws IllegalArgumentException If the turn is not finite.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public void setBoneOffset(String bone, double degrees)
    {
        joints.setOffset(definition.getBoneIndex(bone), Checks.finite(degrees, "Offset"));
        moved = true;
    }

    /**
     * Imposes the angle of a bone in the figure, whatever its animations and the bones above it: an arm that points at
     * a target. The offset of the bone does nothing meanwhile.
     *
     * @param bone The name of the bone.
     * @param degrees The angle in the axes of the figure, before its mirror and its rotation, in degrees,
     *            counter-clockwise on the screen (finite): {@code 0} shows the pictures of the bone as they are drawn.
     * @throws IllegalArgumentException If the angle is not finite.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public void setBoneAim(String bone, double degrees)
    {
        joints.setAim(definition.getBoneIndex(bone), Checks.finite(degrees, "Aim"));
        moved = true;
    }

    /**
     * Gives a bone back to its animations after {@link #setBoneAim(String, double)}.
     *
     * @param bone The name of the bone.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public void clearBoneAim(String bone)
    {
        joints.setAim(definition.getBoneIndex(bone), Double.NaN);
        moved = true;
    }

    /**
     * Returns where the joint of a bone is on the frame, horizontally: the point the pivot of the pictures of its slots
     * is drawn at.
     *
     * @param bone The name of the bone.
     * @return The position, in pixels of the logical frame, with the position and the scale of the figure.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public double getBoneX(String bone)
    {
        return x + getOffsetX(place(bone), scale);
    }

    /**
     * Returns where the joint of a bone is on the frame, vertically: the point the pivot of the pictures of its slots
     * is drawn at.
     *
     * @param bone The name of the bone.
     * @return The position, in pixels of the logical frame, Y down, with the position and the scale of the figure.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public double getBoneY(String bone)
    {
        return y + getOffsetY(place(bone), scale);
    }

    /**
     * Returns the rotation of a bone on the frame, as given to the entries of its slots.
     *
     * @param bone The name of the bone.
     * @return The rotation, in degrees, counter-clockwise as seen on the screen, not brought into one turn.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public double getBoneRotation(String bone)
    {
        return getTurn(place(bone));
    }

    /**
     * Returns the horizontal scale of a bone on the frame, as given to the entries of its slots.
     *
     * @param bone The name of the bone.
     * @return The scale along the X axis of the bone, negative on a mirrored figure.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public double getBoneScaleX(String bone)
    {
        return side() * scale * joints.getScaleX(place(bone));
    }

    /**
     * Returns the vertical scale of a bone on the frame, as given to the entries of its slots.
     *
     * @param bone The name of the bone.
     * @return The scale along the Y axis of the bone.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    public double getBoneScaleY(String bone)
    {
        return scale * joints.getScaleY(place(bone));
    }

    /**
     * Creates a sprite that shows what a slot shows, exactly where it is, hidden or not: a part that leaves the figure
     * and goes on alone. It has the image, the frame, the pivot, the position, the scale, the rotation, the tint, the
     * alpha and the layer of the part, and follows it no more. Allocates.
     *
     * @param slot The name of the slot.
     * @return The sprite.
     * @throws IllegalStateException If the skeleton has no slot of this name, the slot has no attachment, or its image
     *             is released.
     */
    public Sprite createSprite(String slot)
    {
        final int index = definition.getSlotIndex(slot);
        final SlotPicture picture = slots.get(index);
        if (picture == null)
        {
            throw new IllegalStateException("Slot without attachment: " + slot);
        }
        final int bone = definition.getSlotBone(index);
        place();
        final Sprite sprite = picture.createSprite();
        sprite.setPosition(x + getOffsetX(bone, scale), y + getOffsetY(bone, scale));
        sprite.setScale(side() * scale * joints.getScaleX(bone), scale * joints.getScaleY(bone));
        sprite.setRotation(getTurn(bone));
        sprite.setTint(tint);
        sprite.setAlpha(alpha);
        sprite.setLayer(layer);
        sprite.setMaterial(material);
        return sprite;
    }

    /**
     * Adds the entries of the figure at its position and its scale: one per slot drawn, in the order of the slots.
     * Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @throws IllegalArgumentException If the buffer is {@code null}.
     * @throws IllegalStateException If the image of a slot drawn is released; nothing is added then.
     */
    public void render(CommandBuffer commands)
    {
        render(commands, x, y, scale);
    }

    /**
     * Adds the entries of the figure at a position computed for the frame, for example interpolated between two steps,
     * without changing the figure. Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param frameX The horizontal position of the origin, in pixels of the logical frame (finite).
     * @param frameY The vertical position of the origin, in pixels of the logical frame, Y down (finite).
     * @throws IllegalArgumentException If the buffer is {@code null} or a value is not finite.
     * @throws IllegalStateException If the image of a slot drawn is released; nothing is added then.
     */
    public void render(CommandBuffer commands, double frameX, double frameY)
    {
        render(commands, frameX, frameY, scale);
    }

    /**
     * Adds the entries of the figure at a position and a scale computed for the frame, for example by a camera that
     * zooms or a projection, without changing the figure. Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param frameX The horizontal position of the origin, in pixels of the logical frame (finite).
     * @param frameY The vertical position of the origin, in pixels of the logical frame, Y down (finite).
     * @param frameScale The pixels of the frame in a pixel of the art, in place of the scale of the figure, positive
     *            and finite.
     * @throws IllegalArgumentException If the buffer is {@code null}, a position is not finite, or the scale is not
     *             positive and finite.
     * @throws IllegalStateException If the image of a slot drawn is released; nothing is added then.
     */
    public void render(CommandBuffer commands, double frameX, double frameY, double frameScale)
    {
        Checks.notNull(commands, "Commands");
        Checks.finite(frameX, frameY, NAME_POSITION);
        Checks.positive(frameScale, NAME_SCALE);
        for (int i = 0; i < slots.size(); i++)
        {
            if (isDrawn(i))
            {
                slots.get(i).check();
            }
        }
        place();
        for (int i = 0; i < slots.size(); i++)
        {
            if (isDrawn(i) && !slots.get(i).isBlank())
            {
                final int bone = definition.getSlotBone(i);
                final double scaleX = side() * frameScale * joints.getScaleX(bone);
                slots.get(i)
                     .draw(commands)
                     .position((float) (frameX + getOffsetX(bone, frameScale)),
                               (float) (frameY + getOffsetY(bone, frameScale)))
                     .scale((float) scaleX, (float) (frameScale * joints.getScaleY(bone)))
                     .rotation((float) getTurn(bone))
                     .tint(tint)
                     .alpha((float) alpha)
                     .layer(layer);
                if (material != null)
                {
                    commands.material(material);
                }
            }
        }
    }

    /**
     * Tells whether a slot is drawn.
     *
     * @param slot The index of the slot.
     * @return {@code true} if it shows something on a bone that is shown.
     */
    private boolean isDrawn(int slot)
    {
        return slots.isShown(slot) && joints.isShown(definition.getSlotBone(slot));
    }

    /**
     * Places the joints for the pose of the players if something changed.
     */
    private void place()
    {
        final SkeletonPose pose = overlay.getPose();
        if (moved || placed != overlay.getRevision())
        {
            joints.place(pose);
            placed = overlay.getRevision();
            moved = false;
        }
    }

    /**
     * Finds a bone, the joints placed.
     *
     * @param bone The name of the bone.
     * @return The index of the bone.
     * @throws IllegalStateException If the skeleton has no bone of this name.
     */
    private int place(String bone)
    {
        final int index = definition.getBoneIndex(bone);
        place();
        return index;
    }

    /**
     * Returns the factor of the mirror on what goes along the horizontal axis.
     *
     * @return {@code -1} for a mirrored figure, else {@code 1}.
     */
    private double side()
    {
        return flipped ? -1.0 : 1.0;
    }

    /**
     * Returns how far a joint is from the origin on the frame, horizontally.
     *
     * @param bone The index of the bone.
     * @param factor The pixels of the frame in a pixel of the art.
     * @return The distance, in pixels of the frame.
     */
    private double getOffsetX(int bone, double factor)
    {
        return factor * (side() * joints.getX(bone) * cos + joints.getY(bone) * sin);
    }

    /**
     * Returns how far a joint is from the origin on the frame, vertically.
     *
     * @param bone The index of the bone.
     * @param factor The pixels of the frame in a pixel of the art.
     * @return The distance, in pixels of the frame, Y down.
     */
    private double getOffsetY(int bone, double factor)
    {
        return factor * (joints.getY(bone) * cos - side() * joints.getX(bone) * sin);
    }

    /**
     * Returns the rotation of a bone on the frame.
     *
     * @param bone The index of the bone.
     * @return The rotation, in degrees, counter-clockwise on the screen.
     */
    private double getTurn(int bone)
    {
        return rotation + side() * joints.getRotation(bone);
    }
}
