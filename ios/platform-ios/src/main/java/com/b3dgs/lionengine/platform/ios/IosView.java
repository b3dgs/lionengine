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
package com.b3dgs.lionengine.platform.ios;

import org.robovm.apple.coreanimation.CAEAGLLayer;
import org.robovm.apple.coreanimation.CALayer;
import org.robovm.apple.coregraphics.CGPoint;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSSet;
import org.robovm.apple.uikit.UIEvent;
import org.robovm.apple.uikit.UIKey;
import org.robovm.apple.uikit.UIPress;
import org.robovm.apple.uikit.UIPressesEvent;
import org.robovm.apple.uikit.UITouch;
import org.robovm.apple.uikit.UIView;
import org.robovm.objc.annotation.Method;

/**
 * View of {@link IosPlatform}: a layer OpenGL ES draws into, at the native scale of the screen, which gives its
 * touches, its keys and its size to the platform. Main thread.
 */
final class IosView extends UIView
{
    /**
     * Returns the class of the layer, asked by the system.
     *
     * @return The OpenGL ES layer.
     */
    @Method(selector = "layerClass")
    public static Class<? extends CALayer> getLayerClass()
    {
        return CAEAGLLayer.class;
    }

    /** Platform, {@code null} until its start. */
    private IosPlatform platform;

    /**
     * Creates the view.
     *
     * @param frame The bounds of the screen, in points.
     * @param scale The number of device pixels per point.
     */
    IosView(CGRect frame, double scale)
    {
        super(frame);
        setContentScaleFactor(scale);
        setMultipleTouchEnabled(true);
        // No event before the platform starts.
        setUserInteractionEnabled(false);
        getLayer().setOpaque(true);
    }

    /**
     * Sets the platform told the events.
     *
     * @param owner The platform.
     */
    void setPlatform(IosPlatform owner)
    {
        platform = owner;
    }

    @Override
    public boolean canBecomeFirstResponder()
    {
        return true;
    }

    @Override
    public void layoutSubviews()
    {
        super.layoutSubviews();
        if (platform != null)
        {
            platform.layoutChanged();
        }
    }

    @Override
    public void safeAreaInsetsDidChange()
    {
        super.safeAreaInsetsDidChange();
        if (platform != null)
        {
            platform.layoutChanged();
        }
    }

    @Override
    public void touchesBegan(NSSet<UITouch> touches, UIEvent event)
    {
        final double scale = getContentScaleFactor();
        for (final UITouch touch : touches)
        {
            final CGPoint point = touch.getLocationInView(this);
            platform.touchDown(touch.getHandle(), point.getX() * scale, point.getY() * scale);
        }
    }

    @Override
    public void touchesMoved(NSSet<UITouch> touches, UIEvent event)
    {
        final double scale = getContentScaleFactor();
        for (final UITouch touch : touches)
        {
            final CGPoint point = touch.getLocationInView(this);
            platform.touchMove(touch.getHandle(), point.getX() * scale, point.getY() * scale);
        }
    }

    @Override
    public void touchesEnded(NSSet<UITouch> touches, UIEvent event)
    {
        final double scale = getContentScaleFactor();
        for (final UITouch touch : touches)
        {
            final CGPoint point = touch.getLocationInView(this);
            platform.touchUp(touch.getHandle(), point.getX() * scale, point.getY() * scale);
        }
    }

    @Override
    public void touchesCancelled(NSSet<UITouch> touches, UIEvent event)
    {
        touchesEnded(touches, event);
    }

    /**
     * Gives the keys to the platform.
     *
     * @param presses The keys pressed or released.
     * @param down {@code true} if pressed.
     */
    private void keys(NSSet<UIPress> presses, boolean down)
    {
        for (final UIPress press : presses)
        {
            final UIKey key = press.getKey();
            if (key != null && platform != null)
            {
                platform.hardwareKey((int) key.getKeyCodeRaw(), down, down ? key.getCharacters() : "");
            }
        }
    }

    @Override
    public void pressesBegan(NSSet<UIPress> presses, UIPressesEvent event)
    {
        keys(presses, true);
        if (!isFirstResponder())
        {
            // The text field types: the system gives it the text of a key that every view let go.
            super.pressesBegan(presses, event);
        }
    }

    @Override
    public void pressesEnded(NSSet<UIPress> presses, UIPressesEvent event)
    {
        keys(presses, false);
        if (!isFirstResponder())
        {
            super.pressesEnded(presses, event);
        }
    }

    @Override
    public void pressesCancelled(NSSet<UIPress> presses, UIPressesEvent event)
    {
        pressesEnded(presses, event);
    }
}
