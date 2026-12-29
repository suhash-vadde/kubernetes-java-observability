# Grafana dashboard

`observability/grafana/dashboards/service-overview.json` is provisioned
automatically by docker-compose (Grafana -> Dashboards -> "Kubernetes Java
Observability — Service Overview"). To import it into an existing Grafana:
Dashboards -> New -> Import, upload the JSON, select your Prometheus datasource
(the JSON expects datasource uid `prometheus`; Grafana will prompt to remap).
Panels filter on `job="kubernetes-java-observability"`, which matches the
compose scrape job; in Kubernetes adjust the `job` label to whatever your
Prometheus scrape/ServiceMonitor assigns.

## What a screenshot of it should show

> Honest note: no screenshot is committed yet, because a screenshot of empty
> panels proves nothing and a screenshot of staged traffic proves little more.
> Run the stack, generate traffic with `./samples/load.sh`, wait ~1 minute,
> and capture the dashboard with the panels below populated. Save it as
> `docs/dashboard-screenshot.png` and link it from the README.

Panels, top to bottom (RED method first, then saturation, then business):

1. **Request rate by status** — traffic shape and status mix at a glance.
2. **Error ratio 5xx (%)** — the availability SLI, visually.
3. **Latency p50/p95/p99** — histogram quantiles; p99 separates from p50 first
   when a downstream degrades.
4. **Orders created by outcome** — business signal: accepted vs out-of-stock.
5. **JVM heap used vs max** and **GC pause / process CPU** — saturation (USE).
6. **Orders in flight**, **inventory-check p95**, **target up** — concurrency,
   downstream health, scrape health.

With `./samples/load.sh` running you should see: steady 201s, periodic 409s in
the orders panel (not the 5xx panel — rejections are not errors), latency
spikes from the injected 600 ms calls, and a small 5xx bump from the injected
errors. That distinction — business rejection vs server error — is deliberate.
