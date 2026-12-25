#pragma once

#import "Environment/Apple/AppleIncluder.h"

typedef NS_ENUM(NSInteger, iOSAppleSignInCredentialState) {
    iOSAppleSignInCredentialStateUnknown = -1,
    iOSAppleSignInCredentialStateRevoked = 0,
    iOSAppleSignInCredentialStateAuthorized = 1,
    iOSAppleSignInCredentialStateNotFound = 2,
    iOSAppleSignInCredentialStateTransferred = 3,
};

typedef NS_ENUM(NSInteger, iOSAppleSignInButtonType) {
    iOSAppleSignInButtonTypeSignIn = 0,
    iOSAppleSignInButtonTypeContinue = 1,
    iOSAppleSignInButtonTypeSignUp = 2,
};

typedef NS_ENUM(NSInteger, iOSAppleSignInButtonStyle) {
    iOSAppleSignInButtonStyleWhite = 0,
    iOSAppleSignInButtonStyleWhiteOutline = 1,
    iOSAppleSignInButtonStyleBlack = 2,
};

@protocol iOSAppleSignInProviderInterface <NSObject>

// identityToken and authorizationCode are short-lived and must be sent to the
// backend immediately. Email and name components are normally returned only
// on the first authorization for a user.
- (void)onAppleSignInSuccess:(NSDictionary<NSString *, id> *)_credential;
- (void)onAppleSignInCancel;
- (void)onAppleSignInError:(NSInteger)_code message:(NSString *)_errorMessage;

- (void)onAppleSignInCredentialState:(NSString *)_userId state:(iOSAppleSignInCredentialState)_state;
- (void)onAppleSignInCredentialStateError:(NSString *)_userId code:(NSInteger)_code message:(NSString *)_errorMessage;
- (void)onAppleSignInCredentialRevoked:(NSString *)_userId;

@end

@protocol iOSAppleSignInInterface <NSObject>

+ (instancetype)sharedInstance;

- (void)setProvider:(id<iOSAppleSignInProviderInterface>)_provider;
- (id<iOSAppleSignInProviderInterface>)getProvider;

- (BOOL)loginWithEmail:(BOOL)_requestEmail
              fullName:(BOOL)_requestFullName
                 state:(NSString *)_state
                 nonce:(NSString *)_nonce;

- (NSString *)getStoredUserId;
- (void)clearStoredCredential;
- (BOOL)checkCredentialState:(NSString *)_userId;

// The button frame uses UIKit points relative to the root view.
- (BOOL)showButtonWithType:(iOSAppleSignInButtonType)_type
                      style:(iOSAppleSignInButtonStyle)_style
                          x:(CGFloat)_x
                          y:(CGFloat)_y
                      width:(CGFloat)_width
                     height:(CGFloat)_height
               cornerRadius:(CGFloat)_cornerRadius;
- (void)hideButton;
- (BOOL)isButtonVisible;

@end
