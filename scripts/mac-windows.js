// Prints the number of windows of a process on the screen of macOS, 100 points wide at least:
//     osascript -l JavaScript scripts/mac-windows.js <process id>
// A game that hangs at its start still runs, so a running process alone proves nothing.
ObjC.import('CoreGraphics');

function run(argv) {
    const windows = ObjC.deepUnwrap(ObjC.castRefToObject($.CGWindowListCopyWindowInfo(1, 0)));
    return windows.filter(w => w.kCGWindowOwnerPID == argv[0] && w.kCGWindowBounds.Width >= 100).length;
}
