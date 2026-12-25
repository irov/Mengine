#import "iOSSceneDelegate.h"
#import "iOSUIApplicationDelegate.h"

#import "Environment/Apple/AppleLog.h"

@implementation iOSSceneDelegate

- (void)scene:(UIScene *)_scene willConnectToSession:(UISceneSession *)_session options:(UISceneConnectionOptions *)_connectionOptions API_AVAILABLE(ios(13.0)) {
    MENGINE_UNUSED( _session );
    MENGINE_UNUSED( _connectionOptions );

    [AppleLog withFormat:@"Mengine scene willConnectToSession"];

    UIWindowScene * windowScene = (UIWindowScene *)_scene;
    iOSUIApplicationDelegate * appDelegate = (iOSUIApplicationDelegate *)UIApplication.sharedApplication.delegate;

    UIWindow * window = appDelegate.window;

    if (window == nil) {
        window = [[UIWindow alloc] initWithWindowScene:windowScene];

        [appDelegate connectWindow:window];
    } else if (window.windowScene != windowScene) {
        // Keep the existing root controller and its Metal view across scene connections.
        window.windowScene = windowScene;
    }

    self.window = window;

    [window makeKeyAndVisible];
}

- (void)sceneDidDisconnect:(UIScene *)_scene API_AVAILABLE(ios(13.0)) {
    [AppleLog withFormat:@"Mengine scene sceneDidDisconnect"];

    if (self.window.windowScene == _scene) {
        self.window.windowScene = nil;
    }

    self.window = nil;
}

- (void)sceneDidBecomeActive:(UIScene *)_scene API_AVAILABLE(ios(13.0)) {
    [AppleLog withFormat:@"Mengine scene sceneDidBecomeActive"];

    iOSUIApplicationDelegate * appDelegate = (iOSUIApplicationDelegate *)[UIApplication sharedApplication].delegate;
    [appDelegate handleApplicationDidBecomeActive:[UIApplication sharedApplication]];
}

- (void)sceneWillResignActive:(UIScene *)_scene API_AVAILABLE(ios(13.0)) {
    [AppleLog withFormat:@"Mengine scene sceneWillResignActive"];

    iOSUIApplicationDelegate * appDelegate = (iOSUIApplicationDelegate *)[UIApplication sharedApplication].delegate;
    [appDelegate handleApplicationWillResignActive:[UIApplication sharedApplication]];
}

- (void)sceneWillEnterForeground:(UIScene *)_scene API_AVAILABLE(ios(13.0)) {
    [AppleLog withFormat:@"Mengine scene sceneWillEnterForeground"];

    iOSUIApplicationDelegate * appDelegate = (iOSUIApplicationDelegate *)[UIApplication sharedApplication].delegate;
    [appDelegate handleApplicationWillEnterForeground:[UIApplication sharedApplication]];
}

- (void)sceneDidEnterBackground:(UIScene *)_scene API_AVAILABLE(ios(13.0)) {
    [AppleLog withFormat:@"Mengine scene sceneDidEnterBackground"];

    iOSUIApplicationDelegate * appDelegate = (iOSUIApplicationDelegate *)[UIApplication sharedApplication].delegate;
    [appDelegate handleApplicationDidEnterBackground:[UIApplication sharedApplication]];
}

@end
