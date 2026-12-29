# Runbook (example)

The workflow every alert should support: **alert -> dashboard -> trace -> logs -> fix**.
Each alert annotation links back to a section here.

## AppDown
1. `kubectl get pods -n observability-demo` — pending, crash-looping, OOMKilled?
2. `kubectl describe pod` events: image pull, probe failures, resource pressure.
3. `kubectl logs --previous` — the JSON logs include the exception and traceId.
4. If readiness fails but liveness passes, check the `inventory` health
   component: a downstream problem should drain traffic, not restart pods.

## Error budget burn
1. Grafana dashboard: which status codes, since when, correlated with a deploy?
2. Tempo: search traces with `status=error` in the window; open a slow/error
   trace and read the span tree (order -> inventory check).
3. Logs: filter by the traceId from the trace (or from the API error response).
4. Decide: rollback, feature-flag off, scale, or fix forward — then watch the
   burn rate, not just the error count, return to normal.

## High latency
1. p95 panel vs inventory-check p95: is time spent in this service or downstream?
2. JVM panels: GC pause rate and heap — GC thrash looks like "random" latency.
3. CPU throttling: compare usage against limits (`container_cpu_cfs_throttled_seconds_total`
   in a real cluster); throttled JVMs show p99 spikes with low average CPU.
4. Trace waterfall for the slowest requests confirms where the time went.

## JVM heap
Heap > 85% for 10m is a ticket, not a page. Check GC pause trend and old-gen
growth across deploys before raising limits; raising memory on a leak only
delays the OOMKill. Heap dump only on a drained pod, never as a first step.
