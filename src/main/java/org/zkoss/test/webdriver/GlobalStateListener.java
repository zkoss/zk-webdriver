/* GlobalStateListener.java

		Purpose:

		Description:

		History:
				Mon Nov 30 10:00:00 CST 2026, Created by peakerlee

Copyright (C) 2026 Potix Corporation. All Rights Reserved.
*/
package org.zkoss.test.webdriver;

import java.io.File;
import java.lang.reflect.Field;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Prints a {@code [POLLUTION]} line for each piece of JVM-wide state a test class leaves changed:
 * the default time zone and locale, system properties and ZK library properties. A later test class
 * that runs in the same JVM (Gradle {@code forkEvery} other than 1) sees that state. It never fails a test.
 * <p>Enabled by the system property {@code zkWebdriverGlobalStateReport=true}. The library properties
 * that every webapp start sets again (those in {@code WEB-INF/zk.xml} and in the {@code metainfo/zk}
 * configuration files on the classpath) are not reported; the system property
 * {@code zkWebdriverGlobalStateIgnoredKeys} names more of them, comma separated.</p>
 * @since 1.4.43.0.4
 */
public class GlobalStateListener implements TestExecutionListener {
	private static final boolean ENABLED = Boolean.getBoolean("zkWebdriverGlobalStateReport");
	private static final String[] CONFIG_RESOURCES = {"metainfo/zk/config.xml", "metainfo/zk/zk.xml", "metainfo/zk/lang.xml", "metainfo/zk/lang-addon.xml"};
	// set once per JVM by the harness or by a lazily initialized JDK or Jython subsystem, not by a test
	private static final String[] IGNORED_SYSTEM_PROPERTY_PREFIXES = {"java.", "jdk.", "webdriver.", "wdm.", "otel.", "jetty.", "org.eclipse.jetty.",
			"sun.awt.", "sun.font.", "python."};
	private static final Set<String> INIT_LIBRARY_KEYS = ENABLED ? readInitLibraryKeys() : Collections.emptySet();
	private final Map<String, Map<String, String>> _before = new ConcurrentHashMap<>();

	@Override
	public void executionStarted(TestIdentifier testIdentifier) {
		if (ENABLED && isTestClass(testIdentifier))
			_before.put(testIdentifier.getUniqueId(), snapshot());
	}

	@Override
	public void executionFinished(TestIdentifier testIdentifier, TestExecutionResult testExecutionResult) {
		Map<String, String> before = ENABLED && isTestClass(testIdentifier) ? _before.remove(testIdentifier.getUniqueId()) : null;
		if (before == null)
			return;
		Map<String, String> after = snapshot();
		Set<String> keys = new TreeSet<>(before.keySet());
		keys.addAll(after.keySet());
		String testClass = ((ClassSource) testIdentifier.getSource().get()).getClassName();
		for (String key : keys) {
			String oldValue = before.get(key), newValue = after.get(key);
			if (!Objects.equals(oldValue, newValue))
				System.out.println("[POLLUTION] " + testClass + " " + key + ": " + oldValue + " -> " + newValue);
		}
	}

	private static boolean isTestClass(TestIdentifier testIdentifier) {
		return testIdentifier.isContainer() && testIdentifier.getSource().filter(ClassSource.class::isInstance).isPresent();
	}

	private static Map<String, String> snapshot() {
		Map<String, String> state = new TreeMap<>();
		// before the system properties: the first TimeZone.getDefault() sets user.timezone
		state.put("TimeZone", TimeZone.getDefault().getID());
		state.put("Locale", Locale.getDefault().toString());
		for (String name : System.getProperties().stringPropertyNames()) {
			if (!isIgnoredSystemProperty(name))
				state.put("System." + name, System.getProperty(name));
		}
		for (Map.Entry<String, ?> entry : libraryProperties().entrySet()) {
			String value = String.valueOf(entry.getValue());
			// [null] is a key set back to null, the same as never set
			if (!INIT_LIBRARY_KEYS.contains(entry.getKey()) && !"[null]".equals(value))
				state.put("Library." + entry.getKey(), value);
		}
		return state;
	}

	private static boolean isIgnoredSystemProperty(String name) {
		for (String prefix : IGNORED_SYSTEM_PROPERTY_PREFIXES) {
			if (name.startsWith(prefix))
				return true;
		}
		return false;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, ?> libraryProperties() {
		try {
			Field props = Class.forName("org.zkoss.lang.Library").getDeclaredField("_props");
			props.setAccessible(true);
			return (Map<String, ?>) props.get(null);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return Collections.emptyMap();
		}
	}

	private static Set<String> readInitLibraryKeys() {
		Set<String> keys = new HashSet<>();
		for (String key : System.getProperty("zkWebdriverGlobalStateIgnoredKeys", "").split(",")) {
			if (!key.trim().isEmpty())
				keys.add(key.trim());
		}
		addLibraryKeys(keys, new File(BaseTestCase.getBaseResource(), "WEB-INF/zk.xml").toURI().toString());
		try {
			for (String resource : CONFIG_RESOURCES) {
				for (URL url : Collections.list(GlobalStateListener.class.getClassLoader().getResources(resource)))
					addLibraryKeys(keys, url.toString());
			}
		} catch (Exception e) {
			System.out.println("[POLLUTION] cannot list " + Arrays.toString(CONFIG_RESOURCES) + ": " + e);
		}
		return keys;
	}

	private static void addLibraryKeys(Set<String> keys, String uri) {
		try {
			NodeList properties = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(uri)
					.getElementsByTagName("library-property");
			for (int i = 0; i < properties.getLength(); i++)
				keys.add(((Element) properties.item(i)).getElementsByTagName("name").item(0).getTextContent().trim());
		} catch (Exception e) {
			System.out.println("[POLLUTION] cannot read " + uri + ": " + e);
		}
	}
}
