The ZK Webdriver utility library.
-----

### Support Version
* JDK 11+
* Servlet 3 (with Jetty v10+)

### How to specify ContextPath in System Property
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverContextPath", "/zephyr-test"
}
```

### How to specify TestURLPackage in System Property
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverTestURLPackage", "org.zkoss.zephyr.webdriver"
}
```

### How to specify Webapp Base Resource in System Property
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverBaseResource", "./test/webapp/"
}
```
Note: the default value is `"./src/main/webapp/"`

### How to specify a fix Jetty Port in System Property
For example in Gradle,
```gradle
test {
    systemProperty "jetty.port", "8888"
}
```

### How to use Docker compose v1 in System Property
For example in Gradle,
```gradle
test {
    systemProperty "useDockerComposeV2", "false"
}
```

### How to specify Remote Web Driver Url in System Property
For example in Gradle,
```gradle
test {
    systemProperty "RemoteWebDriverUrl", "http://sechrome.test:4444/wd/hub"
}
```

### How to specify Host in System Property
For example in Gradle,
```gradle
test {
    systemProperty "Host", "127.0.0.1"
}
```

### How to specify MobileEmulationDeviceName in System Property
For example in Gradle,
```gradle
test {
    systemProperty "MobileEmulationDeviceName", "iPad Mini"
}
```
**Note:** The device name is `Pixel 9` by default. `iPad` stopped working in ChromeDriver 115+, and
Chrome 153 removed `Nexus 7`.

### How to wait only as long as the page needs in System Property
By default `connect()` and `waitResponse()` wait for a fixed time, 1000 ms and 1750 ms at least. With this property
they return as soon as the page has nothing left to do: no AU request is queued or unanswered, every response has been
processed, no timer is due within the fixed time, and no animation, other request, script, style sheet, image or iframe
is pending. Frames of the same origin, and the window around the current frame, count too.
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverIdleWait", "true"
}
```
* A wait still fails with `Test case timeout!` when ZK is processing for longer than `getTimeout()`.
* When something else stays pending, such as a WebSocket channel or an endless animation, the wait lasts as long as the
fixed time after the last AU response, and at most twice the fixed time plus the time ZK is processing.
* Of a timer that repeats every 250 ms or more, such as a `<timer>` or server push, a wait covers one tick and its
request.
* A test that depends on elapsed time, for example on a `<timer>` later than the fixed time, has to wait for its result.
To keep the fixed time in one test class instead, override `isIdleWait()` to return `false`.
* Not seen: the first timer of a page that repeats every 250 ms, which is how ZK watches the bookmark, a
`setTimeout` of exactly `zk.procDelay` (900 ms by default), and the body of a `fetch` response after its headers.
* With `zkWebdriverTraceWait`, each wait keeps the fixed time and prints a `[zkWebdriverTraceWait] <caller> au=N dom=M`
line when an AU response or a DOM change happens after the page was found idle, or a line with the reason when the page
was not idle within the fixed time.

**Note:** `false` by default. Only a page of a local Chrome is recorded from its start. In Firefox, a remote browser or a
new window, every wait takes the fixed time.

### How to check that an action sends a request
`waitResponse()` cannot tell an answered request from an action that sent none. `expectRequest()` runs the action, waits
for the response of an AU request, and fails when none arrives within `getTimeout()`:
```java
expectRequest(() -> click(jq("@button")));
```
It cannot tell who sent the request: one of a `<timer>`, of server push or of another component counts too.

### How to skip the trailing wait of waitResponse() in System Property
`waitResponse()` returns after 3 idle checks in a row (5 with animation), `getSpeed()` apart, plus one more
`getSpeed()` of sleep. With this property it returns right after the last idle check. `connect()` is not affected.
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverSkipTrailingWait", "true"
}
```
**Note:** `false` by default.

### How to find the callers that depend on the trailing wait in System Property
With this property `waitResponse()` keeps the trailing wait and prints a `[zkWebdriverTraceWait] <caller> au=N dom=M`
line when an AU response or a DOM change happens during it, that is, where `zkWebdriverSkipTrailingWait` could change
what the test sees. For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverTraceWait", "true"
}
```
**Note:** `false` by default.

### How to report the JVM-wide state a test class leaves changed in System Property
With Gradle `forkEvery` other than 1, test classes share a JVM, so a class that changes the default time zone or
locale, a system property or a ZK library property, and does not restore it, affects the classes after it.
This prints a `[POLLUTION] <class> <key>: <before> -> <after>` line for each such change; it never fails a test.
The library properties every webapp start sets again (`WEB-INF/zk.xml` and the `metainfo/zk` configuration files)
are not reported; `zkWebdriverGlobalStateIgnoredKeys` names more of them, comma separated.
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverGlobalStateReport", "true"
    systemProperty "zkWebdriverGlobalStateIgnoredKeys", "3762-labels"
}
```
**Note:** `false` by default.

### How to skip pulling the Docker images in System Property
`DockerWebDriverTestCase` and `DockerFirefoxDriverTestCase` pull the latest Selenium images for every test class
by default. Set it to `false` when the images are pulled once before the test run.
For example in Gradle,
```gradle
test {
    systemProperty "zkWebdriverDockerPull", "false"
}
```


**Note:** By default, it's Docker compose v2 since 1.0.10.2. 
### How to release
1. Update the project `version` in `gradle.properties`
2. Run `./gradlew clean build bundleJar`
3. Upload zk-webdriver-VERSION-bundle.jar from `build/libs`