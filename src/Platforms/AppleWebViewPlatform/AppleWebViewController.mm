#import "AppleWebViewController.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleFile.h"
#import "Environment/Apple/AppleString.h"

#include "Interface/WebViewBridgeServiceInterface.h"

#include "Kernel/ContentHelper.h"
#include "Kernel/Crash.h"
#include "Kernel/FilePath.h"
#include "Kernel/HttpCode.h"
#include "Kernel/JSONHelper.h"
#include "Kernel/Logger.h"

#include "Config/StdIntTypes.h"

//////////////////////////////////////////////////////////////////////////
#if defined(MENGINE_PLATFORM_MACOS)
typedef NSView AppleWebViewView;
typedef NSImage AppleWebViewSnapshotImage;
#else
typedef UIView AppleWebViewView;
typedef UIImage AppleWebViewSnapshotImage;
#endif
//////////////////////////////////////////////////////////////////////////

@implementation AppleWebViewController

#pragma mark - Layout

+ (void)addPinnedSubview:(AppleWebViewView *)_view toParent:(AppleWebViewView *)_parent {
    _view.translatesAutoresizingMaskIntoConstraints = NO;
    [_parent addSubview:_view];

    NSLayoutConstraint * leading = [NSLayoutConstraint constraintWithItem:_view attribute:NSLayoutAttributeLeading relatedBy:NSLayoutRelationEqual toItem:_parent attribute:NSLayoutAttributeLeading multiplier:1.0 constant:0.0];
    NSLayoutConstraint * trailing = [NSLayoutConstraint constraintWithItem:_view attribute:NSLayoutAttributeTrailing relatedBy:NSLayoutRelationEqual toItem:_parent attribute:NSLayoutAttributeTrailing multiplier:1.0 constant:0.0];
    NSLayoutConstraint * top = [NSLayoutConstraint constraintWithItem:_view attribute:NSLayoutAttributeTop relatedBy:NSLayoutRelationEqual toItem:_parent attribute:NSLayoutAttributeTop multiplier:1.0 constant:0.0];
    NSLayoutConstraint * bottom = [NSLayoutConstraint constraintWithItem:_view attribute:NSLayoutAttributeBottom relatedBy:NSLayoutRelationEqual toItem:_parent attribute:NSLayoutAttributeBottom multiplier:1.0 constant:0.0];
    NSArray<NSLayoutConstraint *> * constraints = @[leading, trailing, top, bottom];

    [NSLayoutConstraint activateConstraints:constraints];
}

#pragma mark - Lifecycle

