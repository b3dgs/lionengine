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

import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.uikit.UIReturnKeyType;
import org.robovm.apple.uikit.UITextAutocapitalizationType;
import org.robovm.apple.uikit.UITextAutocorrectionType;
import org.robovm.apple.uikit.UITextField;
import org.robovm.apple.uikit.UITextFieldDelegateAdapter;
import org.robovm.apple.uikit.UITextPosition;
import org.robovm.apple.uikit.UITextRange;
import org.robovm.apple.uikit.UITextSpellCheckingType;

import com.b3dgs.lionengine.platform.AbstractTextEntry;
import com.b3dgs.lionengine.platform.PresentationGeometry;

/**
 * Text entry of the iOS platform (REQ-PLATFORM-010, ADR-0550): a text field the player does not see, over the caret of
 * the game, takes the keys of the view while the entry is started, which shows the on-screen keyboard. Main thread,
 * which is the runtime thread.
 */
final class IosTextEntry extends AbstractTextEntry
{
    /** Usage of the return key in the USB HID tables. */
    static final int RETURN = 0x28;
    /** Usage of the backspace key in the USB HID tables. */
    static final int BACKSPACE = 0x2A;
    /** No text. */
    private static final String NONE = "";

    /**
     * Computes the height the keyboard covers.
     *
     * @param bottom The bottom of the view on the screen, in points.
     * @param keyboardTop The top of the keyboard.
     * @param keyboardBottom The bottom of the keyboard: one that floats over the view covers nothing at its bottom.
     * @param scale The number of device pixels per point.
     * @return The height in device pixels.
     */
    static int getCovered(double bottom, double keyboardTop, double keyboardBottom, double scale)
    {
        return keyboardBottom < bottom ? 0 : (int) Math.round(Math.max(0.0, bottom - keyboardTop) * scale);
    }

    /** View of the platform. */
    private final IosView view;
    /** Text field. */
    private final UITextField field = new UITextField(new CGRect(0.0, 0.0, 1.0, 1.0));
    /** Platform told the texts. */
    private final IosPlatform platform;
    /** Geometry the field was placed with, {@code null} if none. */
    private PresentationGeometry placed;
    /** Whether the caret moved since the field was placed. */
    private boolean moved = true;
    /** Whether a text is composed. */
    private boolean composing;
    /** Whether the return key of a hardware keyboard is down: it is given as a key already. */
    private boolean returnDown;
    /** Whether the backspace key of a hardware keyboard is down. */
    private boolean backspaceDown;
    /** Whether a key of a hardware keyboard may have moved the caret of the field. */
    private boolean caretAway;

    /**
     * Creates the entry, not started.
     *
     * @param view The view of the platform.
     * @param platform The platform told the texts.
     */
    IosTextEntry(IosView view, IosPlatform platform)
    {
        super();
        this.view = view;
        this.platform = platform;
        field.setAlpha(0.0);
        field.setText(FieldText.KEPT);
        field.setAutocapitalizationType(UITextAutocapitalizationType.None);
        field.setAutocorrectionType(UITextAutocorrectionType.No);
        field.setSpellCheckingType(UITextSpellCheckingType.No);
        field.setReturnKeyType(UIReturnKeyType.Done);
        field.addOnEditingChangedListener(control -> changed());
        field.setDelegate(new UITextFieldDelegateAdapter()
        {
            @Override
            public boolean shouldReturn(UITextField textField)
            {
                if (!returnDown)
                {
                    click(RETURN);
                }
                return false;
            }
        });
        view.addSubview(field);
    }

    /**
     * Follows a key of a hardware keyboard, before the field gets its text.
     *
     * @param usage The usage of the key.
     * @param down {@code true} if pressed.
     */
    void key(int usage, boolean down)
    {
        caretAway = true;
        if (usage == RETURN)
        {
            returnDown = down;
        }
        else if (usage == BACKSPACE)
        {
            backspaceDown = down;
            if (down && !isStarted())
            {
                platform.erase(1);
            }
        }
    }

    /**
     * Places the field over the caret of the game, before a frame.
     *
     * @param geometry The presentation geometry.
     */
    void apply(PresentationGeometry geometry)
    {
        if (caretAway)
        {
            caretAway = false;
            keepCaret();
        }
        if (isStarted() && (moved || !geometry.equals(placed)))
        {
            moved = false;
            placed = geometry;
            final double scale = view.getContentScaleFactor();
            field.setFrame(new CGRect(getCaretX(geometry) / scale,
                                      getCaretY(geometry) / scale,
                                      1.0,
                                      Math.max(1.0, getCaretHeight(geometry) / scale)));
        }
    }

    /**
     * Follows the keyboard, when it comes, moves or leaves.
     *
     * @param frame The place of the keyboard on the screen, in points.
     */
    void keyboardMoved(CGRect frame)
    {
        final double top = frame.getY();
        setCoveredHeight(isStarted() ? getCovered(view.getBounds().getHeight(),
                                                  top,
                                                  top + frame.getHeight(),
                                                  view.getContentScaleFactor()) : 0);
    }

    /**
     * Keeps the caret of the field at its end, where the texts are read: the arrows move the one of the game.
     */
    private void keepCaret()
    {
        final UITextPosition end = field.getEndOfDocument();
        final UITextRange selected = field.getSelectedTextRange();
        if (field.getMarkedTextRange() == null && selected != null
            && field.getOffset(selected.getStart(), end) != 0)
        {
            field.setSelectedTextRange(field.getTextRange(end, end));
        }
    }

    /**
     * Gives a key of the on-screen keyboard as a click.
     *
     * @param usage The usage of the key.
     */
    private void click(int usage)
    {
        platform.key(usage, true, NONE);
        platform.key(usage, false, NONE);
    }

    /**
     * Reads the field after a change: a text composed, or else what was typed and erased.
     */
    private void changed()
    {
        final UITextRange marked = field.getMarkedTextRange();
        if (marked != null && isStarted())
        {
            composing = true;
            final UITextRange selected = field.getSelectedTextRange();
            final String text = field.getText(marked);
            final int caret = selected == null ? text.length()
                                               : (int) field.getOffset(marked.getStart(), selected.getEnd());
            platform.composition(text, Math.max(0, Math.min(caret, text.length())));
        }
        else if (isStarted())
        {
            final String value = field.getText();
            final int erased = FieldText.getErased(value);
            if (erased > 0)
            {
                platform.erase(erased);
                if (!backspaceDown)
                {
                    click(BACKSPACE);
                }
            }
            platform.text(FieldText.getTyped(value));
            field.setText(FieldText.KEPT);
            endComposition();
        }
    }

    /**
     * Tells that no text is composed any more.
     */
    private void endComposition()
    {
        if (composing)
        {
            composing = false;
            platform.composition(NONE, 0);
        }
    }

    @Override
    protected void onStarted()
    {
        field.becomeFirstResponder();
    }

    @Override
    protected void onStopped()
    {
        // The entry is stopped already: the text the field accepts as it closes is dropped.
        view.becomeFirstResponder();
        field.setText(FieldText.KEPT);
        endComposition();
        setCoveredHeight(0);
    }

    @Override
    protected void onCaretMoved()
    {
        moved = true;
    }
}
