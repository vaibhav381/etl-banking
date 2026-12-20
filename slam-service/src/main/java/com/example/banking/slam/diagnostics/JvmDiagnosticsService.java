package com.example.banking.slam.diagnostics;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;

@Service
public class JvmDiagnosticsService {

    private final AtomicReference<byte[]> retainedHeap = new AtomicReference<>();
    private final AtomicBoolean deadlockStarted = new AtomicBoolean(false);

    public boolean allocateHeap(int megabytes) {
        byte[] allocation = new byte[megabytes * 1024 * 1024];
        return retainedHeap.compareAndSet(null, allocation);
    }

    public void clearHeap() {
        retainedHeap.set(null);
    }

    public boolean startDeadlock() {
        if (!deadlockStarted.compareAndSet(false, true)) {
            return false;
        }

        Object firstLock = new Object();
        Object secondLock = new Object();
        CountDownLatch bothThreadsHoldOneLock = new CountDownLatch(2);

        Thread first = new Thread(() -> {
            synchronized (firstLock) {
                bothThreadsHoldOneLock.countDown();
                awaitOtherThread(bothThreadsHoldOneLock);
                synchronized (secondLock) {
                    // Intentionally unreachable: this thread is part of the lab deadlock.
                }
            }
        }, "slam-diagnostic-deadlock-1");

        Thread second = new Thread(() -> {
            synchronized (secondLock) {
                bothThreadsHoldOneLock.countDown();
                awaitOtherThread(bothThreadsHoldOneLock);
                synchronized (firstLock) {
                    // Intentionally unreachable: this thread is part of the lab deadlock.
                }
            }
        }, "slam-diagnostic-deadlock-2");

        first.setDaemon(true);
        second.setDaemon(true);
        first.start();
        second.start();
        return true;
    }

    private void awaitOtherThread(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