- (BOOL)initializeBrowser {
    NSURL * scriptURL = [NSBundle.mainBundle URLForResource:@"MengineWebViewBridge" withExtension:@"js"];
    NSError * error = nil;
    NSString * script = [NSString stringWithContentsOfURL:scriptURL encoding:NSUTF8StringEncoding error:&error];

    if (script == nil) {
        LOGGER_ERROR( "WebView bridge script is unavailable" );

        return NO;
    }

    WKWebViewConfiguration * configuration = [[WKWebViewConfiguration alloc] init];
    configuration.websiteDataStore = [WKWebsiteDataStore defaultDataStore];
    [configuration setURLSchemeHandler:self forURLScheme:@"mengine"];

    WKUserContentController * userContentController = configuration.userContentController;
    [userContentController addScriptMessageHandler:self name:@"mengine"];

    WKUserScript * userScript = [[WKUserScript alloc] initWithSource:script injectionTime:WKUserScriptInjectionTimeAtDocumentStart forMainFrameOnly:YES];
    [userContentController addUserScript:userScript];

    WKWebView * browser = [[WKWebView alloc] initWithFrame:CGRectZero configuration:configuration];
    browser.navigationDelegate = self;
    self.m_webView = browser;

#if defined(MENGINE_PLATFORM_MACOS)
    NSView * contentView = [[NSView alloc] initWithFrame:NSZeroRect];
#else
    UIView * contentView = [[UIView alloc] initWithFrame:CGRectZero];
    contentView.backgroundColor = UIColor.systemBackgroundColor;

    UIScrollView * scrollView = browser.scrollView;
    scrollView.contentInsetAdjustmentBehavior = UIScrollViewContentInsetAdjustmentNever;
#endif

    self.view = contentView;
    [AppleWebViewController addPinnedSubview:browser toParent:contentView];

#if defined(MENGINE_PLATFORM_MACOS)
    NSRect overlayFrame = contentView.bounds;
    NSView * overlay = [[NSView alloc] initWithFrame:overlayFrame];
    overlay.wantsLayer = YES;
    overlay.layer.backgroundColor = NSColor.windowBackgroundColor.CGColor;
    overlay.autoresizingMask = NSViewWidthSizable | NSViewHeightSizable;
    [contentView addSubview:overlay];

    CGFloat activitySize = 32;
    NSRect activityFrame = NSMakeRect( 0, 0, activitySize, activitySize );
    NSProgressIndicator * activity = [[NSProgressIndicator alloc] initWithFrame:activityFrame];
    activity.style = NSProgressIndicatorStyleSpinning;
#else
    UIView * overlay = [[UIView alloc] initWithFrame:CGRectZero];
    overlay.backgroundColor = UIColor.systemBackgroundColor;
    [AppleWebViewController addPinnedSubview:overlay toParent:contentView];

    UIActivityIndicatorView * activity = [[UIActivityIndicatorView alloc] initWithActivityIndicatorStyle:UIActivityIndicatorViewStyleLarge];
#endif

    self.m_overlay = overlay;

    activity.translatesAutoresizingMaskIntoConstraints = NO;
    [overlay addSubview:activity];

    NSLayoutConstraint * centerX = [NSLayoutConstraint constraintWithItem:activity attribute:NSLayoutAttributeCenterX relatedBy:NSLayoutRelationEqual toItem:overlay attribute:NSLayoutAttributeCenterX multiplier:1.0 constant:0.0];
    NSLayoutConstraint * centerY = [NSLayoutConstraint constraintWithItem:activity attribute:NSLayoutAttributeCenterY relatedBy:NSLayoutRelationEqual toItem:overlay attribute:NSLayoutAttributeCenterY multiplier:1.0 constant:0.0];
    NSArray<NSLayoutConstraint *> * activityConstraints = @[centerX, centerY];

    [NSLayoutConstraint activateConstraints:activityConstraints];

#if defined(MENGINE_PLATFORM_MACOS)
    [activity startAnimation:nil];
#else
    [activity startAnimating];
#endif

    m_documentCommitted = false;
    m_redirectAllowed = false;
    m_generation = 0;
    m_snapshotRevision = 0;

    return YES;
}

- (void)close {
    m_documentCommitted = false;

    WEBVIEW_BRIDGE_SERVICE()
        ->closeDocument();

    m_externalNavigation = nullptr;
    m_contentFailure = nullptr;
    m_allowedNavigationURL = nil;
    m_redirectAllowed = false;
    m_navigation = nil;

    WKWebView * browser = self.m_webView;
    [browser stopLoading];
    browser.navigationDelegate = nil;

    WKUserContentController * userContentController = browser.configuration.userContentController;
    [userContentController removeScriptMessageHandlerForName:@"mengine"];

    [browser removeFromSuperview];
    self.m_webView = nil;
    m_fileGroup = nullptr;

    [self cancelSnapshot];
}

#pragma mark - Navigation

- (BOOL)openContent:(const Mengine::FileGroupInterfacePtr &)_fileGroup entry:(const Mengine::FilePath &)_entry {
    if (_fileGroup == nullptr) {
        return NO;
    }

    if (_entry.empty() == true) {
        return NO;
    }

    if (_fileGroup->existFile( _entry, false ) == false) {
        return NO;
    }

    m_fileGroup = _fileGroup;

    NSURLComponents * components = [[NSURLComponents alloc] init];
    components.scheme = @"mengine";
    components.host = @"localhost";

    NSString * entry = [AppleString NSStringFromConstString:_entry];
    components.path = [@"/" stringByAppendingString:entry];

    NSURL * url = components.URL;

    if (url == nil) {
        return NO;
    }

    NSURLRequest * request = [NSURLRequest requestWithURL:url];
    m_allowedNavigationURL = url;
    WKWebView * browser = self.m_webView;
    [browser loadRequest:request];

    return YES;
}

