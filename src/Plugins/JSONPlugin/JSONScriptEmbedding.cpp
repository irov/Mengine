#include "JSONScriptEmbedding.h"

#include "Interface/FileGroupInterface.h"

#include "Environment/Python/PythonDocument.h"
#include "Environment/Python/PythonIncluder.h"
#include "Environment/Python/PythonScriptWrapper.h"

#include "AssertionJSONCircularReference.h"
#include "AssertionJSONKey.h"
#include "ResourceJSON.h"

#include "Kernel/AssertionMath.h"
#include "Kernel/JSONHelper.h"
#include "Kernel/String.h"

#include "Config/StdIO.h"
#include "Config/StdLimits.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        namespace Detail
        {
            //////////////////////////////////////////////////////////////////////////
            struct JSONDecodeErrorDesc
            {
                int32_t line;
                int32_t column;
                int32_t position;
                jpp::load_error_code_e code;
                String message;
            };
            //////////////////////////////////////////////////////////////////////////
            static bool __encode_json_string( pybind::kernel_interface * _kernel, PyObject * _string, jpp::object * const _result )
            {
                size_t size;
                const Char * utf8 = _kernel->string_to_char_and_size( _string, &size );

                jpp::object string = jpp::make_stringn( utf8, size );

                if( string.invalid() == true )
                {
                    _kernel->set_error( pybind::error_type_e::Value, "string value is not valid UTF-8" );

                    return false;
                }

                *_result = string;

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static bool __get_json_utf8( pybind::kernel_interface * _kernel, PyObject * _value, PyObject ** const _encoded, const Char ** const _utf8, size_t * const _size )
            {
                if( _kernel->string_check( _value ) == true )
                {
                    *_encoded = nullptr;
                    *_utf8 = _kernel->string_to_char_and_size( _value, _size );

                    return true;
                }

                if( _kernel->unicode_check( _value ) == false )
                {
                    return false;
                }

                PyObject * encoded = _kernel->unicode_encode_utf8( _value );

                if( encoded == nullptr )
                {
                    return false;
                }

                *_encoded = encoded;
                *_utf8 = _kernel->string_to_char_and_size( encoded, _size );

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static bool __pybind_to_jpp( pybind::kernel_interface * _kernel, PyObject * _value, jpp::object * const _result )
            {
                if( _kernel->is_none( _value ) == true )
                {
                    *_result = jpp::make_null();

                    return true;
                }

                if( _kernel->bool_check( _value ) == true )
                {
                    bool value = _kernel->is_true( _value );

                    *_result = jpp::make_boolean( value );

                    return true;
                }

                if( _kernel->int_check( _value ) == true || _kernel->long_check( _value ) == true )
                {
                    int64_t integer;
                    if( _kernel->extract_int64( _value, integer ) == false )
                    {
                        _kernel->set_error( pybind::error_type_e::Overflow, "integer value is outside signed int64 range" );

                        return false;
                    }

                    *_result = jpp::make_integer( integer );

                    return true;
                }

                if( _kernel->float_check( _value ) == true )
                {
                    double real;
                    if( _kernel->extract_double( _value, real ) == false )
                    {
                        _kernel->set_error( pybind::error_type_e::Type, "unable to extract floating-point value" );

                        return false;
                    }

                    MENGINE_ASSERTION_ISINFINITE( real, "non-finite JSON number %f"
                        , real
                    );

                    *_result = jpp::make_real( real );

                    return true;
                }

                if( _kernel->string_check( _value ) == true )
                {
                    if( __encode_json_string( _kernel, _value, _result ) == false )
                    {
                        return false;
                    }

                    return true;
                }

                if( _kernel->unicode_check( _value ) == true )
                {
                    PyObject * pyUtf8 = _kernel->unicode_encode_utf8( _value );

                    if( pyUtf8 == nullptr )
                    {
                        _kernel->set_error( pybind::error_type_e::Value, "string value is not valid UTF-8" );

                        return false;
                    }

                    bool successful = __encode_json_string( _kernel, pyUtf8, _result );

                    _kernel->decref( pyUtf8 );

                    if( successful == false )
                    {
                        return false;
                    }

                    return true;
                }

                if( _kernel->list_check( _value ) == true )
                {
                    jpp::array array = jpp::make_array();

                    size_t count = _kernel->list_size( _value );

                    for( size_t index = 0; index != count; ++index )
                    {
                        PyObject * pyItem = _kernel->list_getitem( _value, index );

                        jpp::object item;
                        if( __pybind_to_jpp( _kernel, pyItem, &item ) == false )
                        {
                            return false;
                        }

                        array.push_back( item );
                    }

                    *_result = array.to_object();

                    return true;
                }

                if( _kernel->tuple_check( _value ) == true )
                {
                    jpp::array array = jpp::make_array();

                    size_t count = _kernel->tuple_size( _value );

                    for( size_t index = 0; index != count; ++index )
                    {
                        PyObject * pyItem = _kernel->tuple_getitem( _value, index );

                        jpp::object item;
                        if( __pybind_to_jpp( _kernel, pyItem, &item ) == false )
                        {
                            return false;
                        }

                        array.push_back( item );
                    }

                    *_result = array.to_object();

                    return true;
                }

                if( _kernel->dict_check( _value ) == true )
                {
                    jpp::object object = jpp::make_object();

                    size_t position = 0;
                    PyObject * pyKey;
                    PyObject * pyItem;
                    while( _kernel->dict_next( _value, &position, &pyKey, &pyItem ) == true )
                    {
                        if( _kernel->string_check( pyKey ) == false && _kernel->unicode_check( pyKey ) == false )
                        {
                            _kernel->set_error( pybind::error_type_e::Type, "JSON object keys must be str or unicode" );

                            return false;
                        }

                        PyObject * encodedKey;
                        const Char * utf8Key;
                        size_t utf8KeySize;
                        if( __get_json_utf8( _kernel, pyKey, &encodedKey, &utf8Key, &utf8KeySize ) == false )
                        {
                            _kernel->set_error( pybind::error_type_e::Value, "JSON object key is not valid UTF-8" );

                            return false;
                        }

                        MENGINE_ASSERTION_JSON_KEY_NO_NUL( utf8Key, utf8KeySize );

                        jpp::object item;
                        if( __pybind_to_jpp( _kernel, pyItem, &item ) == false )
                        {
                            _kernel->xdecref( encodedKey );

                            return false;
                        }

                        bool successful = object.setn( utf8Key, utf8KeySize, item );

                        _kernel->xdecref( encodedKey );

                        if( successful == false )
                        {
                            _kernel->set_error( pybind::error_type_e::Value, "JSON object key is not valid UTF-8" );

                            return false;
                        }
                    }

                    *_result = object;

                    return true;
                }

                _kernel->set_error( pybind::error_type_e::Type, "value type is not supported by encodeJSON" );

                return false;
            }
            //////////////////////////////////////////////////////////////////////////
            static PyObject * __jpp_to_pybind( pybind::kernel_interface * _kernel, const jpp::object & _object )
            {
                jpp::e_type type = _object.type();

                switch( type )
                {
                case jpp::e_type::JPP_OBJECT:
                    {
                        size_t size = _object.size();

                        PyObject * pyDict = _kernel->dict_new_presized( size );

                        if( pyDict == nullptr )
                        {
                            return nullptr;
                        }

                        for( jpp::object_iterator iterator = jpp::begin( _object ), iteratorEnd = jpp::end( _object ); iterator != iteratorEnd; ++iterator )
                        {
                            jpp::object_iterator_pair pair = *iterator;
                            size_t keySize = iterator.key_size();

                            PyObject * pyKey = _kernel->string_from_char_size( pair.key, keySize );

                            if( pyKey == nullptr )
                            {
                                _kernel->decref( pyDict );

                                return nullptr;
                            }

                            PyObject * pyValue = __jpp_to_pybind( _kernel, pair.value );

                            if( pyValue == nullptr )
                            {
                                _kernel->decref( pyKey );
                                _kernel->decref( pyDict );

                                return nullptr;
                            }

                            bool successful = _kernel->dict_set( pyDict, pyKey, pyValue );

                            _kernel->decref( pyKey );
                            _kernel->decref( pyValue );

                            if( successful == false )
                            {
                                _kernel->decref( pyDict );

                                return nullptr;
                            }
                        }

                        return pyDict;
                    }
                case jpp::e_type::JPP_ARRAY:
                    {
                        jpp::array array( _object );
                        size_t size = array.size();

                        PyObject * pyList = _kernel->list_new( size );

                        if( pyList == nullptr )
                        {
                            return nullptr;
                        }

                        for( size_t index = 0; index != size; ++index )
                        {
                            jpp::object item = array[index];

                            PyObject * pyValue = __jpp_to_pybind( _kernel, item );

                            if( pyValue == nullptr )
                            {
                                _kernel->decref( pyList );

                                return nullptr;
                            }

                            bool successful = _kernel->list_setitem( pyList, index, pyValue );

                            _kernel->decref( pyValue );

                            if( successful == false )
                            {
                                _kernel->decref( pyList );

                                return nullptr;
                            }
                        }

                        return pyList;
                    }
                case jpp::e_type::JPP_STRING:
                    {
                        size_t size;
                        const Char * value = jpp::get_string_and_size( _object, &size );

                        PyObject * result = _kernel->string_from_char_size( value, size );

                        return result;
                    }
                case jpp::e_type::JPP_INTEGER:
                    {
                        int64_t value = _object;

                        PyObject * result = _kernel->ptr_integer( value );

                        return result;
                    }
                case jpp::e_type::JPP_REAL:
                    {
                        double value = _object;

                        PyObject * result = _kernel->ptr_double( value );

                        return result;
                    }
                case jpp::e_type::JPP_TRUE:
                    {
                        return _kernel->ret_true();
                    }
                case jpp::e_type::JPP_FALSE:
                    {
                        return _kernel->ret_false();
                    }
                case jpp::e_type::JPP_NULL:
                    {
                        return _kernel->ret_none();
                    }
                }

                _kernel->set_error( pybind::error_type_e::Runtime, "invalid native JSON value type" );

                return nullptr;
            }
            //////////////////////////////////////////////////////////////////////////
            static int appendJSONDump( const Char * _buffer, size_t _size, void * _userData )
            {
                String * output = static_cast<String *>(_userData);

                output->append( _buffer, _size );

                return 0;
            }
            //////////////////////////////////////////////////////////////////////////
            static void recordJSONDecodeError( int32_t _line, int32_t _column, int32_t _position, const Char * _source, const Char * _text, jpp::load_error_code_e _code, void * _userData )
            {
                MENGINE_UNUSED( _source );

                JSONDecodeErrorDesc * error = static_cast<JSONDecodeErrorDesc *>(_userData);

                error->line = _line;
                error->column = _column;
                error->position = _position;
                error->code = _code;
                error->message.assign( _text );
            }
            //////////////////////////////////////////////////////////////////////////
            static bool parseJSONIndent( pybind::kernel_interface * _kernel, PyObject * _value, bool * const _compact, size_t * const _indent )
            {
                if( _kernel->is_none( _value ) == true )
                {
                    *_compact = true;
                    *_indent = 0;

                    return true;
                }

                if( _kernel->bool_check( _value ) == true || (_kernel->int_check( _value ) == false && _kernel->long_check( _value ) == false) )
                {
                    _kernel->set_error( pybind::error_type_e::Type, "indent must be None or an integer" );

                    return false;
                }

                int64_t indent;
                if( _kernel->extract_int64( _value, indent ) == false )
                {
                    _kernel->set_error( pybind::error_type_e::Overflow, "indent is outside signed int64 range" );

                    return false;
                }

                if( indent < 0 )
                {
                    _kernel->set_error( pybind::error_type_e::Value, "indent must be greater than or equal to zero" );

                    return false;
                }

                size_t maxIndent = (StdLimits::numeric_limits<size_t>::max)();

                if( static_cast<uint64_t>(indent) > static_cast<uint64_t>(maxIndent) )
                {
                    _kernel->set_error( pybind::error_type_e::Overflow, "indent is outside platform size range" );

                    return false;
                }

                *_compact = false;
                *_indent = static_cast<size_t>(indent);

                return true;
            }
            //////////////////////////////////////////////////////////////////////////
            static PyObject * encodeJSON( pybind::kernel_interface * _kernel, PyObject * _value, bool _compact, size_t _indent )
            {
                MENGINE_ASSERTION_JSON_CIRCULAR_REFERENCE( _kernel, _value, "circular reference detected in encodeJSON input" );

                jpp::object json;
                if( __pybind_to_jpp( _kernel, _value, &json ) == false )
                {
                    return nullptr;
                }

                String output;
                bool successful = _compact == true
                    ? jpp::dump_compact( json, &appendJSONDump, &output )
                    : jpp::dump( json, _indent, &appendJSONDump, &output );

                if( successful == false )
                {
                    _kernel->set_error( pybind::error_type_e::Runtime, "unable to encode native JSON value" );

                    return nullptr;
                }

                const Char * utf8 = output.data();
                size_t size = output.size();

                PyObject * result = _kernel->string_from_char_size( utf8, size );

                return result;
            }
            //////////////////////////////////////////////////////////////////////////
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * __encode_json( pybind::kernel_interface * _kernel, PyObject * _value, PyObject * _indent )
        {
            bool compact;
            size_t indent;
            if( Detail::parseJSONIndent( _kernel, _indent, &compact, &indent ) == false )
            {
                return nullptr;
            }

            PyObject * result = Detail::encodeJSON( _kernel, _value, compact, indent );

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static PyObject * __decode_json( pybind::kernel_interface * _kernel, PyObject * _text )
        {
            if( _kernel->string_check( _text ) == false && _kernel->unicode_check( _text ) == false )
            {
                _kernel->set_error( pybind::error_type_e::Type, "decodeJSON expects str or unicode" );

                return nullptr;
            }

            PyObject * encodedText;
            const Char * utf8;
            size_t size;
            if( Detail::__get_json_utf8( _kernel, _text, &encodedText, &utf8, &size ) == false )
            {
                _kernel->set_error( pybind::error_type_e::Value, "decodeJSON input is not valid UTF-8" );

                return nullptr;
            }

            Detail::JSONDecodeErrorDesc parseError;
            parseError.line = 0;
            parseError.column = 0;
            parseError.position = 0;
            parseError.code = jpp::load_error_code_e::invalid;

            jpp::object json = jpp::load( utf8, size, jpp::JPP_LOAD_MODE_DECODE_ANY | jpp::JPP_LOAD_MODE_ALLOW_NUL, &Detail::recordJSONDecodeError, &parseError );

            _kernel->xdecref( encodedText );

            if( json.invalid() == true )
            {
                constexpr size_t messageCapacity = 1024;
                Char message[messageCapacity + 1] = {'\0'};
                MENGINE_SNPRINTF( message, messageCapacity, "JSON decode error at line %d column %d: %s"
                    , parseError.line
                    , parseError.column
                    , parseError.message.c_str()
                );

                pybind::error_type_e errorType = parseError.code == jpp::load_error_code_e::numeric_overflow
                    ? pybind::error_type_e::Overflow
                    : pybind::error_type_e::Value;

                _kernel->set_error( errorType, message );

                return nullptr;
            }

            PyObject * result = Detail::__jpp_to_pybind( _kernel, json );

            return result;
        }
        //////////////////////////////////////////////////////////////////////////
        static pybind::object __get_json( pybind::kernel_interface * _kernel, const ResourceJSON * _resource )
        {
            const jpp::object & json = _resource->getJSON();

            PyObject * pyJson = Detail::__jpp_to_pybind( _kernel, json );

            if( pyJson == nullptr )
            {
                pybind::object result = pybind::make_invalid_object_t();

                return result;
            }

            return pybind::object( _kernel, pyJson, pybind::borrowed );
        }
        //////////////////////////////////////////////////////////////////////////
        static pybind::object __load_json_file( pybind::kernel_interface * _kernel, const FileGroupInterfacePtr & _fileGroup, const FilePath & _filePath )
        {
            if( _fileGroup == nullptr )
            {
                _kernel->set_error( pybind::error_type_e::Value, "loadJSONFile requires a valid file group" );

                pybind::object result = pybind::make_invalid_object_t();

                return result;
            }

            jpp::object json = Helper::loadJSONFile( _fileGroup, _filePath, MENGINE_DOCUMENT_PYTHON );

            if( json.invalid() == true )
            {
                _kernel->set_error( pybind::error_type_e::Value, "loadJSONFile could not decode the file" );

                pybind::object result = pybind::make_invalid_object_t();

                return result;
            }

            PyObject * pyJson = Detail::__jpp_to_pybind( _kernel, json );

            if( pyJson == nullptr )
            {
                pybind::object result = pybind::make_invalid_object_t();

                return result;
            }

            return pybind::object( _kernel, pyJson, pybind::borrowed );
        }
        //////////////////////////////////////////////////////////////////////////
    }
    //////////////////////////////////////////////////////////////////////////
    JSONScriptEmbedding::JSONScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    JSONScriptEmbedding::~JSONScriptEmbedding()
    {
    }
    //////////////////////////////////////////////////////////////////////////
    bool JSONScriptEmbedding::embed( pybind::kernel_interface * _kernel )
    {
        pybind::def_function_kernel( _kernel, "encodeJSON", &Helper::__encode_json );
        pybind::def_function_kernel( _kernel, "decodeJSON", &Helper::__decode_json );
        pybind::def_function_kernel( _kernel, "loadJSONFile", &Helper::__load_json_file );

        pybind::interface_<ResourceJSON, pybind::bases<Resource>>( _kernel, "ResourceJSON", false )
            .def_static_kernel( "getJSON", &Helper::__get_json )
            ;

        Helper::registerScriptWrapping<ResourceJSON>( _kernel, MENGINE_DOCUMENT_FACTORABLE );

        return true;
    }
    //////////////////////////////////////////////////////////////////////////
    void JSONScriptEmbedding::eject( pybind::kernel_interface * _kernel )
    {
        _kernel->remove_from_module( "encodeJSON", nullptr );
        _kernel->remove_from_module( "decodeJSON", nullptr );
        _kernel->remove_from_module( "loadJSONFile", nullptr );

        _kernel->remove_scope<ResourceJSON>();

        Helper::unregisterScriptWrapping<ResourceJSON>();
    }
    //////////////////////////////////////////////////////////////////////////
}
