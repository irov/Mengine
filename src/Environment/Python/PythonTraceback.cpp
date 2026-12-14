#include "PythonTraceback.h"

#include "Interface/ScriptProviderServiceInterface.h"
#include "Interface/ThreadSystemInterface.h"

#include "Kernel/Stringalized.h"

#include "Config/StdString.h"

namespace Mengine
{
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        const Char * getPythonTraceback()
        {
            ThreadId scriptThreadId = SCRIPTPROVIDER_SERVICE()
                ->getScriptThreadId();

            ThreadId currentThreadId = THREAD_SYSTEM()
                ->getCurrentThreadId();

            if( scriptThreadId != currentThreadId )
            {
                return "";
            }

            pybind::kernel_interface * kernel = SCRIPTPROVIDER_SERVICE()
                ->getKernel();

            static MENGINE_THREAD_LOCAL Char traceback[MENGINE_LOGGER_MAX_MESSAGE + 1] = {'\0'};
            if( kernel->get_traceback( traceback, MENGINE_LOGGER_MAX_MESSAGE, false ) == false )
            {
                return "";
            }

            return traceback;
        }
        //////////////////////////////////////////////////////////////////////////
        void getPythonTracebackMessage( Char * const _message, size_t _capacity, pybind::kernel_interface * _kernel, PyObject * _traceback )
        {
            StdString::strcpy_safe( _message, "Traceback:", _capacity );

            if( _traceback == nullptr || _kernel->traceback_check( _traceback ) == false )
            {
                StdString::strcpy_safe( _message, "No traceback available.", _capacity );

                return;
            }

            PyObject * tb = _traceback;

            while( tb != nullptr )
            {
                StdString::strcat_safe( _message, "\n", _capacity );
                StdString::strcat_safe( _message, "File: ", _capacity );
                StdString::strcat_safe( _message, _kernel->traceback_filename( tb ).c_str(), _capacity );
                StdString::strcat_safe( _message, ", line ", _capacity );

                uint32_t lineNumber = _kernel->traceback_lineno( tb );
                Char lineNumberBuffer[MENGINE_STRINGALIZED_UINT32_MAX_LENGTH + 1] = {'\0'};
                Helper::stringalized( lineNumber, lineNumberBuffer );

                StdString::strcat_safe( _message, lineNumberBuffer, _capacity );
                StdString::strcat_safe( _message, ", in ", _capacity );
                StdString::strcat_safe( _message, _kernel->traceback_function( tb ).c_str(), _capacity );

                tb = _kernel->traceback_next( tb );
            }
        }
        //////////////////////////////////////////////////////////////////////////
    }
}