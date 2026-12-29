# SLOs and alerting

Example SLOs for this service. The numbers are a starting point to discuss with
product/owners, not a claim about any real system.

| SLI | Definition | SLO (example) | Measured by |
|---|---|---|---|
| Availability | Non-5xx responses / all responses | 99.9% over 30 days | `slo:http_error_ratio:*` recording rules |
| Latency | p95 of `http.server.requests` | < 300 ms over 30 days | `slo:http_latency_p95:rate5m` |
| Freshness of signal | Prometheus scrape success | `up == 1` | `AppDown` alert |

## Error budget and burn alerts

99.9% over 30 days = 0.1% error budget (ratio 0.001, roughly 43 minutes of full
outage per month). Alerts fire on **burn rate** (how fast the budget is being
spent), not on raw error count, using multi-window pairs so a brief blip does
not page and a slow leak does not hide:

- **Fast burn (page):** 1h and 5m error ratio both > 14.4 x budget.
  At that rate the monthly budget is gone in about 2 days.
- **Slow burn (ticket):** 6h and 3d error ratio both > 6 x budget.

Rules live in `observability/prometheus/rules/`. Pair burn alerts with an
`AppDown`/no-traffic alert: with zero traffic the error ratio is undefined and
burn alerts correctly stay silent, which must not be mistaken for "healthy".

## What an SLO is not

- Not a dashboard decoration: if the budget is exhausted, the agreed response
  (freeze risky releases, prioritise reliability work) has to exist beforehand.
- Not 100%: chasing the last nine costs more than users can perceive, and
  downstream dependencies cap what is achievable.
- Not measured from inside one pod: client-side / edge measurement is the
  user's truth; server metrics are the debugging view. This demo measures the
  server side and says so.
