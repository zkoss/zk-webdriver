/* DockerLock.java

		Purpose:

		Description:

		History:
				Fri Nov 27 18:30:00 CST 2026, Created by peakerlee

Copyright (C) 2026 Potix Corporation. All Rights Reserved.
*/
package org.zkoss.test.webdriver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

/**
 * A lock shared by every test JVM on this machine, so that only one Docker based test class
 * runs its docker compose stack at a time: the compose file names a fixed {@code hub} container
 * and fixed host ports. The lock file is never deleted, so every JVM locks the same file.
 */
final class DockerLock {
	private static final Path LOCK_FILE = Paths.get(System.getProperty("java.io.tmpdir"), "zkWebdriver", "docker.lock");

	private DockerLock() {
	}

	static FileLock acquire() {
		try {
			Files.createDirectories(LOCK_FILE.getParent());
			FileChannel channel = FileChannel.open(LOCK_FILE, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
			while (true) {
				try {
					FileLock lock = channel.tryLock();
					if (lock != null) {
						return lock;
					}
				} catch (OverlappingFileLockException e) {
					// held by another thread of this JVM
				}
				Thread.sleep(200);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}

	static void release(FileLock lock) {
		if (lock == null) {
			return;
		}
		try {
			lock.channel().close();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