- (BOOL)openURL:(NSString *)_url {
    NSURL * url = [NSURL URLWithString:_url];
    NSString * scheme = url.scheme;

    if ([scheme isEqualToString:@"https"] == NO) {
        return NO;
    }

    NSUInteger hostLength = url.host.length;

    if (hostLength == 0) {
        return NO;
    }

    NSString * user = url.user;

    if (user != nil) {
        return NO;
    }

    NSString * password = url.password;

    if (password != nil) {
        return NO;
    }

    NSURLRequest * request = [NSURLRequest requestWithURL:url];
    WKWebView * browser = self.m_webView;
    [browser loadRequest:request];

    // WebKit reports "https://example.com" as "https://example.com/".
    m_allowedNavigationURL = browser.URL;

    return YES;
}

- (void)reload {
    WKWebView * browser = self.m_webView;
    m_allowedNavigationURL = browser.URL;
    [browser reload];
}

- (BOOL)goBack {
    WKWebView * browser = self.m_webView;
    BOOL canGoBack = browser.canGoBack;

    if (canGoBack == NO) {
        return NO;
    }

    m_allowedNavigationURL = browser.backForwardList.backItem.URL;
    [browser goBack];

    return YES;
}

- (BOOL)goForward {
    WKWebView * browser = self.m_webView;
    BOOL canGoForward = browser.canGoForward;

    if (canGoForward == NO) {
        return NO;
    }

    m_allowedNavigationURL = browser.backForwardList.forwardItem.URL;
    [browser goForward];

    return YES;
}

- (void)setExternalNavigation:(const Mengine::WebViewPlatformExtensionInterface::LambdaExternalNavigation &)_callback {
    m_externalNavigation = _callback;
}

- (void)setContentFailure:(const Mengine::AppleWebViewPlatformServiceExtensionInterface::LambdaContentFailure &)_callback {
    m_contentFailure = _callback;
}

#pragma mark - URL validation

- (BOOL)isTrustedURL:(NSURL *)_url {
    NSString * scheme = _url.scheme;

    if ([scheme isEqualToString:@"mengine"] == NO) {
        return NO;
    }

    NSString * host = _url.host;

    if ([host isEqualToString:@"localhost"] == NO) {
        return NO;
    }

    NSNumber * port = _url.port;

    if (port != nil) {
        return NO;
    }

    NSString * user = _url.user;

    if (user != nil) {
        return NO;
    }

    NSString * password = _url.password;

    if (password != nil) {
        return NO;
    }

    return YES;
}

- (BOOL)isReadableContentURL:(NSURL *)_url {
    if ([self isTrustedURL:_url] == NO) {
        return NO;
    }

    NSString * path = _url.path;

    if ([path hasPrefix:@"/"] == NO) {
        return NO;
    }

    NSArray<NSString *> * components = path.pathComponents;

    if ([components containsObject:@".."] == YES) {
        return NO;
    }

    if ([path containsString:@"\\"] == YES) {
        return NO;
    }

    unichar nullCharacterCode = 0;
    NSString * nullCharacter = [NSString stringWithFormat:@"%C", nullCharacterCode];
    NSRange nullRange = [path rangeOfString:nullCharacter];

    if (nullRange.location != NSNotFound) {
        return NO;
    }

    return YES;
}

#pragma mark - Bridge

- (void)connectWebViewBridge {
    if (m_documentCommitted == false) {
        return;
    }

    WKWebView * browser = self.m_webView;
    NSString * script = [NSString stringWithFormat:@"window.Mengine.connect('%llu')", m_generation];
    [browser evaluateJavaScript:script completionHandler:nil];
}

- (BOOL)sendJSON:(const jpp::object &)_message {
    bool ready = WEBVIEW_BRIDGE_SERVICE()
        ->isDocumentReady();

    if (ready == false) {
        return NO;
    }

    WKWebView * browser = self.m_webView;

    if (browser == nil) {
        return NO;
    }

    if (m_documentCommitted == false) {
        return NO;
    }

    if (_message.is_type_object() == false) {
        return NO;
    }

    Mengine::String json;
    if (Mengine::Helper::writeJSONStringCompact( _message, &json ) == false) {
        return NO;
    }

    const Mengine::Char * buffer = json.data();
    size_t size = json.size();
    NSData * data = [NSData dataWithBytes:buffer length:size];
    id object = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];

    if ([object isKindOfClass:NSDictionary.class] == NO) {
        return NO;
    }

    NSMutableDictionary * message = [object mutableCopy];
    message[@"generation"] = [NSString stringWithFormat:@"%llu", m_generation];

    NSDictionary * arguments = @{@"message": message};
    WKContentWorld * contentWorld = WKContentWorld.pageWorld;

    [browser callAsyncJavaScript:@"window.Mengine.receive(message)" arguments:arguments inFrame:nil inContentWorld:contentWorld completionHandler:nil];

    return YES;
}

