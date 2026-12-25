# ShardShift

[**Open the interactive lab →**](https://rsreehari18.github.io/shardshift/) · [Java placement engine](Placement.java) · [CLI](ShardShift.java) · [Tests](PlacementTest.java)

Add one server to six. How many of 10,000 keys change owners? Compare three strategies in Java, then switch to the failure scenario and trace an order.

| Strategy | Keys moved | Peak / mean load | Lookup |
| --- | ---: | ---: | --- |
| Modulo | 8,637 | 1.02× | O(1) |
| Consistent ring, 64 points per server | 1,371 | 1.17× | O(log(NV)) |
| Rendezvous | 1,388 | 1.03× | O(N) |

These are reproducible simulation results for the default IDs, not production traffic. N is server count and V is points per server. Lookup assumes bounded key length and excludes setup. The ring needs O(NV) storage and sorting. Rendezvous trades additional hashing for a smaller routing table.

## Why do the results differ?

Changing the divisor changes most remainders. On the ring, a new point only takes over its counterclockwise interval. With rendezvous hashing a server joins by competing with the previous winner. Existing servers keep their scores. Both stable strategies should move keys only to the newcomer on addition and only away from the failed node on removal.

[The tests](PlacementTest.java) check these invariants across 96 configurations, compare ordered map lookup with a linear scan, and verify that discovery order cannot affect placement. A moved key represents a change of primary owner. The model assumes equal key size and ignores replicas, request patterns and migration bandwidth.

## Failure drill

Run `java ShardShift 6 lose 64` after compilation. The same workload now loses server 02. The ring moves 1,430 keys, rendezvous moves 1,673 and modulo moves 8,397. Both stable strategies leave every surviving server's original keys in place. They disagree on the count because server 02 owned different sets of keys before it failed.

Try a file containing the same key on every line. All three strategies put 100% of that workload on one server. Adding ring points cannot split a single hot key. The test suite covers this case too.

## Run locally

```sh
javac Placement.java ShardShift.java PlacementTest.java
java PlacementTest
java ShardShift
java ShardShift 6 lose 64
java ShardShift --export
cd docs
jwebserver -b 127.0.0.1 -p 8080
```

Use JDK 17+ for the engine and JDK 21 for the full walkthrough, including the bundled web server. Open [localhost:8080](http://127.0.0.1:8080) to view the interactive results. For a custom workload run `java ShardShift 6 add 64 keys.txt` from the repository root with one UTF-8 key per line. Repeated keys count repeatedly. The arguments are starting server count, event (add a node or lose node 2), points per server and optional key file.

The browser uses a Java-generated snapshot of 1.8 million assignments. Each server ID fits in a single byte. Reusing placements across adjacent cluster sizes keeps the snapshot at 1.8 MB. CI regenerates the snapshot byte for byte and checks the default results in a headless browser.

Background reading · [Dynamo, section 4.2 on partitioning](https://web.eecs.umich.edu/~manosk/assets/papers/dynamo.pdf) · [Highest random weight mapping](https://www.eecs.umich.edu/techreports/cse/96/CSE-TR-316-96.pdf)
