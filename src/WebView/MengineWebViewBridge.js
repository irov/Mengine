(() => {
    const maxIdentifierBytes = 128;
    const maxMessageBytes = 1024 * 1024;
    const maxPendingRequests = 128;
    const maxJSONDepth = 256;
    const maxLogLength = 2048;
    const maxLogMessages = 32;
    const encoder = new TextEncoder();
    const invalidJSONText = /[\u0000\uD800-\uDFFF]/u;
    const pending = new Map();
    const safeAreaSides = ['top', 'right', 'bottom', 'left'];
    let sequence = 0;
    let safeArea = null;
    let applicationReady = false;

    // The Apple user script also runs on external pages opened by the application.
    const isGamePage = () => {
        if (location.origin === 'https://mengine.localhost') {
            return true;
        }

        if (location.protocol !== 'mengine:') {
            return false;
        }

        if (location.host !== 'localhost') {
            return false;
        }

        return true;
    };

    const installGameLog = () => {
        if (isGamePage() === false) {
            return;
        }

        const queue = [];
        // Frequent console messages must not displace exceptions.
        const consoleLimit = {credit: maxLogMessages, time: performance.now()};
        const exceptionLimit = {credit: maxLogMessages, time: performance.now()};
        let skipped = 0;
        let writing = false;

        const describe = value => {
            if (value instanceof Error) {
                const title = String(value);

                if (typeof value.stack !== 'string') {
                    return title;
                }

                // Only V8 includes the title in the stack.
                if (value.stack.startsWith(title) === true) {
                    return value.stack;
                }

                return title + '\n' + value.stack;
            }

            if (value === null) {
                return 'null';
            }

            if (typeof value !== 'object') {
                return String(value);
            }

            try {
                return JSON.stringify(value);
            } catch {
                return String(value);
            }
        };

        const flush = () => {
            if (connection.closed === true) {
                return;
            }

            if (connection.generation === null) {
                return;
            }

            const records = queue.splice(0);

            for (const record of records) {
                const json = serialize({kind: 'log', generation: connection.generation, level: record.level, text: record.text});

                try {
                    post(json);
                } catch {
                    // A failed log must not prevent the bridge from becoming ready.
                    ++skipped;
                }
            }
        };

        const write = (level, values) => {
            // Describing a value can call the page code, which can write to the console again.
            if (writing === true) {
                return;
            }

            if (connection.closed === true) {
                return;
            }

            const limit = level === 'exception' ? exceptionLimit : consoleLimit;

            // The queue stays bounded because the credit is not renewed before the connection.
            if (connection.generation !== null) {
                const now = performance.now();
                limit.credit = Math.min(maxLogMessages, limit.credit + (now - limit.time) / 1000);
                limit.time = now;
            }

            if (limit.credit < 1) {
                ++skipped;

                return;
            }

            --limit.credit;
            writing = true;

            try {
                const text = values.map(describe).join(' ').slice(0, maxLogLength).replace(/[\u0000\uD800-\uDFFF]/gu, '\uFFFD');

                if (skipped !== 0) {
                    queue.push({level: 'warning', text: `${skipped} messages skipped`});
                    skipped = 0;
                }

                queue.push({level, text});
            } catch {
                ++skipped;
            } finally {
                writing = false;
            }

            flush();
        };

        for (const [method, level] of [['error', 'error'], ['warn', 'warning']]) {
            const native = console[method].bind(console);

            console[method] = (...values) => {
                native(...values);
                write(level, values);
            };
        }

        window.addEventListener('error', event => {
            const source = `${event.filename}:${event.lineno}:${event.colno}`;
            write('exception', [event.error ?? event.message, source]);
        });

        window.addEventListener('unhandledrejection', event => {
            write('exception', ['unhandled rejection:', event.reason]);
        });

        return flush;
    };

    const installGameInput = () => {
        if (isGamePage() === false) {
            return;
        }

        const applyStyles = () => {
            if (document.head === null) {
                return;
            }

            const style = document.createElement('style');
            style.textContent = `
                html:not([data-mengine-focus-ring="true"]) :focus { outline: none !important; }
                html:not([data-mengine-tap-highlight="true"]) * { -webkit-tap-highlight-color: transparent !important; }
                html:not([data-mengine-touch-callout="true"]),
                html:not([data-mengine-touch-callout="true"]) * { -webkit-touch-callout: none !important; }
                html:not([data-mengine-text-selection="true"]),
                html:not([data-mengine-text-selection="true"]) * { -webkit-user-select: none !important; user-select: none !important; }
                html:not([data-mengine-drag-drop="true"]) * { -webkit-user-drag: none !important; }
                html:not([data-mengine-zoom="true"]) { touch-action: pan-x pan-y; }
            `;
            document.head.appendChild(style);
        };
        document.addEventListener('DOMContentLoaded', applyStyles, {once: true});

        const isEnabled = feature => {
            const attribute = 'data-mengine-' + feature;
            const value = document.documentElement?.getAttribute(attribute);

            if (value !== 'true') {
                return false;
            }

            return true;
        };

        // Cancel only the browser action. Games still receive key and pointer events.
        const prevent = (event, feature) => {
            if (isEnabled(feature) === true) {
                return;
            }

            event.preventDefault();
        };

        const actions = {
            selectstart: 'text-selection',
            contextmenu: 'context-menu',
            dragstart: 'drag-drop',
            dragover: 'drag-drop',
            drop: 'drag-drop',
            copy: 'clipboard',
            cut: 'clipboard',
            paste: 'clipboard',
            gesturestart: 'zoom'
        };

        const entries = Object.entries(actions);

        for (const [type, feature] of entries) {
            window.addEventListener(type, event => {
                prevent(event, feature);
            }, true);
        }

        // Text controls can have a range even when Selection.isCollapsed is true.
        const collapseSelection = () => {
            const selection = document.getSelection();
            if (selection?.type !== 'Range') {
                return;
            }

            if (isEnabled('text-selection') === true) {
                return;
            }

            selection.modify('move', 'forward', 'character');
        };
        document.addEventListener('selectionchange', collapseSelection, true);
        // WebKit can select the field value after focusin without a selectionchange.
        document.addEventListener('focusin', () => {
            queueMicrotask(collapseSelection);
        }, true);

        window.addEventListener('wheel', event => {
            if (event.ctrlKey === false) {
                return;
            }

            prevent(event, 'zoom');
        }, {capture: true, passive: false});

        const navigation = ['Tab', 'ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'PageUp', 'PageDown', 'Home', 'End'];
        const commands = {
            KeyA: 'text-selection', KeyC: 'clipboard', KeyX: 'clipboard', KeyV: 'clipboard',
            Equal: 'zoom', Minus: 'zoom', Digit0: 'zoom', NumpadAdd: 'zoom', NumpadSubtract: 'zoom'
        };

        window.addEventListener('keydown', event => {
            if (event.isComposing === true) {
                return;
            }

            const command = commands[event.code] ?? 'shortcuts';

            if (event.ctrlKey === true) {
                prevent(event, command);

                return;
            }

            if (event.metaKey === true) {
                prevent(event, command);

                return;
            }

            if (event.key === 'ContextMenu') {
                prevent(event, 'context-menu');

                return;
            }

            if (event.key === 'F10') {
                const feature = event.shiftKey === true ? 'context-menu' : 'shortcuts';
                prevent(event, feature);

                return;
            }

            if (event.altKey === true) {
                prevent(event, 'shortcuts');

                return;
            }

            if (/^(Shift|Escape|F\d+|Browser\w+)$/.test(event.key) === true) {
                prevent(event, 'shortcuts');

                return;
            }

            if (navigation.includes(event.key) === true) {
                prevent(event, 'keyboard-navigation');

                return;
            }

            if (event.target.matches?.(':read-write') === true) {
                if (event.key !== 'Enter') {
                    return;
                }

                if (event.target.tagName !== 'INPUT') {
                    return;
                }
            }

            if (event.key === 'Backspace') {
                prevent(event, 'keyboard-navigation');

                return;
            }

            switch (event.key) {
                case 'Enter':
                case ' ':
                    prevent(event, 'keyboard-activation');
                    break;
            }
        }, true);

        if (!window.mengine && !window.webkit?.messageHandlers?.mengine) {
            return;
        }

        // The native text loupe can appear before the page receives a selection event.
        const updateNativeInput = () => {
            if (connection.closed === true) {
                return;
            }

            if (connection.generation === null) {
                return;
            }

            const json = serialize({
                kind: 'gameInput',
                generation: connection.generation,
                textSelection: isEnabled('text-selection'),
                contextMenu: isEnabled('context-menu')
            });
            post(json);
        };
        document.addEventListener('DOMContentLoaded', () => {
            const observer = new MutationObserver(updateNativeInput);
            observer.observe(document.documentElement, {
                attributeFilter: ['data-mengine-text-selection', 'data-mengine-context-menu']
            });
            updateNativeInput();
        }, {once: true});

        return updateNativeInput;
    };

    const createConnection = () => {
        const state = {generation: null, closed: false, persisted: false};
        state.ready = new Promise((resolve, reject) => {
            state.resolve = resolve;
            state.reject = reject;
        });
        state.ready.catch(() => undefined);

        return state;
    };
    let connection = createConnection();

    const closeConnection = persisted => {
        const state = connection;

        if (state.closed === true) {
            return;
        }

        state.closed = true;
        state.persisted = persisted;
        const error = new Error('document_closed');
        state.reject(error);
        state.ready = Promise.reject(error);
        state.ready.catch(() => undefined);

        for (const request of pending.values()) {
            request.reject(error);
        }

        pending.clear();
        safeArea = null;
    };

    const validateJSONText = value => {
        if (invalidJSONText.test(value) === true) {
            throw new TypeError('invalid bridge request');
        }
    };

    const serialize = value => {
        const parents = [];
        const json = JSON.stringify(value, function (key, member) {
            validateJSONText(key);

            if (typeof member === 'string') {
                validateJSONText(member);
            }

            while (parents.length !== 0) {
                if (parents[parents.length - 1] === this) {
                    break;
                }

                parents.pop();
            }

            if (parents.length >= maxJSONDepth) {
                throw new RangeError('bridge message is too deeply nested');
            }

            if (member === null) {
                return member;
            }

            if (typeof member !== 'object') {
                return member;
            }

            parents.push(member);

            return member;
        });

        if (typeof json !== 'string') {
            throw new TypeError('invalid bridge request');
        }

        const bytes = encoder.encode(json);

        if (bytes.length > maxMessageBytes) {
            throw new RangeError('bridge message is too large');
        }

        return json;
    };

    const post = json => {
        if (window.mengine) {
            window.mengine.postMessage(json);

            return;
        }

        if (window.chrome?.webview) {
            window.chrome.webview.postMessage(json);

            return;
        }

        window.webkit.messageHandlers.mengine.postMessage(json);
    };

    const applySafeArea = () => {
        const root = document.documentElement;
        if (root === null) {
            return;
        }

        let scale = 0;

        if (safeArea !== null) {
            const viewportWidth = window.visualViewport?.width || window.innerWidth;

            if (Number.isFinite(viewportWidth) === false) {
                return;
            }

            if (viewportWidth <= 0) {
                return;
            }

            scale = viewportWidth / safeArea.width;
        }

        for (const side of safeAreaSides) {
            const nativeValue = `env(safe-area-inset-${side}, 0px)`;
            const value = safeArea === null
                ? nativeValue
                : `max(${nativeValue}, ${safeArea[side] * scale}px)`;
            const propertyName = `--mengine-safe-area-inset-${side}`;
            root.style.setProperty(propertyName, value);
        }
    };

    const bridge = {
        get ready() {
            return connection.ready;
        },
        connect(value) {
            if (typeof value !== 'string') {
                throw new TypeError('invalid bridge generation');
            }

            if (value.length === 0) {
                throw new TypeError('invalid bridge generation');
            }

            if (connection.closed === true) {
                if (connection.persisted === false) {
                    return;
                }

                connection = createConnection();
            }

            if (connection.generation !== null) {
                if (connection.generation !== value) {
                    closeConnection(false);
                    connection = createConnection();
                }
            }

            const state = connection;
            const json = serialize({kind: 'ready', generation: value});
            post(json);

            if (state.closed === true) {
                return;
            }

            state.generation = value;
            flushGameLog?.();
            updateNativeInput?.();
            state.resolve();

            if (applicationReady === false) {
                return;
            }

            const appReadyJSON = serialize({kind: 'appReady', generation: value});
            post(appReadyJSON);
        },
        async call(method, args = {}) {
            const state = connection;

            if (state.closed === true) {
                throw new Error('document_closed');
            }

            if (typeof method !== 'string') {
                throw new TypeError('invalid bridge request');
            }

            if (method.length === 0) {
                throw new TypeError('invalid bridge request');
            }

            validateJSONText(method);
            const methodBytes = encoder.encode(method);

            if (methodBytes.length > maxIdentifierBytes) {
                throw new TypeError('invalid bridge request');
            }

            const argumentsJSON = serialize(args);
            const argumentsValue = JSON.parse(argumentsJSON);

            if (argumentsValue === null) {
                throw new TypeError('invalid bridge request');
            }

            if (typeof argumentsValue !== 'object') {
                throw new TypeError('invalid bridge request');
            }

            if (Array.isArray(argumentsValue) === true) {
                throw new TypeError('invalid bridge request');
            }

            await state.ready;

            if (state.closed === true) {
                throw new Error('document_closed');
            }

            if (pending.size >= maxPendingRequests) {
                throw new Error('too many pending bridge requests');
            }

            const requestSequence = ++sequence;
            const id = String(requestSequence);
            const json = serialize({kind: 'request', generation: state.generation, id, method, arguments: argumentsValue});
            const promise = new Promise((resolve, reject) => {
                pending.set(id, {resolve, reject});

                try {
                    post(json);
                } catch (error) {
                    pending.delete(id);
                    reject(error);
                }
            });

            return promise;
        },
        async appReady() {
            const state = connection;
            await state.ready;

            if (state.closed === true) {
                throw new Error('document_closed');
            }

            applicationReady = true;
            const json = serialize({kind: 'appReady', generation: state.generation});
            post(json);
        },
        receive(message) {
            if (connection.closed === true) {
                return;
            }

            if (message === null) {
                return;
            }

            if (typeof message !== 'object') {
                return;
            }

            if (connection.generation === null) {
                return;
            }

            if (message.generation !== connection.generation) {
                return;
            }

            if (message.kind === 'response') {
                const request = pending.get(message.id);

                if (request === undefined) {
                    return;
                }

                pending.delete(message.id);

                if (message.error) {
                    const error = new Error(message.error);
                    request.reject(error);

                    return;
                }

                request.resolve(message.result);

                return;
            }

            if (message.kind === 'safeArea') {
                const values = [message.top, message.right, message.bottom, message.left];

                if (Number.isFinite(message.width) === false) {
                    return;
                }

                if (message.width <= 0) {
                    return;
                }

                const invalidValue = values.some(value => {
                    if (Number.isFinite(value) === false) {
                        return true;
                    }

                    if (value < 0) {
                        return true;
                    }

                    return false;
                });

                if (invalidValue === true) {
                    return;
                }

                safeArea = {
                    width: message.width,
                    top: message.top,
                    right: message.right,
                    bottom: message.bottom,
                    left: message.left
                };
                applySafeArea();

                return;
            }

            const event = new CustomEvent('mengine-message', {detail: message});
            window.dispatchEvent(event);
        }
    };
    const api = Object.freeze(bridge);
    Object.defineProperty(window, 'Mengine', {value: api});
    const flushGameLog = installGameLog();
    const updateNativeInput = installGameInput();
    applySafeArea();
    document.addEventListener('DOMContentLoaded', applySafeArea, {once: true});
    window.addEventListener('resize', applySafeArea);
    window.visualViewport?.addEventListener('resize', applySafeArea);

    if (window.chrome?.webview) {
        window.chrome.webview.addEventListener('message', event => {
            bridge.receive(event.data);
        });
    }

    window.addEventListener('pagehide', event => {
        closeConnection(event.persisted === true);
    });

    window.addEventListener('pageshow', event => {
        if (event.persisted !== true) {
            return;
        }

        if (connection.closed === true) {
            connection = createConnection();
        }

        applySafeArea();
        const json = serialize({kind: 'connect', generation: connection.generation});
        post(json);
    });

    const json = serialize({kind: 'connect', generation: connection.generation});
    post(json);
})();
