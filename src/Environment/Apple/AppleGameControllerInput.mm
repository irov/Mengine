#import "AppleGameControllerInput.h"

#include "Interface/InputServiceInterface.h"

#include "Kernel/InputServiceHelper.h"
#include "Kernel/TimestampHelper.h"

#import <GameController/GameController.h>

//////////////////////////////////////////////////////////////////////////

@interface AppleGameControllerInput ()

@property (nonatomic, strong) NSMapTable<GCController *, NSNumber *> * m_controllerIds;
@property (nonatomic, strong) id m_connectObserver;
@property (nonatomic, strong) id m_disconnectObserver;
@property (nonatomic, assign) Mengine::ControllerId m_nextControllerId;
@property (nonatomic, assign) BOOL m_started;

- (void)connectController:(GCController *)_controller;
- (void)disconnectController:(GCController *)_controller;
- (void)configureController:(GCController *)_controller controllerId:(Mengine::ControllerId)_controllerId;

@end

@implementation AppleGameControllerInput

- (instancetype)init {
    self = [super init];

    if (self == nil) {
        return nil;
    }

    self.m_controllerIds = [NSMapTable strongToStrongObjectsMapTable];
    self.m_nextControllerId = 1;
    self.m_started = NO;

    return self;
}

- (void)dealloc {
    [self stop];
}

- (void)start {
    if (self.m_started == YES) {
        return;
    }

    self.m_started = YES;

    NSNotificationCenter * notificationCenter = [NSNotificationCenter defaultCenter];
    __weak AppleGameControllerInput * weakSelf = self;

    self.m_connectObserver = [notificationCenter addObserverForName:GCControllerDidConnectNotification
                                                             object:nil
                                                              queue:[NSOperationQueue mainQueue]
                                                         usingBlock:^(NSNotification * _notification) {
        [weakSelf connectController:(GCController *)_notification.object];
    }];

    self.m_disconnectObserver = [notificationCenter addObserverForName:GCControllerDidDisconnectNotification
                                                                object:nil
                                                                 queue:[NSOperationQueue mainQueue]
                                                            usingBlock:^(NSNotification * _notification) {
        [weakSelf disconnectController:(GCController *)_notification.object];
    }];

    for (GCController * controller in [GCController controllers]) {
        [self connectController:controller];
    }
}

- (void)stop {
    if (self.m_started == NO) {
        return;
    }

    self.m_started = NO;

    NSNotificationCenter * notificationCenter = [NSNotificationCenter defaultCenter];

    if (self.m_connectObserver != nil) {
        [notificationCenter removeObserver:self.m_connectObserver];
        self.m_connectObserver = nil;
    }

    if (self.m_disconnectObserver != nil) {
        [notificationCenter removeObserver:self.m_disconnectObserver];
        self.m_disconnectObserver = nil;
    }

    for (GCController * controller in self.m_controllerIds) {
        NSNumber * number = [self.m_controllerIds objectForKey:controller];
        Mengine::ControllerId controllerId = (Mengine::ControllerId)number.unsignedIntValue;

        controller.extendedGamepad.valueChangedHandler = nil;

        if (SERVICE_IS_INITIALIZE( Mengine::InputServiceInterface ) == true) {
            Mengine::Helper::pushControllerConnectEvent( Mengine::Helper::getSystemTimestamp(), controllerId, false );
        }
    }

    [self.m_controllerIds removeAllObjects];
}

- (void)connectController:(GCController *)_controller {
    if (_controller == nil || [self.m_controllerIds objectForKey:_controller] != nil) {
        return;
    }

    Mengine::ControllerId controllerId = self.m_nextControllerId++;
    [self.m_controllerIds setObject:@(controllerId) forKey:_controller];

    [self configureController:_controller controllerId:controllerId];

    if (SERVICE_IS_INITIALIZE( Mengine::InputServiceInterface ) == true) {
        Mengine::Helper::pushControllerConnectEvent( Mengine::Helper::getSystemTimestamp(), controllerId, true );
    }
}

- (void)disconnectController:(GCController *)_controller {
    NSNumber * number = [self.m_controllerIds objectForKey:_controller];

    if (number == nil) {
        return;
    }

    Mengine::ControllerId controllerId = (Mengine::ControllerId)number.unsignedIntValue;

    _controller.extendedGamepad.valueChangedHandler = nil;
    [self.m_controllerIds removeObjectForKey:_controller];

    if (SERVICE_IS_INITIALIZE( Mengine::InputServiceInterface ) == true) {
        Mengine::Helper::pushControllerConnectEvent( Mengine::Helper::getSystemTimestamp(), controllerId, false );
    }
}

