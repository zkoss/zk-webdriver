/* IdleWaitTest.java

	Purpose:

	Description:

	History:
		Wed Dec 30 13:00:00 CST 2026, Created by jumperchen

Copyright (C) 2026 Potix Corporation. All Rights Reserved.
*/
package org.zkoss.test.webdriver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.UnhandledAlertException;
import org.openqa.selenium.WindowType;
import org.opentest4j.AssertionFailedError;

public class IdleWaitTest extends WebDriverTestCase {
	private static final long FIXED = 1750;
	// far above the 100 to 200 ms an idle page takes, far below the fixed time
	private static final long EARLY = 1200;

	private boolean idleWait;

	@BeforeEach
	public void turnOn() {
		idleWait = true; // the tests of a class share one instance
	}

	@Override
	protected boolean isIdleWait() {
		return idleWait;
	}

	@Override
	protected int getTimeout() {
		return 4000;
	}

	@Test
	public void returnsEarlyWhenNothingIsPending() {
		connect("/idle.html");
		assertEarly(clickAndWait("nothing"));
		assertEarly(clickAndWait("cleared"));
	}

	@Test
	public void waitsForQueuedRequestAndItsResponse() {
		connect("/idle.html");
		assertEarly(clickAndWait("request"));
		assertEquals("answered", log());
	}

	@Test
	public void waitsForTimerOfResponseLaterThanFixedTime() {
		connect("/idle.html");
		assertTrue(clickAndWait("late") < 4000);
		assertEquals("done", log());
	}

	@Test
	public void waitsForOtherWork() {
		connect("/idle.html");
		assertEarly(clickAndWait("xhr"));
		assertEquals("loaded", log());
		assertEarly(clickAndWait("move"));
		assertEquals("moved", log());
		clickAndWait("frame");
		driver.switchTo().frame("child");
		assertEquals("slow page", log());
	}

	@Test
	public void waitsForScriptTimerAndFrames() {
		connect("/idle.html");
		assertEarly(clickAndWait("text"));
		assertEquals("evaluated", log());
		assertEarly(clickAndWait("draw"));
		assertEquals("drawn", log());
		assertEarly(clickAndWait("script"));
		assertEquals("script loaded", log());
	}

	@Test
	public void waitsForRequestInOtherFrame() {
		connect("/idle.html");
		clickAndWait("frame");
		assertEarly(clickAndWait("inner"));
		assertEquals("inner answered", log());

		driver.switchTo().frame("child");
		((JavascriptExecutor) driver).executeScript("parent.zAu.send(700, function () { log('outer answered'); })");
		waitResponse();
		assertEquals("outer answered", log());
	}

	@Test
	public void keepsUnhandledRejection() {
		connect("/idle.html");
		clickAndWait("reject");
		assertEquals("unhandled", log());
	}

	@Test
	public void waitsFixedTimeWhenCheckFails() {
		connect("/idle.html");
		assertFixed(clickAndWait("broken"));
	}

	@Test
	public void waitsForNextPage() {
		connect("/idle.html");
		clickAndWait("leave");
		assertEquals("slow page", log());
	}

	@Test
	public void waitsForPageLoadedDuringWait() {
		for (int delay = 0; delay <= 100; delay += 20) {
			connect("/idle.html");
			((JavascriptExecutor) driver).executeScript(
					"setTimeout(function () { location.href = 'slow?ms=0&page=1'; }, " + delay + ")");
			waitResponse();
			assertEquals("slow page", log());
		}
	}

	@Test
	public void waitsForTicksWithinFixedTime() {
		connect("/idle.html");
		assertTrue(clickAndWait("tick") < FIXED);
		assertEquals("ticked", log());
	}

	@Test
	public void waitsFixedTimeForEndlessWork() {
		connect("/idle.html");
		assertFixed(clickAndWait("repeat"));
	}

	@Test
	public void waitsForOneRequestOfRepeatingTimer() {
		connect("/idle.html");
		assertTrue(clickAndWait("poll") < FIXED);
		assertEquals("polled", log());
		assertTrue(clickAndWait("nothing") < FIXED);
	}

	@Test
	public void returnsWhenRequestsNeverStop() {
		connect("/idle.html");
		assertTrue(clickAndWait("hammer") < getTimeout() + FIXED);
	}

	@Test
	public void waitsFixedTimeOnUnrecordedPage() {
		connect("/idle.html");
		String url = driver.getCurrentUrl();
		driver.switchTo().newWindow(WindowType.TAB);
		driver.get(url);
		assertFixed(clickAndWait("nothing"));
		assertFixed(clickAndWait("nothing"));
	}

	@Test
	public void failsWhenRequestIsNotAnswered() {
		connect("/idle.html");
		AssertionFailedError e = assertThrows(AssertionFailedError.class, () -> clickAndWait("never"));
		assertTrue(e.getMessage().startsWith("Test case timeout!"), e.getMessage());
	}

	@Test
	public void reportsAlertOpenedDuringWait() {
		connect("/idle.html");
		assertThrows(UnhandledAlertException.class, () -> clickAndWait("alert"));
	}

	@Test
	public void expectRequestFailsWithoutRequest() {
		connect("/idle.html");
		expectRequest(() -> driver.findElement(By.id("request")).click());
		assertEquals("answered", log());
		AssertionFailedError e = assertThrows(AssertionFailedError.class,
				() -> expectRequest(() -> driver.findElement(By.id("nothing")).click()));
		assertTrue(e.getMessage().startsWith("No AU request"), e.getMessage());
	}

	@Test
	public void sleepsFixedTimeWhenOff() {
		idleWait = false;
		connect("/idle.html");
		assertFixed(clickAndWait("nothing"));
		expectRequest(() -> driver.findElement(By.id("request")).click());
		assertEquals("answered", log());
	}

	private long clickAndWait(String id) {
		driver.findElement(By.id(id)).click();
		long start = System.nanoTime();
		waitResponse();
		return (System.nanoTime() - start) / 1000000;
	}

	private String log() {
		return driver.findElement(By.id("log")).getText();
	}

	private static void assertEarly(long elapsed) {
		assertTrue(elapsed < EARLY, elapsed + " ms");
	}

	private static void assertFixed(long elapsed) {
		assertTrue(elapsed >= FIXED - 50, elapsed + " ms");
	}

	public static class SlowServlet extends HttpServlet {
		@Override
		protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
			try {
				Thread.sleep(Long.parseLong(request.getParameter("ms")));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			if (request.getParameter("script") != null) {
				response.setContentType("text/javascript");
				response.getWriter().write("log('script loaded')");
				return;
			}
			response.setContentType("text/html");
			response.getWriter().write("<!DOCTYPE html><div id=\"log\">slow page</div>"
					+ (request.getParameter("page") == null ? "" : "<script src=\"zk.wpd.js\"></script>"));
		}
	}
}
