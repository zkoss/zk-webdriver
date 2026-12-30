/* Waits until the page has nothing left to do, in one asynchronous script. page-work.js has recorded the page.
 * arguments: the fixed wait (ms) this check replaces, the longest time (ms) for this call, whether the page is
 * still connecting, whether to include jQuery animations, and the callback of WebDriver.
 * result: [state, reason, ms since ZK was last processing]
 *   idle      nothing is running and nothing is scheduled within the fixed wait
 *   fixed     something else than ZK's processing is still pending, but it has been waited for long enough
 *   unsettled the same at the end of the longest time, because short requests keep coming
 *   busy      ZK is still processing at the end of the longest time */
var fixed = arguments[0], longest = arguments[1], connecting = arguments[2], animation = arguments[3],
	callback = arguments[arguments.length - 1], recorded = window.__zkPageWork,
	setTimer = recorded ? recorded.setTimeout : window.setTimeout,
	requestFrame = recorded ? recorded.requestFrame : window.requestAnimationFrame,
	// quiet: when ZK was last processing; since: when it began to; soft: how long only other work was pending
	start = Date.now(), last = start, quiet = start, since = 0, soft = 0, idle = 0;

function processing(win) {
	if (win.zAu && win.zAu.processing()) return 'request';
	var state = win.mobx && win.mobx._getGlobalState && win.mobx._getGlobalState();
	return state && state.isRunningReactions ? 'mobx' : '';
}

function busy() {
	if (connecting) return !window.zk || zk.loading ? 'loading' : '';
	return processing(window) || (animation && window.jq && jq.timers.length ? 'animation' : '');
}

// this window, the top window, and all frames in them that the page may access
function windows() {
	var found = [];
	function add(win) {
		try {
			if (!win.document || found.indexOf(win) >= 0) return;
		} catch (e) {
			return; // of another origin
		}
		found.push(win);
		for (var i = 0; i < win.frames.length; i++) add(win.frames[i]);
	}
	add(window);
	add(top);
	return found;
}

function pending(deadline) {
	if (!recorded) return 'page not recorded from its start';
	var reason = '';
	windows().some(function (win) { return reason = pendingIn(win, deadline); });
	return reason;
}

function pendingIn(win, deadline) {
	var doc = win.document, work = win.__zkPageWork, zk = win.zk, jq = win.jq;
	if (doc.readyState !== 'complete' || (work && work.leaving)) return 'page';
	if (zk && zk.loading) return 'loading';
	if ((connecting || win !== window) && processing(win)) return processing(win);
	if (queued(win)) return 'queued request';
	if (win.zWs && win.zWs.webSocketEndPoint) return 'websocket';
	if (work) {
		if (work.document !== doc) work.watch();
		if (work.requests > 0) return 'other request';
		if (Array.from(work.timers.values()).some(function (it) { return it.due < deadline && !ticked(it); })) return 'timer';
		if (work.frames.size) return 'animation frame';
		if (Array.from(doc.scripts).some(function (it) { return loadingScript(it) && !work.loaded.has(it); })) return 'script';
		if (Array.from(doc.querySelectorAll('link[rel~=stylesheet]')).some(function (it) {
			return it.href && !it.disabled && !it.sheet && !work.loaded.has(it);
		})) return 'style sheet';
	}
	if (jq && jq.timers && jq.timers.length) return 'animation';
	if (doc.getAnimations && doc.getAnimations().some(function (it) {
		var timing = it.effect && it.effect.getComputedTiming();
		return it.playState === 'running' && timing && isFinite(timing.endTime);
	})) return 'css animation';
	if (doc.fonts && doc.fonts.status === 'loading') return 'font';
	if (Array.from(doc.images).some(function (it) { return !it.complete && it.loading !== 'lazy'; })) return 'image';
	if (Array.from(doc.getElementsByTagName('iframe')).some(loadingFrame)) return 'iframe';
	return '';
}

function queued(win) {
	var desktops = win.zAu && win.zk && win.zk.Desktop && win.zk.Desktop.all;
	return Object.keys(desktops || {}).some(function (id) {
		return (desktops[id]._aureqs || []).some(function (req) { return !(req.opts && req.opts.defer); });
	});
}

// one tick of a repeating timer is enough, unless it is so quick that its ticks are the steps of an animation
function ticked(timer) {
	return timer.repeats && timer.delay >= 250 && timer.fired >= start;
}

function loadingScript(script) {
	return script.src && !script.noModule && (!script.type || /javascript|module/.test(script.type));
}

function loadingFrame(frame) {
	try {
		var doc = frame.contentDocument;
		return !!doc && doc.URL === 'about:blank' && !!frame.src && !/^(about|javascript):/.test(frame.src);
	} catch (e) {
		return false;
	}
}

// two frames, so that the scroll, resize or focus event an action caused has reached its listener;
// a page in the background draws no frame
function afterFrames(next) {
	var called = false;
	function once() {
		if (!called) {
			called = true;
			next();
		}
	}
	requestFrame.call(window, function () { requestFrame.call(window, once); });
	setTimer.call(window, once, 100);
}

function check() {
	var now = Date.now(), reason, processingNow = false;
	function end(state) { callback([state, reason, now - quiet]); }
	try {
		reason = busy();
		processingNow = !!reason;
		if (!reason) reason = pending(quiet + fixed);
	} catch (e) {
		reason = 'error in the page: ' + e;
	}
	if (processingNow) {
		since = since || now;
		quiet = now;
		if (now - start >= longest && now - since >= Math.min(fixed, longest)) return end('busy');
	} else {
		since = 0;
		soft += now - last;
		if (reason && (now - quiet >= fixed || soft >= 2 * fixed)) return end('fixed');
		if (reason && now - start >= Math.max(longest, fixed)) return end('unsettled');
	}
	last = now;
	idle = reason ? 0 : idle + 1;
	if (idle === 2) return end('idle');
	if (idle) afterFrames(check);
	else setTimer.call(window, check, 5);
}
afterFrames(check);
