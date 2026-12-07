package com.errorocc8.smartsttudentbudgettracker.advisor.application;

import com.errorocc8.smartsttudentbudgettracker.advisor.ai.RetentionPurgeService;
import com.errorocc8.smartsttudentbudgettracker.budgetplanner.integration.F2ReadAdapter;

/**
 * GUI-agnostic Feature 3 application startup and shutdown lifecycle coordinator
 * (WP09-04-B, D-E-PURGE Option A, PROP-SESSION Option A, CF-10).
 *
 * <p>Coordinates the strictly ordered, synchronous, single-execution startup sequence:</p>
 * <ol>
 *   <li>Validate supplied Feature 1 and Feature 2 dependencies fail-fast.</li>
 *   <li>Run {@link RetentionPurgeService#runStartupPurge()} exactly once synchronously on
 *       the calling thread (no background thread or periodic scheduler).</li>
 *   <li>Capture and report independent cleanup outcomes via {@link PurgeOutcomeReporter}.</li>
 *   <li>Continue core Feature 3 initialization when individual per-file cleanup errors are
 *       reported inside {@link RetentionPurgeService.PurgeSummary} (CF-10).</li>
 *   <li>Complete Feature 3 composition via {@link Feature3CompositionRoot}.</li>
 *   <li>Publish {@link AdvisoryFacade} through {@link #getAdvisoryFacade()} only after
 *       startup initialization completes and the lifecycle transitions to
 *       {@link LifecycleState#RUNNING}.</li>
 * </ol>
 *
 * <p>Unexpected {@link RuntimeException} or {@link Error} failures during purge or
 * composition transition the lifecycle to terminal {@link LifecycleState#FAILED}
 * (taking precedence over concurrent shutdown requests) and propagate to the caller.</p>
 *
 * <p>Single-mechanism shutdown: {@link #shutdown()} delegates to
 * {@link AdvisoryFacade#shutdownGuidanceSessions()} without introducing a second session
 * lifecycle mechanism or registering a JVM shutdown hook (deferred until real production
 * bootstrap and GUI shutdown integration). Graceful shutdown (Option A) rejects new
 * sessions and new requests immediately, while an already-running {@code AIHelper} HTTP
 * request that has passed entry validation cannot be cancelled and may finish gracefully.</p>
 *
 * <p>Java reference caveat: {@link #getAdvisoryFacade()} is the sole publication point for
 * the initialized facade, but Java cannot revoke an {@link AdvisoryFacade} reference that
 * a caller already obtained before {@link #shutdown()}. Permanent session shutdown inside
 * {@code AdvisorySessionManager} ensures that subsequent {@code startGuidanceSession()}
 * and {@code requestGuidance(...)} calls on any retained reference fail closed.</p>
 */
public final class Feature3ApplicationLifecycle {

    /** Explicit lifecycle states for Feature 3 startup and shutdown coordination. */
    public enum LifecycleState {
        NOT_STARTED,
        INITIALIZING,
        RUNNING,
        FAILED,
        SHUT_DOWN
    }

    /**
     * Immutable outcome returned by {@link #start(Feature3CompositionRoot.F1AdapterServices, F2ReadAdapter)}.
     *
     * <p>Deliberately omits any direct {@link AdvisoryFacade} reference so
     * {@link Feature3ApplicationLifecycle#getAdvisoryFacade()} remains the single
     * lifecycle-guarded publication point.</p>
     */
    public record StartupResult(
            LifecycleState state,
            RetentionPurgeService.PurgeSummary purgeSummary) {

        public StartupResult {
            if (state != LifecycleState.RUNNING) {
                throw new IllegalArgumentException(
                        "StartupResult state must be RUNNING, got: " + state);
            }
            if (purgeSummary == null) {
                throw new IllegalArgumentException("purgeSummary must not be null.");
            }
        }

        /** @return {@code true} if all three independent retention purge targets succeeded */
        public boolean allPurgesSucceeded() {
            return purgeSummary.allSucceeded();
        }
    }

    /** Non-generic callback for observing startup retention purge outcomes. */
    public interface PurgeOutcomeReporter {
        void report(RetentionPurgeService.PurgeSummary summary);
    }

    /** Package-private composition seam allowing isolated test wiring without mutating the composition root. */
    interface FacadeFactory {
        AdvisoryFacade create(
                Feature3CompositionRoot.F1AdapterServices f1Services,
                F2ReadAdapter f2Adapter);
    }

    private static final FacadeFactory DEFAULT_FACADE_FACTORY =
            (f1Services, f2Adapter) -> new Feature3CompositionRoot().createFacade(f1Services, f2Adapter);

    private static final PurgeOutcomeReporter DEFAULT_REPORTER = summary -> {
        if (!summary.allSucceeded()) {
            System.err.println(formatNonFatalPurgeWarning(summary));
        }
    };

