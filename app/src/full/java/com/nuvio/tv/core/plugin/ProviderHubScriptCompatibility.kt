package com.nuvio.tv.core.plugin

/** Web APIs expected by the Hub's browser-oriented CommonJS bundles. */
internal val PROVIDER_HUB_SCRIPT_COMPATIBILITY = """
    globalThis.Headers = class {
        constructor(input) {
            this.values = Object.create(null);
            if (!input) return;
            if (typeof input.entries === "function" && !Array.isArray(input)) {
                for (const [key, value] of input.entries()) this.set(key, value);
            } else {
                for (const [key, value] of Array.isArray(input) ? input : Object.entries(input)) {
                    this.set(key, value);
                }
            }
        }
        set(key, value) { this.values[String(key).toLowerCase()] = String(value); }
        get(key) { return this.values[String(key).toLowerCase()] ?? null; }
        has(key) { return this.get(key) !== null; }
        delete(key) { delete this.values[String(key).toLowerCase()]; }
        append(key, value) {
            const previous = this.get(key);
            this.set(key, previous === null ? value : previous + ", " + value);
        }
        entries() { return Object.entries(this.values)[Symbol.iterator](); }
        [Symbol.iterator]() { return this.entries(); }
        forEach(fn) { for (const [key, value] of this) fn(value, key, this); }
        toJSON() { return this.values; }
    };

    globalThis.TextEncoder = class {
        encode(text = "") {
            return __fetch_base64_to_bytes(__hub_encode_utf8(String(text)));
        }
    };
    globalThis.TextDecoder = class {
        decode(bytes = new Uint8Array()) {
            const input = ArrayBuffer.isView(bytes)
                ? new Uint8Array(bytes.buffer, bytes.byteOffset, bytes.byteLength)
                : new Uint8Array(bytes);
            return __hub_decode_utf8(__fetch_bytes_to_base64(input));
        }
    };

    const hubTimers = new Set();
    let hubTimerId = 0;
    globalThis.setTimeout = function(callback, delay, ...args) {
        const id = ++hubTimerId;
        hubTimers.add(id);
        __hub_delay(delay || 0).then(() => {
            if (hubTimers.delete(id)) callback(...args);
        });
        return id;
    };
    globalThis.clearTimeout = function(id) { hubTimers.delete(id); };

    // The native bridge already buffers a bounded body. Expose it to scripts
    // that use the Fetch reader API (including the Seanime adapter).
    const bufferedFetch = fetch;
    fetch = async function(url, options) {
        const response = await bufferedFetch(String(url), options);
        let consumed = false;
        const cancel = async () => { consumed = true; };
        response.body = {
            cancel,
            getReader() {
                return {
                    async read() {
                        if (consumed) return { done: true };
                        consumed = true;
                        const value = new Uint8Array(await response.arrayBuffer());
                        return value.length ? { value, done: false } : { done: true };
                    },
                    cancel,
                    releaseLock() {}
                };
            }
        };
        return response;
    };

    const originalRequire = require;
    require = function(name) {
        if (name !== "axios") return originalRequire(name);

        function create(defaults = {}) {
            async function request(url, options) {
                const config = { ...defaults, ...(typeof url === "string" ? { ...options, url } : url) };
                const headers = new Headers(defaults.headers);
                new Headers(config.headers).forEach((value, key) => headers.set(key, value));
                let target = config.baseURL ? new URL(config.url, config.baseURL).toString() : config.url;
                if (config.params) {
                    const query = new URLSearchParams(config.params).toString();
                    if (query) target += (target.includes("?") ? "&" : "?") + query;
                }
                let body = config.data;
                if (body && typeof body === "object" && !ArrayBuffer.isView(body) && !(body instanceof ArrayBuffer)) {
                    if (!headers.has("content-type")) headers.set("content-type", "application/json");
                    body = JSON.stringify(body);
                }
                const raw = await fetch(target, {
                    method: config.method || "GET",
                    headers: Object.fromEntries(headers),
                    body,
                    signal: config.signal,
                    redirect: config.maxRedirects === 0 ? "manual" : "follow"
                });
                let data = config.responseType === "arraybuffer" ? await raw.arrayBuffer() : await raw.text();
                if (typeof data === "string" && config.responseType !== "text") {
                    try { data = JSON.parse(data); } catch (_) {}
                }
                const response = { data, status: raw.status, statusText: raw.statusText, headers: raw.headers, config };
                if (config.validateStatus ? !config.validateStatus(raw.status) : !raw.ok) {
                    const error = new Error("Request failed with status code " + raw.status);
                    error.response = response;
                    throw error;
                }
                return response;
            }
            request.request = request;
            request.create = create;
            request.default = request;
            for (const method of ["get", "delete", "head"]) {
                request[method] = (url, config) => request(url, { ...config, method });
            }
            for (const method of ["post", "put", "patch"]) {
                request[method] = (url, data, config) => request(url, { ...config, method, data });
            }
            return request;
        }
        return create();
    };
""".trimIndent()
