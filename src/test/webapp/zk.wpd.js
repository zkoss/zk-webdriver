// the parts of the ZK client that a wait depends on
window.zk = {loading: 0, mounting: false, procDelay: 900, Desktop: {all: {d: {_aureqs: []}}}};
window.jq = function () {};
jq.timers = [];
window.zAu = {
	seqId: 1,
	processing: function () { return zk.mounting || !!zAu.ajaxReq; },
	send: function (ms, onResponse) {
		zk.Desktop.all.d._aureqs.push({opts: {}});
		setTimeout(function () {
			zk.Desktop.all.d._aureqs = [];
			zAu.ajaxReq = true;
			setTimeout(function () { document.title = 'Processing'; }, zk.procDelay);
			fetch('slow?ms=' + ms).then(function () {
				zAu.ajaxReq = undefined;
				zAu.seqId++;
				onResponse();
			});
		}, 38);
	}
};
function log(text) { document.getElementById('log').textContent = text; }
