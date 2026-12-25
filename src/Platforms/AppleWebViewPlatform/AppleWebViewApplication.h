#pragma once

#include "Interface/LoggerInterface.h"

#import "AppleWebViewApplicationHostInterface.h"
#import "AppleWebViewMCPApplicationInterface.h"

#import <Foundation/Foundation.h>

NS_ASSUME_NONNULL_BEGIN

@class AppleWebViewMCP;
@class WKWebView;

@interface AppleWebViewApplication : NSObject<AppleWebViewMCPApplicationInterface> {
@private
    Mengine::LoggerInterfacePtr m_logger;
    NSMutableArray * m_records;

    AppleWebViewMCP * m_mcp;

    __weak id<AppleWebViewApplicationHostInterface> m_host;
}

@property (nonatomic, strong, nullable) NSTimer * m_runtimeTimer;
@property (nonatomic) CFTimeInterval m_previousTime;

- (instancetype)initWithHost:(id<AppleWebViewApplicationHostInterface>)_host;

- (nullable WKWebView *)browser;

- (BOOL)initializeApplication;
- (void)finalizeApplication;

- (BOOL)runEngine;
- (void)stopEngine;

- (BOOL)openContent;
- (void)closeContent;

- (void)resumeRuntime;
- (void)pauseRuntime;

- (void)eventLog:(AppleLogRecordParam *)_record;

@end

NS_ASSUME_NONNULL_END
