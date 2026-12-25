#import "AppleDetail.h"
#import "AppleString.h"
#import "AppleFactorablePtr.h"

#import "Environment/Apple/AppleBundle.h"

#include "Kernel/Assertion.h"
#include "Kernel/PathHelper.h"

#include "Config/Path.h"
#include "Config/StdString.h"

@implementation AppleDetail

+ (NSString * _Nonnull)NSIdToString:(id _Nonnull)_value {
    NSString * value_string = [NSString stringWithFormat:@"%@", _value];
    
    return value_string;
}

+ (NSString * _Nonnull)getMessageFromNSError:(NSError * _Nonnull)_error {
    NSString * message = [NSString stringWithFormat:@"[Error %ld Description: %@ Failure reason: %@ Recovery suggestion: %@"
        , [_error code]
        , [_error description]
        , [_error localizedFailureReason]
        , [_error localizedRecoverySuggestion]
    ];
    
    return message;
}

+ (NSInteger)getTimestamp {
    NSTimeInterval time = [[NSDate date] timeIntervalSince1970];
    
    NSInteger millis = (NSInteger)(time * 1000.0);
    
    return millis;
}

+ (NSTimeInterval)getSystemUptime {
    NSTimeInterval uptime = NSProcessInfo.processInfo.systemUptime;

    return uptime;
}

+ (NSInteger)getUptimeTimestamp {
    NSTimeInterval uptime = [AppleDetail getSystemUptime];
    NSInteger timestamp = (NSInteger)(uptime * 1000.0);

    return timestamp;
}

+ (NSInteger)getTimestampOffsetSeconds:(NSInteger)_timestamp baseTimestamp:(NSInteger)_baseTimestamp {
    NSInteger offset = MAX(0L, (_timestamp - _baseTimestamp) / 1000L);

    return offset;
}

+ (NSInteger)getSecureRandomInteger {
    NSInteger randomNumber;
    size_t size = sizeof(randomNumber);
    
    if (SecRandomCopyBytes(kSecRandomDefault, size, (uint8_t *)&randomNumber) != 0) {
        return 0;
    }
    
    if (randomNumber == 0) {
        randomNumber = 1;
    } else if (randomNumber < 0) {
        randomNumber = -randomNumber;
    }       
    
    return randomNumber;
}

+ (NSString * _Nonnull)getRandomHexString:(NSUInteger)_length {
    MENGINE_ASSERTION_FATAL(_length < 2048, "length must be less than 2048");
    
    NSUInteger lengthBytes = (_length + 1) / 2;
    uint8_t randomBytes[1028];
    if (SecRandomCopyBytes(kSecRandomDefault, lengthBytes, randomBytes) != 0) {
        return @"";
    }
    
    NSUInteger capacity = (_length + 1) / 2 * 2;
    
    NSMutableString * randomHexString = [NSMutableString stringWithCapacity:capacity];
    
    for (NSUInteger i = 0; i != lengthBytes; ++i) {
        [randomHexString appendFormat:@"%02X", randomBytes[i]];
    }
    
    NSString * randomHexStringTrim = [randomHexString substringToIndex:_length];
    
    return randomHexStringTrim;
}

+ (CGSize)CGSizeFromResolution:(const Mengine::Resolution &)_resolution {
    CGFloat width = _resolution.getWidth();
    CGFloat height = _resolution.getHeight();
    CGSize size = CGSizeMake( width, height );

    return size;
}

+ (size_t)getTemporaryDirectoryPath:(Mengine::Char * const)_temporaryPath {
    NSString * temporaryPath = NSTemporaryDirectory();

    if (temporaryPath == nil) {
        _temporaryPath[0] = '\0';

        return 0;
    }

    const Mengine::Char * temporaryPathRepresentation = temporaryPath.fileSystemRepresentation;

    Mengine::StdString::strcpy_safe( _temporaryPath, temporaryPathRepresentation, MENGINE_MAX_PATH );
    Mengine::Helper::pathCorrectFolderPathA( _temporaryPath, MENGINE_PATH_FORWARDSLASH );
    Mengine::Helper::pathCorrectBackslashA( _temporaryPath );

    size_t length = Mengine::StdString::strlen( _temporaryPath );

    return length;
}