#pragma mark - Snapshots

- (void)takeSnapshot:(const Mengine::WebViewPlatformExtensionInterface::LambdaSnapshot &)_callback {
    WKWebView * browser = self.m_webView;

    if (m_snapshot != nullptr) {
        Mengine::Data data;
        _callback( data, 0, 0 );

        return;
    }

    if (browser == nil) {
        Mengine::Data data;
        _callback( data, 0, 0 );

        return;
    }

    m_snapshot = _callback;
    uint64_t revision = ++m_snapshotRevision;

    __weak AppleWebViewController * weakSelf = self;
    [browser takeSnapshotWithConfiguration:nil completionHandler:^(AppleWebViewSnapshotImage * _image, NSError * _error) {
        MENGINE_UNUSED( _error );

        AppleWebViewController * controller = weakSelf;

        if (controller == nil) {
            return;
        }

        if (controller->m_snapshotRevision != revision) {
            return;
        }

        if (controller->m_snapshot == nullptr) {
            return;
        }

        Mengine::WebViewPlatformExtensionInterface::LambdaSnapshot callback = controller->m_snapshot;
        controller->m_snapshot = nullptr;

        Mengine::Data data;

        if (_image == nil) {
            callback( data, 0, 0 );

            return;
        }

#if defined(MENGINE_PLATFORM_MACOS)
        NSData * tiff = _image.TIFFRepresentation;
        NSBitmapImageRep * bitmap = [NSBitmapImageRep imageRepWithData:tiff];
        NSDictionary * properties = @{};
        NSData * png = [bitmap representationUsingType:NSBitmapImageFileTypePNG properties:properties];
        uint32_t width = static_cast<uint32_t>(bitmap.pixelsWide);
        uint32_t height = static_cast<uint32_t>(bitmap.pixelsHigh);
#else
        NSData * png = UIImagePNGRepresentation( _image );
        uint32_t width = static_cast<uint32_t>(_image.size.width * _image.scale);
        uint32_t height = static_cast<uint32_t>(_image.size.height * _image.scale);
#endif
        if (png == nil) {
            callback( data, width, height );

            return;
        }

        const uint8_t * bytes = static_cast<const uint8_t *>(png.bytes);
        NSUInteger size = png.length;
        const uint8_t * end = bytes + size;
        data.assign( bytes, end );

        callback( data, width, height );
    }];
}

- (void)cancelSnapshot {
    ++m_snapshotRevision;

    if (m_snapshot == nullptr) {
        return;
    }

    Mengine::WebViewPlatformExtensionInterface::LambdaSnapshot callback = m_snapshot;
    m_snapshot = nullptr;

    Mengine::Data data;
    callback( data, 0, 0 );
}

#pragma mark - WKURLSchemeHandler

- (void)failURLSchemeTask:(id<WKURLSchemeTask>)_task code:(NSInteger)_code {
    NSURL * url = _task.request.URL;
    NSError * error = [NSError errorWithDomain:NSURLErrorDomain code:_code userInfo:@{NSURLErrorFailingURLErrorKey: url}];

    [_task didFailWithError:error];
}

