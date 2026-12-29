# Kubernetes Java Observability

A runnable Spring Boot service that shows how I make microservices **debuggable in
production**: Micrometer/Prometheus metrics, OpenTelemetry traces (OTLP), structured
JSON logs correlated by `traceId`, a provisioned Grafana dashboard, SLO burn-rate
alerts, and Kubernetes + Helm deployment with correct probes and autoscaling.

**Stack:** Java 21 · Spring Boot 3.4 · Actuator / Micrometer · OpenTelemetry (OTLP) ·
Prometheus · Grafana · Tempo · Kubernetes · Helm · Docker Compose · JUnit 5 / Mockito

> Portfolio demo by **Suhash Vadde, Senior Java Developer** (telecom, retail, banking).
> It is intentionally small and honest: **no production users, traffic, uptime or
> performance numbers are claimed.** All traffic is synthetic (`samples/load.sh`),
> the inventory dependency is simulated in-process, and every threshold is labelled
> as an example to tune. The patterns mirror production systems I have worked on.

## The problem: blind microservices, slow MTTR

The service is up. Health checks are green. And users are still failing.

That is the normal failure mode of microservices: a downstream slows down, retries
amplify it, thread pools fill, p99 latency explodes while averages look fine, and
the team burns the first hour of the incident just answering *"where is the time
going, and which requests are failing?"* — because logs have no trace IDs, metrics
have no business dimension, and alerts fire on CPU instead of user impact.

This repo wires the three signals together so that question takes minutes:

| Signal | Implementation here | Question it answers |
|---|---|---|
| **Metrics** | Micrometer → `/actuator/prometheus`, histogram buckets, business counters | Is it broken, how badly, since when? (RED + SLO burn) |
| **Traces** | Micrometer Observation → OpenTelemetry bridge → OTLP → Tempo | Which hop is slow/failing for *this* request? |
| **Logs** | JSON (Logstash encoder) with `traceId`/`spanId` from MDC | What exactly happened, joined to the trace? |
| **Alerts** | Multi-window SLO burn-rate rules + runbook links | Page on user impact, not on noise |
| **Platform** | k8s probes/HPA/PDB, Helm chart, graceful shutdown | Deploy and scale without dropping requests |

The API even returns the `traceId` in error responses, so a user report
("failed at 10:03, traceId `abc…`") pastes straight into Tempo and log search.

## Architecture

```mermaid
flowchart LR
  Client -->|POST /api/orders| App[Spring Boot app<br/>Actuator + Micrometer]
  App -->|RestClient, traceparent<br/>propagated| Inv[Inventory endpoint<br/>simulated downstream]
  App -->|scrape /actuator/prometheus| Prom[(Prometheus<br/>+ recording/alert rules)]
  App -->|OTLP traces :4318| Tempo[(Tempo)]
  App -->|JSON logs + traceId| Logs[stdout -> Loki/ELK<br/>in a real cluster]
  Prom --> Graf[Grafana dashboard<br/>RED + JVM + business]
  Tempo --> Graf
  Prom -. burn-rate alerts .-> AM[Alertmanager<br/>your paging tool]
  subgraph Kubernetes
    App
    HPA[HPA cpu/mem] --> App
    Probes[startup/liveness/readiness] --> App
  end
```

One instrumentation API does double duty: `@Observed` on `OrderService` and
`InventoryClient` produces **both** a timer metric and a trace span, so metric
names and span names cannot drift apart. Design rationale and trade-offs:
[docs/observability-design.md](docs/observability-design.md).

## Quickstart — full stack locally (recommended)

```bash
docker compose up --build
./samples/load.sh            # synthetic traffic: orders, 409s, latency, a few 500s
```

Then open:

| What | URL | Notes |
|---|---|---|
| Grafana dashboard | http://localhost:3000 | admin / admin (demo only), dashboard is provisioned |
| Prometheus | http://localhost:9090 | try `slo:http_error_ratio:rate5m`, check Alerts tab |
| Tempo (via Grafana Explore) | http://localhost:3000/explore | search service `kubernetes-java-observability` |
| App health / metrics | http://localhost:8080/actuator/health · `/actuator/prometheus` | |
| JSON logs | `docker compose logs app` | one JSON object per line, with `traceId` |

