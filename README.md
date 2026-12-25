# ShardShift

[**Open the interactive lab →**](https://rsreehari18.github.io/shardshift/) · [Placement code](docs/engine.mjs) · [Tests](test.mjs)

Add one server to six. How many of 10,000 keys change owners? Compare strategies on identical inputs, then remove server 02 and trace your own key.

| Strategy | Keys moved | Peak / mean load | Lookup |
| --- | ---: | ---: | --- |
| Modulo | 8,637 | 1.02× | O(1) |
| Consistent ring, 64 points per server | 1,371 | 1.17× | O(log(NV)) |
| Rendezvous | 1,388 | 1.03× | O(N) |

These are reproducible simulation results for the default IDs, not production traffic. N is server count and V is points per server. Lookup assumes bounded key length and excludes setup. The ring needs O(NV) storage and sorting. Rendezvous trades additional hashing for a smaller routing table.

## Why do the results differ?

Changing the divisor changes most remainders. On the ring, a new point only takes over its counterclockwise interval. With rendezvous hashing a server joins by competing with the previous winner. Existing servers keep their scores. Both stable strategies should move keys only to the newcomer on addition and only away from the failed node on removal.

[The tests](test.mjs) check these invariants across 96 configurations, compare binary search with a linear scan, and verify that discovery order cannot affect placement. A moved key represents a change of primary owner. The model assumes equal key size and ignores replicas, requests and migration bandwidth.

## Run locally

```sh
node --test test.mjs
python -m http.server 8080 --directory docs --bind 127.0.0.1
```

Open [localhost:8080](http://127.0.0.1:8080). No packages, server-side state or telemetry. Use Node 22 for the tests.

Background reading · [Dynamo, section 4.2 on partitioning](https://web.eecs.umich.edu/~manosk/assets/papers/dynamo.pdf) · [Highest random weight mapping](https://www.eecs.umich.edu/techreports/cse/96/CSE-TR-316-96.pdf)
