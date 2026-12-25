#import "iOSFacebookShareDelegate.h"

#import "Environment/Apple/AppleDetail.h"

@implementation iOSFacebookShareDelegate

#pragma mark -

@synthesize m_facebook;

- (instancetype _Nonnull) initWithFacebook:(id<iOSFacebookInterface> _Nonnull)_facebook {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_facebook = _facebook;

    return self;
}

- (void) sharer:(id <FBSDKSharing> _Nonnull) _sharer didCompleteWithResults:(NSDictionary<NSString *, id> * _Nonnull) _results {
    (void)_sharer;

    id<iOSFacebookProviderInterface> provider = [self.m_facebook getProvider];

    if (provider == nil) {
        return;
    }

    id postId = _results[@"postId"];

    if (postId == nil) {
        postId = _results[@"post_id"];
    }

    NSString * message = @"";

    if ([postId isKindOfClass:[NSString class]] == YES) {
        message = (NSString *)postId;
    } else if (postId != nil) {
        message = [postId description];
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onFacebookShareSuccess:message];
    }];
}

- (void) sharer:(id <FBSDKSharing> _Nonnull) _sharer didFailWithError:(NSError * _Nonnull) _error {
    (void)_sharer;

    id<iOSFacebookProviderInterface> provider = [self.m_facebook getProvider];

    if (provider == nil) {
        return;
    }

    NSInteger code = _error.code;
    NSString * message = _error.description;

    [AppleDetail addMainQueueOperation:^{
        [provider onFacebookShareError:code message:message];
    }];
}

- (void) sharerDidCancel:(id <FBSDKSharing> _Nonnull) _sharer {
    (void)_sharer;

    id<iOSFacebookProviderInterface> provider = [self.m_facebook getProvider];

    if (provider == nil) {
        return;
    }

    [AppleDetail addMainQueueOperation:^{
        [provider onFacebookShareCancel];
    }];
}

@end