Try it by hand:

```bash
curl -s -X POST localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d '{"customerId":"cust-1","sku":"SKU-1","quantity":2,"amount":49.99}'
curl -s -X POST localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d '{"customerId":"cust-1","sku":"OUT-OF-STOCK","quantity":1,"amount":9.99}'   # 409 + traceId
curl -s 'localhost:8080/api/demo/latency?ms=600'   # watch p95 move (compose only)
curl -s localhost:8080/api/demo/error              # watch error ratio / burn alert
```

Local dev without Docker for the app: `docker compose up prometheus grafana tempo`,
then `DEMO_ENDPOINTS_ENABLED=true mvn spring-boot:run` (plain-text logs under the
`local` profile if you add `--spring.profiles.active=local`). Tests: `mvn test`.

## Quickstart — Kubernetes

```bash
docker build -t kubernetes-java-observability:0.1.0 .
# kind/minikube: load the image, or push to your registry and update the image name
kubectl apply -k k8s/
kubectl -n observability-demo rollout status deployment/kubernetes-java-observability
kubectl -n observability-demo port-forward svc/kubernetes-java-observability 8080:80
curl localhost:8080/actuator/health/readiness
```

Or with Helm (same resources, values-driven):

```bash
helm install demo helm/kubernetes-java-observability \
  --namespace observability-demo --create-namespace \
  --set image.repository=<your-registry>/kubernetes-java-observability \
  --set config.otlpTracesEndpoint=http://tempo.monitoring.svc.cluster.local:4318/v1/traces
helm lint helm/kubernetes-java-observability   # also run in CI, with promtool + kustomize
```

Manifests include: Deployment (2 replicas, resource requests/limits, non-root,
read-only root FS, topology spread), Service, ConfigMap, HPA (CPU 70% / memory 80%,
2–6 replicas), PodDisruptionBudget, ServiceAccount (no token automount), and an
optional Prometheus Operator `ServiceMonitor`. Probes are deliberately split:
**startup** protects slow JVM starts, **liveness** checks only the process,
**readiness** includes the dependency health component — flip
`INVENTORY_HEALTHY=false` in the ConfigMap and watch the pod drain instead of restart.

> In a cluster you still need Prometheus/Grafana/Tempo (or an OTel Collector)
> installed — e.g. kube-prometheus-stack. This repo ships the app, its dashboard
> JSON, recording/alert rules and scrape config to plug into that stack; it does
> not pretend to be a full platform install.

## Dashboard

`observability/grafana/dashboards/service-overview.json` is provisioned automatically
in compose and importable into any Grafana. Panels follow RED → saturation → business:
request rate by status, 5xx error ratio, p50/p95/p99 latency, orders by outcome,
JVM heap/GC/CPU, orders in flight, downstream (inventory) p95, scrape health.

**Screenshot:** none is committed yet — a screenshot of empty panels proves nothing.
Run the stack, run `./samples/load.sh`, wait a minute, and the dashboard shows steady
201s, periodic 409s in the *orders* panel (business rejections, deliberately not in
the 5xx panel), p95 spikes from injected latency, and a small error-ratio bump.
Panel-by-panel description and capture instructions: [docs/dashboard.md](docs/dashboard.md).

## Metrics that matter here

| Meter | Type | Why |
|---|---|---|
| `http.server.requests` | timer + histogram | RED duration; buckets make p95/p99 and SLO math possible |
| `orders.created{status}` | counter | Business outcome: accepted vs rejected (low-cardinality tag only) |
| `orders.value` | distribution summary | Order value distribution for business dashboards |
| `orders.inflight` | gauge | Concurrency saturation before thread-pool queueing hides it |
| `orders.place`, `inventory.check` | `@Observed` timers + spans | Service vs downstream time, same names in metrics and traces |
| `jvm.*`, `process.cpu.usage` | Actuator defaults | Heap, GC pause, CPU — the usual latency suspects |

No `customerId`/`orderId`/`sku` metric tags, ever: unbounded cardinality is how
Prometheus dies. IDs live in logs and span attributes.

## SLOs and alerts (examples, tune them)

