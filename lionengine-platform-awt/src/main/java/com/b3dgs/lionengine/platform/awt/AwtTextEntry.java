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
package com.b3dgs.lionengine.platform.awt;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.font.TextHitInfo;
import java.awt.im.InputContext;
import java.awt.im.InputMethodRequests;
import java.text.AttributedCharacterIterator;
import java.text.AttributedCharacterIterator.Attribute;
import java.text.AttributedString;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.b3dgs.lionengine.platform.AbstractTextEntry;
import com.b3dgs.lionengine.platform.PresentationGeometry;

/**
 * Text entry of the AWT window (REQ-PLATFORM-010, ADR-0550): while it is started, the canvas answers the input method,
 * which then gives the text it composes to the listeners of the canvas and shows its choices beside the caret; stopped,
 * the canvas answers nothing, and the system shows the composition in a window of its own. Its changes run on the AWT
 * event thread, where the input method also asks its questions.
 */
final class AwtTextEntry extends AbstractTextEntry implements InputMethodRequests
{
    /** Canvas of the window. */
    private final AwtCanvas canvas;
    /** Gives the presentation geometry. */
    private final Supplier<PresentationGeometry> geometry;
    /** Runs a task on the AWT event thread, later. */
    private final Consumer<Runnable> eventThread;

    /**
     * Creates the entry, not started.
     *
     * @param canvas The canvas of the window.
     * @param geometry Gives the presentation geometry.
     * @param eventThread The hook running a task on the AWT event thread, later.
     */
    AwtTextEntry(AwtCanvas canvas, Supplier<PresentationGeometry> geometry, Consumer<Runnable> eventThread)
    {
        super();
        this.canvas = canvas;
        this.geometry = geometry;
        this.eventThread = eventThread;
    }

    /**
     * Ends the composition and empties it for the listeners, whatever the input method tells.
     */
    private void end()
    {
        final InputContext context = canvas.getInputContext();
        if (context != null)
        {
            context.endComposition();
        }
        canvas.setRequests(null);
        final InputMethodEvent event = new InputMethodEvent(canvas,
                                                            InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                                                            null,
                                                            0,
                                                            null,
                                                            null);
        for (final InputMethodListener listener : canvas.getInputMethodListeners())
        {
            listener.inputMethodTextChanged(event);
        }
    }

    @Override
    protected void onStarted()
    {
        eventThread.accept(() -> canvas.setRequests(this));
    }

    @Override
    protected void onStopped()
    {
        eventThread.accept(this::end);
    }

    @Override
    protected void onCaretMoved()
    {
        // The input method asks where the caret is when it needs it.
    }

    @Override
    public Rectangle getTextLocation(TextHitInfo offset)
    {
        final double scaleX = AwtWindowEvents.getScaleX(canvas);
        final double scaleY = AwtWindowEvents.getScaleY(canvas);
        final PresentationGeometry current = geometry.get();
        final Point origin = canvas.isShowing() ? canvas.getLocationOnScreen() : new Point();
        return new Rectangle(origin.x + AwtWindow.toUnits(getCaretX(current), scaleX),
                             origin.y + AwtWindow.toUnits(getCaretY(current), scaleY),
                             0,
                             AwtWindow.toUnits(getCaretHeight(current), scaleY));
    }

    @Override
    public TextHitInfo getLocationOffset(int x, int y)
    {
        return null;
    }

    @Override
    public int getInsertPositionOffset()
    {
        return 0;
    }

    @Override
    public AttributedCharacterIterator getCommittedText(int beginIndex, int endIndex, Attribute[] attributes)
    {
        // The text of the game is not known: the input method corrects nothing already typed.
        return new AttributedString("").getIterator();
    }

    @Override
    public int getCommittedTextLength()
    {
        return 0;
    }

    @Override
    public AttributedCharacterIterator cancelLatestCommittedText(Attribute[] attributes)
    {
        return null;
    }

    @Override
    public AttributedCharacterIterator getSelectedText(Attribute[] attributes)
    {
        return null;
    }
}