- (void)configureController:(GCController *)_controller controllerId:(Mengine::ControllerId)_controllerId {
    _controller.handlerQueue = dispatch_get_main_queue();

    GCExtendedGamepad * gamepad = _controller.extendedGamepad;

    if (gamepad == nil) {
        return;
    }

    gamepad.valueChangedHandler = ^(GCExtendedGamepad * _changedGamepad, GCControllerElement * _element) {
        if (SERVICE_IS_INITIALIZE( Mengine::InputServiceInterface ) == false) {
            return;
        }

        const Mengine::Timestamp timestamp = Mengine::Helper::getSystemTimestamp();

        if (_element == _changedGamepad.buttonA) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_A, _changedGamepad.buttonA.value, _changedGamepad.buttonA.isPressed == YES );
        } else if (_element == _changedGamepad.buttonB) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_B, _changedGamepad.buttonB.value, _changedGamepad.buttonB.isPressed == YES );
        } else if (_element == _changedGamepad.buttonX) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_X, _changedGamepad.buttonX.value, _changedGamepad.buttonX.isPressed == YES );
        } else if (_element == _changedGamepad.buttonY) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_Y, _changedGamepad.buttonY.value, _changedGamepad.buttonY.isPressed == YES );
        } else if (_element == _changedGamepad.leftShoulder) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_LEFT_SHOULDER, _changedGamepad.leftShoulder.value, _changedGamepad.leftShoulder.isPressed == YES );
        } else if (_element == _changedGamepad.rightShoulder) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_RIGHT_SHOULDER, _changedGamepad.rightShoulder.value, _changedGamepad.rightShoulder.isPressed == YES );
        } else if (_element == _changedGamepad.leftTrigger) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_LEFT_TRIGGER, _changedGamepad.leftTrigger.value, _changedGamepad.leftTrigger.isPressed == YES );
            Mengine::Helper::pushControllerAxisEvent( timestamp, _controllerId, Mengine::CA_LEFT_TRIGGER, _changedGamepad.leftTrigger.value );
        } else if (_element == _changedGamepad.rightTrigger) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_RIGHT_TRIGGER, _changedGamepad.rightTrigger.value, _changedGamepad.rightTrigger.isPressed == YES );
            Mengine::Helper::pushControllerAxisEvent( timestamp, _controllerId, Mengine::CA_RIGHT_TRIGGER, _changedGamepad.rightTrigger.value );
        } else if (_element == _changedGamepad.buttonMenu) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_MENU, _changedGamepad.buttonMenu.value, _changedGamepad.buttonMenu.isPressed == YES );
        } else if (_element == _changedGamepad.buttonOptions) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_OPTIONS, _changedGamepad.buttonOptions.value, _changedGamepad.buttonOptions.isPressed == YES );
        } else if (_element == _changedGamepad.dpad) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_DPAD_UP, _changedGamepad.dpad.up.value, _changedGamepad.dpad.up.isPressed == YES );
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_DPAD_DOWN, _changedGamepad.dpad.down.value, _changedGamepad.dpad.down.isPressed == YES );
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_DPAD_LEFT, _changedGamepad.dpad.left.value, _changedGamepad.dpad.left.isPressed == YES );
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_DPAD_RIGHT, _changedGamepad.dpad.right.value, _changedGamepad.dpad.right.isPressed == YES );
        } else if (_element == _changedGamepad.leftThumbstick) {
            Mengine::Helper::pushControllerAxisEvent( timestamp, _controllerId, Mengine::CA_LEFT_X, _changedGamepad.leftThumbstick.xAxis.value );
            Mengine::Helper::pushControllerAxisEvent( timestamp, _controllerId, Mengine::CA_LEFT_Y, _changedGamepad.leftThumbstick.yAxis.value );
        } else if (_element == _changedGamepad.rightThumbstick) {
            Mengine::Helper::pushControllerAxisEvent( timestamp, _controllerId, Mengine::CA_RIGHT_X, _changedGamepad.rightThumbstick.xAxis.value );
            Mengine::Helper::pushControllerAxisEvent( timestamp, _controllerId, Mengine::CA_RIGHT_Y, _changedGamepad.rightThumbstick.yAxis.value );
        } else if (_element == _changedGamepad.leftThumbstickButton) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_LEFT_THUMB, _changedGamepad.leftThumbstickButton.value, _changedGamepad.leftThumbstickButton.isPressed == YES );
        } else if (_element == _changedGamepad.rightThumbstickButton) {
            Mengine::Helper::pushControllerButtonEvent( timestamp, _controllerId, Mengine::CB_RIGHT_THUMB, _changedGamepad.rightThumbstickButton.value, _changedGamepad.rightThumbstickButton.isPressed == YES );
        }
    };
}

@end
