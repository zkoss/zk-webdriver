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