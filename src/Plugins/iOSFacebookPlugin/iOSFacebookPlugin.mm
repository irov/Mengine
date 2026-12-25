#import "iOSFacebookPlugin.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/iOS/iOSApplication.h"
#import "Environment/iOS/iOSDetail.h"
#import "Environment/iOS/iOSLog.h"

#import <AuthenticationServices/AuthenticationServices.h>
#import <SafariServices/SafariServices.h>
#import <FBSDKCoreKit/FBSDKCoreKit.h>
#import <FBSDKCoreKit/FBSDKCoreKit-Swift.h>

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
#   include "Kernel/ScriptEmbeddingHelper.h"

#   include "iOSFacebookScriptEmbedding.h"
#endif

@implementation iOSFacebookPlugin

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_provider = nil;
    self.m_loginManager = [[FBSDKLoginManager alloc] init];
    self.m_shareDelegate = [[iOSFacebookShareDelegate alloc] initWithFacebook:self];
    self.m_userId = nil;

    return self;
}

#pragma mark - iOSPluginInterface

- (void)onRunBegin {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::addScriptEmbedding<Mengine::iOSFacebookScriptEmbedding>( MENGINE_DOCUMENT_FUNCTION );
#endif
}

- (void)onStopEnd {
#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    Mengine::Helper::removeScriptEmbedding<Mengine::iOSFacebookScriptEmbedding>();
#endif
}

- (void)onFinalize {
    self.m_provider = nil;
    self.m_loginManager = nil;
    self.m_shareDelegate = nil;
    self.m_userId = nil;
}

- (BOOL)application:(UIApplication *)_application didFinishLaunchingWithOptions:(NSDictionary *)_launchOptions {
    [FBSDKApplicationDelegate.sharedInstance application:_application didFinishLaunchingWithOptions:_launchOptions];

    return YES;
}

#pragma mark - UISceneSession lifecycle

- (BOOL)application:(UIApplication *)_application openURL:(NSURL *)_url options:(NSDictionary<NSString *, id> *)_options {
    BOOL result = [FBSDKApplicationDelegate.sharedInstance application:_application openURL:_url options:_options];

    return result;
}

#pragma mark - iOSFacebookInterface

+ (instancetype)sharedInstance {
    static iOSFacebookPlugin * sharedInstance = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        sharedInstance = [iOSDetail getPluginDelegateOfClass:[iOSFacebookPlugin class]];
    });

    return sharedInstance;
}

- (void)setProvider:(id<iOSFacebookProviderInterface>)_provider {
    self.m_provider = _provider;
}

- (id<iOSFacebookProviderInterface>)getProvider {
    return self.m_provider;
}

- (BOOL)login:(NSArray<NSString *> *)_permissions {
    UIViewController * viewController = [iOSDetail getRootViewController];

    NSString * sessionId = [iOSApplication.sharedInstance getSessionId];

    FBSDKLoginConfiguration * configuration = [[FBSDKLoginConfiguration alloc] initWithPermissions:_permissions
                                                                                            tracking:FBSDKLoginTrackingLimited
                                                                                               nonce:sessionId];

    __weak iOSFacebookPlugin * weakSelf = self;

    [self.m_loginManager logInFromViewController:viewController configuration:configuration completion:^(FBSDKLoginManagerLoginResult * _Nullable _result, NSError * _Nullable _error) {
        iOSFacebookPlugin * strongSelf = weakSelf;

        if (strongSelf == nil) {
            return;
        }

        id<iOSFacebookProviderInterface> provider = strongSelf.m_provider;

        if (_error != nil) {
            NSString * errorMessage = [AppleDetail getMessageFromNSError:_error];

            IOS_LOGGER_ERROR( @"Facebook login error: %@", errorMessage );

            if (provider != nil) {
                [AppleDetail addMainQueueOperation:^{
                    [provider onFacebookError:-2 message:errorMessage];
                }];
            }

            return;
        }

        if (_result.isCancelled == YES) {
            IOS_LOGGER_MESSAGE( @"Facebook login cancel" );

            if (provider != nil) {
                [AppleDetail addMainQueueOperation:^{
                    [provider onFacebookLoginCancel];
                }];
            }

            return;
        }

        IOS_LOGGER_MESSAGE( @"Facebook login successful" );

        if (provider != nil) {
            NSMutableDictionary<NSString *, NSString *> * params = [NSMutableDictionary dictionary];

            FBSDKProfile * profile = [FBSDKProfile currentProfile];

            if (profile != nil) {
                if (profile.userID != nil) {
                    strongSelf.m_userId = profile.userID;

                    [params setObject:profile.userID forKey:@"profile.userID"];
                }

                if (profile.imageURL != nil) {
                    NSURL * imageURL = profile.imageURL.absoluteURL;

                    if (imageURL != nil && imageURL.absoluteString != nil) {
                        [params setObject:imageURL.absoluteString forKey:@"profile.imageURL"];
                    }
                }
            }

            FBSDKAuthenticationToken * authenticationToken = [FBSDKAuthenticationToken currentAuthenticationToken];

            if (authenticationToken != nil && authenticationToken.tokenString != nil) {
                [params setObject:authenticationToken.tokenString forKey:@"authentication.token"];
            }

            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookLoginSuccess:params];
            }];
        }
    }];

    return YES;
}

