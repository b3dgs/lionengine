LIONENGINE HARDWARE TEST
========================

What this is: automatic checks, then a small program of four pages where you
look, listen, type and touch. Everything you have to send back is written in
one file for you. Nothing is sent by itself.

Unzip the whole folder first. Do not start anything from inside the zip.


NEW: THE FASTER SOUND AND THE SMOOTHER GAME (about 6 minutes)
-------------------------------------------------------------
If you did A and B before, this is all there is to do.
 1. Turn the sound of the computer on. Close what plays sound.
 2. Plug the phone in, unlock it. "USB debugging" has to be on again (see B).
 3. Windows: double-click   5-confirm-sound-and-game.bat
    Mac, Linux:             5-confirm-sound-and-game.command
 4. The computer plays short sounds, then the phone opens the game Windfall
    Ridge 3 times. Do not touch the phone until the window says Done.
    If the window asks to remove the games: type y, then Enter.
SEND BACK: the file SEND-THIS-confirm.zip, made in this folder.


A. THE COMPUTER (about 10 minutes)
----------------------------------
Before: turn the speakers on. Plug a gamepad in, if you have one.

  Windows: double-click   1-test-this-computer.bat
           If "Windows protected your PC" shows: More info > Run anyway.
  Linux:   start          ./1-test-this-computer.command
  Mac:     see D first, then double-click 1-test-this-computer.command

 1. First come automatic checks. Windows open and close by themselves:
    keep your hands off the mouse and the keyboard, about 3 minutes.
 2. Then the test program opens. It checks some pictures for about
    20 seconds, then shows four pages. On each one do what it says and press
    the button that fits what you see or hear.

SEND BACK: the file SEND-THIS-computer.zip, made in this folder.

To see the four pages again without the checks: 4-only-the-four-pages. It makes
SEND-THIS-pages.zip.


B. THE ANDROID PHONE (about 20 minutes, most of it alone)
---------------------------------------------------------
Before, once:
 1. On the phone: Settings > About phone, tap "Build number" 7 times.
    (Some phones have it in "Software information".)
 2. Settings > System > Developer options: turn on "USB debugging".
    (Xiaomi, Redmi, Poco: also turn on "Install via USB".)
 3. Plug the phone into the computer with a cable that carries data. Unlock
    it, turn its sound up. Pair a Bluetooth gamepad, if you have one.

  Windows: double-click   2-test-android-phone.bat
  Mac, Linux:             2-test-android-phone.command

 4. The phone asks "Allow USB debugging?": accept.
 5. If the games are already on the phone, from another source, the window asks
    at the start to remove them, with their saved games: type y, then Enter.
    Any other answer skips the games.
 6. The checks install applications and open games by themselves. Leave the
    phone unlocked and do not touch it until the window says STEP 2.
 7. Then follow the four pages on the phone, up to the results page.

SEND BACK: the file SEND-THIS-phone.zip, made in this folder.

To finish: turn "USB debugging" off again. Two applications stay on the
phone, "LionEngine test" and the games; uninstall them when you like.

Without a computer: copy phone/LionEngine-test.apk to the phone, open it,
follow its pages, and send a screenshot of the results page. This skips the
automatic checks.


C. TWO MORE THINGS, IF YOU HAVE 10 MINUTES
------------------------------------------
The computer against the phone. Both on the same Wi-Fi:
 1. On the computer, start 3-play-with-the-phone. If a firewall asks, allow
    private networks. Choose NETWORK MATCH, then HOST.
 2. On the phone (after B), open the games, choose Windfall Ridge, then
    NETWORK MATCH, then JOIN. Play a few turns.
SEND BACK: "it worked", or what went wrong and a photo of the two screens.

The games in the browser of the phone:
 1. Open  https://b3dgs.github.io/lionengine/play/?arg=fox-hop
 2. Play a minute, then turn the phone, then switch to another application
    and come back.
SEND BACK: is it smooth, is there sound, does it come back?


D. A MAC
--------
The Mac kit is made for one processor: "arm64" for Apple M1 and later, "x64"
for Intel. (Apple menu > About This Mac tells which.)

The kit has no Apple signature, so macOS blocks it. To allow this folder only:
 1. Open the application Terminal.
 2. Type the line below with a space at its end, drag the unzipped folder
    onto the window, then press Return:

      xattr -dr com.apple.quarantine 

 3. Continue with A.


E. AN IPHONE OR AN IPAD
-----------------------
Easy part, nothing to install: open the link of C in Safari, same questions.

The application (iOS 15 or later). It has to be signed with an Apple account;
a free one works, for 7 days. An account made just for this is a good idea,
since the tool below asks for its password.
 1. On a Windows PC or a Mac, install Sideloadly, from sideloadly.io only.
    It is free and not made by us.
 2. Plug the iPhone in, unlock it, accept "Trust this computer".
 3. Drag LionEngine-test.ipa onto Sideloadly, type the Apple account, Start.
 4. On the iPhone: Settings > General > VPN & Device Management, tap the
    account, Trust. With iOS 16 or later also: Settings > Privacy & Security
    > Developer Mode, turn it on; the iPhone restarts.
 5. Open LionTestKit and follow its pages.
    The page Typing speaks of copy and paste: an iPhone has no menu for it in
    a game yet, so judge the typing only.

SEND BACK: a screenshot of the results page, and the model of the iPhone.


IF SOMETHING GOES WRONG
-----------------------
Send the folder results-pc or results-phone as it is, with one line on what
you saw. A photo of the screen is always welcome.
