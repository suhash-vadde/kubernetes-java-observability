# Observability design notes

Decisions in this repo, and the trade-offs behind them.

## One instrumentation API: Micrometer Observation
`@Observed` and the auto-instrumented `RestClient` produce **both** a timer
metric and a trace span from the same code path. The alternative — separate
Micrometer timers plus manual OpenTelemetry spans — drifts: names, tags and
coverage diverge. Observation keeps metric names and span names consistent.

## Vendor neutrality via OTLP
The app exports traces over OTLP to Tempo locally. In production the endpoint
points at an **OpenTelemetry Collector**, which handles batching, retries,
tail-based sampling (keep all errors, sample successes), and routing to
Tempo/Jaeger/vendor backends without app changes. No vendor SDK in the code.

## Sampling
100% locally (every demo request traceable), 10% head sampling in the Helm
values as a production starting point. Head sampling alone drops the traces
you need most (rare errors); pair it with collector tail sampling. Metrics and
logs are not sampled — they are the always-on signal; traces explain them.

## Cardinality discipline
Metric tags: `status`, `operation`, `dependency`, `application`, `environment`
— all bounded. Never `customerId`, `orderId`, `sku`, or full URLs as tags:
each unique value is a new Prometheus time series, and unbounded cardinality
is how Prometheus falls over. IDs go in logs and span attributes instead.

## Logs correlated, not duplicated
JSON logs carry `traceId`/`spanId` from MDC. The API error response also
returns the `traceId`, so a user report can be pasted into Tempo and the log
search. Log level discipline: 4xx/business rejections at WARN without stack
traces, 5xx at ERROR with stack trace. No request/response body logging
(PII and volume).

## Probes: liveness != readiness
- **Startup** probe: slow JVM start does not get killed by liveness.
- **Liveness**: only "process wedged" — no downstream checks, ever. A
  downstream outage must not restart every pod.
- **Readiness**: may include dependencies, but checks must be cheap, timed
  out and cached; every pod probing a sick dependency makes it sicker.
- Graceful shutdown + `preStop` sleep + PDB so deploys do not drop requests.

## Actuator exposure
Only `health,info,metrics,prometheus` are exposed. In production also:
separate management port or network policy so `/actuator/prometheus` is only
reachable by Prometheus, `show-details: when-authorized`, and never expose
`env`/`heapdump`/`threaddump` outside a break-glass process.

## Cost and retention
Metrics: 15s scrape, recording rules for expensive queries, retention by
need (7d local). Traces: sampled, short retention (24h local). Logs: the
expensive signal at volume — structured fields, no bodies, level discipline.