- (void)webView:(WKWebView *)_webView startURLSchemeTask:(id<WKURLSchemeTask>)_task {
    MENGINE_UNUSED( _webView );

    NSURL * url = _task.request.URL;
    NSString * path = url.path;
    BOOL valid = [self isReadableContentURL:url];

    if (valid == NO) {
        LOGGER_ERROR( "WebView content '%s' has invalid path"
            , path.UTF8String
        );

        [self failURLSchemeTask:_task code:NSURLErrorNoPermissionsToReadFile];

        return;
    }

    if (m_fileGroup == nullptr) {
        [self failURLSchemeTask:_task code:NSURLErrorNoPermissionsToReadFile];

        return;
    }

    NSString * relativePath = [path substringFromIndex:1];
    Mengine::ConstString relativePathString = [AppleString NSStringToConstString:relativePath];
    Mengine::FilePath filePath( relativePathString );

    if (m_fileGroup->existFile( filePath, false ) == false) {
        LOGGER_ERROR( "WebView content '%s' not found"
            , filePath.c_str()
        );

        [self failURLSchemeTask:_task code:NSURLErrorFileDoesNotExist];

        return;
    }

    NSError * error = nil;
    NSMutableData * data = [AppleFile getNSDataFromFileGroup:m_fileGroup filePath:filePath error:&error];

    if (data == nil) {
        LOGGER_ERROR( "WebView content '%s' cannot be read: %s"
            , filePath.c_str()
            , error.localizedDescription.UTF8String
        );

        [self failURLSchemeTask:_task code:NSURLErrorCannotOpenFile];

        return;
    }

    static NSDictionary<NSString *, NSString *> * const textMimeTypes = @{
        @"html": @"text/html; charset=utf-8",
        @"js": @"text/javascript; charset=utf-8",
        @"mjs": @"text/javascript; charset=utf-8",
        @"css": @"text/css; charset=utf-8",
        @"json": @"application/json",
        @"svg": @"image/svg+xml"
    };
    static NSDictionary<NSString *, NSString *> * const binaryMimeTypes = @{
        @"png": @"image/png",
        @"jpg": @"image/jpeg",
        @"jpeg": @"image/jpeg",
        @"webp": @"image/webp",
        @"avif": @"image/avif",
        @"gif": @"image/gif",
        @"woff": @"font/woff",
        @"woff2": @"font/woff2",
        @"wasm": @"application/wasm",
        @"ico": @"image/x-icon"
    };

    NSString * pathExtension = path.pathExtension;
    NSString * extension = pathExtension.lowercaseString;
    NSString * textMime = textMimeTypes[extension];
    NSString * mime = textMime ?: binaryMimeTypes[extension] ?: @"application/octet-stream";

    NSDictionary * headers = @{
        @"Content-Type": mime,
        @"Access-Control-Allow-Origin": @"mengine://localhost",
        @"X-Content-Type-Options": @"nosniff"
    };

    if (textMime != nil) {
        void * bytes = data.mutableBytes;
        size_t size = data.length;
        bool protectedContent = Mengine::Helper::unprotectContent( bytes, &size );

        if (protectedContent == true) {
            data.length = size;

            NSMutableDictionary * decodedHeaders = [headers mutableCopy];
            decodedHeaders[@"Cache-Control"] = @"no-store";
            headers = decodedHeaders;
        }
    }

    NSHTTPURLResponse * response = [[NSHTTPURLResponse alloc] initWithURL:url statusCode:Mengine::HTTP_OK HTTPVersion:@"HTTP/1.1" headerFields:headers];

    [_task didReceiveResponse:response];
    [_task didReceiveData:data];
    [_task didFinish];
}

- (void)webView:(WKWebView *)_webView stopURLSchemeTask:(id<WKURLSchemeTask>)_task {
    MENGINE_UNUSED( _webView );
    MENGINE_UNUSED( _task );

    //Empty
}

#pragma mark - WKScriptMessageHandler

