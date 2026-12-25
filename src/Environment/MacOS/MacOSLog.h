#pragma once

#import "Environment/Apple/AppleIncluder.h"

#include "Kernel/LoggerLevel.h"

@interface MacOSLog : NSObject

+ (void)logWithCategory:(NSString * _Nonnull)_category level:(Mengine::ELoggerLevel)_level flag:(uint32_t)_flag filter:(uint32_t)_filter color:(uint32_t)_color file:(NSString * _Nullable)_file line:(int32_t)_line function:(NSString * _Nullable)_function format:(NSString * _Nonnull)_format, ... NS_FORMAT_FUNCTION(9, 10);

@end

//////////////////////////////////////////////////////////////////////////
#if defined(MENGINE_DEBUG)
#   define MACOS_LOGGER_FATAL( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_FATAL flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED) file:@(MENGINE_CODE_FILE) line:(MENGINE_CODE_LINE) function:@(MENGINE_CODE_FUNCTION) format:__VA_ARGS__]
#   define MACOS_LOGGER_ERROR( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_ERROR flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED) file:@(MENGINE_CODE_FILE) line:(MENGINE_CODE_LINE) function:@(MENGINE_CODE_FUNCTION) format:__VA_ARGS__]
#   define MACOS_LOGGER_WARNING( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_WARNING flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED | Mengine::LCOLOR_GREEN) file:@(MENGINE_CODE_FILE) line:(MENGINE_CODE_LINE) function:@(MENGINE_CODE_FUNCTION) format:__VA_ARGS__]
#   define MACOS_LOGGER_MESSAGE( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_MESSAGE flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED | Mengine::LCOLOR_BLUE) file:@(MENGINE_CODE_FILE) line:(MENGINE_CODE_LINE) function:@(MENGINE_CODE_FUNCTION) format:__VA_ARGS__]
#   define MACOS_LOGGER_INFO( Category, ... ) [MacOSLog logWithCategory:Category level:Mengine::LM_INFO flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_BLUE) file:@(MENGINE_CODE_FILE) line:(MENGINE_CODE_LINE) function:@(MENGINE_CODE_FUNCTION) format:__VA_ARGS__]
#else
#   define MACOS_LOGGER_FATAL( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_FATAL flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED) file:nil line:0 function:nil format:__VA_ARGS__]
#   define MACOS_LOGGER_ERROR( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_ERROR flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED) file:nil line:0 function:nil format:__VA_ARGS__]
#   define MACOS_LOGGER_WARNING( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_WARNING flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED | Mengine::LCOLOR_GREEN) file:nil line:0 function:nil format:__VA_ARGS__]
#   define MACOS_LOGGER_MESSAGE( ... ) [MacOSLog logWithCategory:@(MENGINE_CODE_LIBRARY) level:Mengine::LM_MESSAGE flag:Mengine::LFLAG_SHORT filter:Mengine::LFILTER_NONE color:(Mengine::LCOLOR_RED | Mengine::LCOLOR_BLUE) file:nil line:0 function:nil format:__VA_ARGS__]
#   define MACOS_LOGGER_INFO( Category, ... )
#endif
//////////////////////////////////////////////////////////////////////////
