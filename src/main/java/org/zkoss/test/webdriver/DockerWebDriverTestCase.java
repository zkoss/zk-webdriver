/* DockerWebDriverTestCase.java

	Purpose:

	Description:

	History:
		1:29 PM 2021/12/30, Created by jumperchen

Copyright (C) 2021 Potix Corporation. All Rights Reserved.
*/
package org.zkoss.test.webdriver;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;

import com.palantir.docker.compose.DockerComposeExtension;
import com.palantir.docker.compose.configuration.ShutdownStrategy;
import com.palantir.docker.compose.connection.waiting.HealthChecks;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;

/**
 * A local Docker container to support a linux based remote WebDriver for
 * Chrome. (Optional Edge and Firefox)
 * @author jumperchen
 */
@ResourceLock("dockerResource")
public abstract class DockerWebDriverTestCase extends WebDriverTestCase {

	// enable to use docker env.
	protected final boolean isUseDocker() {
		return true;
	}

	protected String getRemoteWebDriverUrl() {
		final int externalPort = docker.containers().container("hub").port(4444).getExternalPort();
		return "http://localhost:" + externalPort + "/wd/hub";
	}

	protected FileLock globalLock;

	private static final String tempDir = new SimpleDateFormat("yyyyMMdd").format(new java.util.Date());

	// create a temp file for docker compose.yml
	protected String exportResource(String file) {
		globalLock = DockerLock.acquire();
		InputStream resourceAsStream = ClassLoader.getSystemResourceAsStream(
				"docker/docker-compose.yml");
		try {
			Path path = Paths.get(System.getProperty("java.io.tmpdir"), tempDir, "zkWebdriver").resolve(file);
			if (!Files.isDirectory(path.getParent())) {
				Files.createDirectories(path.getParent());
			}

			// always copy the docker-compose.yml to the temp file
			Files.copy(resourceAsStream, path, StandardCopyOption.REPLACE_EXISTING);
			return path.toAbsolutePath().toString();
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	public void unlockGlobalLock() {
		DockerLock.release(globalLock);
		globalLock = null;
	}

	// ordered before the compose extension, so its afterAll runs after the compose KILL_DOWN
	@RegisterExtension
	@Order(1)
	final AfterAllCallback globalLockRelease = context -> unlockGlobalLock();

	// remove the docker env. if the bug has fixed - https://tracker.zkoss.org/browse/ZK-5092
	@RegisterExtension
	@Order(2)
	public final DockerComposeExtension docker = DockerComposeExtension.builder()
			.file(exportResource("docker/docker-compose.yml"))
			.useDockerComposeV2(Boolean.parseBoolean(System.getProperty("useDockerComposeV2", "true")))
			.pullOnStartup(Boolean.parseBoolean(System.getProperty("zkWebdriverDockerPull", "true")))
			.waitingForService("hub", HealthChecks.toRespondOverHttp(4444,
					(port) -> port.inFormat("http://$HOST:$EXTERNAL_PORT/ui/index.html")))
			.waitingForService("chrome", HealthChecks.toHaveAllPortsOpen())
			.shutdownStrategy(ShutdownStrategy.KILL_DOWN)
			.removeConflictingContainersOnStartup(true)
			.build();
}
