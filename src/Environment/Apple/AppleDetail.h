#pragma once

#import "Environment/Apple/AppleIncluder.h"

#import <CoreGraphics/CGGeometry.h>

#include "Kernel/Params.h"
#include "Kernel/Data.h"
#include "Kernel/Resolution.h"
#include "Kernel/VectorString.h"
#include "Kernel/VectorConstString.h"

#ifndef MENGINE_APPLE_MESSAGE_NSID
#define MENGINE_APPLE_MESSAGE_NSID 1024
#endif

#ifndef MENGINE_APPLE_MESSAGE_NSERROR
#define MENGINE_APPLE_MESSAGE_NSERROR 4096
#endif

@interface AppleDetail : NSObject

+ (NSString * _Nonnull)NSIdToString:(id _Nonnull)_value;
+ (NSString * _Nonnull)getMessageFromNSError:(NSError * _Nonnull)_error;

+ (NSInteger)getTimestamp;
+ (NSTimeInterval)getSystemUptime;
+ (NSInteger)getUptimeTimestamp;
+ (NSInteger)getTimestampOffsetSeconds:(NSInteger)_timestamp baseTimestamp:(NSInteger)_baseTimestamp;
+ (NSInteger)getSecureRandomInteger;
+ (NSString * _Nonnull)getRandomHexString:(NSUInteger)_length;

+ (CGSize)CGSizeFromResolution:(const Mengine::Resolution &)_resolution;

+ (size_t)getTemporaryDirectoryPath:(Mengine::Char * const _Nonnull)_temporaryPath;

+ (void)addMainQueueOperation:(dispatch_block_t _Nonnull)_block;
+ (void)addMainQueueOperation:(dispatch_block_t _Nonnull)_block afterSeconds:(NSTimeInterval)_seconds;

+ (void)addDefaultQueueOperation:(dispatch_block_t _Nonnull)_block;
+ (void)addBackgroundQueueOperation:(dispatch_block_t _Nonnull)_block;
+ (void)addUtilityQueueOperation:(dispatch_block_t _Nonnull)_block;
+ (void)addUserInitiatedQueueOperation:(dispatch_block_t _Nonnull)_block;
+ (void)addUserInteractiveQueueOperation:(dispatch_block_t _Nonnull)_block;

+ (void)cancelAllQueueOperations;

+ (BOOL)hasOption:(NSString * _Nonnull)_value;

+ (BOOL)isValidJSONString:(NSString * _Nonnull)_value;

+ (void)getParamsFromNSDictionary:(NSDictionary * _Nonnull)_in outParams:(Mengine::Params * const _Nonnull)_out;
+ (BOOL)getParamsFromJSON:(NSString * _Nonnull)_in outParams:(Mengine::Params * const _Nonnull)_out;
+ (id _Nonnull)getNSObjectFromParamVariant:(const Mengine::ParamVariant &)_variant;
+ (NSDictionary * _Nonnull)getNSDictionaryFromParams:(const Mengine::Params &)_params;
+ (void)getVectorStringFromNSArray:(NSArray<NSString *> * _Nonnull)_in outVectorString:(Mengine::VectorString * const _Nonnull)_out;
+ (NSArray<NSString *> * _Nonnull)getNSArrayFromVectorString:(const Mengine::VectorString &)_strings;
+ (void)getVectorConstStringFromNSArray:(NSArray<NSString *> * _Nonnull)_in outVectorConstString:(Mengine::VectorConstString * const _Nonnull)_out;
+ (NSArray<NSString *> * _Nonnull)getNSArrayFromVectorConstString:(const Mengine::VectorConstString &)_strings;
+ (void)getDataFromNSData:(NSData * _Nonnull)_in outData:(Mengine::Data * const _Nonnull)_out;
+ (NSData * _Nonnull)getNSDataFromData:(const Mengine::Data &)_data;

+ (void)raisePureVirtualMethodException:(Class _Nonnull)_klass selector:(SEL _Nonnull)_selector;

+ (void)visitParameters:(NSDictionary<NSString *, id> * _Nonnull)_parameters
                forBool:(void (^ _Nonnull)(NSString * _Nonnull _key, BOOL _value))_forBool
             forInteger:(void (^ _Nonnull)(NSString * _Nonnull _key, int64_t _value))_forInteger
              forDouble:(void (^ _Nonnull)(NSString * _Nonnull _key, double _value))_forDouble
              forString:(void (^ _Nonnull)(NSString * _Nonnull _key, NSString * _Nonnull _value))_forString
                forNull:(void (^ _Nonnull)(NSString * _Nonnull _key))_forNull
             forUnknown:(void (^ _Nonnull)(NSString * _Nonnull _key, id _Nonnull _value))_forUnknown;

@end