static volatile BOOL OPERATION_QUEUES_WORKING = YES;

+ (NSOperationQueue *)userInteractiveOperationQueue {
    static NSOperationQueue *queue = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        queue = [[NSOperationQueue alloc] init];
        NSString * bundleId = [AppleBundle getIdentifier];
        queue.name = [NSString stringWithFormat:@"%@.queue.user.interactive", bundleId];
        queue.qualityOfService = NSQualityOfServiceUserInteractive;
    });
    return queue;
}

+ (NSOperationQueue *)userInitiatedOperationQueue {
    static NSOperationQueue *queue = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        queue = [[NSOperationQueue alloc] init];
        NSString * bundleId = [AppleBundle getIdentifier];
        queue.name = [NSString stringWithFormat:@"%@.queue.user.initiated", bundleId];
        queue.qualityOfService = NSQualityOfServiceUserInitiated;
    });
    return queue;
}

+ (NSOperationQueue *)utilityOperationQueue {
    static NSOperationQueue *queue = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        queue = [[NSOperationQueue alloc] init];
        NSString * bundleId = [AppleBundle getIdentifier];
        queue.name = [NSString stringWithFormat:@"%@.queue.utility", bundleId];
        queue.qualityOfService = NSQualityOfServiceUtility;
    });
    return queue;
}

+ (NSOperationQueue *)backgroundOperationQueue {
    static NSOperationQueue *queue = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        queue = [[NSOperationQueue alloc] init];
        NSString * bundleId = [AppleBundle getIdentifier];
        queue.name = [NSString stringWithFormat:@"%@.queue.background", bundleId];
        queue.qualityOfService = NSQualityOfServiceBackground;
    });
    return queue;
}

+ (NSOperationQueue *)defaultOperationQueue {
    static NSOperationQueue *queue = nil;
    static dispatch_once_t onceToken;
    dispatch_once(&onceToken, ^{
        queue = [[NSOperationQueue alloc] init];
        NSString * bundleId = [AppleBundle getIdentifier];
        queue.name = [NSString stringWithFormat:@"%@.queue.default", bundleId];
        queue.qualityOfService = NSQualityOfServiceDefault;
    });
    return queue;
}

+ (void)addMainQueueOperation:(dispatch_block_t _Nonnull)_block {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    NSBlockOperation * operation = [NSBlockOperation blockOperationWithBlock:_block];
    
    [[NSOperationQueue mainQueue] addOperation:operation];
}

+ (void)addMainQueueOperation:(dispatch_block_t _Nonnull)_block afterSeconds:(NSTimeInterval)_seconds {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    dispatch_time_t time = dispatch_time(DISPATCH_TIME_NOW, (int64_t)(_seconds * NSEC_PER_SEC));
    
    dispatch_after(time, dispatch_get_global_queue(QOS_CLASS_DEFAULT, 0), ^{
        [AppleDetail addMainQueueOperation:_block];
    });
}

+ (void)addDefaultQueueOperation:(dispatch_block_t _Nonnull)_block {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    NSBlockOperation * operation = [NSBlockOperation blockOperationWithBlock:_block];
    
    [[AppleDetail defaultOperationQueue] addOperation:operation];
}

+ (void)addBackgroundQueueOperation:(dispatch_block_t _Nonnull)_block {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    NSBlockOperation * operation = [NSBlockOperation blockOperationWithBlock:_block];
    
    [[AppleDetail backgroundOperationQueue] addOperation:operation];
}

+ (void)addUtilityQueueOperation:(dispatch_block_t _Nonnull)_block {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    NSBlockOperation * operation = [NSBlockOperation blockOperationWithBlock:_block];
    
    [[AppleDetail utilityOperationQueue] addOperation:operation];
}

