Module.preRun = Module.preRun || [];
Module.preRun.push( function()
{
    // The default Emscripten environment reads navigator.language, even if ENV.LANG is set.
    addRunDependency( 'youtube-language' );
    Promise.resolve().then( function()
    {
        return ytgame.system.getLanguage();
    } ).catch( function( error )
    {
        err( 'YouTube getLanguage: ' + error );
        return 'en';
    } ).then( function( language )
    {
        getEnvStrings.strings = [ 'HOME=/home/web_user', 'PWD=/', 'PATH=/', 'LANG=' + language ];
        removeRunDependency( 'youtube-language' );
    } );
} );