    private final RetentionPurgeService purgeService;
    private final PurgeOutcomeReporter outcomeReporter;
    private final FacadeFactory facadeFactory;

    private final Object stateLock = new Object();
    private LifecycleState state = LifecycleState.NOT_STARTED;
    private boolean shutdownRequested;
    private AdvisoryFacade advisoryFacade;
    private RetentionPurgeService.PurgeSummary lastPurgeSummary;

    /** Creates a lifecycle coordinator using default retention paths and {@link Feature3CompositionRoot}. */
    public Feature3ApplicationLifecycle() {
        this(new RetentionPurgeService(), DEFAULT_REPORTER, DEFAULT_FACADE_FACTORY);
    }

    /**
     * Creates a lifecycle coordinator with an explicit {@link RetentionPurgeService} and
     * optional {@link PurgeOutcomeReporter}, composing Feature 3 via {@link Feature3CompositionRoot}.
     *
     * @param purgeService required startup retention purge service
     * @param outcomeReporter optional callback for cleanup summaries; defaults to stderr warnings on partial failure
     */
    public Feature3ApplicationLifecycle(
            RetentionPurgeService purgeService,
            PurgeOutcomeReporter outcomeReporter) {
        this(purgeService, outcomeReporter, DEFAULT_FACADE_FACTORY);
    }

    Feature3ApplicationLifecycle(
            RetentionPurgeService purgeService,
            PurgeOutcomeReporter outcomeReporter,
            FacadeFactory facadeFactory) {
        if (purgeService == null) {
            throw new IllegalArgumentException("purgeService must not be null.");
        }
        if (facadeFactory == null) {
            throw new IllegalArgumentException("facadeFactory must not be null.");
        }
        this.purgeService = purgeService;
        this.outcomeReporter = outcomeReporter != null ? outcomeReporter : DEFAULT_REPORTER;
        this.facadeFactory = facadeFactory;
    }

    /**
     * Executes Feature 3 startup initialization synchronously and at most once.
     *
     * <p>The internal state monitor is never held across retention purge file I/O,
     * outcome reporting callbacks, Feature 3 composition, or delegated session shutdown.</p>
     *
     * @param f1Services non-null bundle of ready Feature 1 services
     * @param f2Adapter non-null Feature 2 read adapter
     * @return immutable {@link StartupResult} carrying {@link LifecycleState#RUNNING} and purge summary
     * @throws IllegalArgumentException if {@code f1Services} or {@code f2Adapter} is {@code null}
     * @throws IllegalStateException if startup has already started/completed/failed/shut down,
     *         if shutdown is requested during initialization, or if purge/composition returns {@code null}
     */
    public StartupResult start(
            Feature3CompositionRoot.F1AdapterServices f1Services,
            F2ReadAdapter f2Adapter) {
        if (f1Services == null) {
            throw new IllegalArgumentException("f1Services must not be null.");
        }
        if (f2Adapter == null) {
            throw new IllegalArgumentException("f2Adapter must not be null.");
        }

        synchronized (stateLock) {
            if (state != LifecycleState.NOT_STARTED) {
                throw new IllegalStateException(
                        "Feature 3 lifecycle cannot start from state " + state + ".");
            }
            state = LifecycleState.INITIALIZING;
        }

        RetentionPurgeService.PurgeSummary summary;
        try {
            summary = purgeService.runStartupPurge();
            if (summary == null) {
                throw new IllegalStateException(
                        "RetentionPurgeService.runStartupPurge() returned null.");
            }
        } catch (RuntimeException | Error startupFailure) {
            markFailed();
            throw startupFailure;
        }

        synchronized (stateLock) {
            lastPurgeSummary = summary;
        }

        try {
            outcomeReporter.report(summary);
        } catch (RuntimeException reporterFailure) {
            System.err.println(
                    "Warning: Feature 3 startup purge outcome reporting failed; continuing startup.");
        } catch (Error fatalError) {
            markFailed();
            throw fatalError;
        }

        synchronized (stateLock) {
            if (shutdownRequested) {
                state = LifecycleState.SHUT_DOWN;
                throw new IllegalStateException(
                        "Feature 3 startup aborted because shutdown was requested during initialization.");
            }
        }

        AdvisoryFacade composed;
        try {
            composed = facadeFactory.create(f1Services, f2Adapter);
            if (composed == null) {
                throw new IllegalStateException(
                        "Feature 3 composition returned a null AdvisoryFacade.");
            }
        } catch (RuntimeException | Error compositionFailure) {
            markFailed();
            throw compositionFailure;
        }

        boolean abortedByShutdown = false;
        synchronized (stateLock) {
            if (shutdownRequested) {
                state = LifecycleState.SHUT_DOWN;
                abortedByShutdown = true;
            } else {
                advisoryFacade = composed;
                state = LifecycleState.RUNNING;
            }
        }

        if (abortedByShutdown) {
            composed.shutdownGuidanceSessions();
            throw new IllegalStateException(
                    "Feature 3 startup aborted because shutdown was requested during initialization.");
        }

        return new StartupResult(LifecycleState.RUNNING, summary);
    }

