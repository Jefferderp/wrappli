// Only the missing audio-input path. Do not spoof isSecureContext or change a native implementation.
(() => {
    const port = window.wrappliHttpMic;
    if (!port || top !== window || location.protocol !== 'http:' || isSecureContext ||
        navigator.mediaDevices || document.featurePolicy?.allowsFeature('microphone') === false) return;

    let live;
    function end(name, notify) {
        const s = live;
        if (!s) return;
        live = null;
        clearTimeout(s.timeout);
        if (notify) port.postMessage('stop');
        s.stop();
        s.ctx.close().catch(() => {});
        if (s.ready) s.track.dispatchEvent(new Event('ended'));
        else s.reject(new DOMException(name, name));
    }
    addEventListener('pagehide', () => end('AbortError', true));
    port.onmessage = ({data}) => {
        const s = live;
        if (!s) return;
        if (!data.startsWith(':')) return end(data, false);
        if (s.track.readyState === 'ended') return end('AbortError', true);
        port.postMessage('ack');
        // 40 ms PCM16LE chunks. Web Audio resamples to the device output rate.
        const raw = atob(data.slice(1));
        const buf = s.ctx.createBuffer(1, raw.length / 2, 48000);
        const out = buf.getChannelData(0);
        for (let i = 0; i < out.length; ++i) {
            const v = raw.charCodeAt(2*i) | raw.charCodeAt(2*i+1) << 8;
            out[i] = (v << 16 >> 16) / 32768;
        }
        const now = s.ctx.currentTime;
        if (s.next > now + 0.3) return;
        const src = s.ctx.createBufferSource();
        src.buffer = buf;
        src.connect(s.dest);
        if (s.next <= now) s.next = now + 0.08;
        src.start(s.next);
        s.next += buf.duration;
        if (!s.ready && s.ctx.state === 'running') {
            clearTimeout(s.timeout);
            s.ready = true;
            s.resolve(s.dest.stream);
        } else if (!s.ready && !s.timeout) {
            s.timeout = setTimeout(() => end('NotReadableError', true), 3000);
        }
    };
    const devices = new EventTarget();
    devices.enumerateDevices = async () => [{kind:'audioinput',deviceId:'default',groupId:'',label:''}];
    devices.getSupportedConstraints = () => ({});
    devices.getUserMedia = async ({audio, video} = {}) => {
        if (!audio || video) throw new DOMException('Audio only', 'NotSupportedError');
        if (live) throw new DOMException('Already in use', 'NotReadableError');
        if (document.hidden) throw new DOMException('Not visible', 'NotAllowedError');
        const ctx = new AudioContext();
        // Start from the original click, before Android's permission UI consumes activation.
        ctx.resume().catch(() => { if (live?.ctx === ctx) end('AbortError', true); });
        const dest = ctx.createMediaStreamDestination();
        const track = dest.stream.getAudioTracks()[0];
        const stop = track.stop.bind(track);
        track.stop = () => { if (live?.track === track) end('AbortError', true); };
        return new Promise((resolve, reject) => {
            live = {ctx, dest, track, stop, resolve, reject, next:0};
            port.postMessage('start');
        });
    };
    Object.defineProperty(navigator, 'mediaDevices', { value: devices, configurable: true });
})();
