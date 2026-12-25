#pragma once

#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@class AppleLogRecordParam;

@protocol AppleWebViewApplicationHostInterface <NSObject>

- (void)stopApplication;
- (void)failApplication:(NSString *)_message;
- (void)log:(AppleLogRecordParam *)_record;

@end

NS_ASSUME_NONNULL_END
