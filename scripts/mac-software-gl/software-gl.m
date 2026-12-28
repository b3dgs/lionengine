/*
 * JVM agent of scripts/mac-run.sh (docs/roadmap.md, "Mac run checklist"): lets GLFW use the software OpenGL renderer
 * of macOS, on a Mac without OpenGL graphics card such as the virtual Mac of a GitHub-hosted runner.
 *
 * GLFW asks NSOpenGLPixelFormat for an accelerated renderer only (NSOpenGLPFAAccelerated), whatever its hints. This
 * agent removes that attribute from every request of the process; the rest of the request, the context and the OpenGL
 * library are those of macOS. A test tool only: no game and no module of the engine loads it.
 */
#import <AppKit/AppKit.h>
#import <objc/runtime.h>
#include <stdio.h>

#pragma clang diagnostic ignored "-Wdeprecated-declarations"

enum { MAX_ATTRIBUTES = 128 };

typedef id (*InitWithAttributes)(id, SEL, const NSOpenGLPixelFormatAttribute *);

static InitWithAttributes original;

/** Tells whether the next element of the list is the value of an attribute, which may be 0, not another attribute. */
static int hasValue(NSOpenGLPixelFormatAttribute attribute)
{
    switch (attribute)
    {
        case NSOpenGLPFAAuxBuffers:
        case NSOpenGLPFAColorSize:
        case NSOpenGLPFAAlphaSize:
        case NSOpenGLPFADepthSize:
        case NSOpenGLPFAStencilSize:
        case NSOpenGLPFAAccumSize:
        case NSOpenGLPFASampleBuffers:
        case NSOpenGLPFASamples:
        case NSOpenGLPFARendererID:
        case NSOpenGLPFAScreenMask:
        case NSOpenGLPFAOpenGLProfile:
            return 1;
        default:
            return 0;
    }
}

static id initWithoutAccelerated(id self, SEL command, const NSOpenGLPixelFormatAttribute *attributes)
{
    NSOpenGLPixelFormatAttribute kept[MAX_ATTRIBUTES];
    int count = 0;
    for (int i = 0; attributes[i] != 0 && count < MAX_ATTRIBUTES - 2; i++)
    {
        const NSOpenGLPixelFormatAttribute attribute = attributes[i];
        if (attribute != NSOpenGLPFAAccelerated)
        {
            kept[count++] = attribute;
        }
        if (hasValue(attribute))
        {
            i++;
            kept[count++] = attributes[i];
        }
    }
    kept[count] = 0;
    return original(self, command, kept);
}

__attribute__((visibility("default"))) int Agent_OnLoad(void *vm, char *options, void *reserved)
{
    // Loaded twice in a JVM that gets the agent from its command line and from JAVA_TOOL_OPTIONS.
    if (original != NULL)
    {
        return 0;
    }
    Method method = class_getInstanceMethod([NSOpenGLPixelFormat class], @selector(initWithAttributes:));
    if (method == NULL)
    {
        fprintf(stderr, "software-gl: NSOpenGLPixelFormat has no initWithAttributes:\n");
        return 1;
    }
    original = (InitWithAttributes) method_setImplementation(method, (IMP) initWithoutAccelerated);
    return 0;
}
