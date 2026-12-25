#import "iOSLog.h"

#import "Environment/Apple/AppleDetail.h"
#import "Environment/Apple/AppleLog.h"

#include "Kernel/ThreadHelper.h"

#include "Config/StdArg.h"

#import "iOSDetail.h"

@implementation iOSLog

+ (void)logWithCategory:(NSString * _Nonnull)_category
                  level:(Mengine::ELoggerLevel)_level
                   flag:(uint32_t)_flag
                 filter:(uint32_t)_filter
                  color:(uint32_t)_color
                   file:(NSString * _Nullable)_file
                   line:(int32_t)_line
               function:(NSString * _Nullable)_function
                 format:(NSString * _Nonnull)_format, ... NS_FORMAT_FUNCTION(9, 10) {
    MENGINE_VA_LIST_TYPE args;
    MENGINE_VA_LIST_START( args, _format );
    NSString * message = [[NSString alloc] initWithFormat:_format arguments:args];
    MENGINE_VA_LIST_END( args );
        
    AppleLogRecordParam * record = [[AppleLogRecordParam alloc] init];
    
    record.LOG_TIMESTAMP = [AppleDetail getTimestamp];
    record.LOG_CATEGORY = _category;
    record.LOG_THREAD = [NSThread isMainThread] ? @"Main" : [[NSThread currentThread] name];
    record.LOG_LEVEL = _level;
    record.LOG_FLAG = _flag;
    record.LOG_FILTER = _filter;
    record.LOG_COLOR = _color;
    record.LOG_FILE = _file;
    record.LOG_LINE = _line;
    record.LOG_FUNCTION = _function;
    record.LOG_DATA = message;
    
    [iOSDetail log:record];
}

@end
