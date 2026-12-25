#pragma once

#import "Environment/Apple/AppleIncluder.h"

@protocol iOSFacebookProviderInterface <NSObject>

- (void)onFacebookLoginSuccess:(NSDictionary<NSString *, NSString *> *)_params;
- (void)onFacebookLoginCancel;

- (void)onFacebookError:(NSInteger)_code message:(NSString *)_errorMessage;

- (void)onFacebookShareSuccess:(NSString *)_postId;
- (void)onFacebookShareCancel;
- (void)onFacebookShareError:(NSInteger)_code message:(NSString *)_errorMessage;

- (void)onFacebookProfilePictureLinkGetSuccess:(NSString *)_userId pictureURL:(NSString *)_pictureURL;
- (void)onFacebookProfilePictureLinkGetError:(NSInteger)_code message:(NSString *)_errorMessage;

@end

@protocol iOSFacebookInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)setProvider:(id<iOSFacebookProviderInterface>)_provider;
- (id<iOSFacebookProviderInterface>)getProvider;

- (BOOL)login:(NSArray<NSString *> *)_permissions;
- (void)logout;
- (BOOL)isLoggedIn;
- (NSString *)getAccessToken;
- (NSString *)getUserId;
- (NSDictionary<NSString *, NSString *> *)getUser;
- (void)shareLink:(NSString *)_link picture:(NSString *)_picture;
- (void)getProfilePictureLink;

@end
