#import "AppleHttpNetwork.h"

#if defined(MENGINE_ENVIRONMENT_TARGET_IOS)
#   import "Environment/iOS/iOSLog.h"
#elif defined(MENGINE_ENVIRONMENT_TARGET_IOS_SIMULATOR)
#   import "Environment/iOS/iOSLog.h"
#else
#   define IOS_LOGGER_ERROR(...) NSLog(__VA_ARGS__)
#endif

@implementation AppleHttpRequestParam

@end

@implementation AppleHttpResponseParam

@end

@implementation AppleHttpNetwork

+ (void)httpRequestSetCacheWithMemoryCapacity:(NSUInteger)_memoryCapacity diskCapacity:(NSUInteger)_diskCapacity directoryURL:(NSURL * _Nonnull)_directoryURL {
    NSURLCache *sharedCache = [[NSURLCache alloc] initWithMemoryCapacity:_memoryCapacity diskCapacity:_diskCapacity directoryURL:_directoryURL];

    [NSURLCache setSharedURLCache:sharedCache];
}

+ (void)httpRequestClearCache {
    [[NSURLCache sharedURLCache] removeAllCachedResponses];
}

+ (void)setTimeout:(NSMutableURLRequest *)_request timeout:(int)_timeout {
    if (_timeout != -1) {
        _request.timeoutInterval = _timeout;
    }
}

+ (void)setBasicAuthorization:(NSMutableURLRequest *)_request login:(NSString *)_login password:(NSString *)_password {
    if (_login.length == 0) {
        return;
    }

    NSString * userCredentials = [NSString stringWithFormat:@"%@:%@", _login, _password];
    NSData * data = [userCredentials dataUsingEncoding:NSUTF8StringEncoding];
    NSString * base64 = [data base64EncodedStringWithOptions:NSDataBase64Encoding64CharacterLineLength];
    NSString * authHeader = [NSString stringWithFormat:@"Basic %@", base64];
    [_request setValue:authHeader forHTTPHeaderField:@"Authorization"];
}

+ (void)setData:(NSMutableURLRequest *)_request data:(NSData *)_data {
    _request.HTTPBody = _data;
}

+ (void)setHeaders:(NSMutableURLRequest *)_request headers:(NSArray<NSString *> *)_headers {
    for (NSString * header in _headers) {
        NSRange range = [header rangeOfString:@":"];
        if (range.location != NSNotFound) {
            NSString * key = [header substringToIndex:range.location];
            NSString * value = [[header substringFromIndex:range.location + 1] stringByTrimmingCharactersInSet:[NSCharacterSet whitespaceCharacterSet]];
            [_request setValue:value forHTTPHeaderField:key];
        }
    }
}

+ (void)setMultipartFormData:(NSMutableURLRequest *)_request properties:(NSDictionary<NSString *, NSString *> *)_properties {
    NSString * boundary = [[NSUUID UUID] UUIDString];
    NSString * contentType = [NSString stringWithFormat:@"multipart/form-data; boundary=%@", boundary];
    [_request setValue:contentType forHTTPHeaderField:@"Content-Type"];

    NSMutableData * body = [NSMutableData data];
    [_properties enumerateKeysAndObjectsUsingBlock:^(NSString *_key, NSString *_value, BOOL *_stop) {
        [body appendData:[[NSString stringWithFormat:@"--%@\r\n", boundary] dataUsingEncoding:NSUTF8StringEncoding]];
        [body appendData:[[NSString stringWithFormat:@"Content-Disposition: form-data; name=\"%@\"\r\n\r\n", _key] dataUsingEncoding:NSUTF8StringEncoding]];
        [body appendData:[[NSString stringWithFormat:@"%@\r\n", _value] dataUsingEncoding:NSUTF8StringEncoding]];
    }];
    [body appendData:[[NSString stringWithFormat:@"--%@--\r\n", boundary] dataUsingEncoding:NSUTF8StringEncoding]];

    _request.HTTPBody = body;
}

+ (AppleHttpResponseParam *)makeResponse:(NSHTTPURLResponse *)_response data:(NSData *)_data error:(NSError *)_error {
    AppleHttpResponseParam * httpResponse = [[AppleHttpResponseParam alloc] init];

    if (_response != nil) {
        httpResponse.HTTP_RESPONSE_CODE = (int)_response.statusCode;
    } else {
        httpResponse.HTTP_RESPONSE_CODE = 0;
    }

    if (_error != nil) {
        httpResponse.HTTP_ERROR_MESSAGE = _error.domain;
        httpResponse.HTTP_ERROR_CODE = _error.code;
    } else {
        httpResponse.HTTP_ERROR_MESSAGE = nil;
        httpResponse.HTTP_ERROR_CODE = 0;
    }

    if (_data != nil) {
        httpResponse.HTTP_CONTENT_DATA = _data;
        httpResponse.HTTP_CONTENT_LENGTH = (int)_data.length;
    } else {
        httpResponse.HTTP_CONTENT_DATA = nil;
        httpResponse.HTTP_CONTENT_LENGTH = 0;
    }

    return httpResponse;
}

