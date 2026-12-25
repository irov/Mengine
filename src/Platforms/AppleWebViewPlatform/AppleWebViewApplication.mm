#import "AppleWebViewApplication.h"

#include "Interface/FileServiceInterface.h"
#include "Interface/LoggerServiceInterface.h"
#include "Interface/WebViewBootstrapperInterface.h"
#include "Interface/WebViewBridgeServiceInterface.h"
#include "Interface/WebViewPlatformServiceInterface.h"

#import "AppleWebViewMCP.h"
#include "AppleWebViewPlatformServiceExtensionInterface.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"
#import "Environment/Apple/AppleString.h"

#include "Runtime/MengineRuntime.h"

#include "Kernel/ConstStringHelper.h"
#include "Kernel/FilePath.h"
#include "Kernel/FactorableUnique.h"
#include "Kernel/Logger.h"
#include "Kernel/ProxyLogger.h"

#include "Config/StdString.h"

#import <WebKit/WebKit.h>

//////////////////////////////////////////////////////////////////////////
SERVICE_EXTERN( WebViewPlatformService );
//////////////////////////////////////////////////////////////////////////
@implementation AppleWebViewApplication

#pragma mark - Lifecycle

- (instancetype)initWithHost:(id<AppleWebViewApplicationHostInterface>)_host {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    m_host = _host;

    return self;
}

- (BOOL)initializeApplication {
    NSString * resourcePath = NSBundle.mainBundle.resourcePath;
    NSString * content = [resourcePath stringByAppendingPathComponent:@"WebView"];
    const Mengine::Char * contentPath = content.fileSystemRepresentation;

    Mengine::Configuration configuration;
    configuration.nopause = [NSProcessInfo.processInfo.arguments containsObject:@"--cli"] == YES;
    configuration.silentDialog = configuration.nopause;
    Mengine::StdString::strcpy_safe( configuration.dataDirectory, contentPath, MENGINE_MAX_PATH );

    if (API_MengineCreate( &configuration ) == nullptr) {
        return NO;
    }

    if (API_MengineBootstrap() == false) {
        API_MengineFinalize();

        return NO;
    }

    if ([self initializeLogger] == NO) {
        [self finalizeApplication];

        return NO;
    }

    const Mengine::FilePath & rootPath = Mengine::FilePath::none();

    if (FILE_SERVICE()
        ->mountFileGroup( STRINGIZE_STRING_LOCAL( "webview" ), nullptr, nullptr, rootPath, STRINGIZE_STRING_LOCAL( "dir" ), nullptr, false, nullptr ) == false) {
        [self finalizeApplication];

        return NO;
    }

    if (SERVICE_CREATE_SAFE( WebViewPlatformService, nullptr ) == false) {
        [self finalizeApplication];

        return NO;
    }

    return YES;
}

- (BOOL)runEngine {
    if (API_MengineRun() == false) {
        return NO;
    }

    return YES;
}

- (void)stopEngine {
    [m_mcp stop];
    m_mcp = nil;

    [self pauseRuntime];

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    if (SERVICE_IS_EXIST( Mengine::WebViewPlatformServiceInterface ) == true) {
        SERVICE_FINALIZE( WebViewPlatformService );
        SERVICE_DESTROY( WebViewPlatformService );
    }

    if (SERVICE_IS_INITIALIZE( Mengine::WebViewBootstrapperInterface ) == true) {
        WEBVIEW_BOOTSTRAPPER_SERVICE()
            ->stop();
    }
}

- (void)finalizeApplication {
    [self stopEngine];

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    if (SERVICE_IS_INITIALIZE( Mengine::FileServiceInterface ) == true) {
        if (FILE_SERVICE()
            ->hasFileGroup( STRINGIZE_STRING_LOCAL( "webview" ), nullptr ) == true) {
            FILE_SERVICE()
                ->unmountFileGroup( STRINGIZE_STRING_LOCAL( "webview" ) );
        }
    }

    m_records = nil;

    if (m_logger != nullptr) {
        LOGGER_SERVICE()
            ->unregisterLogger( m_logger );

        m_logger = nullptr;
    }

    API_MengineFinalize();
}

- (void)stopApplication {
    [m_host stopApplication];
}

#pragma mark - Content

- (BOOL)openContent {
    NSString * entry = [NSBundle.mainBundle objectForInfoDictionaryKey:@"MengineWebViewEntry"] ?: @"index.html";
    Mengine::ConstString entryString = [AppleString NSStringToConstString:entry];
    Mengine::FilePath entryPath( entryString );

    const Mengine::FileGroupInterfacePtr & fileGroup = FILE_SERVICE()
        ->getFileGroup( STRINGIZE_STRING_LOCAL( "webview" ) );

    Mengine::AppleWebViewPlatformServiceExtensionInterface * browser = WEBVIEW_PLATFORM_SERVICE()
        ->getUnknown();

    __weak id<AppleWebViewApplicationHostInterface> weakHost = m_host;

    browser->setContentFailureCallback( [weakHost]( NSString * _reason )
    {
        NSString * message = [NSString stringWithFormat:@"WebView content failed to load: %@", _reason];

        [AppleDetail addMainQueueOperation:^{
            [weakHost failApplication:message];
        }];
    } );

    if (browser->openContent( fileGroup, entryPath ) == false) {
        LOGGER_ERROR( "cannot open WebView content '%s'"
            , entryPath.c_str()
        );

        [self closeContent];

        return NO;
    }

    [self resumeRuntime];

    if (m_mcp == nil) {
        Class mcpClass = NSClassFromString( @"AppleWebViewMCP" );
        m_mcp = [[mcpClass alloc] init];
        [m_mcp startWithDelegate:self];
    }

    return YES;
}