    /**
     * Sole publication point for the initialized {@link AdvisoryFacade}.
     *
     * <p>Note: Java cannot revoke an {@link AdvisoryFacade} reference already obtained by
     * a caller prior to {@link #shutdown()}; however, {@link #shutdown()} permanently closes
     * guidance session management so new sessions and post-shutdown guidance requests on any
     * retained reference fail closed.</p>
     *
     * @return the initialized {@link AdvisoryFacade} while {@link LifecycleState#RUNNING}
     * @throws IllegalStateException in {@code NOT_STARTED}, {@code INITIALIZING},
     *         {@code FAILED}, or {@code SHUT_DOWN}
     */
    public AdvisoryFacade getAdvisoryFacade() {
        synchronized (stateLock) {
            if (state != LifecycleState.RUNNING || advisoryFacade == null) {
                throw new IllegalStateException(
                        "AdvisoryFacade is unavailable in lifecycle state " + state + ".");
            }
            return advisoryFacade;
        }
    }

    /**
     * Explicitly shuts down Feature 3 guidance sessions in an idempotent, non-blocking manner.
     *
     * <p>Delegates session cleanup exclusively to {@link AdvisoryFacade#shutdownGuidanceSessions()}
     * outside the internal state lock. Calling {@code shutdown()} while
     * {@link LifecycleState#INITIALIZING} marks a cooperative abort without blocking or
     * deadlocking; calling {@code shutdown()} in {@link LifecycleState#FAILED} or
     * {@link LifecycleState#SHUT_DOWN} is an idempotent no-op preserving terminal state.</p>
     *
     * <p>Graceful shutdown limitation (Option A): once shutdown begins, new sessions and new
     * guidance requests are rejected immediately, while an already-running {@code AIHelper}
     * HTTP request that has passed entry validation cannot be cancelled and may finish
     * gracefully without mutating the cleared session buffer.</p>
     */
    public void shutdown() {
        AdvisoryFacade facadeToClose = null;
        synchronized (stateLock) {
            if (state == LifecycleState.NOT_STARTED) {
                shutdownRequested = true;
                state = LifecycleState.SHUT_DOWN;
                return;
            }
            if (state == LifecycleState.INITIALIZING) {
                shutdownRequested = true;
                return;
            }
            if (state == LifecycleState.RUNNING) {
                shutdownRequested = true;
                facadeToClose = advisoryFacade;
                advisoryFacade = null;
                state = LifecycleState.SHUT_DOWN;
            }
            // FAILED and SHUT_DOWN are terminal states: idempotent no-op.
        }
        if (facadeToClose != null) {
            facadeToClose.shutdownGuidanceSessions();
        }
    }

    /** @return current {@link LifecycleState} */
    public LifecycleState getState() {
        synchronized (stateLock) {
            return state;
        }
    }

    /**
     * @return the captured {@link RetentionPurgeService.PurgeSummary} once startup purge
     *         returns, or {@code null} if purge has not completed or failed unexpectedly
     */
    public RetentionPurgeService.PurgeSummary getLastPurgeSummary() {
        synchronized (stateLock) {
            return lastPurgeSummary;
        }
    }

    private void markFailed() {
        synchronized (stateLock) {
            advisoryFacade = null;
            state = LifecycleState.FAILED;
        }
    }

    private static String formatNonFatalPurgeWarning(RetentionPurgeService.PurgeSummary summary) {
        StringBuilder warning = new StringBuilder(
                "Warning: Feature 3 startup retention purge reported non-fatal cleanup failure(s):");
        if (!summary.aiLogSucceeded()) {
            warning.append(" [ai_log.txt: ")
                    .append(summary.aiLogError() != null ? summary.aiLogError() : "cleanup failed")
                    .append("]");
        }
        if (!summary.conversationHistorySucceeded()) {
            warning.append(" [f3_conversation_history.txt: ")
                    .append(summary.conversationHistoryError() != null
                            ? summary.conversationHistoryError()
                            : "cleanup failed")
                    .append("]");
        }
        if (!summary.rejectedRequestsSucceeded()) {
            warning.append(" [f3_rejected_requests.txt: ")
                    .append(summary.rejectedRequestsError() != null
                            ? summary.rejectedRequestsError()
                            : "cleanup failed")
                    .append("]");
        }
        return warning.toString();
    }
}