- (void)userContentController:(WKUserContentController *)_controller didReceiveScriptMessage:(WKScriptMessage *)_message {
    MENGINE_UNUSED( _controller );

    if (m_documentCommitted == false) {
        return;
    }

    WKFrameInfo * frame = _message.frameInfo;
    BOOL mainFrame = frame.mainFrame;

    if (mainFrame == NO) {
        return;
    }

    NSURL * url = frame.request.URL;

    if ([self isTrustedURL:url] == NO) {
        return;
    }

    id messageBody = _message.body;

    if ([messageBody isKindOfClass:NSString.class] == NO) {
        return;
    }

    NSString * json = messageBody;
    NSData * data = [json dataUsingEncoding:NSUTF8StringEncoding];

    if (data == nil) {
        return;
    }

    NSUInteger maximumMessageSize = 1024 * 1024;
    NSUInteger size = data.length;

    if (size > maximumMessageSize) {
        return;
    }

    id object = [NSJSONSerialization JSONObjectWithData:data options:0 error:nil];

    if ([object isKindOfClass:NSDictionary.class] == NO) {
        return;
    }

    NSDictionary * body = object;
    NSString * kind = body[@"kind"];

    if ([kind isKindOfClass:NSString.class] == NO) {
        return;
    }

    if ([kind isEqualToString:@"connect"] == YES) {
        [self connectWebViewBridge];

        return;
    }

    NSString * generation = body[@"generation"];

    if ([generation isKindOfClass:NSString.class] == NO) {
        return;
    }

    NSString * expected = [NSString stringWithFormat:@"%llu", m_generation];

    if ([generation isEqualToString:expected] == NO) {
        return;
    }

    if ([kind isEqualToString:@"gameInput"] == YES) {
        WKPreferences * preferences = self.m_webView.configuration.preferences;
        preferences.textInteractionEnabled = [body[@"textSelection"] isEqual:@YES];

        return;
    }

    const void * buffer = data.bytes;
    jpp::object message = Mengine::Helper::loadJSONBuffer( buffer, size, nullptr );

    WEBVIEW_BRIDGE_SERVICE()
        ->receiveMessage( m_generation, message );

    if (WEBVIEW_BRIDGE_SERVICE()
        ->isAppReady() == false) {
        self.m_overlay.hidden = NO;
    } else {
        self.m_overlay.hidden = YES;
    }
}

#pragma mark - WKNavigationDelegate

- (void)webView:(WKWebView *)_webView didStartProvisionalNavigation:(WKNavigation *)_navigation {
    MENGINE_UNUSED( _webView );

    m_redirectAllowed = true;
    m_navigation = _navigation;
}

- (void)webView:(WKWebView *)_webView didCommitNavigation:(WKNavigation *)_navigation {
    if (_navigation != m_navigation) {
        return;
    }

    m_documentCommitted = false;
    m_redirectAllowed = false;
    [self cancelSnapshot];

    NSURL * url = _webView.URL;
    BOOL local = [self isTrustedURL:url];
    WKPreferences * preferences = _webView.configuration.preferences;
    preferences.textInteractionEnabled = local == NO;

    if (local == NO) {
        WEBVIEW_BRIDGE_SERVICE()
            ->closeDocument();

        self.m_overlay.hidden = YES;

        return;
    }

    m_generation = WEBVIEW_BRIDGE_SERVICE()
        ->beginDocument();

    self.m_overlay.hidden = NO;

    m_documentCommitted = true;
    [self connectWebViewBridge];
}

- (void)webView:(WKWebView *)_webView decidePolicyForNavigationAction:(WKNavigationAction *)_action decisionHandler:(void (^)(WKNavigationActionPolicy))_decisionHandler {
    MENGINE_UNUSED( _webView );

    NSURL * url = _action.request.URL;
    BOOL local = [self isTrustedURL:url];
    NSString * scheme = url.scheme;
    BOOL https = [scheme isEqualToString:@"https"];
    BOOL allowedNavigation = [url isEqual:m_allowedNavigationURL];
    BOOL explicitHTTPS = https == YES && (allowedNavigation == YES || m_redirectAllowed == true);
    WKFrameInfo * targetFrame = _action.targetFrame;
    BOOL mainFrame = targetFrame.mainFrame;

    if (mainFrame == YES && (local == YES || explicitHTTPS == YES)) {
        m_allowedNavigationURL = nil;
        _decisionHandler( WKNavigationActionPolicyAllow );

        return;
    }

    _decisionHandler( WKNavigationActionPolicyCancel );

    WKNavigationType navigationType = _action.navigationType;

    if (navigationType != WKNavigationTypeLinkActivated) {
        return;
    }

    if (targetFrame != nil && mainFrame == NO) {
        return;
    }

    if (m_externalNavigation == nullptr) {
        return;
    }

    if (url == nil) {
        return;
    }

    NSString * urlString = url.absoluteString;
    Mengine::String value = [AppleString NSStringToString:urlString];
    Mengine::WebViewPlatformExtensionInterface::LambdaExternalNavigation callback = m_externalNavigation;
    callback( value );
}