+ (void)addUserInitiatedQueueOperation:(dispatch_block_t _Nonnull)_block {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    NSBlockOperation * operation = [NSBlockOperation blockOperationWithBlock:_block];
    
    [[AppleDetail userInitiatedOperationQueue] addOperation:operation];
}

+ (void)addUserInteractiveQueueOperation:(dispatch_block_t _Nonnull)_block {
    if (OPERATION_QUEUES_WORKING == NO) {
        return;
    }
    
    NSBlockOperation * operation = [NSBlockOperation blockOperationWithBlock:_block];
    
    [[AppleDetail userInteractiveOperationQueue] addOperation:operation];
}

+ (void)cancelAllQueueOperations {
    OPERATION_QUEUES_WORKING = NO;
    
    [[AppleDetail defaultOperationQueue] cancelAllOperations];
    [[AppleDetail backgroundOperationQueue] cancelAllOperations];
    [[AppleDetail utilityOperationQueue] cancelAllOperations];
    [[AppleDetail userInitiatedOperationQueue] cancelAllOperations];
    [[AppleDetail userInteractiveOperationQueue] cancelAllOperations];
    
    [[NSOperationQueue mainQueue] cancelAllOperations];
}

+ (BOOL)hasOption:(NSString *)_value {
    NSString * hyphen_value = [NSString stringWithFormat:@"-%@", _value];
    
    if ([[[NSProcessInfo processInfo] arguments] containsObject:hyphen_value] == YES) {
        return YES;
    }
    
    NSString * double_hyphen_value = [NSString stringWithFormat:@"--%@", _value];
    
    if ([[[NSProcessInfo processInfo] arguments] containsObject:double_hyphen_value] == YES) {
        return YES;
    }
    
    return NO;
}

+ (BOOL)isValidJSONString:(NSString *)_value {
    if (_value == nil) {
        return NO;
    }
    
    NSData *data = [_value dataUsingEncoding:NSUTF8StringEncoding];
    NSError *error = nil;
    
    [NSJSONSerialization JSONObjectWithData:data options:0 error:&error];
    
    if (error != nil) {
        return NO;
    }
    
    return YES;
}

+ (BOOL)getParamsFromJSON:(NSString * _Nonnull)_in outParams:(Mengine::Params * const _Nonnull)_out {
    if ([_in length] == 0) {
        return NO;
    }
    
    NSData * data = [_in dataUsingEncoding:NSUTF8StringEncoding];
    
    NSError * error = nil;
    id jsonObject = [NSJSONSerialization JSONObjectWithData:data options:0 error:&error];
    
    if (error != nil) {
        return NO;
    }
    
    NSDictionary * jsonDictionary = (NSDictionary *)jsonObject;
    
    [AppleDetail getParamsFromNSDictionary:jsonDictionary outParams:_out];
    
    return YES;
}

