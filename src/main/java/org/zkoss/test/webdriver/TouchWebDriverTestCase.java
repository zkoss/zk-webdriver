/* TouchWebDriverTestCase.java

	Purpose:
		
	Description:
		
	History:
		1:30 PM 2021/12/30, Created by jumperchen

Copyright (C) 2021 Potix Corporation. All Rights Reserved.
*/
package org.zkoss.test.webdriver;

import static java.time.Duration.ofMillis;
import static org.openqa.selenium.interactions.PointerInput.MouseButton.LEFT;
import static org.openqa.selenium.interactions.PointerInput.Origin.fromElement;
import static org.openqa.selenium.interactions.PointerInput.Origin.viewport;

import java.time.Duration;
import java.util.Collections;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Point;
import org.openqa.selenium.Rectangle;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Pause;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.remote.RemoteWebDriver;

/**
 * A base class to test using a Touch Simulator to run a remote Docker WebDriver.
 * @author jumperchen
 */
public abstract class TouchWebDriverTestCase extends DockerWebDriverTestCase {

	@Override
	protected final ChromeOptions getWebDriverOptions() {
		return super.getWebDriverOptions()
				.setExperimentalOption("mobileEmulation", Collections.singletonMap("deviceName",
						System.getProperty("MobileEmulationDeviceName", "Pixel 9")));
						// iPad not working for ChromeDriver 115+; ; Nexus 7 removed in Chrome 153
	}

	protected PointerInput FINGER = new PointerInput(
			PointerInput.Kind.MOUSE, "finger");

	public void swipe(Point start, Point end) {
		swipe(start, end, 0);
	}
	public void swipe(Point start, Point end, int duration) {
		Sequence swipe = new Sequence(FINGER, 1)
				.addAction(FINGER.createPointerMove(ofMillis(0), viewport(), start.getX(), start.getY()))
				.addAction(FINGER.createPointerDown(LEFT.asArg()))
				.addAction(FINGER.createPointerMove(ofMillis(duration), viewport(), end.getX(), end.getY()))
				.addAction(FINGER.createPointerUp(LEFT.asArg()));
		((RemoteWebDriver) driver).perform(Collections.singleton(swipe));
	}

	public void swipe(WebElement start, WebElement end) {
		swipe(start, end, 0);
	}

	/**
	 * Swipes from the center of {@code start} to the center of {@code end}.
	 * Both elements must be inside the viewport.
	 */
	public void swipe(WebElement start, WebElement end, int duration) {
		Sequence swipe = new Sequence(FINGER, 1)
				.addAction(FINGER.createPointerMove(ofMillis(0), fromElement(start), 0, 0))
				.addAction(FINGER.createPointerDown(LEFT.asArg()))
				.addAction(FINGER.createPointerMove(ofMillis(duration), fromElement(end), 0, 0))
				.addAction(FINGER.createPointerUp(LEFT.asArg()));
		((RemoteWebDriver) driver).perform(Collections.singleton(swipe));
	}

	public void tap(Point point) {
		tap(point, 0);
	}

	/**
	 * Taps the given viewport coordinates.
	 */
	public void tap(Point point, int duration) {
		tap(viewport(), point.getX(), point.getY(), duration);
	}

	/**
	 * Taps the center of the element, as a click does, after scrolling it to
	 * the middle of the viewport.
	 */
	public void tap(WebElement element, int duration) {
		((JavascriptExecutor) driver).executeScript(
				"arguments[0].scrollIntoView({block: 'center', inline: 'center'});", element);
		tap(fromElement(element), 0, 0, duration);
	}

	public void tap(WebElement element) {
		tap(element, 0);
	}

	private void tap(PointerInput.Origin origin, int x, int y, int duration) {
		Sequence tap = new Sequence(FINGER, 1)
				.addAction(FINGER.createPointerMove(ofMillis(0), origin, x, y))
				.addAction(FINGER.createPointerDown(LEFT.asArg()))
				.addAction(new Pause(FINGER, ofMillis(duration)))
				.addAction(FINGER.createPointerUp(LEFT.asArg()));
		((RemoteWebDriver) driver).perform(Collections.singleton(tap));
	}

	public void scrollTo(int startX, int startY, int endX, int endY) {
		PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
		Sequence scrollAction = new Sequence(finger, 0);
		scrollAction.addAction(finger.createPointerMove(Duration.ofMillis(0), PointerInput.Origin.viewport(), startX, startY));
		scrollAction.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
		scrollAction.addAction(finger.createPointerMove(Duration.ofMillis(500), PointerInput.Origin.viewport(), endX, endY));
		// repeat last action as if to make the finger stay in place for 500 ms
		scrollAction.addAction(finger.createPointerMove(Duration.ofMillis(500), PointerInput.Origin.viewport(), endX, endY));
		scrollAction.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
		((RemoteWebDriver) driver).perform(Collections.singleton(scrollAction));
	}

	public void scroll(WebElement target, int startY, int endY, int delta) {
		Rectangle rect = target.getRect();
		int length = Math.abs(startY - endY);
		int times = (int) Math.ceil(length / Math.max(1, rect.getHeight()));
		if (startY >= endY) { // move up
			while (times-- > 0) {
				scrollTo(rect.getX() + delta, rect.getY() + delta,
						rect.getX() + delta, rect.getHeight() - delta);
			}
		} else { // move down
			while (times-- > 0) {
				scrollTo(rect.getX() + delta, rect.getHeight() - delta,
						rect.getX() + delta, rect.getY() + delta);
			}
		}
	}
	public void scroll(WebElement target, int startY, int endY) {
		scroll(target, startY, endY, 20);
	}

}