- (void)logout {
    [self.m_loginManager logOut];

    [FBSDKAuthenticationToken setCurrentAuthenticationToken:nil];
    [FBSDKProfile setCurrentProfile:nil];

    self.m_userId = nil;
}

- (BOOL)isLoggedIn {
    FBSDKAuthenticationToken * authenticationToken = [FBSDKAuthenticationToken currentAuthenticationToken];

    return authenticationToken != nil;
}

- (NSString *)getAccessToken {
    FBSDKAuthenticationToken * authenticationToken = [FBSDKAuthenticationToken currentAuthenticationToken];

    if (authenticationToken == nil) {
        return nil;
    }

    return authenticationToken.tokenString;
}

- (NSString *)getUserId {
    FBSDKProfile * profile = [FBSDKProfile currentProfile];

    if (profile != nil && profile.userID != nil) {
        self.m_userId = profile.userID;
        return profile.userID;
    }

    if (self.m_userId != nil) {
        return self.m_userId;
    }

    return nil;
}

- (NSDictionary<NSString *, NSString *> *)getUser {
    FBSDKProfile * profile = [FBSDKProfile currentProfile];

    if (profile == nil) {
        return nil;
    }

    NSMutableDictionary<NSString *, NSString *> * user = [NSMutableDictionary dictionary];

    if (profile.userID != nil) {
        self.m_userId = profile.userID;

        [user setObject:profile.userID forKey:@"id"];
    }

    if (profile.name != nil) {
        [user setObject:profile.name forKey:@"name"];
    }

    if (profile.email != nil) {
        [user setObject:profile.email forKey:@"email"];
    }

    if (profile.imageURL != nil) {
        NSURL * imageURL = profile.imageURL.absoluteURL;

        if (imageURL != nil && imageURL.absoluteString != nil) {
            [user setObject:imageURL.absoluteString forKey:@"pictureURL"];
        }
    }

    return user;
}

