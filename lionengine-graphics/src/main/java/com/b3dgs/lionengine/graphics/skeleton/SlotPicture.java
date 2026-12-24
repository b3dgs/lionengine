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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * An attachment of a slot of one figure: its sheet found, its frame and its pivot checked, and the image it is drawn
 * from, the one of the sheet or a variant (REQ-SKEL-005, ADR-0501).
 */
final class SlotPicture
{
    /**
     * Returns a pivot.
     *
     * @param given The pivot of the definition, not a number for the one of the sheet.
     * @param sheet The pivot of the sheet, in pixels.
     * @return The pivot, in pixels.
     */
    private static double getPivot(double given, double sheet)
    {
        return Double.isNaN(given) ? sheet : given;
    }

    /** The name of the attachment. */
    private final String name;
    /** The sheet. */
    private final SpriteSheet sheet;
    /** The frame. */
    private final int frame;
    /** The horizontal pivot in pixels from the left edge of the frame. */
    private final double pivotX;
    /** The vertical pivot in pixels from the top edge of the frame. */
    private final double pivotY;
    /** The image, owned by its acquirer. */
    private Image image;

    /**
     * Finds the picture of an attachment.
     *
     * @param name The name of the attachment.
     * @param picture The attachment.
     * @param sheets The sheets.
     * @throws IllegalArgumentException If the frame is not a cell of the sheet.
     * @throws IllegalStateException If the sheet is not in the group.
     */
    SlotPicture(String name, SkeletonPicture picture, SheetGroup sheets)
    {
        super();

        this.name = name;
        sheet = sheets.get(picture.sheet());
        frame = picture.frame();
        if (frame >= sheet.getCellCount())
        {
            throw new IllegalArgumentException("Frame of the attachment "
                                               + name
                                               + " outside the sheet "
                                               + sheet.getId()
                                               + ": "
                                               + frame
                                               + " of "
                                               + sheet.getCellCount());
        }
        pivotX = getPivot(picture.pivotX(), sheet.getPivotX());
        pivotY = getPivot(picture.pivotY(), sheet.getPivotY());
        image = sheet.getImage();
    }

    /**
     * Returns the name.
     *
     * @return The name of the attachment.
     */
    String getName()
    {
        return name;
    }

    /**
     * Returns the sheet.
     *
     * @return The sheet.
     */
    SpriteSheet getSheet()
    {
        return sheet;
    }

    /**
     * Sets the image the frame is drawn from.
     *
     * @param variant The image, of the size of the one of the sheet; {@code null} for the one of the sheet.
     */
    void setVariant(Image variant)
    {
        image = variant == null ? sheet.getImage() : variant;
    }

    /**
     * Checks that the picture can be drawn.
     *
     * @throws IllegalStateException If its image is released.
     */
    void check()
    {
        if (image.isReleased())
        {
            throw new IllegalStateException("Image released: " + image.getKey());
        }
    }

    /**
     * Tells whether the frame has no pixel, a trimmed frame of nothing.
     *
     * @return {@code true} if there is nothing to draw.
     */
    boolean isBlank()
    {
        return sheet.getCellWidth(frame) == 0 || sheet.getCellHeight(frame) == 0;
    }

    /**
     * Adds the entry of the picture, its pivot set, for the caller to place.
     *
     * @param commands The command buffer.
     * @return The command buffer.
     */
    CommandBuffer draw(CommandBuffer commands)
    {
        return sheet.draw(commands, frame, image)
                    .pivot((float) (pivotX - sheet.getCellOffsetX(frame)),
                           (float) (pivotY - sheet.getCellOffsetY(frame)));
    }

    /**
     * Creates a sprite that shows the picture about its pivot.
     *
     * @return The sprite, at the origin.
     * @throws IllegalStateException If the image is released.
     */
    Sprite createSprite()
    {
        final Sprite sprite = new Sprite(sheet, image);
        sprite.setFrame(frame);
        sprite.setPivot(pivotX, pivotY);
        return sprite;
    }
}