- (void)closeContent {
    [self pauseRuntime];

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    Mengine::WebViewPlatformExtensionInterface * browser = WEBVIEW_PLATFORM_SERVICE()
        ->getUnknown();
    browser->close();
}

#pragma mark - Runtime

- (void)resumeRuntime {
    NSTimer * runtimeTimer = self.m_runtimeTimer;

    if (runtimeTimer != nil) {
        return;
    }

    if (SERVICE_PROVIDER_EXIST() == false) {
        return;
    }

    self.m_previousTime = [AppleDetail getSystemUptime];

    __weak AppleWebViewApplication * weakSelf = self;
    NSTimeInterval runtimeInterval = 0.01;
    NSTimer * timer = [NSTimer timerWithTimeInterval:runtimeInterval repeats:YES block:^(NSTimer * _timer) {
        MENGINE_UNUSED( _timer );

        AppleWebViewApplication * application = weakSelf;

        if (application == nil) {
            return;
        }

        if (SERVICE_PROVIDER_EXIST() == false) {
            return;
        }

        CFTimeInterval now = [AppleDetail getSystemUptime];
        float milliseconds = static_cast<float>((now - application.m_previousTime) * 1000.0);
        application.m_previousTime = now;

        WEBVIEW_BOOTSTRAPPER_SERVICE()
            ->tick( milliseconds );
    }];

    [NSRunLoop.mainRunLoop addTimer:timer forMode:NSRunLoopCommonModes];
    self.m_runtimeTimer = timer;
}

- (void)pauseRuntime {
    NSTimer * timer = self.m_runtimeTimer;
    [timer invalidate];
    self.m_runtimeTimer = nil;
}

#pragma mark - WebView

- (WKWebView *)browser {
    if (SERVICE_PROVIDER_EXIST() == false) {
        return nil;
    }

    Mengine::AppleWebViewPlatformServiceExtensionInterface * platform = WEBVIEW_PLATFORM_SERVICE()
        ->getUnknown();
    WKWebView * browser = platform->getWKWebView();

    return browser;
}

- (NSDictionary *)webViewStatus {
    bool documentReady = WEBVIEW_BRIDGE_SERVICE()
        ->isDocumentReady();
    bool appReady = WEBVIEW_BRIDGE_SERVICE()
        ->isAppReady();
    uint64_t generation = WEBVIEW_BRIDGE_SERVICE()
        ->getDocumentGeneration();
    NSString * documentGeneration = [NSString stringWithFormat:@"%llu", generation];

    WKWebView * browser = [self browser];
    BOOL runtimeTimer = self.m_runtimeTimer.valid;
    NSString * url = browser.URL.absoluteString ?: @"";

    NSDictionary * status = @{
        @"documentReady": @(documentReady),
        @"appReady": @(appReady),
        @"generation": documentGeneration,
        @"runtimeTimer": @(runtimeTimer),
        @"url": url
    };

    return status;
}

- (void)reloadWebView {
    Mengine::WebViewPlatformExtensionInterface * browser = WEBVIEW_PLATFORM_SERVICE()
        ->getUnknown();

    browser->reload();
}

- (void)captureWebView:(void (^)(NSData *, uint32_t, uint32_t))_completion {
    Mengine::WebViewPlatformExtensionInterface * browser = WEBVIEW_PLATFORM_SERVICE()
        ->getUnknown();

    browser->takeSnapshot( [_completion]( const Mengine::Data & _data, uint32_t _width, uint32_t _height )
    {
        const uint8_t * buffer = _data.data();
        size_t size = _data.size();

        NSData * data = [NSData dataWithBytes:buffer length:size];

        _completion( data, _width, _height );
    } );
}

- (void)evaluateWebView:(NSString *)_script completion:(void (^)(id, NSError *))_completion {
    WKWebView * browser = [self browser];
    [browser evaluateJavaScript:_script completionHandler:_completion];
}

#pragma mark - Logging

- (BOOL)initializeLogger {
    Class mcpClass = NSClassFromString( @"AppleWebViewMCP" );

    if (mcpClass != nil) {
        m_records = [[NSMutableArray alloc] init];
    }

    __weak id<AppleWebViewApplicationHostInterface> weakHost = m_host;

    Mengine::ProxyLoggerPtr logger = Mengine::Helper::makeFactorableUnique<Mengine::ProxyLogger>( nullptr );
    logger->setLambda( [weakHost]( const Mengine::LoggerRecordInterfacePtr & _record )
    {
        Mengine::LoggerMessage message;
        _record->getMessage( &message );

        AppleLogRecordParam * record = [AppleLog getRecordFromMessage:message];

        [weakHost log:record];
    } );
    logger->setWriteHistory( true );

    if (LOGGER_SERVICE()
        ->registerLogger( logger ) == false) {
        return NO;
    }

    m_logger = logger;

    return YES;
}

- (void)eventLog:(AppleLogRecordParam *)_record {
    if (m_records == nil) {
        return;
    }

    NSDictionary * previous = m_records.lastObject;
    NSNumber * previousSequence = previous[@"sequence"];
    uint64_t sequence = previousSequence.unsignedLongLongValue + 1;

    NSDictionary * record = @{
        @"sequence": @(sequence),
        @"timestamp": @(_record.LOG_TIMESTAMP),
        @"level": @(_record.LOG_LEVEL),
        @"category": _record.LOG_CATEGORY,
        @"message": _record.LOG_DATA
    };

    if (m_records.count >= 5000) {
        [m_records removeObjectAtIndex:0];
    }

    [m_records addObject:record];
}

- (NSArray *)readLogs {
    NSArray * records = [m_records copy];

    return records;
}

@end
