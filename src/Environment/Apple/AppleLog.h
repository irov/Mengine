#pragma once

#import "Environment/Apple/AppleLogRecordParam.h"

#include "Kernel/LoggerMessage.h"

@interface AppleLog : NSObject

+ (void) withFormat:(NSString * _Nonnull)_format, ... NS_FORMAT_FUNCTION(1, 2);
+ (void) withFormatV:(NSString * _Nonnull)_format arguments:(va_list)_args;

+ (void) withRecord:(AppleLogRecordParam * _Nonnull)_record;

+ (AppleLogRecordParam * _Nonnull)getRecordFromMessage:(const Mengine::LoggerMessage &)_message;

@end
