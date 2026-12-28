// Starts the game of the page: the WebAssembly build where the browser runs it, the JavaScript build elsewhere, or the
// one the address asks for (?build=js or ?build=wasm). The other arguments of the address are those of the game.
(function() {
    'use strict';

    // The smallest module with a structure: only a browser with the garbage collection of WebAssembly accepts it.
    const PROBE = new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0]);

    function script(source) {
        return new Promise(function(resolve, reject) {
            const element = document.createElement('script');
            element.src = source;
            element.onload = resolve;
            element.onerror = function() {
                reject(new Error('Not given by the server: ' + source));
            };
            document.head.appendChild(element);
        });
    }

    async function start() {
        const parameters = new URLSearchParams(location.search);
        const supported = typeof WebAssembly === 'object' && WebAssembly.validate(PROBE);
        const build = parameters.get('build') || (supported ? 'wasm' : 'js');
        const game = parameters.getAll('arg');
        document.documentElement.dataset.build = build;
        if (build === 'wasm') {
            await script('game.wasm-runtime.js');
            const module = await TeaVM.wasmGC.load('game.wasm');
            await module.exports.main(game);
        } else {
            await script('game.js');
            main(game);
        }
    }

    start().catch(function(error) {
        console.error(error);
        const text = document.createElement('p');
        text.id = 'error';
        text.textContent = 'The game could not start: ' + error.message;
        document.body.appendChild(text);
    });
})();
