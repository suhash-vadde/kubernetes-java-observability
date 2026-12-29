# Contributing

Thanks for looking. This is a portfolio/demo project, but it is maintained like a real one.

## Local setup

```bash
mvn test                 # unit + endpoint tests (Java 21)
docker compose up --build   # app + Prometheus + Grafana + Tempo
./samples/load.sh        # generate demo traffic
```

## Ground rules

- **No fake numbers.** Do not add throughput/latency/uptime claims that were not measured
  on stated hardware with a stated method. Demo traffic is synthetic and labelled as such.
- **Cardinality discipline.** New metric tags must be low-cardinality (status, operation,
  dependency). IDs belong in logs/traces, never in Prometheus labels.
- **Dashboards and alerts move with code.** If you rename a meter, update
  `observability/grafana/dashboards/`, `observability/prometheus/rules/` and the README
  metric table in the same PR. CI validates dashboard JSON, promtool rules, Helm and Kustomize.
- **Probes stay honest.** Liveness must not check downstream systems. Readiness checks
  must be cheap, timed out, and cached if they call anything remote.
- Keep the demo runnable with one `docker compose up`. New infrastructure needs a
  fallback or an opt-in profile.

## Pull requests

Small, focused PRs with a short "what / why / how verified" description. Run
`mvn -B verify` and, if you touched manifests, `helm lint helm/kubernetes-java-observability`
and `kubectl kustomize k8s`.
