#pragma once

#include "Kernel/InputEvent.h"
#include "Kernel/Resolution.h"
#include "Kernel/Array.h"

namespace Mengine
{
    class TouchGestureRecognizer
    {
    public:
        TouchGestureRecognizer();
        ~TouchGestureRecognizer();

    public:
        typedef Array<InputGestureEvent, 3> Gestures;

        uint32_t handleButton( const InputMouseButtonEvent & _event, const Resolution & _resolution, Gestures * const _gestures );
        void handleMove( const InputMouseMoveEvent & _event, const Resolution & _resolution );
        uint32_t finishMove( const InputTouchMoveEndEvent & _event, const Resolution & _resolution, Gestures * const _gestures );
        void resetTap();
        const mt::vec2f & getTouchPosition( ETouchCode _touchId ) const;

    protected:
        bool updatePinchOrTap_( const InputMouseButtonEvent & _event, const Resolution & _resolution, InputGestureEvent * const _gesture );
        bool updatePinch_( const InputTouchMoveEndEvent & _event, const Resolution & _resolution, InputGestureEvent * const _gesture );
        bool finishTap_( const InputMouseButtonEvent & _event, const Resolution & _resolution, InputGestureEvent * const _gesture );
        bool beginPinch_( const InputBaseData & _base, const InputSpecialData & _special, const Resolution & _resolution, InputGestureEvent * const _gesture );
        bool endPinch_( const InputBaseData & _base, const InputSpecialData & _special, EInputGesturePhase _phase, InputGestureEvent * const _gesture );
        void makePinchEvent_( const InputBaseData & _base, const InputSpecialData & _special, float _scale, EInputGesturePhase _phase, InputGestureEvent * const _gesture ) const;

        bool updateRotation_( const InputBaseData & _base, const InputSpecialData & _special, const Resolution & _resolution, InputGestureEvent * const _gesture );
        void makeRotationEvent_( const InputBaseData & _base, const InputSpecialData & _special, float _degrees, EInputGesturePhase _phase, InputGestureEvent * const _gesture ) const;

    protected:
        struct TouchDesc
        {
            mt::vec2f screen;
            mt::vec2f rotationScreen;
            bool active;
        };

        TouchDesc m_touches[MENGINE_INPUT_MAX_TOUCH];
        uint32_t m_touchCount;

        mt::vec2f m_startScreen;
        Timestamp m_startTimestamp;
        bool m_tapCandidate;

        mt::vec2f m_lastTapScreen;
        Timestamp m_lastTapTimestamp;
        bool m_hasLastTap;

        ETouchCode m_pinchTouch0;
        ETouchCode m_pinchTouch1;
        float m_pinchDistance;

        bool m_rotating;
    };
}
