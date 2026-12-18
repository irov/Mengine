addToLibrary( {
    $mengineYouTube: {
        listeners: [],
        resumed: null,
        resume: null,
        dataRequests: null,
    },

    mengineYouTubeSubscribe__deps: [ '$mengineYouTube' ],
    mengineYouTubeSubscribe: function( user, pause, audio )
    {
        var setAudio = function( enabled )
        {
            {{{ makeDynCall( 'vi', 'audio' ) }}}( enabled );
        };

        mengineYouTube.listeners.push( ytgame.system.onPause( function()
        {
            if( mengineYouTube.resumed !== null )
            {
                return;
            }

            var canvas = Module['canvas'];
            var inert = canvas.inert;
            mengineYouTube.resumed = new Promise( function( resolve )
            {
                mengineYouTube.resume = function()
                {
                    canvas.inert = inert;
                    mengineYouTube.resumed = null;
                    mengineYouTube.resume = null;
                    resolve();
                };
            } );
            canvas.inert = true;
            {{{ makeDynCall( 'vii', 'pause' ) }}}( user, true );
        } ) );
        mengineYouTube.listeners.push( ytgame.system.onResume( function()
        {
            if( mengineYouTube.resumed === null )
            {
                return;
            }

            mengineYouTube.resume();
            {{{ makeDynCall( 'vii', 'pause' ) }}}( user, false );
        } ) );
        mengineYouTube.listeners.push( ytgame.system.onAudioEnabledChange( setAudio ) );
        setAudio( ytgame.system.isAudioEnabled() );
    },

    mengineYouTubeUnsubscribe__deps: [ '$mengineYouTube' ],
    mengineYouTubeUnsubscribe: function()
    {
        for( var unsubscribe of mengineYouTube.listeners )
        {
            unsubscribe();
        }

        mengineYouTube.listeners.length = 0;

        if( mengineYouTube.resumed !== null )
        {
            mengineYouTube.resume();
        }
    },

    mengineYouTubeSetDataRequestsEnabled__deps: [ '$mengineYouTube' ],
    mengineYouTubeSetDataRequestsEnabled: function( enabled )
    {
        var requests = mengineYouTube.dataRequests;
        mengineYouTube.dataRequests = enabled ? new Map() : null;

        if( requests === null )
        {
            return;
        }

        for( var complete of requests.values() )
        {
            complete( null );
        }
    },

    mengineYouTubeCancelDataRequest__deps: [ '$mengineYouTube' ],
    mengineYouTubeCancelDataRequest: function( requestId )
    {
        var requests = mengineYouTube.dataRequests;

        if( requests === null )
        {
            return;
        }

        var complete = requests.get( requestId );

        if( complete !== undefined )
        {
            complete( null );
        }
    },

    $mengineYouTubeRequestData__deps: [ '$mengineYouTube', '$stringToNewUTF8', 'free' ],
    $mengineYouTubeRequestData: function( requestId, context, callback, cleanup, method, request )
    {
        var requests = mengineYouTube.dataRequests;

        var complete = function( data )
        {
            if( requests !== null && requests.get( requestId ) === complete )
            {
                requests.delete( requestId );
            }

            if( context === 0 )
            {
                return;
            }

            var pointer = 0;

            try
            {
                if( typeof data === 'string' && data.includes( '\0' ) === false )
                {
                    pointer = stringToNewUTF8( data );
                }

                {{{ makeDynCall( 'vpip', 'callback' ) }}}( context, requestId, pointer );
            }
            finally
            {
                _free( pointer );
                {{{ makeDynCall( 'vp', 'cleanup' ) }}}( context );
            }
        };

        if( requests === null || requests.has( requestId ) )
        {
            complete( null );
            return;
        }

        var finish = function( data )
        {
            // A cancelled request can still settle, even after its ID is reused.
            if( requests.get( requestId ) !== complete )
            {
                return;
            }

            if( mengineYouTube.resumed !== null )
            {
                mengineYouTube.resumed.then( function()
                {
                    finish( data );
                } );
                return;
            }

            complete( data );
        };

        requests.set( requestId, complete );

        Promise.resolve().then( function()
        {
            if( requests.get( requestId ) !== complete )
            {
                return;
            }

            return request();
        } ).then( finish, function( error )
        {
            err( 'YouTube ' + method + ': ' + error );
            finish( null );
        } );
    },

    mengineYouTubeLoadData__deps: [ '$mengineYouTubeRequestData' ],
    mengineYouTubeLoadData: function( requestId, context, callback, cleanup )
    {
        mengineYouTubeRequestData( requestId, context, callback, cleanup, 'loadData', function()
        {
            return ytgame.game.loadData();
        } );
    },

    mengineYouTubeSaveData__deps: [ '$mengineYouTubeRequestData', '$UTF8ToString' ],
    mengineYouTubeSaveData: function( requestId, pointer, context, callback, cleanup )
    {
        var data = UTF8ToString( pointer );

        mengineYouTubeRequestData( requestId, context, callback, cleanup, 'saveData', function()
        {
            return Promise.resolve( ytgame.game.saveData( data ) ).then( function()
            {
                return '';
            } );
        } );
    },

    mengineYouTubeSendScore: function( score )
    {
        Promise.resolve().then( function()
        {
            return ytgame.engagement.sendScore( { value: score } );
        } ).catch( function( error )
        {
            err( 'YouTube sendScore: ' + error );
        } );
    },

    mengineYouTubeGameReady: function()
    {
        ytgame.game.gameReady();
    }
} );
