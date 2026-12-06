#include "Win32EnvironmentService.h"

#include "Interface/DateTimeSystemInterface.h"

#include "Environment/Windows/Win32Helper.h"

#include "Kernel/Hexadecimal.h"
#include "Kernel/Logger.h"
#include "Kernel/SHA1.h"
#include "Kernel/Stringalized.h"
#include "Kernel/TimestampHelper.h"
#include "Kernel/CryptographyHelper.h"

#include "Config/StdString.h"
#include "Config/StdIO.h"
#include "Config/Path.h"

//////////////////////////////////////////////////////////////////////////
SERVICE_FACTORY( EnvironmentService, Mengine::Win32EnvironmentService );
//////////////////////////////////////////////////////////////////////////
namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Detail
    {
        //////////////////////////////////////////////////////////////////////////
        static void getUserName( Char * const _userName )
        {
            DWORD unicode_userNameLen = UNLEN + 1;
            ::GetUserNameA( _userName, &unicode_userNameLen );

            LOGGER_INFO_PROTECTED( "environment", "user name '%s'"
                , _userName
            );
        }
        //////////////////////////////////////////////////////////////////////////
        static void getDeviceModel( Char * const _deviceModel )
        {
            MENGINE_STRCPY_STATIC( _deviceModel, "PC", MENGINE_ENVIRONMENT_DEVICE_MODEL_MAXNAME );

            LOGGER_INFO_PROTECTED( "environment", "device model '%s'"
                , _deviceModel
            );
        }
        //////////////////////////////////////////////////////////////////////////
        static void getOSFamily( Char * const _osFamily )
        {
            MENGINE_STRCPY_STATIC( _osFamily, "Windows", MENGINE_ENVIRONMENT_OS_FAMILY_MAXNAME );

            LOGGER_INFO_PROTECTED( "environment", "os family '%s'"
                , _osFamily
            );
        }
        //////////////////////////////////////////////////////////////////////////
        static void getOSVersion( const OSVERSIONINFOEXW * _osInfo, Char * const _osVersion )
        {
            switch( _osInfo->dwMajorVersion )
            {
            case 10:
                {
                    switch( _osInfo->dwMinorVersion )
                    {
                    case 0:
                        {
                            if( _osInfo->wProductType == VER_NT_WORKSTATION )
                            {
                                if( _osInfo->dwBuildNumber >= 22000 )
                                {
                                    MENGINE_STRCPY_STATIC( _osVersion, "11", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                                }
                                else
                                {
                                    MENGINE_STRCPY_STATIC( _osVersion, "10", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                                }
                            }
                            else
                            {
                                MENGINE_STRCPY_STATIC( _osVersion, "Server 2016", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                            }
                        }break;
                    default:
                        MENGINE_STRCPY_STATIC( _osVersion, "Unknown", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                    }
                }break;
            case 6:
                {
                    switch( _osInfo->dwMinorVersion )
                    {
                    case 3:
                        MENGINE_STRCPY_STATIC( _osVersion, "8.1", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    case 2:
                        MENGINE_STRCPY_STATIC( _osVersion, "8", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    case 1:
                        MENGINE_STRCPY_STATIC( _osVersion, "7", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    case 0:
                        MENGINE_STRCPY_STATIC( _osVersion, "Vista", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    default:
                        MENGINE_STRCPY_STATIC( _osVersion, "Unknown", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    }
                }break;
            case 5:
                {
                    switch( _osInfo->dwMinorVersion )
                    {
                    case 2:
                        MENGINE_STRCPY_STATIC( _osVersion, "XP64", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    case 1:
                        MENGINE_STRCPY_STATIC( _osVersion, "XP", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    default:
                        MENGINE_STRCPY_STATIC( _osVersion, "Unknown", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                        break;
                    }
                }break;
            default:
                {
                    MENGINE_STRCPY_STATIC( _osVersion, "Unknown", MENGINE_ENVIRONMENT_OS_VERSION_MAXNAME );
                }break;
            }

            LOGGER_INFO_PROTECTED( "environment", "os version '%s'"
                , _osVersion
            );
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    Win32EnvironmentService::Win32EnvironmentService()
        : m_installTimestamp( 0 )
        , m_installRND( 0 )
        , m_sessionIndex( 0 )
        , m_sessionRND( 0 )
    {
    }
    //////////////////////////////////////////////////////////////////////////
    Win32EnvironmentService::~Win32EnvironmentService()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    const ServiceRequiredList & Win32EnvironmentService::requiredServices() const
    {
        static const ServiceRequiredList required = {
            SERVICE_ID( DateTimeSystemInterface )
        };

        return required;
    }
    //////////////////////////////////////////////////////////////////////////
    bool Win32EnvironmentService::_initializeService()
    {
        OSVERSIONINFOEXW osInfo;
        ::ZeroMemory( &osInfo, sizeof( osInfo ) );
        osInfo.dwOSVersionInfoSize = sizeof( osInfo );

        HMODULE hNtdll = ::LoadLibraryW( L"ntdll.dll" );

        if( hNtdll != NULL )
        {
            LONG( WINAPI * RtlGetVersion )(LPOSVERSIONINFOEXW);
            *(FARPROC *)&RtlGetVersion = ::GetProcAddress( hNtdll, "RtlGetVersion" );

            if( RtlGetVersion != NULL )
            {
                (*RtlGetVersion)(&osInfo);

                LOGGER_INFO( "platform", "windows version: %lu.%lu (build %lu)"
                    , osInfo.dwMajorVersion
                    , osInfo.dwMinorVersion
                    , osInfo.dwBuildNumber
                );

                LOGGER_INFO( "platform", "windows platform: %lu"
                    , osInfo.dwPlatformId
                );

                LOGGER_INFO( "platform", "windows service pack: %lu.%lu"
                    , (DWORD)osInfo.wServicePackMajor
                    , (DWORD)osInfo.wServicePackMinor
                );
            }

            ::FreeLibrary( hNtdll );
        }

        Detail::getUserName( m_userName.data() );
        Detail::getDeviceModel( m_deviceModel.data() );
        Detail::getOSFamily( m_osFamily.data() );
        Detail::getOSVersion( &osInfo, m_osVersion.data() );

        StaticString<MENGINE_ENVIRONMENT_USER_MAXNAME + MENGINE_ENVIRONMENT_DEVICE_MODEL_MAXNAME + 64> fingerprintGarbage;

        fingerprintGarbage.assign( "FINGERPRINT" );

        fingerprintGarbage.append( "_" );
        fingerprintGarbage.append( m_userName.c_str() );
        fingerprintGarbage.append( "_" );
        fingerprintGarbage.append( m_deviceModel.c_str() );

        DWORD VolumeSerialNumber = 0;
        DWORD VolumeMaxComponentLen = 0;
        DWORD VolumeFileSystemFlags = 0;
        CHAR VolumeFileSystemNameBuffer[MENGINE_MAX_PATH + 1] = {'\0'};
        CHAR VolumeNameBuffer[MENGINE_MAX_PATH + 1] = {'\0'};

        if( ::GetVolumeInformationA( NULL
            , VolumeNameBuffer
            , MENGINE_MAX_PATH
            , &VolumeSerialNumber
            , &VolumeMaxComponentLen
            , &VolumeFileSystemFlags
            , VolumeFileSystemNameBuffer
            , MENGINE_MAX_PATH ) == TRUE )
        {
            LOGGER_INFO_PROTECTED( "environment", "system volume serial number: %u"
                , VolumeSerialNumber
            );

            Char volumeSerialNumberBuffer[MENGINE_STRINGALIZED_UINT32_MAX_LENGTH + 1] = {'\0'};
            Helper::stringalized( (uint32_t)VolumeSerialNumber, volumeSerialNumberBuffer );

            fingerprintGarbage.append( "_" );
            fingerprintGarbage.append( volumeSerialNumberBuffer );
        }

        StaticString<MENGINE_SHA1_HEX_COUNT> fingerprint;
        Helper::makeSHA1HEX( fingerprintGarbage.data(), fingerprintGarbage.size(), fingerprint.data(), EHF_LOWERCASE );

        m_installId.assign( fingerprint );

        m_sessionTimestamp = Helper::getSystemTimestamp();
        DATETIME_SYSTEM()
            ->getSystemDateTimeFromMilliseconds( m_sessionTimestamp, &m_sessionDate );
        
        Char * sessionIdData = m_sessionId.data();
        size_t sessionIdCapacity = m_sessionId.capacity();

        if( Helper::generateRandomHexadecimal( sessionIdData, sessionIdCapacity, EHF_UPPERCASE ) == false )
        {
            return false;
        }

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::_finalizeService()
    {
        //Empty
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getUserName( Char * const _userName ) const
    {
        m_userName.copy( _userName );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getDeviceModel( Char * const _deviceModel ) const
    {
        m_deviceModel.copy( _deviceModel );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getOSFamily( Char * const _osFamily ) const
    {
        m_osFamily.copy( _osFamily );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getOSVersion( Char * const _osVersion ) const
    {
        m_osVersion.copy( _osVersion );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getBundleId( Char * const _bundleId ) const
    {
        m_bundleId.copy( _bundleId );
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getInstallId( Char * const _installId ) const
    {
        m_installId.copy( _installId );
    }
    //////////////////////////////////////////////////////////////////////////
    Timestamp Win32EnvironmentService::getInstallTimestamp() const
    {
        return m_installTimestamp;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getInstallVersion( Char * const _installVersion ) const
    {
        m_installVersion.copy( _installVersion );
    }
    //////////////////////////////////////////////////////////////////////////
    int64_t Win32EnvironmentService::getInstallRND() const
    {
        return m_installRND;
    }
    //////////////////////////////////////////////////////////////////////////
    int64_t Win32EnvironmentService::getSessionIndex() const
    {        
        return m_sessionIndex;
    }
    //////////////////////////////////////////////////////////////////////////
    Timestamp Win32EnvironmentService::getSessionTimestamp() const
    {
        return m_sessionTimestamp;
    }
    //////////////////////////////////////////////////////////////////////////
    int64_t Win32EnvironmentService::getSessionRND() const
    {
        return m_sessionRND;
    }
    //////////////////////////////////////////////////////////////////////////
    void Win32EnvironmentService::getSessionId( Char * const _sessionId ) const
    {
        m_sessionId.copy( _sessionId );
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t Win32EnvironmentService::getSessionDateYear() const
    {
        return m_sessionDate.year;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t Win32EnvironmentService::getSessionDateMonth() const
    {
        return m_sessionDate.month;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t Win32EnvironmentService::getSessionDateDay() const
    {
        return m_sessionDate.day;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t Win32EnvironmentService::getSessionDateHour() const
    {
        return m_sessionDate.hour;
    }
    //////////////////////////////////////////////////////////////////////////
    uint32_t Win32EnvironmentService::getSessionDateWeekday() const
    {
        return m_sessionDate.weekday;
    }
    //////////////////////////////////////////////////////////////////////////
    int64_t Win32EnvironmentService::getSessionGap() const
    {
        return 0;
    }
    //////////////////////////////////////////////////////////////////////////
}