+ (void)visitParameters:(NSDictionary<NSString *, id> * _Nonnull)_parameters
                forBool:(void (^ _Nonnull)(NSString * _Nonnull _key, BOOL _value))_forBool
             forInteger:(void (^ _Nonnull)(NSString * _Nonnull _key, int64_t _value))_forInteger
              forDouble:(void (^ _Nonnull)(NSString * _Nonnull _key, double _value))_forDouble
              forString:(void (^ _Nonnull)(NSString * _Nonnull _key, NSString * _Nonnull _value))_forString
                forNull:(void (^ _Nonnull)(NSString * _Nonnull _key))_forNull
             forUnknown:(void (^ _Nonnull)(NSString * _Nonnull _key, id _Nonnull _value))_forUnknown {
    if (_parameters == nil) {
        return;
    }
    
    CFTypeID boolenTypeId = CFBooleanGetTypeID();
    CFTypeID numberTypeId = CFNumberGetTypeID();
    
    for (NSString * key in _parameters) {
        id value = [_parameters objectForKey:key];
        
        if (value == nil) {
            _forNull(key);
        } else if ([value isKindOfClass:[NSNumber class]] == YES) {
            CFTypeID valueTypeId = CFGetTypeID((__bridge CFTypeRef)(value));
            
            if (valueTypeId == boolenTypeId) {
                BOOL b = [value boolValue];
                
                _forBool(key, b);
            } else if (valueTypeId == numberTypeId) {
                CFNumberType numberType = CFNumberGetType((__bridge CFNumberRef)value);
                
                switch (numberType) {
                    case kCFNumberSInt8Type:
                    case kCFNumberSInt16Type:
                    case kCFNumberSInt32Type:
                    case kCFNumberSInt64Type:
                    case kCFNumberCharType:
                    case kCFNumberShortType:
                    case kCFNumberIntType:
                    case kCFNumberLongType:
                    case kCFNumberLongLongType: {
                        int64_t n = [value longLongValue];
                        
                        _forInteger(key, n);
                    } break;
                    case kCFNumberFloat32Type:
                    case kCFNumberFloat64Type:
                    case kCFNumberFloatType:
                    case kCFNumberDoubleType: {
                        double d = [value doubleValue];
                        
                        _forDouble(key, d);
                    } break;
                    case kCFNumberCFIndexType:
                    case kCFNumberNSIntegerType:
                    case kCFNumberCGFloatType: {
                        double d = [value doubleValue];
                        
                        _forDouble(key, d);
                    } break;
                }
            } else {
                _forUnknown(key, value);
            }
        } else if ([value isKindOfClass:[NSString class]] == YES) {
            NSString * s = (NSString *)value;
            
            _forString(key, s);
        } else if ([value isKindOfClass:[NSNull class]]) {
            _forNull(key);
        } else {
            _forUnknown(key, value);
        }
    }
}

+ (void)getParamsFromNSDictionary:(NSDictionary *)_in outParams:(Mengine::Params * const)_out {
    if (_in == nil) {
        return;
    }
    
    [AppleDetail visitParameters:_in forBool:^(NSString * _key, BOOL _value) {
        Mengine::ConstString key_cstr = [AppleString NSStringToConstString:_key];
        Mengine::ParamVariant variant = Mengine::ParamBool(_value);
        
        _out->emplace(key_cstr, variant);
    } forInteger:^(NSString * _key, int64_t _value) {
        Mengine::ConstString key_cstr = [AppleString NSStringToConstString:_key];
        Mengine::ParamVariant variant = Mengine::ParamInteger(_value);
        
        _out->emplace(key_cstr, variant);
    } forDouble:^(NSString * _key, double _value) {
        Mengine::ConstString key_cstr = [AppleString NSStringToConstString:_key];
        Mengine::ParamVariant variant = Mengine::ParamDouble(_value);
        
        _out->emplace(key_cstr, variant);
    } forString:^(NSString * _key, NSString * _value) {
        Mengine::ConstString key_cstr = [AppleString NSStringToConstString:_key];
        Mengine::ConstString s = [AppleString NSStringToConstString:_value];
        Mengine::ParamVariant variant = Mengine::ParamConstString(s);
        
        _out->emplace(key_cstr, variant);
    } forNull:^(NSString * _key) {
        Mengine::ConstString key_cstr = [AppleString NSStringToConstString:_key];
        Mengine::ParamVariant variant = Mengine::ParamNull();
        
        _out->emplace(key_cstr, variant);
    } forUnknown:^(NSString * _key, id _value) {
        Mengine::ConstString key_cstr = [AppleString NSStringToConstString:_key];
        const Mengine::Char * value_str = [[NSString stringWithFormat:@"%@", _value] UTF8String];
        Mengine::ParamVariant variant = Mengine::ParamString(value_str);
        
        _out->emplace(key_cstr, variant);
    }];
}

