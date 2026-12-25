#import "iOSWebViewSceneDelegate.h"

#import "iOSWebViewApplicationDelegate.h"

@implementation iOSWebViewSceneDelegate

#pragma mark - Scene

- (void)scene:(UIScene *)_scene willConnectToSession:(UISceneSession *)_session options:(UISceneConnectionOptions *)_options {
    MENGINE_UNUSED( _session );
    MENGINE_UNUSED( _options );

    if ([_scene isKindOfClass:UIWindowScene.class] == NO) {
        return;
    }

    iOSWebViewApplicationDelegate * delegate = (iOSWebViewApplicationDelegate *)UIApplication.sharedApplication.delegate;
    UIWindowScene * scene = (UIWindowScene *)_scene;
    [delegate connectScene:scene];
}

- (void)sceneDidDisconnect:(UIScene *)_scene {
    MENGINE_UNUSED( _scene );

    iOSWebViewApplicationDelegate * delegate = (iOSWebViewApplicationDelegate *)UIApplication.sharedApplication.delegate;
    [delegate disconnectScene];
}

#pragma mark - Activity

- (void)sceneDidBecomeActive:(UIScene *)_scene {
    MENGINE_UNUSED( _scene );

    UIApplication * application = UIApplication.sharedApplication;
    iOSWebViewApplicationDelegate * delegate = (iOSWebViewApplicationDelegate *)application.delegate;
    [delegate handleApplicationDidBecomeActive:application];
}

- (void)sceneWillResignActive:(UIScene *)_scene {
    MENGINE_UNUSED( _scene );

    UIApplication * application = UIApplication.sharedApplication;
    iOSWebViewApplicationDelegate * delegate = (iOSWebViewApplicationDelegate *)application.delegate;
    [delegate handleApplicationWillResignActive:application];
}

#pragma mark - Foreground

- (void)sceneWillEnterForeground:(UIScene *)_scene {
    MENGINE_UNUSED( _scene );

    UIApplication * application = UIApplication.sharedApplication;
    iOSWebViewApplicationDelegate * delegate = (iOSWebViewApplicationDelegate *)application.delegate;
    [delegate handleApplicationWillEnterForeground:application];
}

- (void)sceneDidEnterBackground:(UIScene *)_scene {
    MENGINE_UNUSED( _scene );

    UIApplication * application = UIApplication.sharedApplication;
    iOSWebViewApplicationDelegate * delegate = (iOSWebViewApplicationDelegate *)application.delegate;
    [delegate handleApplicationDidEnterBackground:application];
}

@end
