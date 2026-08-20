# Java Systems Lab

A comprehensive Java 21 project covering algorithms, system design patterns, low-level design implementations, distributed systems, and performance engineering.

## Project Structure

```
java-systems-lab/
├── algorithms/       # Data structures, algorithms, and classic CS problems
├── distributed/      # Distributed systems patterns and implementations
├── lld/              # Low-level design problem solutions
├── performance/      # Performance profiling, tuning, and benchmarking
└── system-design/    # Scalable system design implementations
```

## Modules

### 1. Algorithms (`com.javasystemslab.algorithms`)

#### Advanced Data Structures (`algorithms.advanced`)

| Class | Description |
|-------|-------------|
| `FenwickTree` | Binary Indexed Tree for efficient prefix sum queries and point updates in O(log n) |
| `SegmentTree` | Range query tree supporting sum/min/max queries with lazy propagation |
| `UnionFind` | Disjoint Set Union with path compression and union by rank for connectivity queries |

#### Binary Trees (`algorithms.trees`)

| Class | Description |
|-------|-------------|
| `BinarySearchTree` | Self-balancing BST with insert, delete, search, and in-order traversal |
| `AVLTree` | Height-balanced BST with automatic rotations maintaining |height(left) - height(right)| ≤ 1 |
| `Trie` | Prefix tree for efficient string storage, autocomplete, and prefix search |

#### Dynamic Programming (`algorithms.dp`)

| Class | Description |
|-------|-------------|
| `Knapsack` | 0/1 Knapsack and Unbounded Knapsack problem solvers |
| `DynamicProgramming` | Classic DP problems including coin change, edit distance, and subset sum |
| `MatrixChain` | Matrix Chain Multiplication optimizer for minimizing scalar multiplication cost |
| `LCS` | Longest Common Subsequence solver using tabulation and memoization |

#### String Algorithms (`algorithms.strings`)

| Class | Description |
|-------|-------------|
| `StringMatching` | Naive and Boyer-Moore-Horspool string matching algorithms |
| `RabinKarp` | Rolling hash-based string search for multiple pattern matching |
| `KMPAlgorithm` | Knuth-Morris-Pratt pattern matching with failure function preprocessing |

#### Graph Algorithms (`algorithms.graphs`)