99.9% availability over 30 days and p95 < 300 ms as *example* SLOs, with
multi-window burn-rate alerts (fast burn pages, slow burn tickets), latency,
heap, crash-loop and HPA-saturation rules. Definitions, budget math and caveats:
[docs/slo.md](docs/slo.md). Alert → dashboard → trace → logs workflow:
[docs/runbook.md](docs/runbook.md).

## Interview talking points

- **Why Observation API instead of manual spans + timers?** One code path emits both
  signals with consistent names/tags; separate instrumentation drifts. Vendor
  neutrality comes from OTLP + a Collector in production (batching, tail sampling,
  routing) — no vendor SDK in the app.
- **Sampling:** 100% locally, ~10% head sampling as a prod starting point, plus
  collector tail sampling so error traces are kept. Metrics/logs are not sampled;
  traces explain what metrics detect.
- **Cardinality:** the fastest way to take down Prometheus is tagging by user/order
  ID. Bounded tags only; IDs in logs/traces.
- **Liveness vs readiness:** liveness = wedged process only. Putting downstream
  checks in liveness turns a dependency outage into a restart storm. Readiness
  checks must be cheap, timed out and cached.
- **Alert on burn rate, not CPU:** pages should mean users are burning error
  budget. CPU is a dashboard panel and an HPA input, not a page.
- **p95/p99 over averages:** averages hide the tail that users feel; histogram
  buckets (not client-side percentiles) so quantiles aggregate across pods.
- **Graceful shutdown is an observability-adjacent correctness issue:** `preStop`
  drain + Spring graceful shutdown + PDB, or every deploy is a small outage.
- **Actuator security:** only health/info/metrics/prometheus exposed; in prod,
  management port or network policy, `show-details: when-authorized`, never
  `env`/`heapdump` by default.
- **What I would add next in production:** OTel Collector with tail sampling,
  exemplars linking histogram buckets to trace IDs, Loki log shipping with
  trace-to-logs in Grafana, Prometheus Adapter custom-metric HPA (latency/queue
  depth, not just CPU), continuous profiling, and synthetic checks from outside
  the cluster — server-side SLIs are the debugging view, not the user's truth.

## Project layout

| Path | What it shows |
|---|---|
| `service/OrderService.java` | `@Observed`, business counter/summary/gauge, cardinality discipline |
| `service/InventoryClient.java` | Instrumented `RestClient`, automatic `traceparent` propagation |
| `api/GlobalExceptionHandler.java` | RFC 9457 errors with `traceId` returned to the caller |
| `health/InventoryHealthIndicator.java` | Readiness contributor, liveness/readiness split |
| `config/ObservabilityConfig.java` | `ObservedAspect`, common low-cardinality tags |
| `src/main/resources/logback-spring.xml` | JSON logs in containers, readable logs locally |
| `observability/` | Prometheus config + SLO/alert rules, Tempo config, Grafana provisioning + dashboard JSON |
| `k8s/` | Kustomize manifests: deployment/service/HPA/PDB/configmap/probes |
| `helm/kubernetes-java-observability/` | Helm chart mirroring the manifests, values-driven |
| `docker-compose.yml` | App + Prometheus + Grafana + Tempo, one command |
| `docs/` | SLOs, runbook, dashboard guide, design trade-offs |
| `src/test/...` | Metric assertions, controller/problem-detail tests, probe + scrape endpoint tests |
| `.github/workflows/ci.yml` | `mvn verify`, Docker build, promtool, Helm lint/template, Kustomize |

## Roadmap

- [ ] OTel Collector in compose (tail sampling, log pipeline) between app and Tempo
- [ ] Loki + Grafana trace-to-logs linking; exemplars on latency histograms
- [ ] Second real service instead of in-process inventory simulation
- [ ] Prometheus Adapter custom-metric HPA example (p95 / in-flight based)
- [ ] Dashboard screenshot captured from a real local run (see docs/dashboard.md)
- [ ] Testcontainers smoke test of the full compose stack
- [ ] Alertmanager routing example (severity-based, inhibition rules)

## License

MIT — see [LICENSE](LICENSE). Contributions welcome, see [CONTRIBUTING.md](CONTRIBUTING.md).