- (NSInteger)externalHTTPStatus:(WKNavigationResponse *)_navigationResponse {
    if (_navigationResponse.forMainFrame == NO) {
        return 0;
    }

    NSURLResponse * response = _navigationResponse.response;

    if ([response isKindOfClass:NSHTTPURLResponse.class] == NO) {
        return 0;
    }

    if ([self isTrustedURL:response.URL] == YES) {
        return 0;
    }

    NSHTTPURLResponse * httpResponse = static_cast<NSHTTPURLResponse *>(response);

    return httpResponse.statusCode;
}

- (void)webView:(WKWebView *)_webView decidePolicyForNavigationResponse:(WKNavigationResponse *)_navigationResponse decisionHandler:(void (^)(WKNavigationResponsePolicy))_decisionHandler {
    MENGINE_UNUSED( _webView );

    NSInteger status = [self externalHTTPStatus:_navigationResponse];

    if (status >= 400) {
        // The failure caused by this cancellation is not reported again.
        m_navigation = nil;
        m_redirectAllowed = false;
        _decisionHandler( WKNavigationResponsePolicyCancel );

        NSURL * url = _navigationResponse.response.URL;
        NSString * reason = [NSString stringWithFormat:@"HTTP %ld", static_cast<long>(status)];
        [self failExternalNavigation:url reason:reason];

        return;
    }

    BOOL canShow = _navigationResponse.canShowMIMEType;
    WKNavigationResponsePolicy policy = canShow == YES ? WKNavigationResponsePolicyAllow : WKNavigationResponsePolicyCancel;
    _decisionHandler( policy );
}

- (void)failExternalNavigation:(NSURL *)_url reason:(NSString *)_reason {
    LOGGER_CATEGORY_VERBOSE_LEVEL( Mengine::LM_ERROR, Mengine::LFILTER_EXCEPTION, Mengine::LCOLOR_RED, Mengine::LFLAG_FULL )("cannot load external page: %s"
        , _reason.UTF8String
    );

    WKWebView * browser = self.m_webView;
    NSURL * currentURL = browser.backForwardList.currentItem.URL;

    // The page was reloaded after the loss of its process, there is no document to stay on.
    if ([_url isEqual:currentURL] == YES) {
        [self goBack];
    }
}

- (void)webView:(WKWebView *)_webView didFailProvisionalNavigation:(WKNavigation *)_navigation withError:(NSError *)_error {
    if (_navigation != m_navigation) {
        return;
    }

    m_redirectAllowed = false;

    NSInteger code = _error.code;

    if (code == NSURLErrorCancelled) {
        return;
    }

    NSString * description = _error.localizedDescription;
    NSString * reason = [NSString stringWithFormat:@"%@ (code %ld)", description, static_cast<long>(code)];
    NSURL * url = _error.userInfo[NSURLErrorFailingURLErrorKey];
    WKBackForwardListItem * currentItem = _webView.backForwardList.currentItem;

    if ([self isTrustedURL:url] == NO) {
        if (currentItem != nil) {
            [self failExternalNavigation:url reason:reason];

            return;
        }
    }

    Mengine::AppleWebViewPlatformServiceExtensionInterface::LambdaContentFailure callback = m_contentFailure;
    callback( reason );
}

- (void)webView:(WKWebView *)_webView didFailNavigation:(WKNavigation *)_navigation withError:(NSError *)_error {
    [self webView:_webView didFailProvisionalNavigation:_navigation withError:_error];
}

- (void)webViewWebContentProcessDidTerminate:(WKWebView *)_webView {
    MENGINE_UNUSED( _webView );

#if defined(MENGINE_PLATFORM_IOS)
    UIApplicationState state = UIApplication.sharedApplication.applicationState;

    // The system ends the page process of an inactive application to free memory.
    if (state != UIApplicationStateActive) {
        LOGGER_WARNING( "WebView process was terminated in the background" );

        m_documentCommitted = false;

        WEBVIEW_BRIDGE_SERVICE()
            ->closeDocument();

        self.m_overlay.hidden = NO;

        [self reload];

        return;
    }
#endif

    LOGGER_FATAL( "WebView process terminated" );

    // The log subscribers receive messages in the main queue.
    [AppleDetail addMainQueueOperation:^{
        Mengine::Helper::crash( "WebView process terminated" );
    }];
}

@end
