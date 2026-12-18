Module.preRun = Module.preRun || [];
Module.preRun.push( function()
{
    FS.mkdirTree( '/user' );
} );