| Class | Description |
|-------|-------------|
| `WeightedGraph` | Adjacency list weighted graph with DFS, BFS, and connectivity checks |
| `TopologicalSort` | DAG topological ordering using Kahn's algorithm (BFS) and DFS-based approach |
| `DijkstraShortestPath` | Single-source shortest path using min-heap priority queue |
| `GraphAlgorithms` | Union-Find based cycle detection, MST (Kruskal's), and connected components |

---

### 2. Distributed Systems (`com.javasystemslab.distributed`)

#### Key-Value Store (`distributed.kvstore`)

| Class | Description |
|-------|-------------|
| `KVStore` | Thread-safe distributed key-value store with TTL support, persistence, and snapshots |
| `ConsistentHash` | Consistent hashing ring for partitioning keys across nodes with virtual nodes |
| `ReplicationManager` | Leader-follower replication with sync/async modes and automatic failover |

#### Publish-Subscribe (`distributed.pubsub`)

| Class | Description |
|-------|-------------|
| `MessageBroker` | Thread-safe message broker managing topics, subscriptions, and delivery |
| `Topic` | Named message topic with subscriber management and message retention |
| `Message` | Immutable message with ID, content, timestamp, headers, and TTL |
| `Subscriber` | Functional interface for receiving messages from topics |

#### Job Scheduler (`distributed.jobscheduler`)

| Class | Description |
|-------|-------------|
| `JobScheduler` | Cron-expression based job scheduler with pause/resume and execution history |
| `Job` | Represents a schedulable task with retry logic and state management |
| `Worker` | Thread pool worker that pulls and executes jobs from the scheduler |
| `JobStatus` | Enum defining job states: PENDING, RUNNING, COMPLETED, FAILED, CANCELLED |

#### Distributed Lock (`distributed.distributedlock`)

| Class | Description |
|-------|-------------|
| `DistributedLock` | JVM-based distributed lock using `ReentrantLock` with lease expiry and watchdog renewal |
| `LockManager` | Central lock manager for acquiring, releasing, and querying lock status |
| `LockInfo` | Lock metadata including owner, creation time, expiry, and renewal count |

---

### 3. Low-Level Design (`com.javasystemslab.lld`)

#### Parking Lot (`lld.parkinglot`)

| Class | Description |
|-------|-------------|
| `ParkingLot` | Singleton parking lot managing spots, vehicles, tickets, and fee calculation |
| `ParkingSpot` | Represents a parking space with type (SMALL/MEDIUM/LARGE) and occupancy |
| `Vehicle` | Vehicle entity with type, license plate, and owner information |
| `Ticket` | Parking ticket with entry/exit times and fee calculation |
| `ParkingStrategy` | Strategy interface for finding available spots (Nearest, Largest, etc.) |

#### Elevator (`lld.elevator`)

| Class | Description |
|-------|-------------|
| `Elevator` | Single elevator with floor movement, request queue, and state management |
| `ElevatorController` | Multi-elevator controller using SCAN algorithm for request dispatch |
| `Request` | Elevator request with source/destination floors and direction |
| `Direction` | Enum for UP, DOWN, and IDLE movement states |

#### Task Scheduler (`lld.scheduler`)

| Class | Description |
|-------|-------------|
| `TaskScheduler` | Cron-based scheduler with fixed-rate, fixed-delay, and one-shot execution |
| `ScheduledTask` | Task wrapper with schedule, state, retry count, and execution history |
| `CronExpression` | Cron parser supporting 5-field expressions (minute through day-of-week) |

#### Workflow Engine (`lld.workflowengine`)

| Class | Description |
|-------|-------------|
| `WorkflowEngine` | Executes multi-step workflows with dependency ordering and retry support |
| `Workflow` | Workflow definition containing ordered steps |
| `WorkflowStep` | Individual step with name, action, dependencies, and retry configuration |
| `WorkflowResult` | Execution result with status, timing, and per-step outcomes |

#### Rate Limiter (`lld.ratelimiter`)

| Class | Description |
|-------|-------------|
| `TokenBucket` | Token bucket algorithm with configurable refill rate and burst capacity |
| `SlidingWindow` | Sliding window counter for smooth rate limiting with boundary handling |
| `LeakyBucket` | Leaky bucket algorithm for traffic shaping with constant outflow rate |
| `RateLimiter` | Common interface for all rate limiter implementations |

---

### 4. Performance Engineering (`com.javasystemslab.performance`)

#### Profiling (`performance.profiling`)

| Class | Description |
|-------|-------------|
| `CPUTProfiler` | CPU sampling profiler tracking method execution time via JMX ThreadMXBean |
| `MemoryProfiler` | Memory allocation profiler measuring object creation rates and GC impact |
| `FlameGraph` | Call stack sampling and flame graph visualization data structure |

#### Garbage Collection (`performance.gc`)

| Class | Description |
|-------|-------------|
| `ObjectPool` | Generic object pool with min/max sizing, borrow/return, and eviction |
| `WeakReferenceCache` | GC-friendly cache using `WeakReference` with automatic cleanup |
| `GCTuning` | JVM GC parameter tuning helper with throughput/latency/balanced presets |

#### Concurrency (`performance.concurrency`)

| Class | Description |
|-------|-------------|
| `VirtualThreadDemo` | Java 21 virtual thread benchmarks comparing platform vs virtual thread throughput |
| `ConcurrentHashMapPerf` | `ConcurrentHashMap` vs `Collections.synchronizedMap` performance comparison |
| `LockFreeStack` | Lock-free stack using `AtomicReference` CAS operations for thread-safe push/pop |

#### JMH Benchmarks (`performance.jmh`)

| Class | Description |
|-------|-------------|
| `StringBenchmark` | JMH microbenchmark comparing String concatenation methods (+, concat, StringBuilder) |
| `CollectionBenchmark` | JMH microbenchmark comparing ArrayList vs LinkedList add/get/remove performance |
| `JMHBenchmark` | JMH setup template with warmup, measurement, and fork configuration |

---

### 5. System Design (`com.javasystemslab.systemdesign`)

#### News Feed (`systemdesign.feed`)

| Class | Description |
|-------|-------------|
| `FeedPost` | Immutable post entity with author, content, timestamp, and engagement metrics |
| `UserFeed` | Fan-out-on-write feed builder assembling posts from followed users |
| `FanoutService` | Writes new posts to all followers' feeds (fan-out-on-write pattern) |
| `NewsFeedService` | Orchestrates feed generation, post publishing, and like/comment interactions |

#### Payment Processing (`systemdesign.payment`)

| Class | Description |
|-------|-------------|
| `PaymentGateway` | Gateway interface with `PaymentResult`, `PaymentStatus`, and processing contract |
| `Payment` | Payment entity with amount, currency, payer/payee, method, and status |
| `PaymentService` | Orchestrates payment creation, gateway submission, and transaction lifecycle |
| `TransactionManager` | Idempotent transaction manager with begin/commit/rollback and retry logic |

#### URL Shortener (`systemdesign.urlshortener`)

| Class | Description |
|-------|-------------|
| `URLShortener` | Main service with hash generation, storage, rate limiting, and URL expansion |
| `HashGenerator` | SHA-256 based base62 code generator with salt support and thread safety |
| `URLStore` | Thread-safe `ConcurrentHashMap` storage with TTL-based expiry and auto-cleanup |
| `ShortURL` | Short URL entity with click tracking, expiry, and creator metadata |

#### Notification System (`systemdesign.notification`)

| Class | Description |
|-------|-------------|
| `NotificationService` | Template-based notification sender with bulk dispatch and delivery tracking |
| `NotificationTemplate` | Mustache-style template with `{{variable}}` placeholder substitution |
| `Notification` | Notification entity with delivery lifecycle (PENDING → SENT → DELIVERED/FAILED) |
| `NotificationChannel` | Enum for EMAIL, SMS, PUSH, and IN_APP channels with metadata |

---

## Build & Run

```bash
# Build all modules
mvn clean compile

# Run all tests
mvn test

# Run a specific class
mvn exec:java -Dexec.mainClass="com.javasystemslab.algorithms.graphs.DijkstraShortestPath"

# Generate fat jar
mvn package
```

## Requirements

- Java 21+
- Maven 3.8+

## License

MIT
