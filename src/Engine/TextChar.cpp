#include "TextChar.h"

#include "Interface/TextServiceInterface.h"

#include "Config/StdAlgorithm.h"
#include "Config/StdIterator.h"

namespace Mengine
{
    //////////////////////////////////////////////////////////////////////////
    namespace Helper
    {
        //////////////////////////////////////////////////////////////////////////
        namespace Detail
        {
            //////////////////////////////////////////////////////////////////////////
            static void appendChunk( VectorTextLineChunks * const _chunks, const TextLineChunk & _chunk )
            {
                if( _chunks->empty() == false )
                {
                    if( _chunk.value.empty() == true )
                    {
                        return;
                    }

                    TextLineChunk & lastChunk = _chunks->back();

                    if( lastChunk.fontId == _chunk.fontId )
                    {
                        lastChunk.value.append( _chunk.value );

                        return;
                    }
                }

                _chunks->emplace_back( _chunk );
            }
            //////////////////////////////////////////////////////////////////////////
            static MENGINE_CONSTEXPR VectorTextLineChunks::size_type TEXT_CHUNK_NPOS = MENGINE_UNKNOWN_SIZE;
            //////////////////////////////////////////////////////////////////////////
        }
        //////////////////////////////////////////////////////////////////////////
        bool makeTextLineChunks( VectorTextLineChunks * const _out, const U32String & _text, const FontInterfacePtr & _baseFont, VectorCacheFonts * const _cacheFonts )
        {
            _cacheFonts->emplace_back( _baseFont );

            auto appendChunk = [_out, _cacheFonts]( const FontInterfacePtr & _font, const Char32 * _chunk, size_t _size )
            {
                VectorCacheFonts::const_iterator it_begin = _cacheFonts->cbegin();
                VectorCacheFonts::const_iterator it_end = _cacheFonts->cend();
                VectorCacheFonts::const_iterator it_found = StdAlgorithm::find( it_begin, it_end, _font );

                ptrdiff_t fontId = StdIterator::distance( it_begin, it_found );

                if( it_found == it_end )
                {
                    _cacheFonts->emplace_back( _font );
                }

                TextLineChunk & chunk = _out->emplace_back();

                chunk.value.assign( _chunk, _size );
                chunk.fontId = (uint32_t)fontId;

                return true;
            };

            if( TEXT_SERVICE()
                ->foreachTextFontChunk( _text, _baseFont, appendChunk ) == false )
            {
                return false;
            }

            return true;
        }
        //////////////////////////////////////////////////////////////////////////
        void substr( VectorTextLineChunks * const _out, const VectorTextLineChunks & _str, VectorTextLineChunks::size_type _offset, VectorTextLineChunks::size_type _size )
        {
            VectorTextLineChunks::const_iterator it_offset = _str.begin();
            StdIterator::advance( it_offset, _offset );

            VectorTextLineChunks::const_iterator it_size = _str.begin();

            if( _size == Detail::TEXT_CHUNK_NPOS )
            {
                it_size = _str.end();
            }
            else
            {
                StdIterator::advance( it_size, _offset + _size );
            }

            _out->insert( _out->begin(), it_offset, it_size );
        }
        //////////////////////////////////////////////////////////////////////////
        void split( VectorTextLineChunks2 * const _lines, const VectorTextLineChunks & _chunks, const VectorU32String & _delims )
        {
            U32String text;

            for( const TextLineChunk & chunk : _chunks )
            {
                text.append( chunk.value );
            }

            VectorTextLineChunks collect;
            size_t begin = 0;
            size_t chunkEnd = 0;

            for( const TextLineChunk & chunk : _chunks )
            {
                size_t chunkBegin = chunkEnd;
                chunkEnd += chunk.value.size();

                size_t index = begin;

                while( index < chunkEnd )
                {
                    size_t delimiterSize = 0;

                    for( const U32String & delimiter : _delims )
                    {
                        size_t size = delimiter.size();

                        if( size <= delimiterSize )
                        {
                            continue;
                        }

                        if( text.compare( index, size, delimiter ) != 0 )
                        {
                            continue;
                        }

                        delimiterSize = size;
                    }

                    if( delimiterSize == 0 )
                    {
                        ++index;

                        continue;
                    }

                    TextLineChunk lineChunk;
                    lineChunk.value = chunk.value.substr( begin - chunkBegin, index - begin );
                    lineChunk.fontId = chunk.fontId;

                    Detail::appendChunk( &collect, lineChunk );

                    _lines->emplace_back( collect );
                    collect.clear();

                    index += delimiterSize;
                    begin = index;
                }

                if( begin > chunkEnd )
                {
                    continue;
                }

                TextLineChunk tailChunk;
                tailChunk.value = chunk.value.substr( begin - chunkBegin );
                tailChunk.fontId = chunk.fontId;

                Detail::appendChunk( &collect, tailChunk );

                begin = chunkEnd;
            }

            if( collect.empty() == false )
            {
                _lines->emplace_back( collect );
            }
        }
        //////////////////////////////////////////////////////////////////////////
    }
};