- (void)shareLink:(NSString *)_link picture:(NSString *)_picture {
    id<iOSFacebookProviderInterface> provider = self.m_provider;

    NSString * strPicture = _picture != nil ? _picture : @"";
    NSString * strLink = _link != nil ? _link : @"";

    if (strLink.length <= 0 && strPicture.length <= 0) {
        IOS_LOGGER_ERROR( @"Facebook link and picture is empty" );

        if (provider != nil) {
            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookShareError:-1 message:@"empty data"];
            }];
        }

        return;
    }

    if (self.m_shareDelegate == nil) {
        IOS_LOGGER_ERROR( @"Facebook share delegate is nil" );

        if (provider != nil) {
            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookShareError:-2 message:@"share delegate nil"];
            }];
        }

        return;
    }

    if (strPicture.length <= 0) {
        dispatch_async( dispatch_get_main_queue(), ^{
            FBSDKShareLinkContent * content = [[FBSDKShareLinkContent alloc] init];

            NSURL * linkURL = [NSURL URLWithString:strLink];

            if (linkURL != nil) {
                content.contentURL = linkURL;
            }

            UIViewController * viewController = [iOSDetail getRootViewController];

            FBSDKShareDialog * dialog = [FBSDKShareDialog dialogWithViewController:viewController
                                                                        withContent:content
                                                                           delegate:self.m_shareDelegate];

            [dialog show];
        });

        return;
    }

    NSURL * url = [NSURL URLWithString:strPicture];

    if (url == nil) {
        IOS_LOGGER_ERROR( @"Facebook picture not convert to NSURL" );

        if (provider != nil) {
            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookShareError:-3 message:@"error picture to NSURL"];
            }];
        }

        return;
    }

    NSURLSessionDataTask * task = [[NSURLSession sharedSession] dataTaskWithURL:url
                                                               completionHandler:^(NSData * _Nullable _data, NSURLResponse * _Nullable _response, NSError * _Nullable _error) {
        (void)_response;

        if (_error != nil || _data == nil) {
            IOS_LOGGER_ERROR( @"Facebook picture not convert to NSData" );

            if (provider != nil) {
                [AppleDetail addMainQueueOperation:^{
                    [provider onFacebookShareError:-4 message:@"empty NSURL to NSData"];
                }];
            }

            return;
        }

        UIImage * img = [UIImage imageWithData:_data];

        if (img == nil) {
            IOS_LOGGER_ERROR( @"Facebook picture not convert to UIImage" );

            if (provider != nil) {
                [AppleDetail addMainQueueOperation:^{
                    [provider onFacebookShareError:-5 message:@"empty NSData to UIImage"];
                }];
            }

            return;
        }

        dispatch_async( dispatch_get_main_queue(), ^{
            FBSDKSharePhoto * sharePhoto = [[FBSDKSharePhoto alloc] initWithImage:img isUserGenerated:true];

            FBSDKShareMediaContent * content = [[FBSDKShareMediaContent alloc] init];

            NSURL * linkURL = [NSURL URLWithString:strLink];

            if (linkURL != nil) {
                content.contentURL = linkURL;
            }

            content.media = @[sharePhoto];

            UIViewController * viewController = [iOSDetail getRootViewController];

            FBSDKShareDialog * dialog = [FBSDKShareDialog dialogWithViewController:viewController
                                                                        withContent:content
                                                                           delegate:self.m_shareDelegate];

            [dialog show];
        });
    }];

    [task resume];
}

- (void)getProfilePictureLink {
    id<iOSFacebookProviderInterface> provider = self.m_provider;

    if (provider == nil) {
        return;
    }

    FBSDKProfile * profile = [FBSDKProfile currentProfile];

    if (profile != nil) {
        NSString * userId = profile.userID != nil ? profile.userID : @"";

        if (userId.length > 0) {
            self.m_userId = userId;
        }

        NSString * imageURL = @"";

        if (profile.imageURL != nil) {
            NSURL * absoluteURL = profile.imageURL.absoluteURL;

            if (absoluteURL != nil && absoluteURL.absoluteString != nil) {
                imageURL = absoluteURL.absoluteString;
            }
        }

        [AppleDetail addMainQueueOperation:^{
            [provider onFacebookProfilePictureLinkGetSuccess:userId pictureURL:imageURL];
        }];

        return;
    }

    [FBSDKProfile loadCurrentProfileWithCompletion:^(FBSDKProfile * _Nullable _loadedProfile, NSError * _Nullable _error) {
        if (_error != nil) {
            IOS_LOGGER_ERROR( @"Facebook get picture error: %@", [AppleDetail getMessageFromNSError:_error] );

            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookProfilePictureLinkGetError:_error.code message:_error.description];
            }];

            return;
        }

        if (_loadedProfile == nil) {
            IOS_LOGGER_ERROR( @"Facebook profile is nil" );

            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookProfilePictureLinkGetError:-1 message:@"profile is nil"];
            }];

            return;
        }

        if (_loadedProfile.imageURL == nil) {
            IOS_LOGGER_ERROR( @"Facebook profile image URL is nil" );

            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookProfilePictureLinkGetError:-2 message:@"imageURL is nil"];
            }];

            return;
        }

        if (_loadedProfile.imageURL.absoluteURL == nil) {
            IOS_LOGGER_ERROR( @"Facebook profile image URL absolute is nil" );

            [AppleDetail addMainQueueOperation:^{
                [provider onFacebookProfilePictureLinkGetError:-3 message:@"absoluteURL is nil"];
            }];

            return;
        }

        NSString * userId = _loadedProfile.userID != nil ? _loadedProfile.userID : @"";

        if (userId.length > 0) {
            self.m_userId = userId;
        }

        NSString * imageURL = _loadedProfile.imageURL.absoluteURL.absoluteString != nil
            ? _loadedProfile.imageURL.absoluteURL.absoluteString
            : @"";

        [AppleDetail addMainQueueOperation:^{
            [provider onFacebookProfilePictureLinkGetSuccess:userId pictureURL:imageURL];
        }];
    }];
}

@end