+ (id)getNSObjectFromParamVariant:(const Mengine::ParamVariant &)_variant {
    id value = nil;

    Mengine::Helper::visit( _variant
        , [&value]( const Mengine::ParamNull & _element ) {
            MENGINE_UNUSED( _element );

            value = NSNull.null;
        }, [&value]( const Mengine::ParamBool & _element ) {
            value = [NSNumber numberWithBool:_element];
        }, [&value]( const Mengine::ParamInteger & _element ) {
            value = [NSNumber numberWithLongLong:_element];
        }, [&value]( const Mengine::ParamDouble & _element ) {
            value = [NSNumber numberWithDouble:_element];
        }, [&value]( const Mengine::ParamString & _element ) {
            value = [AppleString NSStringFromString:_element];
        }, [&value]( const Mengine::ParamWString & _element ) {
            value = [AppleString NSStringFromUnicode:_element];
        }, [&value]( const Mengine::ParamConstString & _element ) {
            value = [AppleString NSStringFromConstString:_element];
        }, [&value]( const Mengine::ParamFilePath & _element ) {
            value = [AppleString NSStringFromConstString:_element];
        }, [&value]( const Mengine::ParamColor & _element ) {
            int32_t argb = (int32_t)_element.getAsARGB();

            value = [NSNumber numberWithInt:argb];
        }, [&value]( const Mengine::ParamFactorablePtr & _element ) {
            value = [[AppleFactorablePtr alloc] initWithValue:_element];
        } );

    return value;
}

+ (NSDictionary *)getNSDictionaryFromParams:(const Mengine::Params &)_params {
    NSMutableDictionary * dictionary = [NSMutableDictionary dictionary];

    for (const Mengine::Params::value_type & entry : _params) {
        NSString * key = [AppleString NSStringFromConstString:entry.first];
        id value = [AppleDetail getNSObjectFromParamVariant:entry.second];

        [dictionary setObject:value
                       forKey:key];
    }

    return dictionary;
}

+ (void)getVectorStringFromNSArray:(NSArray<NSString *> *) _in outVectorString:(Mengine::VectorString *const) _out {
    for (NSString * string in _in) {
        Mengine::String cstr = [AppleString NSStringToString:string];
        
        _out->emplace_back( cstr );
    }
}

+ (NSArray<NSString *> *)getNSArrayFromVectorString:(const Mengine::VectorString &) _strings {
    NSMutableArray<NSString *> * array = [NSMutableArray array];
    
    for (const Mengine::String & str : _strings) {
        NSString * string = [AppleString NSStringFromString:str];
        
        [array addObject:string];
    }
    
    return array;
}

+ (void)getVectorConstStringFromNSArray:(NSArray<NSString *> *) _in outVectorConstString:(Mengine::VectorConstString *const) _out {
    for (NSString * string in _in) {
        Mengine::ConstString cstr = [AppleString NSStringToConstString:string];
        
        _out->emplace_back( cstr );
    }
}

+ (NSArray<NSString *> *)getNSArrayFromVectorConstString:(const Mengine::VectorConstString &) _strings {
    NSMutableArray<NSString *> * array = [NSMutableArray array];
    
    for (const Mengine::ConstString & cstr : _strings) {
        NSString * string = [AppleString NSStringFromConstString:cstr];
        
        [array addObject:string];
    }
    
    return array;
}

+ (void)getDataFromNSData:(NSData *) _in outData:(Mengine::Data *const) _out {
    const uint8_t * bytes = (const uint8_t *)[_in bytes];
    NSUInteger length = [_in length];
    
    _out->insert( _out->end(), bytes, bytes + length );
}

+ (NSData *)getNSDataFromData:(const Mengine::Data &) _data {
    const Mengine::Data::value_type * bytes = _data.data();
    Mengine::Data::size_type size = _data.size();
    
    NSData * data = [NSData dataWithBytes:bytes length:size];
    
    return data;
}

+ (void)raisePureVirtualMethodException:(Class)_klass selector:(SEL)_selector {
    @throw [NSException exceptionWithName:NSInternalInconsistencyException
                                   reason:[NSString stringWithFormat:@"You must override %@.%@ in a subclass", NSStringFromClass(_klass), NSStringFromSelector(_selector)]
                                 userInfo:nil];
}

@end
