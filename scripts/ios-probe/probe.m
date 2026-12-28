// Temporary: does a display link fire, and does OpenGL ES show a frame, in a native application of this simulator?
#import <UIKit/UIKit.h>
#import <OpenGLES/EAGL.h>
#import <OpenGLES/ES2/gl.h>
#import <Metal/Metal.h>
@interface GlView : UIView @end
@implementation GlView + (Class)layerClass { return [CAEAGLLayer class]; } @end
@interface Scene : UIResponder <UIWindowSceneDelegate> @property UIWindow *window; @end
@implementation Scene { int calls; EAGLContext *context; GLuint fb, rb; GlView *view; }
- (void)scene:(UIScene *)scene willConnectToSession:(UISceneSession *)s options:(UISceneConnectionOptions *)o {
  self.window = [[UIWindow alloc] initWithWindowScene:(UIWindowScene *)scene];
  UIViewController *c = [UIViewController new];
  view = [[GlView alloc] initWithFrame:UIScreen.mainScreen.bounds]; view.layer.opaque = YES; c.view = view;
  self.window.rootViewController = c; [self.window makeKeyAndVisible];
  NSLog(@"PROBE metal %@", MTLCreateSystemDefaultDevice().name);
  context = [[EAGLContext alloc] initWithAPI:kEAGLRenderingAPIOpenGLES2]; [EAGLContext setCurrentContext:context];
  glGenFramebuffers(1, &fb); glBindFramebuffer(GL_FRAMEBUFFER, fb); glGenRenderbuffers(1, &rb); glBindRenderbuffer(GL_RENDERBUFFER, rb);
  NSLog(@"PROBE gl %s, storage %d", glGetString(GL_RENDERER), [context renderbufferStorage:GL_RENDERBUFFER fromDrawable:(CAEAGLLayer *)view.layer]);
  glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, rb);
  [self draw];
  CADisplayLink *l = [CADisplayLink displayLinkWithTarget:self selector:@selector(tick)];
  [l addToRunLoop:NSRunLoop.mainRunLoop forMode:NSRunLoopCommonModes];
  [NSTimer scheduledTimerWithTimeInterval:10 repeats:YES block:^(NSTimer *t) { NSLog(@"PROBE display link calls %d", self->calls); }];
}
- (void)draw { glClearColor(0, 1, calls % 2, 1); glClear(GL_COLOR_BUFFER_BIT); [context presentRenderbuffer:GL_RENDERBUFFER]; }
- (void)tick { calls++; [self draw]; }
@end
@interface App : UIResponder <UIApplicationDelegate> @end
@implementation App
- (UISceneConfiguration *)application:(UIApplication *)a configurationForConnectingSceneSession:(UISceneSession *)s options:(UISceneConnectionOptions *)o {
  UISceneConfiguration *c = [[UISceneConfiguration alloc] initWithName:nil sessionRole:s.role]; c.delegateClass = [Scene class]; return c; }
@end
int main(int n, char **v) { @autoreleasepool { return UIApplicationMain(n, v, nil, @"App"); } }
