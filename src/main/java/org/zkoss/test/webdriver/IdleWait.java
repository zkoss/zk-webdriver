/* IdleWait.java

	Purpose:

	Description:

	History:
		Wed Dec 30 13:00:00 CST 2026, Created by jumperchen

Copyright (C) 2026 Potix Corporation. All Rights Reserved.
*/
package org.zkoss.test.webdriver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoSuchSessionException;
import org.openqa.selenium.NoSuchWindowException;
import org.openqa.selenium.UnhandledAlertException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.chromium.HasCdp;

/**
 * Asks the page whether it has work left, instead of sleeping for a fixed time.
 * @see BaseTestCase#isIdleWait()
 */
class IdleWait {
	/** Whether an AU request is queued or unanswered. */
	static final String REQUEST_PENDING = "!!window.zAu && (zAu.processing() || Object.keys(zk.Desktop.all).some(function (id) {"
			+ "return (zk.Desktop.all[id]._aureqs || []).some(function (r) {return !(r.opts && r.opts.defer);});}))";
	static final String MARK_REQUEST = "window.__zkWebdriverSeqId = window.zAu ? zAu.seqId : undefined";
	/** Whether the page is still the marked one and no response has advanced the sequence ID. */
	static final String NO_NEW_RESPONSE = "!!window.zAu && window.__zkWebdriverSeqId === zAu.seqId";

	private static final String PAGE_WORK = load("page-work.js");
	private static final String WAIT = load("idle-wait.js");
	// one script call has to end before the script timeout of the driver, 30 seconds by default
	private static final long LONGEST_CALL = 10000;
	private static final long RETRY_INTERVAL = 50;
	private static final List<String> UNFINISHED = Arrays.asList("busy", "unsettled");

	private IdleWait() {
	}

	/**
	 * Makes every page of this window, and every frame in it, record its work from the start. On a page without the
	 * record, every wait takes the fixed time.
	 */
	static void recordFromPageStart(WebDriver driver) {
		if (driver instanceof HasCdp) {
			((HasCdp) driver).executeCdpCommand("Page.addScriptToEvaluateOnNewDocument",
					Collections.singletonMap("source", PAGE_WORK));
		}
	}

	static Result await(WebDriver driver, long timeout, long fixedWait, boolean connecting, boolean includingAnimation) {
		long start = System.currentTimeMillis();
		while (true) {
			long left = timeout - (System.currentTimeMillis() - start);
			try {
				List<?> result = (List<?>) ((JavascriptExecutor) driver).executeAsyncScript(WAIT, fixedWait,
						Math.max(0, Math.min(left, LONGEST_CALL)), connecting, includingAnimation);
				// null: an alert opened during the script; the next call reports it
				if (result != null && (left <= LONGEST_CALL || !UNFINISHED.contains(result.get(0)))) {
					return new Result((String) result.get(0), (String) result.get(1), ((Number) result.get(2)).longValue());
				}
			} catch (UnhandledAlertException | NoSuchWindowException | NoSuchSessionException e) {
				throw e;
			} catch (WebDriverException e) {
				// the page was unloaded during the script, reported at once as a script timeout or an error: ask the next page
				if (left <= 0) {
					throw e;
				}
				pause();
			}
		}
	}

	private static void pause() {
		try {
			Thread.sleep(RETRY_INTERVAL);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static String load(String name) {
		try (InputStream in = IdleWait.class.getResourceAsStream(name)) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[4096];
			for (int n; (n = in.read(buffer)) >= 0;) {
				out.write(buffer, 0, n);
			}
			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static class Result {
		private final String state;
		private final String reason;
		private final long quietTime;

		private Result(String state, String reason, long quietTime) {
			this.state = state;
			this.reason = reason;
			this.quietTime = quietTime;
		}

		boolean isBusy() {
			return "busy".equals(state);
		}

		boolean isIdle() {
			return "idle".equals(state);
		}

		String getReason() {
			return reason;
		}

		/** Milliseconds since ZK was last processing, or since the wait started. */
		long getQuietTime() {
			return quietTime;
		}
	}
}
