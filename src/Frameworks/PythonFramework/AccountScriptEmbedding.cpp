#include "AccountScriptEmbedding.h"

#include "Interface/AccountServiceInterface.h"
#include "Interface/ArchivatorInterface.h"
#include "Interface/FileServiceInterface.h"

#include "Environment/Python/PythonCallbackProvider.h"
#include "Environment/Python/PythonDocument.h"
#include "Environment/Python/PythonIncluder.h"

#include "Kernel/Assertion.h"
#include "Kernel/AssertionMemoryPanic.h"
#include "Kernel/FactorableUnique.h"
#include "Kernel/FilePathHelper.h"
#include "Kernel/FileStreamHelper.h"
#include "Kernel/Logger.h"
#include "Kernel/MemoryStreamHelper.h"
#include "Kernel/StreamHelper.h"
#include "Kernel/StringHelper.h"
#include "Kernel/Stringalized.h"
#include "Kernel/UnicodeHelper.h"
#include "Kernel/VectorConstString.h"
#include "Kernel/VectorWString.h"
#include "Kernel/VocabularyHelper.h"

#include "Config/StdString.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static ConstString getCurrentAccountIdForSetting( const ConstString & _setting )
        {
            ConstString accountId = ACCOUNT_SERVICE()
                ->getCurrentAccountId();

            if( accountId.empty() == true )
            {
                LOGGER_ERROR( "currentAccount is none [%s]"
                    , _setting.c_str()
                );
            }

            return accountId;
        }
        //////////////////////////////////////////////////////////////////////////
        static ConstString getGlobalAccountIdForSetting()
        {
            ConstString accountId = ACCOUNT_SERVICE()
                ->getGlobalAccountId();

            if( accountId.empty() == true )
            {
                LOGGER_ERROR( "global account is none" );
            }

            return accountId;
        }
        //////////////////////////////////////////////////////////////////////////
        typedef PyObject * (pybind::kernel_interface::*AccountSettingValueConverter)( const Char * );
        //////////////////////////////////////////////////////////////////////////
        class PythonAccountSettingProvider
            : public AccountSettingProviderInterface
            , public PythonCallbackProvider
            , public Factorable
        {
            DECLARE_FACTORABLE( PythonAccountSettingProvider );

        public:
            PythonAccountSettingProvider( pybind::kernel_interface * _kernel, const ConstString & _accountId, const pybind::callable & _cb, const pybind::args & _args, AccountSettingValueConverter _convertValue )
                : PythonCallbackProvider( _cb, _args )
                , m_kernel( _kernel )
                , m_accountId( _accountId )
                , m_convertValue( _convertValue )
            {
            }

            ~PythonAccountSettingProvider() override
            {
            }

        protected:
            void onChangeSetting( const Char * _value ) override
            {
                PyObject * pyValue = (m_kernel->*m_convertValue)( _value );

                if( pyValue == nullptr )
                {
                    return;
                }

                this->call_cb( m_accountId, pyValue );

                m_kernel->decref( pyValue );
            }

        protected:
            pybind::kernel_interface * m_kernel;

            ConstString m_accountId;
            AccountSettingValueConverter m_convertValue;
        };
        //////////////////////////////////////////////////////////////////////////
        static const Char * getAccountSettingStringValue( pybind::kernel_interface * _kernel, PyObject * _value )
        {
            MENGINE_ASSERTION_FATAL( _kernel->string_check( _value ) == true, "account setting expects str" );

            size_t size;
            const Char * value = _kernel->string_to_char_and_size( _value, &size );

            MENGINE_ASSERTION_FATAL( StdString::strlen( value ) == size, "account setting contains a null character" );
            MENGINE_ASSERTION_FATAL( Helper::utf8Validate( value, value + size, nullptr ) == true, "account setting expects UTF-8" );

            return value;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool addAccountSettingText( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, const Char * _defaultValue, const pybind::callable & _cb, const pybind::args & _args, AccountSettingValueConverter _convertValue )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account not found '%s'"
                , _accountId.c_str()
            );

            AccountSettingProviderInterfacePtr provider = Helper::makeFactorableUnique<PythonAccountSettingProvider>( MENGINE_DOCUMENT_PYTHON, _kernel, _accountId, _cb, _args, _convertValue );

            bool successful = account->addSetting( _setting, _defaultValue, provider );

            LOGGER_INFO( "account", "%s add account '%s' setting '%s' default value '%s'"
                , successful == true ? "success" : "failed"
                , _accountId.c_str()
                , _setting.c_str()
                , _defaultValue
            );

            if( successful == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingString( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, PyObject * _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            const Char * defaultValue = Detail::getAccountSettingStringValue( _kernel, _defaultValue );

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::string_from_char ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, PyObject * _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            MENGINE_ASSERTION_FATAL( _kernel->unicode_check( _defaultValue ) == true, "account '%s' setting '%s' default value is not UNICODE '%s'"
                , _accountId.c_str()
                , _setting.c_str()
                , _kernel->object_repr( _defaultValue ).c_str()
            );

            PyObject * pyDefaultValue = _kernel->unicode_encode_utf8( _defaultValue );

            if( pyDefaultValue == nullptr )
            {
                return false;
            }

            const Char * defaultValue = _kernel->string_to_char( pyDefaultValue );

            bool successful = Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 );

            _kernel->decref( pyDefaultValue );

            if( successful == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingBool( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, bool _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            const Char * defaultValue = _defaultValue == true ? "True" : "False";

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingInt( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, int32_t _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            Char defaultValue[MENGINE_STRINGALIZED_INT32_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _defaultValue, defaultValue ) == false )
            {
                return false;
            }

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingUInt( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, uint32_t _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            Char defaultValue[MENGINE_STRINGALIZED_UINT32_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _defaultValue, defaultValue ) == false )
            {
                return false;
            }

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingUInt64( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, uint64_t _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            Char defaultValue[MENGINE_STRINGALIZED_UINT64_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _defaultValue, defaultValue ) == false )
            {
                return false;
            }

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingFloat( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, float _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            Char defaultValue[MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _defaultValue, defaultValue ) == false )
            {
                return false;
            }

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValue, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addAccountSettingStrings( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, const VectorWString & _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            String defaultValue;

            for( const WString & value : _defaultValue )
            {
                if( defaultValue.empty() == false )
                {
                    defaultValue += " ,,, ";
                }

                String utf8Value;
                if( Helper::unicodeToUtf8( value, &utf8Value ) == false )
                {
                    return false;
                }

                defaultValue += utf8Value;
            }

            const Char * defaultValueText = defaultValue.c_str();

            if( Detail::addAccountSettingText( _kernel, _accountId, _setting, defaultValueText, _cb, _args, &pybind::kernel_interface::unicode_from_utf8 ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasAccountSetting( const ConstString & _accountId, const ConstString & _setting )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account not found '%s'"
                , _accountId.c_str()
            );

            if( account->hasSetting( _setting, nullptr ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool changeAccountSettingText( const ConstString & _accountId, const ConstString & _setting, const Char * _value )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account not found '%s'"
                , _accountId.c_str()
            );

            if( account->hasSetting( _setting, nullptr ) == false )
            {
                LOGGER_ERROR( "account '%s' not found setting '%s'"
                    , _accountId.c_str()
                    , _setting.c_str()
                );

                return false;
            }

            if( account->changeSetting( _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingString( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, PyObject * _value )
        {
            const Char * value = Detail::getAccountSettingStringValue( _kernel, _value );

            if( Detail::changeAccountSettingText( _accountId, _setting, value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, PyObject * _value )
        {
            MENGINE_ASSERTION_FATAL( _kernel->unicode_check( _value ) == true, "account '%s' setting '%s' value is not UNICODE '%s'"
                , _accountId.c_str()
                , _setting.c_str()
                , _kernel->object_repr( _value ).c_str()
            );

            PyObject * pyValue = _kernel->unicode_encode_utf8( _value );

            if( pyValue == nullptr )
            {
                return false;
            }

            const Char * value = _kernel->string_to_char( pyValue );

            bool successful = Detail::changeAccountSettingText( _accountId, _setting, value );

            _kernel->decref( pyValue );

            if( successful == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingBool( const ConstString & _accountId, const ConstString & _setting, bool _value )
        {
            const Char * value = _value == true ? "True" : "False";

            if( Detail::changeAccountSettingText( _accountId, _setting, value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingInt( const ConstString & _accountId, const ConstString & _setting, int32_t _value )
        {
            Char value[MENGINE_STRINGALIZED_INT32_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _value, value ) == false )
            {
                return false;
            }

            if( Detail::changeAccountSettingText( _accountId, _setting, value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingUInt( const ConstString & _accountId, const ConstString & _setting, uint32_t _value )
        {
            Char value[MENGINE_STRINGALIZED_UINT32_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _value, value ) == false )
            {
                return false;
            }

            if( Detail::changeAccountSettingText( _accountId, _setting, value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingUInt64( const ConstString & _accountId, const ConstString & _setting, uint64_t _value )
        {
            Char value[MENGINE_STRINGALIZED_UINT64_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _value, value ) == false )
            {
                return false;
            }

            if( Detail::changeAccountSettingText( _accountId, _setting, value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingFloat( const ConstString & _accountId, const ConstString & _setting, float _value )
        {
            Char value[MENGINE_STRINGALIZED_FLOAT_MAX_LENGTH + 1] = {'\0'};
            if( Helper::stringalized( _value, value ) == false )
            {
                return false;
            }

            if( Detail::changeAccountSettingText( _accountId, _setting, value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeAccountSettingStrings( const ConstString & _accountId, const ConstString & _setting, const VectorWString & _values )
        {
            String settingValue;

            for( const WString & value : _values )
            {
                if( settingValue.empty() == false )
                {
                    settingValue += " ,,, ";
                }

                String utf8Value;
                Helper::unicodeToUtf8( value, &utf8Value );

                settingValue += utf8Value;
            }

            const Char * valueText = settingValue.c_str();

            if( Detail::changeAccountSettingText( _accountId, _setting, valueText ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountUID( pybind::kernel_interface * _kernel, const ConstString & _accountId )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account '%s' is none"
                , _accountId.c_str()
            );

            const AccountUID & accountUID = account->getUID();

            return _kernel->string_from_char_size( accountUID.data, AccountUID::size_data );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountPurchaseToken( pybind::kernel_interface * _kernel, const ConstString & _accountId )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account '%s' is none"
                , _accountId.c_str()
            );

            const UUIDv4 & purchaseToken = account->getPurchaseToken();

            return _kernel->string_from_char_size( purchaseToken.data, UUIDv4::size_data );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * getAccountSettingText( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting, AccountSettingValueConverter _convertValue )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account '%s' is none"
                , _accountId.c_str()
            );

            const Char * value = nullptr;
            if( account->getSetting( _setting, &value ) == false )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = (_kernel->*_convertValue)( value );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingString( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            PyObject * pyValue = Detail::getAccountSettingText( _kernel, _accountId, _setting, &pybind::kernel_interface::string_from_char );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            PyObject * pyValue = Detail::getAccountSettingText( _kernel, _accountId, _setting, &pybind::kernel_interface::unicode_from_utf8 );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static const Char * getAccountSettingValue( const ConstString & _accountId, const ConstString & _setting )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account '%s' is none"
                , _accountId.c_str()
            );

            const Char * value;
            if( account->getSetting( _setting, &value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' not found"
                    , _accountId.c_str()
                    , _setting.c_str()
                );

                return nullptr;
            }

            return value;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingBool( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            const Char * settingValue = Detail::getAccountSettingValue( _accountId, _setting );

            if( settingValue == nullptr )
            {
                return _kernel->ret_none();
            }

            if( settingValue[0] == '\0' )
            {
                return _kernel->ret_none();
            }

            if( MENGINE_STRICMP( settingValue, "true" ) == 0 )
            {
                return _kernel->ret_true();
            }

            if( MENGINE_STRICMP( settingValue, "false" ) == 0 )
            {
                return _kernel->ret_false();
            }

            LOGGER_ERROR( "account '%s' setting '%s' value '%s' is not bool [True|False]"
                , _accountId.c_str()
                , _setting.c_str()
                , settingValue
            );

            return _kernel->ret_none();
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingInt( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            const Char * settingValue = Detail::getAccountSettingValue( _accountId, _setting );

            if( settingValue == nullptr )
            {
                return _kernel->ret_none();
            }

            if( settingValue[0] == '\0' )
            {
                return _kernel->ret_none();
            }

            int32_t value;
            if( Helper::stringalized( settingValue, &value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' can't scanf from '%s'"
                    , _accountId.c_str()
                    , _setting.c_str()
                    , settingValue
                );

                return _kernel->ret_none();
            }

            return pybind::ptr( _kernel, value );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingUInt( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            const Char * settingValue = Detail::getAccountSettingValue( _accountId, _setting );

            if( settingValue == nullptr )
            {
                return _kernel->ret_none();
            }

            if( settingValue[0] == '\0' )
            {
                return _kernel->ret_none();
            }

            uint32_t value;
            if( Helper::stringalized( settingValue, &value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' can't scanf from '%s'"
                    , _accountId.c_str()
                    , _setting.c_str()
                    , settingValue
                );

                return _kernel->ret_none();
            }

            return pybind::ptr( _kernel, value );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingUInt64( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            const Char * settingValue = Detail::getAccountSettingValue( _accountId, _setting );

            if( settingValue == nullptr )
            {
                return _kernel->ret_none();
            }

            if( settingValue[0] == '\0' )
            {
                return _kernel->ret_none();
            }

            uint64_t value;
            if( Helper::stringalized( settingValue, &value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' can't scanf from '%s'"
                    , _accountId.c_str()
                    , _setting.c_str()
                    , settingValue
                );

                return _kernel->ret_none();
            }

            return pybind::ptr( _kernel, value );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingStrings( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            const Char * settingValue = Detail::getAccountSettingValue( _accountId, _setting );

            if( settingValue == nullptr )
            {
                return _kernel->ret_none();
            }

            if( settingValue[0] == '\0' )
            {
                pybind::list l( _kernel );

                return l.ret();
            }

            WString unicodeValue;
            Helper::utf8ToUnicode( settingValue, &unicodeValue );

            VectorWString strings;
            Helper::wsplit( &strings, unicodeValue, true, L" ,,, " );

            pybind::list l = pybind::make_list_container_t( _kernel, strings );

            return l.ret();
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getAccountSettingFloat( pybind::kernel_interface * _kernel, const ConstString & _accountId, const ConstString & _setting )
        {
            const Char * settingValue = Detail::getAccountSettingValue( _accountId, _setting );

            if( settingValue == nullptr )
            {
                return _kernel->ret_none();
            }

            if( settingValue[0] == '\0' )
            {
                return _kernel->ret_none();
            }

            float value;
            if( Helper::stringalized( settingValue, &value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' can't scanf from '%s'"
                    , _accountId.c_str()
                    , _setting.c_str()
                    , settingValue
                );

                return _kernel->ret_none();
            }

            return pybind::ptr( _kernel, value );
        }
        //////////////////////////////////////////////////////////////////////////
        static float s_getAccountSettingFloatDefault( const ConstString & _accountId, const ConstString & _setting, float _default )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "account '%s' is none"
                , _accountId.c_str()
            );

            if( account->hasSetting( _setting, nullptr ) == false )
            {
                return _default;
            }

            const Char * setting_value = nullptr;
            if( account->getSetting( _setting, &setting_value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' not found"
                    , _accountId.c_str()
                    , _setting.c_str()
                );

                return _default;
            }

            if( StdString::strlen( setting_value ) == 0 )
            {
                return _default;
            }

            float value;
            if( Helper::stringalized( setting_value, &value ) == false )
            {
                LOGGER_ERROR( "account '%s' setting '%s' can't scanf from '%s'"
                    , _accountId.c_str()
                    , _setting.c_str()
                    , setting_value
                );

                return _default;
            }

            return value;
        }
        //////////////////////////////////////////////////////////////////////////
        static VectorConstString s_getAccounts()
        {
            VectorConstString accounts;

            ACCOUNT_SERVICE()
                ->foreachAccounts( [&accounts]( const AccountInterfacePtr & _account )
            {
                const ConstString & accountId = _account->getAccountId();

                accounts.emplace_back( accountId );
            } );

            return accounts;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingString( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingString( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingUnicode( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingBool( pybind::kernel_interface * _kernel, const ConstString & _setting, bool _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingBool( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingInt( pybind::kernel_interface * _kernel, const ConstString & _setting, int32_t _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingInt( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingUInt( pybind::kernel_interface * _kernel, const ConstString & _setting, uint32_t _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingUInt( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingUInt64( pybind::kernel_interface * _kernel, const ConstString & _setting, uint64_t _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingUInt64( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingFloat( pybind::kernel_interface * _kernel, const ConstString & _setting, float _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingFloat( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addCurrentAccountSettingStrings( pybind::kernel_interface * _kernel, const ConstString & _setting, const VectorWString & _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingStrings( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingString( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingString( _kernel, accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingUnicode( _kernel, accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingBool( const ConstString & _setting, bool _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingBool( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingInt( const ConstString & _setting, int32_t _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingInt( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingUInt( const ConstString & _setting, uint32_t _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingUInt( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingUInt64( const ConstString & _setting, uint64_t _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingUInt64( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingFloat( const ConstString & _setting, float _value )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingFloat( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeCurrentAccountSettingStrings( const ConstString & _setting, const VectorWString & _values )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingStrings( accountId, _setting, _values ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasCurrentAccountSetting( const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_hasAccountSetting( accountId, _setting ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountUID( pybind::kernel_interface * _kernel )
        {
            if( ACCOUNT_SERVICE()
                ->hasCurrentAccount() == false )
            {
                LOGGER_ERROR( "currentAccount is none" );

                return _kernel->ret_none();
            }

            const ConstString & accountId = ACCOUNT_SERVICE()
                ->getCurrentAccountId();

            PyObject * pyValue = s_getAccountUID( _kernel, accountId );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingString( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingString( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingUnicode( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingBool( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingBool( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingInt( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingInt( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingUInt( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingUInt( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingUInt64( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingUInt64( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingFloat( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingFloat( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getCurrentAccountSettingStrings( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingStrings( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static float s_getCurrentAccountSettingFloatDefault( const ConstString & _setting, float _default )
        {
            ConstString accountId = getCurrentAccountIdForSetting( _setting );

            if( accountId.empty() == true )
            {
                return _default;
            }

            float value = s_getAccountSettingFloatDefault( accountId, _setting, _default );

            return value;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addGlobalSettingString( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingString( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addGlobalSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingUnicode( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_addGlobalSettingStrings( pybind::kernel_interface * _kernel, const ConstString & _setting, const VectorWString & _defaultValue, const pybind::callable & _cb, const pybind::args & _args )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_addAccountSettingStrings( _kernel, accountId, _setting, _defaultValue, _cb, _args ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasGlobalSetting( const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_hasAccountSetting( accountId, _setting ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingString( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingString( _kernel, accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _setting, PyObject * _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingUnicode( _kernel, accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingBool( const ConstString & _setting, bool _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingBool( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingInt( const ConstString & _setting, int32_t _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingInt( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingUInt( const ConstString & _setting, uint32_t _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingUInt( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingUInt64( const ConstString & _setting, uint64_t _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingUInt64( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingFloat( const ConstString & _setting, float _value )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingFloat( accountId, _setting, _value ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_changeGlobalSettingStrings( const ConstString & _setting, const VectorWString & _values )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return false;
            }

            if( s_changeAccountSettingStrings( accountId, _setting, _values ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalAccountUID( pybind::kernel_interface * _kernel )
        {
            if( ACCOUNT_SERVICE()
                ->hasGlobalAccount() == false )
            {
                LOGGER_ERROR( "global account is none" );

                return _kernel->ret_none();
            }

            const ConstString & accountId = ACCOUNT_SERVICE()
                ->getGlobalAccountId();

            PyObject * pyValue = s_getAccountUID( _kernel, accountId );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingString( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingString( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingUnicode( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingUnicode( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingBool( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingBool( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingInt( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingInt( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingUInt( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingUInt( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingUInt64( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingUInt64( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingFloat( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingFloat( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_getGlobalSettingStrings( pybind::kernel_interface * _kernel, const ConstString & _setting )
        {
            ConstString accountId = Detail::getGlobalAccountIdForSetting();

            if( accountId.empty() == true )
            {
                return _kernel->ret_none();
            }

            PyObject * pyValue = s_getAccountSettingStrings( _kernel, accountId, _setting );

            return pyValue;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_createAccount( pybind::kernel_interface * _kernel )
        {
            AccountInterfacePtr account = ACCOUNT_SERVICE()
                ->createAccount( false, MENGINE_DOCUMENT_PYTHON );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "invalid create account" );

            const ConstString & accountId = account->getAccountId();

            return pybind::ptr( _kernel, accountId );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_createDefaultAccount( pybind::kernel_interface * _kernel )
        {
            AccountInterfacePtr account = ACCOUNT_SERVICE()
                ->createAccount( true, MENGINE_DOCUMENT_PYTHON );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "invalid create default account" );

            const ConstString & accountId = account->getAccountId();

            return pybind::ptr( _kernel, accountId );
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_createGlobalAccount( pybind::kernel_interface * _kernel )
        {
            AccountInterfacePtr account = ACCOUNT_SERVICE()
                ->createGlobalAccount( MENGINE_DOCUMENT_PYTHON );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "invalid create account" );

            const ConstString & accountId = account->getAccountId();

            return pybind::ptr( _kernel, accountId );
        }
        //////////////////////////////////////////////////////////////////////////
        static void s_selectAccount( const ConstString & _accountId )
        {
            ACCOUNT_SERVICE()
                ->selectAccount( _accountId );
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasCurrentAccount()
        {
            if( ACCOUNT_SERVICE()
                ->hasCurrentAccount() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static void s_setDefaultAccount( const ConstString & _accountId )
        {
            ACCOUNT_SERVICE()
                ->setDefaultAccount( _accountId );
        }
        //////////////////////////////////////////////////////////////////////////
        static void s_setGlobalAccount( const ConstString & _accountId )
        {
            ACCOUNT_SERVICE()
                ->setGlobalAccount( _accountId );
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasGlobalAccount()
        {
            if( ACCOUNT_SERVICE()
                ->hasGlobalAccount() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static const ConstString & s_getGlobalAccountId()
        {
            const ConstString & accountId = ACCOUNT_SERVICE()
                ->getGlobalAccountId();

            return accountId;
        }
        //////////////////////////////////////////////////////////////////////////
        static const ConstString & s_getDefaultAccount()
        {
            const ConstString & accountId = ACCOUNT_SERVICE()
                ->getDefaultAccountId();

            return accountId;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasDefaultAccount()
        {
            if( ACCOUNT_SERVICE()
                ->hasDefaultAccount() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_isCurrentDefaultAccount()
        {
            if( ACCOUNT_SERVICE()
                ->isCurrentDefaultAccount() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_selectDefaultAccount()
        {
            if( ACCOUNT_SERVICE()
                ->selectDefaultAccount() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_saveAccount()
        {
            if( ACCOUNT_SERVICE()
                ->hasCurrentAccount() == false )
            {
                return false;
            }

            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getCurrentAccount();

            if( account->save() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_saveAccounts()
        {
            if( ACCOUNT_SERVICE()
                ->saveAccounts() == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static void s_saveAccountsInfo()
        {
            //Empty
        }
        //////////////////////////////////////////////////////////////////////////
        static void s_deleteAccount( const ConstString & _accountName )
        {
            ACCOUNT_SERVICE()
                ->deleteAccount( _accountName );
        }
        //////////////////////////////////////////////////////////////////////////
        static const ConstString & s_getCurrentAccountName()
        {
            if( ACCOUNT_SERVICE()
                ->hasCurrentAccount() == false )
            {
                LOGGER_ERROR( "currentAccount is none" );

                return ConstString::none();
            }

            const ConstString & name = ACCOUNT_SERVICE()
                ->getCurrentAccountId();

            return name;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_writeGlobalPickleFile( pybind::kernel_interface * _kernel, const WString & _filePath, PyObject * _data, PyObject * _pickleTypes )
        {
            size_t size;
            if( pybind::pickle( _kernel, _data, _pickleTypes, nullptr, 0, &size ) == false )
            {
                LOGGER_ERROR( "file '%ls' invalid get pickle size"
                    , _filePath.c_str()
                );

                return false;
            }

            MemoryInterfacePtr buffer = Helper::createMemoryCacheBuffer( size, MENGINE_DOCUMENT_PYTHON );

            MENGINE_ASSERTION_MEMORY_PANIC( buffer, "invalid get memory for '%zu' size"
                , size
            );

            void * memory_buffer = buffer->getBuffer();
            size_t memory_size = buffer->getSize();

            if( pybind::pickle( _kernel, _data, _pickleTypes, memory_buffer, memory_size, &size ) == false )
            {
                LOGGER_ERROR( "file '%ls' invalid pickle"
                    , _filePath.c_str()
                );

                return false;
            }

            const FileGroupInterfacePtr & fileGroup = FILE_SERVICE()
                ->getFileGroup( STRINGIZE_STRING_LOCAL( "user" ) );

            String utf8_filePath;
            if( Helper::unicodeToUtf8( _filePath, &utf8_filePath ) == false )
            {
                LOGGER_ERROR( "invalid file '%ls' convert to utf8"
                    , _filePath.c_str()
                );

                return false;
            }

            FilePath filePath = Helper::stringizeFilePath( utf8_filePath );

            OutputStreamInterfacePtr stream = Helper::openOutputStreamFile( fileGroup, filePath, true, MENGINE_DOCUMENT_FUNCTION );

            if( stream == nullptr )
            {
                LOGGER_ERROR( "invalid open file '%s'"
                    , filePath.c_str()
                );

                return false;
            }

            ArchivatorInterfacePtr archivator = VOCABULARY_GET( STRINGIZE_STRING_LOCAL( "Archivator" ), STRINGIZE_STRING_LOCAL( "lz4" ) );

            if( archivator == nullptr )
            {
                LOGGER_ERROR( "invalid get archivator '%s'"
                    , "lz4"
                );

                return false;
            }

            //TODO create global data save
            bool successful = Helper::writeStreamArchiveMagic( stream, archivator, GET_MAGIC_NUMBER( MAGIC_ACCOUNT_DATA ), GET_MAGIC_VERSION( MAGIC_ACCOUNT_DATA ), true, memory_buffer, memory_size, EAC_NORMAL );

            if( Helper::closeOutputStreamFile( fileGroup, stream, successful ) == false )
            {
                LOGGER_ERROR( "invalid close file '%s'"
                    , filePath.c_str()
                );

                return false;
            }

            if( successful == false )
            {
                LOGGER_ERROR( "invalid write file '%s'"
                    , filePath.c_str()
                );

                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_loadGlobalPickleFile( pybind::kernel_interface * _kernel, const WString & _filePath, PyObject * _pickleTypes )
        {
            ArchivatorInterfacePtr archivator = VOCABULARY_GET( STRINGIZE_STRING_LOCAL( "Archivator" ), STRINGIZE_STRING_LOCAL( "lz4" ) );

            if( archivator == nullptr )
            {
                LOGGER_ERROR( "invalid get archivator '%s'"
                    , "lz4"
                );

                return _kernel->ret_none();
            }

            String utf8_filePath;
            if( Helper::unicodeToUtf8( _filePath, &utf8_filePath ) == false )
            {
                LOGGER_ERROR( "invalid convert file '%ls' to utf8"
                    , _filePath.c_str()
                );

                return _kernel->ret_none();
            }

            const FileGroupInterfacePtr & fileGroup = FILE_SERVICE()
                ->getFileGroup( STRINGIZE_STRING_LOCAL( "user" ) );

            FilePath filePath = Helper::stringizeFilePath( utf8_filePath );

            if( fileGroup->existFile( filePath, true ) == false )
            {
                return _kernel->ret_none();
            }

            InputStreamInterfacePtr stream = Helper::openInputStreamFile( fileGroup, filePath, false, false, MENGINE_DOCUMENT_FUNCTION );

            if( stream == nullptr )
            {
                LOGGER_ERROR( "invalid open file '%s'"
                    , filePath.c_str()
                );

                return _kernel->ret_none();
            }

            MemoryInterfacePtr memory = Helper::readStreamArchiveMagic( stream, archivator, GET_MAGIC_NUMBER( MAGIC_ACCOUNT_DATA ), GET_MAGIC_VERSION( MAGIC_ACCOUNT_DATA ), MENGINE_DOCUMENT_FUNCTION );

            if( memory == nullptr )
            {
                LOGGER_ERROR( "invalid load stream archive '%s'"
                    , filePath.c_str()
                );

                return _kernel->ret_none();
            }

            void * memory_buffer = memory->getBuffer();
            size_t memory_size = memory->getSize();

            PyObject * py_data = pybind::unpickle( _kernel, memory_buffer, memory_size, _pickleTypes );

            if( py_data == nullptr )
            {
                LOGGER_ERROR( "invalid unpickle file '%s'"
                    , filePath.c_str()
                );

                return _kernel->ret_none();
            }

            memory = nullptr;

            return py_data;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_writeAccountPickleFile( pybind::kernel_interface * _kernel, const ConstString & _accountId, const WString & _filePath, PyObject * _data, PyObject * _pickleTypes )
        {
            String utf8_filePath;
            if( Helper::unicodeToUtf8( _filePath, &utf8_filePath ) == false )
            {
                LOGGER_ERROR( "account '%s' invalid file '%ls' convert to utf8"
                    , _accountId.c_str()
                    , _filePath.c_str()
                );

                return false;
            }

            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            MENGINE_ASSERTION_MEMORY_PANIC( account, "invalid account '%s'"
                , _accountId.c_str()
            );

            FilePath filePath = Helper::stringizeFilePath( utf8_filePath );

            size_t size;
            if( pybind::pickle( _kernel, _data, _pickleTypes, nullptr, 0, &size ) == false )
            {
                LOGGER_ERROR( "account '%s' invalid file '%ls' get pickle size"
                    , _accountId.c_str()
                    , _filePath.c_str()
                );

                return false;
            }

            MemoryInterfacePtr buffer = Helper::createMemoryCacheBuffer( size, MENGINE_DOCUMENT_PYTHON );

            MENGINE_ASSERTION_MEMORY_PANIC( buffer, "'%s' invalid get memory for '%zu' size"
                , _accountId.c_str()
                , size
            );

            void * memory_buffer = buffer->getBuffer();
            size_t memory_size = buffer->getSize();

            if( pybind::pickle( _kernel, _data, _pickleTypes, memory_buffer, memory_size, &size ) == false )
            {
                LOGGER_ERROR( "account '%s' invalid file '%ls' pickle"
                    , _accountId.c_str()
                    , _filePath.c_str()
                );

                return false;
            }

            if( account->writeBinaryFile( filePath, memory_buffer, memory_size ) == false )
            {
                LOGGER_ERROR( "account '%s' invalid write file '%ls'"
                    , _accountId.c_str()
                    , _filePath.c_str()
                );

                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * s_loadAccountPickleFile( pybind::kernel_interface * _kernel, const ConstString & _accountId, const WString & _filePath, PyObject * _pickleTypes )
        {
            String utf8_filePath;
            if( Helper::unicodeToUtf8( _filePath, &utf8_filePath ) == false )
            {
                LOGGER_ERROR( "invalid convert file '%ls' to utf8"
                    , _filePath.c_str()
                );

                return _kernel->ret_none();
            }

            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            if( account == nullptr )
            {
                LOGGER_ERROR( "invalid get account '%s'"
                    , _accountId.c_str()
                );

                return _kernel->ret_none();
            }

            FilePath filePath = Helper::stringizeFilePath( utf8_filePath );

            MemoryInterfacePtr binaryBuffer = account->loadBinaryFile( filePath );

            if( binaryBuffer == nullptr )
            {
                LOGGER_ERROR( "account '%s' invalid load file '%ls'"
                    , _accountId.c_str()
                    , _filePath.c_str()
                );

                return _kernel->ret_none();
            }

            void * binaryBuffer_memory = binaryBuffer->getBuffer();
            size_t binaryBuffer_size = binaryBuffer->getSize();

            PyObject * py_data = pybind::unpickle( _kernel, binaryBuffer_memory, binaryBuffer_size, _pickleTypes );

            if( py_data == nullptr )
            {
                LOGGER_ERROR( "account '%s' invalid unpickle file '%ls'"
                    , _accountId.c_str()
                    , _filePath.c_str()
                );

                return _kernel->ret_none();
            }

            binaryBuffer = nullptr;

            return py_data;
        }
        //////////////////////////////////////////////////////////////////////////
        static bool s_hasAccountPickleFile( const ConstString & _accountId, const WString & _filePath )
        {
            const AccountInterfacePtr & account = ACCOUNT_SERVICE()
                ->getAccount( _accountId );

            if( ACCOUNT_SERVICE()
                ->hasCurrentAccount() == false )
            {
                LOGGER_ERROR( "invalid get account '%s'"
                    , _accountId.c_str()
                );

                return false;
            }

            String utf8_filePath;
            if( Helper::unicodeToUtf8( _filePath, &utf8_filePath ) == false )
            {
                LOGGER_ERROR( "invalid convert file '%ls' to utf8"
                    , _filePath.c_str()
                );

                return false;
            }

            FilePath filePath = Helper::stringizeFilePath( utf8_filePath );

            if( account->hasBinaryFile( filePath ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    AccountScriptEmbedding::AccountScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    AccountScriptEmbedding::~AccountScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool AccountScriptEmbedding::embed( pybind::kernel_interface * _kernel )
    {
        pybind::def_function( _kernel, "getAccounts", &Detail::s_getAccounts );

        pybind::def_function_kernel( _kernel, "getCurrentAccountUID", &Detail::s_getCurrentAccountUID );

        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingString", &Detail::s_getCurrentAccountSettingString );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingUnicode", &Detail::s_getCurrentAccountSettingUnicode );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingBool", &Detail::s_getCurrentAccountSettingBool );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingInt", &Detail::s_getCurrentAccountSettingInt );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingUInt", &Detail::s_getCurrentAccountSettingUInt );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingUInt64", &Detail::s_getCurrentAccountSettingUInt64 );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingFloat", &Detail::s_getCurrentAccountSettingFloat );
        pybind::def_function_kernel( _kernel, "getCurrentAccountSettingStrings", &Detail::s_getCurrentAccountSettingStrings );
        pybind::def_function( _kernel, "getCurrentAccountSettingFloatDefault", &Detail::s_getCurrentAccountSettingFloatDefault );

        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingString", &Detail::s_addCurrentAccountSettingString );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingUnicode", &Detail::s_addCurrentAccountSettingUnicode );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingBool", &Detail::s_addCurrentAccountSettingBool );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingInt", &Detail::s_addCurrentAccountSettingInt );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingUInt", &Detail::s_addCurrentAccountSettingUInt );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingUInt64", &Detail::s_addCurrentAccountSettingUInt64 );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingFloat", &Detail::s_addCurrentAccountSettingFloat );
        pybind::def_function_kernel_args( _kernel, "addCurrentAccountSettingStrings", &Detail::s_addCurrentAccountSettingStrings );
        pybind::def_function( _kernel, "hasCurrentAccountSetting", &Detail::s_hasCurrentAccountSetting );
        pybind::def_function_kernel( _kernel, "changeCurrentAccountSettingString", &Detail::s_changeCurrentAccountSettingString );
        pybind::def_function_kernel( _kernel, "changeCurrentAccountSettingUnicode", &Detail::s_changeCurrentAccountSettingUnicode );
        pybind::def_function( _kernel, "changeCurrentAccountSettingBool", &Detail::s_changeCurrentAccountSettingBool );
        pybind::def_function( _kernel, "changeCurrentAccountSettingInt", &Detail::s_changeCurrentAccountSettingInt );
        pybind::def_function( _kernel, "changeCurrentAccountSettingUInt", &Detail::s_changeCurrentAccountSettingUInt );
        pybind::def_function( _kernel, "changeCurrentAccountSettingUInt64", &Detail::s_changeCurrentAccountSettingUInt64 );
        pybind::def_function( _kernel, "changeCurrentAccountSettingFloat", &Detail::s_changeCurrentAccountSettingFloat );
        pybind::def_function( _kernel, "changeCurrentAccountSettingStrings", &Detail::s_changeCurrentAccountSettingStrings );

        pybind::def_function_kernel( _kernel, "getAccountUID", &Detail::s_getAccountUID );
        pybind::def_function_kernel( _kernel, "getAccountPurchaseToken", &Detail::s_getAccountPurchaseToken );

        pybind::def_function_kernel( _kernel, "getAccountSettingString", &Detail::s_getAccountSettingString );
        pybind::def_function_kernel( _kernel, "getAccountSettingUnicode", &Detail::s_getAccountSettingUnicode );
        pybind::def_function_kernel( _kernel, "getAccountSettingBool", &Detail::s_getAccountSettingBool );
        pybind::def_function_kernel( _kernel, "getAccountSettingInt", &Detail::s_getAccountSettingInt );
        pybind::def_function_kernel( _kernel, "getAccountSettingUInt", &Detail::s_getAccountSettingUInt );
        pybind::def_function_kernel( _kernel, "getAccountSettingUInt64", &Detail::s_getAccountSettingUInt64 );
        pybind::def_function_kernel( _kernel, "getAccountSettingFloat", &Detail::s_getAccountSettingFloat );
        pybind::def_function_kernel( _kernel, "getAccountSettingStrings", &Detail::s_getAccountSettingStrings );
        pybind::def_function( _kernel, "getAccountSettingFloatDefault", &Detail::s_getAccountSettingFloatDefault );

        pybind::def_function_kernel_args( _kernel, "addAccountSettingString", &Detail::s_addAccountSettingString );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingUnicode", &Detail::s_addAccountSettingUnicode );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingBool", &Detail::s_addAccountSettingBool );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingInt", &Detail::s_addAccountSettingInt );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingUInt", &Detail::s_addAccountSettingUInt );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingUInt64", &Detail::s_addAccountSettingUInt64 );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingFloat", &Detail::s_addAccountSettingFloat );
        pybind::def_function_kernel_args( _kernel, "addAccountSettingStrings", &Detail::s_addAccountSettingStrings );
        pybind::def_function( _kernel, "hasAccountSetting", &Detail::s_hasAccountSetting );
        pybind::def_function_kernel( _kernel, "changeAccountSettingString", &Detail::s_changeAccountSettingString );
        pybind::def_function_kernel( _kernel, "changeAccountSettingUnicode", &Detail::s_changeAccountSettingUnicode );
        pybind::def_function( _kernel, "changeAccountSettingBool", &Detail::s_changeAccountSettingBool );
        pybind::def_function( _kernel, "changeAccountSettingInt", &Detail::s_changeAccountSettingInt );
        pybind::def_function( _kernel, "changeAccountSettingUInt", &Detail::s_changeAccountSettingUInt );
        pybind::def_function( _kernel, "changeAccountSettingUInt64", &Detail::s_changeAccountSettingUInt64 );
        pybind::def_function( _kernel, "changeAccountSettingFloat", &Detail::s_changeAccountSettingFloat );
        pybind::def_function( _kernel, "changeAccountSettingStrings", &Detail::s_changeAccountSettingStrings );

        pybind::def_function_kernel( _kernel, "getGlobalAccountUID", &Detail::s_getGlobalAccountUID );

        pybind::def_function_kernel( _kernel, "getGlobalSettingString", &Detail::s_getGlobalSettingString );
        pybind::def_function_kernel( _kernel, "getGlobalSettingUnicode", &Detail::s_getGlobalSettingUnicode );
        pybind::def_function_kernel( _kernel, "getGlobalSettingBool", &Detail::s_getGlobalSettingBool );
        pybind::def_function_kernel( _kernel, "getGlobalSettingInt", &Detail::s_getGlobalSettingInt );
        pybind::def_function_kernel( _kernel, "getGlobalSettingUInt", &Detail::s_getGlobalSettingUInt );
        pybind::def_function_kernel( _kernel, "getGlobalSettingUInt64", &Detail::s_getGlobalSettingUInt64 );
        pybind::def_function_kernel( _kernel, "getGlobalSettingFloat", &Detail::s_getGlobalSettingFloat );
        pybind::def_function_kernel( _kernel, "getGlobalSettingStrings", &Detail::s_getGlobalSettingStrings );

        pybind::def_function_kernel_args( _kernel, "addGlobalSettingString", &Detail::s_addGlobalSettingString );
        pybind::def_function_kernel_args( _kernel, "addGlobalSettingUnicode", &Detail::s_addGlobalSettingUnicode );
        pybind::def_function_kernel_args( _kernel, "addGlobalSettingStrings", &Detail::s_addGlobalSettingStrings );
        pybind::def_function( _kernel, "hasGlobalSetting", &Detail::s_hasGlobalSetting );
        pybind::def_function_kernel( _kernel, "changeGlobalSettingString", &Detail::s_changeGlobalSettingString );
        pybind::def_function_kernel( _kernel, "changeGlobalSettingUnicode", &Detail::s_changeGlobalSettingUnicode );
        pybind::def_function( _kernel, "changeGlobalSettingBool", &Detail::s_changeGlobalSettingBool );
        pybind::def_function( _kernel, "changeGlobalSettingInt", &Detail::s_changeGlobalSettingInt );
        pybind::def_function( _kernel, "changeGlobalSettingUInt", &Detail::s_changeGlobalSettingUInt );
        pybind::def_function( _kernel, "changeGlobalSettingUInt64", &Detail::s_changeGlobalSettingUInt64 );
        pybind::def_function( _kernel, "changeGlobalSettingFloat", &Detail::s_changeGlobalSettingFloat );
        pybind::def_function( _kernel, "changeGlobalSettingStrings", &Detail::s_changeGlobalSettingStrings );

        pybind::def_function_kernel( _kernel, "createAccount", &Detail::s_createAccount );
        pybind::def_function_kernel( _kernel, "createDefaultAccount", &Detail::s_createDefaultAccount );
        pybind::def_function_kernel( _kernel, "createGlobalAccount", &Detail::s_createGlobalAccount );

        pybind::def_function( _kernel, "selectAccount", &Detail::s_selectAccount );
        pybind::def_function( _kernel, "deleteAccount", &Detail::s_deleteAccount );

        pybind::def_function( _kernel, "saveAccount", &Detail::s_saveAccount );
        pybind::def_function( _kernel, "saveAccounts", &Detail::s_saveAccounts );
        pybind::def_function( _kernel, "saveAccountsInfo", &Detail::s_saveAccountsInfo );
        pybind::def_function( _kernel, "hasCurrentAccount", &Detail::s_hasCurrentAccount );
        pybind::def_function( _kernel, "getCurrentAccountName", &Detail::s_getCurrentAccountName );
        pybind::def_function( _kernel, "getCurrentAccountId", &Detail::s_getCurrentAccountName );

        pybind::def_function( _kernel, "setGlobalAccount", &Detail::s_setGlobalAccount );
        pybind::def_function( _kernel, "hasGlobalAccount", &Detail::s_hasGlobalAccount );
        pybind::def_function( _kernel, "getGlobalAccountName", &Detail::s_getGlobalAccountId );

        pybind::def_function( _kernel, "setDefaultAccount", &Detail::s_setDefaultAccount );
        pybind::def_function( _kernel, "getDefaultAccount", &Detail::s_getDefaultAccount );
        pybind::def_function( _kernel, "hasDefaultAccount", &Detail::s_hasDefaultAccount );
        pybind::def_function( _kernel, "isCurrentDefaultAccount", &Detail::s_isCurrentDefaultAccount );
        pybind::def_function( _kernel, "selectDefaultAccount", &Detail::s_selectDefaultAccount );

        pybind::def_function_kernel( _kernel, "writeGlobalPickleFile", &Detail::s_writeGlobalPickleFile );
        pybind::def_function_kernel( _kernel, "loadGlobalPickleFile", &Detail::s_loadGlobalPickleFile );

        pybind::def_function_kernel( _kernel, "writeAccountPickleFile", &Detail::s_writeAccountPickleFile );
        pybind::def_function_kernel( _kernel, "loadAccountPickleFile", &Detail::s_loadAccountPickleFile );
        pybind::def_function( _kernel, "hasAccountPickleFile", &Detail::s_hasAccountPickleFile );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void AccountScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "getAccounts", nullptr );
        _kernel->remove_from_module( "getCurrentAccountUID", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingString", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingUnicode", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingBool", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingInt", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingUInt", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingUInt64", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingFloat", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingStrings", nullptr );
        _kernel->remove_from_module( "getCurrentAccountSettingFloatDefault", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingString", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingUnicode", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingBool", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingInt", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingUInt", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingUInt64", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingFloat", nullptr );
        _kernel->remove_from_module( "addCurrentAccountSettingStrings", nullptr );
        _kernel->remove_from_module( "hasCurrentAccountSetting", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingString", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingUnicode", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingBool", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingInt", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingUInt", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingUInt64", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingFloat", nullptr );
        _kernel->remove_from_module( "changeCurrentAccountSettingStrings", nullptr );
        _kernel->remove_from_module( "getAccountUID", nullptr );
        _kernel->remove_from_module( "getAccountPurchaseToken", nullptr );
        _kernel->remove_from_module( "getAccountSettingString", nullptr );
        _kernel->remove_from_module( "getAccountSettingUnicode", nullptr );
        _kernel->remove_from_module( "getAccountSettingBool", nullptr );
        _kernel->remove_from_module( "getAccountSettingInt", nullptr );
        _kernel->remove_from_module( "getAccountSettingUInt", nullptr );
        _kernel->remove_from_module( "getAccountSettingUInt64", nullptr );
        _kernel->remove_from_module( "getAccountSettingFloat", nullptr );
        _kernel->remove_from_module( "getAccountSettingStrings", nullptr );
        _kernel->remove_from_module( "getAccountSettingFloatDefault", nullptr );
        _kernel->remove_from_module( "addAccountSettingString", nullptr );
        _kernel->remove_from_module( "addAccountSettingUnicode", nullptr );
        _kernel->remove_from_module( "addAccountSettingBool", nullptr );
        _kernel->remove_from_module( "addAccountSettingInt", nullptr );
        _kernel->remove_from_module( "addAccountSettingUInt", nullptr );
        _kernel->remove_from_module( "addAccountSettingUInt64", nullptr );
        _kernel->remove_from_module( "addAccountSettingFloat", nullptr );
        _kernel->remove_from_module( "addAccountSettingStrings", nullptr );
        _kernel->remove_from_module( "hasAccountSetting", nullptr );
        _kernel->remove_from_module( "changeAccountSettingString", nullptr );
        _kernel->remove_from_module( "changeAccountSettingUnicode", nullptr );
        _kernel->remove_from_module( "changeAccountSettingBool", nullptr );
        _kernel->remove_from_module( "changeAccountSettingInt", nullptr );
        _kernel->remove_from_module( "changeAccountSettingUInt", nullptr );
        _kernel->remove_from_module( "changeAccountSettingUInt64", nullptr );
        _kernel->remove_from_module( "changeAccountSettingFloat", nullptr );
        _kernel->remove_from_module( "changeAccountSettingStrings", nullptr );
        _kernel->remove_from_module( "getGlobalAccountUID", nullptr );
        _kernel->remove_from_module( "getGlobalSettingString", nullptr );
        _kernel->remove_from_module( "getGlobalSettingUnicode", nullptr );
        _kernel->remove_from_module( "getGlobalSettingBool", nullptr );
        _kernel->remove_from_module( "getGlobalSettingInt", nullptr );
        _kernel->remove_from_module( "getGlobalSettingUInt", nullptr );
        _kernel->remove_from_module( "getGlobalSettingUInt64", nullptr );
        _kernel->remove_from_module( "getGlobalSettingFloat", nullptr );
        _kernel->remove_from_module( "getGlobalSettingStrings", nullptr );
        _kernel->remove_from_module( "addGlobalSettingString", nullptr );
        _kernel->remove_from_module( "addGlobalSettingUnicode", nullptr );
        _kernel->remove_from_module( "addGlobalSettingStrings", nullptr );
        _kernel->remove_from_module( "hasGlobalSetting", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingString", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingUnicode", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingBool", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingInt", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingUInt", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingUInt64", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingFloat", nullptr );
        _kernel->remove_from_module( "changeGlobalSettingStrings", nullptr );
        _kernel->remove_from_module( "createAccount", nullptr );
        _kernel->remove_from_module( "createDefaultAccount", nullptr );
        _kernel->remove_from_module( "createGlobalAccount", nullptr );
        _kernel->remove_from_module( "selectAccount", nullptr );
        _kernel->remove_from_module( "deleteAccount", nullptr );
        _kernel->remove_from_module( "saveAccount", nullptr );
        _kernel->remove_from_module( "saveAccounts", nullptr );
        _kernel->remove_from_module( "saveAccountsInfo", nullptr );
        _kernel->remove_from_module( "hasCurrentAccount", nullptr );
        _kernel->remove_from_module( "getCurrentAccountName", nullptr );
        _kernel->remove_from_module( "getCurrentAccountId", nullptr );
        _kernel->remove_from_module( "setGlobalAccount", nullptr );
        _kernel->remove_from_module( "hasGlobalAccount", nullptr );
        _kernel->remove_from_module( "getGlobalAccountName", nullptr );
        _kernel->remove_from_module( "setDefaultAccount", nullptr );
        _kernel->remove_from_module( "getDefaultAccount", nullptr );
        _kernel->remove_from_module( "hasDefaultAccount", nullptr );
        _kernel->remove_from_module( "isCurrentDefaultAccount", nullptr );
        _kernel->remove_from_module( "selectDefaultAccount", nullptr );
        _kernel->remove_from_module( "writeGlobalPickleFile", nullptr );
        _kernel->remove_from_module( "loadGlobalPickleFile", nullptr );
        _kernel->remove_from_module( "writeAccountPickleFile", nullptr );
        _kernel->remove_from_module( "loadAccountPickleFile", nullptr );
        _kernel->remove_from_module( "hasAccountPickleFile", nullptr );
    }
    //////////////////////////////////////////////////////////////////////////
}
