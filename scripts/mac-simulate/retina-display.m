/*
 * Tool of scripts/mac-run.sh --simulate (docs/roadmap.md, "Mac run checklist"): adds a virtual Retina display of 1440 by
 * 900 points and 2880 by 1800 pixels to this Mac and makes it the main one, until it is stopped.
 *
 * The windows and the display modes of a program on it are those of a Retina panel: a scale of 2, the modes listed in
 * points, some of them with a scale of 1. The classes CGVirtualDisplay of CoreGraphics are private and may change with a
 * version of macOS. A test tool only, for a hosted Mac: it moves the windows of the session.
 */
#import <AppKit/AppKit.h>

@interface CGVirtualDisplayMode : NSObject
- (instancetype)initWithWidth:(unsigned)width height:(unsigned)height refreshRate:(double)rate;
@end

@interface CGVirtualDisplaySettings : NSObject
@property(retain) NSArray *modes;
@property unsigned hiDPI;
@end

@interface CGVirtualDisplayDescriptor : NSObject
@property(retain) NSString *name;
@property unsigned maxPixelsWide, maxPixelsHigh, productID, vendorID, serialNum;
@property CGSize sizeInMillimeters;
@property(assign) dispatch_queue_t queue;
@end

@interface CGVirtualDisplay : NSObject
- (instancetype)initWithDescriptor:(CGVirtualDisplayDescriptor *)descriptor;
- (BOOL)applySettings:(CGVirtualDisplaySettings *)settings;
@property(readonly) unsigned displayID;
@end

enum { POINTS_WIDE = 1440, POINTS_HIGH = 900, SCALE = 2, MAX_DISPLAYS = 8 };

/** Returns the mode of the points above at the scale above, NULL when the display has none. */
static CGDisplayModeRef retinaMode(CGDirectDisplayID display)
{
    NSDictionary *options = @{(id)kCGDisplayShowDuplicateLowResolutionModes: @YES};
    NSArray *modes = CFBridgingRelease(CGDisplayCopyAllDisplayModes(display, (__bridge CFDictionaryRef)options));
    for (id item in modes)
    {
        CGDisplayModeRef mode = (__bridge CGDisplayModeRef)item;
        if (CGDisplayModeGetWidth(mode) == POINTS_WIDE && CGDisplayModeGetHeight(mode) == POINTS_HIGH
            && CGDisplayModeGetPixelWidth(mode) == POINTS_WIDE * SCALE)
        {
            return CGDisplayModeRetain(mode);
        }
    }
    return NULL;
}

int main(void)
{
    @autoreleasepool
    {
        CGVirtualDisplayDescriptor *descriptor = [[NSClassFromString(@"CGVirtualDisplayDescriptor") alloc] init];
        descriptor.queue = dispatch_get_global_queue(0, 0);
        descriptor.name = @"Virtual Retina";
        descriptor.maxPixelsWide = POINTS_WIDE * SCALE;
        descriptor.maxPixelsHigh = POINTS_HIGH * SCALE;
        descriptor.sizeInMillimeters = CGSizeMake(330, 206);
        descriptor.productID = 1;
        descriptor.vendorID = 1;
        descriptor.serialNum = 1;
        CGVirtualDisplay *display = [[NSClassFromString(@"CGVirtualDisplay") alloc] initWithDescriptor:descriptor];
        CGVirtualDisplaySettings *settings = [[NSClassFromString(@"CGVirtualDisplaySettings") alloc] init];
        settings.hiDPI = 1;
        Class modes = NSClassFromString(@"CGVirtualDisplayMode");
        settings.modes = @[[[modes alloc] initWithWidth:1440 height:900 refreshRate:60],
                           [[modes alloc] initWithWidth:1280 height:800 refreshRate:60],
                           [[modes alloc] initWithWidth:1024 height:640 refreshRate:60]];
        if (![display applySettings:settings])
        {
            fprintf(stderr, "retina-display: this macOS refuses a virtual display\n");
            return 1;
        }
        sleep(3);

        CGDirectDisplayID displays[MAX_DISPLAYS];
        uint32_t count = 0;
        CGGetOnlineDisplayList(MAX_DISPLAYS, displays, &count);
        CGDisplayConfigRef change;
        CGBeginDisplayConfiguration(&change);
        CGDisplayModeRef mode = retinaMode(display.displayID);
        if (mode)
        {
            CGConfigureDisplayWithDisplayMode(change, display.displayID, mode, NULL);
        }
        // The display at the origin is the main one: the others go to its right.
        CGConfigureDisplayOrigin(change, display.displayID, 0, 0);
        int32_t right = POINTS_WIDE;
        for (uint32_t i = 0; i < count; i++)
        {
            if (displays[i] != display.displayID)
            {
                CGConfigureDisplayOrigin(change, displays[i], right, 0);
                right += (int32_t)CGDisplayPixelsWide(displays[i]);
            }
        }
        CGCompleteDisplayConfiguration(change, kCGConfigureForSession);
        sleep(2);
        if (!mode || CGMainDisplayID() != display.displayID)
        {
            fprintf(stderr, "retina-display: the virtual display is not the main one at a scale of 2\n");
            return 1;
        }
        printf("READY\n");
        fflush(stdout);
        // The display lives as long as this process.
        [[NSRunLoop currentRunLoop] runUntilDate:[NSDate distantFuture]];
    }
    return 0;
}