+ (NSMutableURLRequest *)makeRequest:(AppleHttpRequestParam *)_request method:(NSString *)_method {
    NSURL * url = [NSURL URLWithString:_request.HTTP_URL];

    if (url == nil) {
        IOS_LOGGER_ERROR(@"[HTTP] invalid URL: %@", _request.HTTP_URL);

        return nil;
    }

    NSMutableURLRequest * urlRequest = [NSMutableURLRequest requestWithURL:url];
    urlRequest.HTTPMethod = _method;
    [AppleHttpNetwork setTimeout:urlRequest timeout:_request.HTTP_TIMEOUT];
    [AppleHttpNetwork setHeaders:urlRequest headers:_request.HTTP_HEADERS];

    return urlRequest;
}

+ (AppleHttpResponseParam *)processRequest:(NSMutableURLRequest *)_urlRequest {
    __block AppleHttpResponseParam *responseParam = nil;
    dispatch_semaphore_t semaphore = dispatch_semaphore_create(0);

    NSURLSessionDataTask * dataTask = [[NSURLSession sharedSession] dataTaskWithRequest:_urlRequest completionHandler:^(NSData *_data, NSURLResponse *_response, NSError *_error) {
        NSHTTPURLResponse * httpResponse = (NSHTTPURLResponse *)_response;
        responseParam = [AppleHttpNetwork makeResponse:httpResponse data:_data error:_error];
        dispatch_semaphore_signal(semaphore);
    }];

    [dataTask resume];
    dispatch_semaphore_wait(semaphore, DISPATCH_TIME_FOREVER);

    return responseParam;
}

+ (nullable AppleHttpResponseParam *)httpRequestPing:(AppleHttpRequestParam *)_request {
    @try {
        NSMutableURLRequest * urlRequest = [AppleHttpNetwork makeRequest:_request method:@"HEAD"];

        if (urlRequest == nil) {
            return nil;
        }

        AppleHttpResponseParam * responseParam = [AppleHttpNetwork processRequest:urlRequest];

        return responseParam;
    } @catch (NSException *exception) {
        IOS_LOGGER_ERROR(@"[HTTP] httpRequestPing caught an exception: %@", exception.reason);
    }

    return nil;
}

+ (nullable AppleHttpResponseParam *)httpRequestPostMessage:(AppleHttpRequestParam *)_request properties:(NSDictionary<NSString *, NSString *> *)_properties {
    @try {
        NSMutableURLRequest * urlRequest = [AppleHttpNetwork makeRequest:_request method:@"POST"];

        if (urlRequest == nil) {
            return nil;
        }

        [AppleHttpNetwork setMultipartFormData:urlRequest properties:_properties];

        AppleHttpResponseParam * responseParam = [AppleHttpNetwork processRequest:urlRequest];

        return responseParam;
    } @catch (NSException *exception) {
        IOS_LOGGER_ERROR(@"[HTTP] httpRequestPostMessage caught an exception: %@", exception.reason);
    }

    return nil;
}

+ (nullable AppleHttpResponseParam *)httpRequestHeaderData:(AppleHttpRequestParam *)_request data:(NSData *)_data {
    @try {
        NSMutableURLRequest * urlRequest = [AppleHttpNetwork makeRequest:_request method:@"POST"];

        if (urlRequest == nil) {
            return nil;
        }

        [AppleHttpNetwork setData:urlRequest data:_data];

        AppleHttpResponseParam * responseParam = [AppleHttpNetwork processRequest:urlRequest];

        return responseParam;
    } @catch (NSException *exception) {
        IOS_LOGGER_ERROR(@"[HTTP] httpRequestHeaderData caught an exception: %@", exception.reason);
    }

    return nil;
}

+ (nullable AppleHttpResponseParam *)httpRequestGetMessage:(AppleHttpRequestParam *)_request {
    @try {
        NSMutableURLRequest * urlRequest = [AppleHttpNetwork makeRequest:_request method:@"GET"];

        if (urlRequest == nil) {
            return nil;
        }

        AppleHttpResponseParam * responseParam = [AppleHttpNetwork processRequest:urlRequest];

        return responseParam;
    } @catch (NSException *exception) {
        IOS_LOGGER_ERROR(@"[HTTP] httpRequestGetMessage caught an exception: %@", exception.reason);
    }

    return nil;
}

+ (nullable AppleHttpResponseParam *)httpRequestDeleteMessage:(AppleHttpRequestParam *)_request {
    @try {
        NSMutableURLRequest * urlRequest = [AppleHttpNetwork makeRequest:_request method:@"DELETE"];

        if (urlRequest == nil) {
            return nil;
        }

        AppleHttpResponseParam * responseParam = [AppleHttpNetwork processRequest:urlRequest];

        return responseParam;
    } @catch (NSException *exception) {
        IOS_LOGGER_ERROR(@"[HTTP] httpRequestDeleteMessage caught an exception: %@", exception.reason);
    }

    return nil;
}

+ (nullable AppleHttpResponseParam *)httpRequestGetAsset:(AppleHttpRequestParam *)_request login:(NSString *)_login password:(NSString *)_password {
    @try {
        NSMutableURLRequest * urlRequest = [AppleHttpNetwork makeRequest:_request method:@"GET"];

        if (urlRequest == nil) {
            return nil;
        }

        [AppleHttpNetwork setBasicAuthorization:urlRequest login:_login password:_password];

        AppleHttpResponseParam * responseParam = [AppleHttpNetwork processRequest:urlRequest];

        return responseParam;
    } @catch (NSException *exception) {
        IOS_LOGGER_ERROR(@"[HTTP] httpRequestGetAsset caught an exception: %@", exception.reason);
    }

    return nil;
}

@end
