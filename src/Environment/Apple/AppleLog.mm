#import "AppleLog.h"

#import "Environment/Apple/AppleString.h"

#include "Kernel/LoggerHelper.h"

#include "Config/StdArg.h"

#define MENGINE_APPLE_LOG_MAX_MESSAGE 1024

@implementation AppleLog

+ (void)withFormat:(NSString *)_format, ... {
    MENGINE_VA_LIST_TYPE args;
    MENGINE_VA_LIST_START( args, _format );
            
    [AppleLog withFormatV:_format arguments:args];
    
    MENGINE_VA_LIST_END( args );
}

+ (void)withFormatV:(NSString *)_format arguments:(va_list)_args {
    NSLogv(_format, _args);
}

+ (void) withRecord:(AppleLogRecordParam * _Nonnull)_record {
    NSMutableString * buffer = [[NSMutableString alloc] initWithCapacity:512];

#if defined(MENGINE_DEBUG)
    if (_record.LOG_LEVEL == Mengine::LM_ERROR) {
        [buffer appendString:@"🔴 "];
    } else if (_record.LOG_LEVEL == Mengine::LM_WARNING) {
        [buffer appendString:@"🟡 "];
    }
#endif
    
    if (_record.LOG_FLAG & Mengine::LFLAG_TIMESTAMP) {
        NSDate * date = [NSDate dateWithTimeIntervalSince1970:_record.LOG_TIMESTAMP / 1000];
        NSDateFormatter * formatter = [[NSDateFormatter alloc] init];
        [formatter setDateFormat:[NSString stringWithFormat:@"[HH:mm:ss:%04lld] ", _record.LOG_TIMESTAMP % 1000]];
        NSString * datestamp = [formatter stringFromDate:date];
        
        [buffer appendString:datestamp];
    }

    if (_record.LOG_FLAG & Mengine::LFLAG_SYMBOLSTAMP) {
        Mengine::ELoggerLevel level = _record.LOG_LEVEL;

        Mengine::Char symbol = Mengine::Helper::getLoggerLevelSymbol( level );

        [buffer appendFormat:@"%c ", symbol];
    }

    if (_record.LOG_FLAG & Mengine::LFLAG_CATEGORYSTAMP) {
        NSString * category = _record.LOG_CATEGORY;
        
        [buffer appendFormat:@"[%@] ", category];
    }
    
    if (_record.LOG_FLAG & Mengine::LFLAG_THREADSTAMP) {
        NSString * threadName = _record.LOG_THREAD;
        
        [buffer appendFormat:@"|%@| ", threadName];
    }
    
    if (_record.LOG_FLAG & Mengine::LFLAG_FILESTAMP) {
        NSString * file = _record.LOG_FILE;
        int32_t line = _record.LOG_LINE;
        
        if (file != nil) {
            [buffer appendFormat:@"%@[%d] ", file, line];
        }
    }

    if (_record.LOG_FLAG & Mengine::LFLAG_FUNCTIONSTAMP) {
        NSString * function = _record.LOG_FUNCTION;
        
        if (function != nil) {
            [buffer appendFormat:@"%@ ", function];
        }
    }

    NSString * data = _record.LOG_DATA;
    
    [buffer appendString:data];
    
    size_t buffer_len = [buffer length];

    size_t buffer_packages = buffer_len / MENGINE_APPLE_LOG_MAX_MESSAGE;
    size_t buffer_tail = buffer_len % MENGINE_APPLE_LOG_MAX_MESSAGE;

    if (buffer_packages != 0) {
        NSLog(@"%@ <<<", [buffer substringWithRange:NSMakeRange(0, MENGINE_APPLE_LOG_MAX_MESSAGE)]);

        for (size_t package = 1; package != buffer_packages; ++package) {
            NSLog(@">>>  %@", [buffer substringWithRange:NSMakeRange(package * MENGINE_APPLE_LOG_MAX_MESSAGE, MENGINE_APPLE_LOG_MAX_MESSAGE)]);
        }

        if (buffer_tail != 0) {
            NSLog(@">>>  %@", [buffer substringFromIndex:buffer_packages * MENGINE_APPLE_LOG_MAX_MESSAGE]);
        }
    } else {
        NSLog(@"%@", [buffer substringFromIndex:buffer_packages * MENGINE_APPLE_LOG_MAX_MESSAGE]);
    }
}

+ (AppleLogRecordParam *)getRecordFromMessage:(const Mengine::LoggerMessage &)_message {
    AppleLogRecordParam * record = [[AppleLogRecordParam alloc] init];

    record.LOG_TIMESTAMP = _message.timestamp;
    record.LOG_CATEGORY = [NSString stringWithUTF8String:_message.category];
    record.LOG_THREAD = [AppleString NSStringFromConstString:_message.thread];
    record.LOG_LEVEL = _message.level;
    record.LOG_FLAG = _message.flag;
    record.LOG_FILTER = _message.filter;
    record.LOG_COLOR = _message.color;
    record.LOG_FILE = (_message.file != nullptr) ? [NSString stringWithUTF8String:_message.file] : nil;
    record.LOG_LINE = _message.line;
    record.LOG_FUNCTION = (_message.function != nullptr) ? [NSString stringWithUTF8String:_message.function] : nil;
    // The logger can cut a long message in the middle of a UTF-8 character.
    record.LOG_DATA = [AppleString NSStringFromString:_message.data withSize:_message.size] ?: @"[invalid UTF-8 message]";

    return record;
}

@end
