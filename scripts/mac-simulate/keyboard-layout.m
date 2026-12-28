/*
 * Tool of scripts/mac-run.sh --simulate (docs/roadmap.md, "Mac run checklist"): selects a keyboard layout of macOS by its
 * identifier, com.apple.keylayout.French for example.
 */
#import <Carbon/Carbon.h>
#import <Foundation/Foundation.h>

int main(int argc, char **argv)
{
    @autoreleasepool
    {
        if (argc != 2)
        {
            fprintf(stderr, "usage: keyboard-layout <identifier>\n");
            return 2;
        }
        NSDictionary *filter = @{(id)kTISPropertyInputSourceID: @(argv[1])};
        NSArray *sources = CFBridgingRelease(TISCreateInputSourceList((__bridge CFDictionaryRef)filter, true));
        TISInputSourceRef source = (__bridge TISInputSourceRef)sources.firstObject;
        if (!source || TISEnableInputSource(source) != noErr || TISSelectInputSource(source) != noErr)
        {
            fprintf(stderr, "keyboard-layout: %s cannot be selected\n", argv[1]);
            return 1;
        }
        printf("%s\n", argv[1]);
    }
    return 0;
}
