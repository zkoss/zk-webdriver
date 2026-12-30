/* Records the work a page has scheduled but not finished, for idle-wait.js. It must run before the scripts of the page.
 * timers: {due, delay, repeats, fired} by ID, in ms since the epoch. The callbacks of the page are passed on untouched:
 * a second timer or frame, requested right after each one and so called right after it, updates the record. */
(function () {
	if (window.__zkPageWork) return;
	var setTimer = window.setTimeout, setRepeat = window.setInterval,
		clearTimer = window.clearTimeout, clearRepeat = window.clearInterval,
		requestFrame = window.requestAnimationFrame, cancelFrame = window.cancelAnimationFrame,
		bookmark = false,
		work = window.__zkPageWork = {setTimeout: setTimer, requestFrame: requestFrame,
			timers: new Map(), frames: new Set(), requests: 0, loaded: new WeakSet(), leaving: false};

	window.setTimeout = function (handler, delay) {
		var id = setTimer.apply(window, arguments);
		delay = Math.max(+delay || 0, 0);
		// zk.procDelay only decides when to show the "Processing" prompt
		if (window.zk && delay > 0 && delay === zk.procDelay) return id;
		work.timers.set(id, {due: Date.now() + delay});
		setTimer.call(window, function () { work.timers.delete(id); }, delay);
		return id;
	};
	window.setInterval = function (handler, delay) {
		var id = setRepeat.apply(window, arguments), timer, updater;
		delay = Math.max(+delay || 0, 0);
		// ZK looks at the bookmark this often on every page
		if (delay === 250 && !bookmark) {
			bookmark = true;
			return id;
		}
		timer = {due: Date.now() + delay, delay: delay, repeats: true, fired: 0};
		work.timers.set(id, timer);
		updater = setRepeat.call(window, function () {
			if (work.timers.get(id) !== timer) return clearRepeat.call(window, updater);
			timer.fired = Date.now();
			timer.due = timer.fired + delay;
		}, delay);
		return id;
	};
	// the browser lets either function clear both kinds
	[['clearTimeout', clearTimer], ['clearInterval', clearRepeat]].forEach(function (it) {
		window[it[0]] = function (id) {
			work.timers.delete(+id);
			return it[1].call(window, id);
		};
	});
	window.requestAnimationFrame = function (callback) {
		var id = requestFrame.call(window, callback);
		work.frames.add(id);
		requestFrame.call(window, function () { work.frames.delete(id); });
		return id;
	};
	window.cancelAnimationFrame = function (id) {
		work.frames.delete(id);
		return cancelFrame.call(window, id);
	};

	var send = XMLHttpRequest.prototype.send, fetch = window.fetch;
	function ended() { work.requests--; }
	XMLHttpRequest.prototype.send = function () {
		var result = send.apply(this, arguments);
		if (this.readyState !== 4) { // 4: a synchronous request, already done
			work.requests++;
			this.addEventListener('loadend', ended, {once: true});
		}
		return result;
	};
	if (fetch)
		window.fetch = function () {
			var result = fetch.apply(window, arguments);
			work.requests++;
			// the derived promise, so that a rejection the page does not handle is still reported
			return result.then(function (response) {
				ended();
				return response;
			}, function (error) {
				ended();
				throw error;
			});
		};

	// scripts and style sheets; idle-wait.js calls it again for an iframe, which keeps its window but not its first document
	work.watch = function () {
		work.document = document;
		Array.from(document.scripts).forEach(function (script) { work.loaded.add(script); });
		['load', 'error'].forEach(function (type) {
			document.addEventListener(type, function (event) { work.loaded.add(event.target); }, true);
		});
	};
	work.watch();
	window.addEventListener('beforeunload', function () { work.leaving = true; });
	// back from the back/forward cache
	window.addEventListener('pageshow', function () { work.leaving = false; });
})();
