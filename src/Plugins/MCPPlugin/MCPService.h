#pragma once

#include "Interface/LoggerInterface.h"
#include "Interface/RenderPipelineInterface.h"
#include "Interface/SocketInterface.h"
#include "Interface/ThreadIdentityInterface.h"
#include "Interface/ThreadMutexInterface.h"

#include "Commands/Input/Steps/MCPInputSequenceStepInterface.h"
#include "Commands/MCPCommandInterface.h"
#include "Commands/MCPCommandRegistry.h"
#include "Commands/Wait/MCPWaitConditionInterface.h"
#include "Contexts/MCPDebuggerContext.h"
#include "Contexts/MCPHandlerRegistry.h"
#include "Contexts/MCPInputContext.h"
#include "Contexts/MCPResourceContext.h"
#include "Contexts/MCPRuntimeContext.h"
#include "Contexts/MCPSceneContext.h"
#include "Contexts/MCPScriptContext.h"
#include "MCPInterface.h"
#include "MCPProtocol.h"

#include "Kernel/Deque.h"
#include "Kernel/LoggerMessage.h"
#include "Kernel/Map.h"
#include "Kernel/ServiceBase.h"
#include "Kernel/Set.h"

#include "Config/Atomic.h"
#include "Config/Timestamp.h"

#if defined(MENGINE_PLATFORM_ANDROID)
#   include "Kernel/Params.h"
#endif

namespace Mengine
{
    class MCPLogger;

    //////////////////////////////////////////////////////////////////////////
    class MCPService
        : public ServiceBase<MCPServiceInterface>
        , public MCPCommandHostInterface
    {
        DECLARE_FACTORABLE( MCPService );
        DECLARE_LIFECYCLEABLE();

    public:
        MCPService();
        ~MCPService() override;

    public:
        bool run( const String & _host, const String & _port, const String & _token, const String & _mode, bool _listen ) override;
        void stop() override;

    public:
        const ServiceRequiredList & requiredServices() const override;
        void _dependencyService() override;
        bool _initializeService() override;
        void _finalizeService() override;
        bool _activateService() override;
        void _deactivateService() override;

    protected:
        bool addHandler( const ConstString & _name, const MCPHandlerInterfacePtr & _handler ) override;
        void removeHandler( const MCPHandlerInterfacePtr & _handler ) override;

    public:
        bool isConnected() const override;
        bool isDebuggerPaused() const override;
        void captureRuntimeLog( const LoggerMessage & _message );

    public:
        const String & getMCPMode() const override;
        uint64_t getMCPUpdateFrame() const override;
        uint64_t getMCPRenderFrame() const override;
        bool isMCPConnected() const override;
        bool isMCPDebuggerPaused() const override;
        void setMCPDebuggerPaused( bool _paused ) override;
        void processMCPDebuggerRequests() override;

    protected:
        void _preUpdate() override;

#if defined(MENGINE_BUILD_MENGINE_SCRIPT_EMBEDDED)
    protected:
        bool initializeDebuggerCommands_();
#endif

    protected:
        void processConnection_();
        void processRequests_();
        void dispatchRequests_();
        void cancelOperations_();
        void updateOperations_();
        void releaseOperations_();
        void releaseSession_();

        void notifyApplicationBeginUpdate_();
        void notifyRenderSceneEnd_( const RenderPipelineInterfacePtr & _pipeline );
        void notifyBootstrapperFinalizeGame_();

#if defined(MENGINE_PLATFORM_ANDROID)
        void notifyApplicationIntent_( const String & _action, const String & _data, const String & _type, uint32_t _flags, const Params & _extras );
#endif

    protected:
        struct IncomingRequest
        {
            uint32_t requestId;
            Data payload;
            Data attachment;
        };

        struct IncomingAssembly
        {
            Data payload;
            Data attachment;
            Set<uint32_t> chunks;
            uint32_t chunkCount;
            size_t expectedSize;
        };

        typedef Deque<IncomingRequest> DequeIncomingRequests;
        typedef Deque<Data> DequeOutgoingFrames;
        typedef Map<uint32_t, IncomingAssembly> MapIncomingAssemblies;
        typedef Map<uint32_t, MCPOperationInterfacePtr> MapOperations;

    protected:
        bool processSocket_( const ThreadIdentityRunnerInterfacePtr & _runner );
        bool openSocket_();
        bool connectSocket_();
        bool acceptSocket_();
        bool flushOutgoing_();
        bool receiveIncoming_();
        bool processFrame_( MCPFrame & _frame );
        bool processHandshake_( const MCPFrame & _frame );
        void disconnectSocket_();

        void makeCapabilities_( jpp::array * const _capabilities ) const;
        void queueHandshake_();
        void queueResponse_( uint32_t _requestId, const jpp::object & _response );
        void queueError_( uint32_t _requestId, const Char * _code, const Char * _message );
        void queueFrame_( Data & _frame );
        void queueBinary_( uint32_t _requestId, const Data & _data );

        void processRequest_( IncomingRequest & _request );
        void sendCommandResult_( uint32_t _requestId, EMCPCommandStatus _status, const MCPCommandResponse & _response );

    protected:
        ThreadMutexInterfacePtr m_incomingMutex;
        ThreadMutexInterfacePtr m_outgoingMutex;
        ThreadIdentityInterfacePtr m_thread;
        SocketInterfacePtr m_socket;
        MCPFrameDecoder m_decoder;

        DequeIncomingRequests m_incomingRequests;
        DequeOutgoingFrames m_outgoingFrames;
        Data m_outgoingFrame;
        size_t m_outgoingOffset;
        Set<uint32_t> m_cancelledRequests;
        MapIncomingAssemblies m_incomingAssemblies;
        MapOperations m_operations;

        AtomicBool m_socketConnected;
        AtomicBool m_connected;
        AtomicBool m_debuggerPaused;
        AtomicBool m_sessionEnded;

        bool m_running;
        bool m_listen;
        bool m_operationsUpdating;
        String m_host;
        String m_port;
        String m_token;
        String m_mode;
        Timestamp m_connectDeadline;
        uint64_t m_updateFrame;
        uint64_t m_renderFrame;

        MCPCommandRegistry m_commandRegistry;
        MCPWaitConditionRegistry m_waitConditionRegistry;
        MCPInputSequenceStepRegistry m_inputSequenceStepRegistry;
        MCPRuntimeContext m_runtimeContext;
        MCPSceneContext m_sceneContext;
        MCPInputContext m_inputContext;
        MCPHandlerRegistry m_handlerRegistry;
        MCPResourceContext m_resourceContext;
        MCPScriptContext m_scriptContext;
        MCPDebuggerContext m_debuggerContext;

        LoggerInterfacePtr m_runtimeLogger;
    };
    //////////////////////////////////////////////////////////////////////////
}
