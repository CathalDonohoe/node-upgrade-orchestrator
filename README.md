# Node Upgrade Orchestrator

![CI](https://github.com/CathalDonohoe/node-upgrade-orchestrator/actions/workflows/ci.yml/badge.svg)
![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
![Camunda 8](https://img.shields.io/badge/Camunda-8.10-FC5D0D?logo=camunda&logoColor=white)

Workflow-driven software upgrades for a fleet of radio nodes, built with **Java 21**, **Spring Boot** and **Camunda 8**.

Upgrading network equipment at scale is risky: a node that fails mid-upgrade takes coverage down with it. This project models the upgrade as an explicit BPMN workflow. Every node is pre-checked, backed up, upgraded and verified, and if anything goes wrong it is **automatically rolled back** to its previous version. Each upgrade is a process instance you can watch step by step in Camunda Operate.

The radio nodes are simulated, and failures are injected at configurable rates so the rollback paths actually get exercised.

## The workflow

```mermaid
flowchart LR
    A([Upgrade requested]) --> B[Run pre-checks]
    B --> C{Pre-checks<br/>passed?}
    C -- no --> R([Upgrade rejected])
    C -- yes --> D[Back up node<br/>configuration]
    D --> E[Upgrade software]
    E --> F{Upgrade<br/>succeeded?}
    F -- yes --> G[Verify node health]
    G --> H{Node<br/>healthy?}
    H -- yes --> I([Node upgraded])
    F -- no --> J[Roll back to<br/>previous version]
    H -- no --> J
    J --> K([Node rolled back])
```

The executable model lives in [`src/main/resources/bpmn/node-upgrade.bpmn`](src/main/resources/bpmn/node-upgrade.bpmn). Open it in [Camunda Desktop Modeler](https://camunda.com/download/modeler/) to see the diagram.

## Architecture

```mermaid
flowchart LR
    client[REST client] -->|POST /api/upgrades| api[UpgradeController]
    api -->|start process instance| camunda[(Camunda 8<br/>Orchestration Cluster)]
    camunda -->|activate jobs| workers[Job workers]
    workers --> ops[NodeOperations<br/>simulator]
    ops --> inv[(Node inventory)]
    workers -->|complete job + variables| camunda
```

| Component | Responsibility |
|---|---|
| `UpgradeController` | REST API: list nodes, request an upgrade |
| `UpgradeProcessStarter` | Starts `node-upgrade` process instances via the Camunda client |
| `UpgradeWorkers` | One `@JobWorker` per service task; returns variables that drive the gateways |
| `NodeOperations` | Simulated pre-check, backup, upgrade, verify and rollback with failure injection |
| `NodeInventory` | In-memory fleet of radio nodes |

## Running locally

**Prerequisites:** Java 21, Docker Desktop.

1. **Start Camunda 8** using the official lightweight Docker Compose setup. Download `docker-compose-8.10.zip` from the [Camunda distributions releases](https://github.com/camunda/camunda-distributions/releases), extract it and run:
   ```bash
   docker compose up -d
   ```
   Operate is then available at http://localhost:8080/operate (user `demo`, password `demo`).

2. **Start the orchestrator**:
   ```bash
   ./mvnw spring-boot:run
   ```
   The BPMN model is deployed to Camunda automatically on startup. The app listens on port **8081**.

3. **Request an upgrade.**

   Windows PowerShell:
   ```powershell
   Invoke-RestMethod http://localhost:8081/api/nodes

   Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/upgrades -ContentType "application/json" -Body '{"nodeId": "RBS-ATH-001", "targetVersion": "24.Q4"}'
   ```

   Upgrade the whole fleet at once:
   ```powershell
   foreach ($n in "RBS-ATH-002","RBS-LFD-001","RBS-SLG-001","RBS-GWY-001") {
     Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/upgrades -ContentType "application/json" -Body "{`"nodeId`": `"$n`", `"targetVersion`": `"25.Q1`"}"
   }
   ```

   macOS / Linux (in Windows PowerShell 5.1, `curl` is an alias for `Invoke-WebRequest`, so use `curl.exe` there):
   ```bash
   curl -X POST http://localhost:8081/api/upgrades \
        -H "Content-Type: application/json" \
        -d '{"nodeId": "RBS-ATH-001", "targetVersion": "24.Q4"}'
   ```

4. **Watch it run** in Operate. Request a few upgrades and you will see some take the rollback path. `RBS-GWY-001` starts out `DEGRADED`, so its pre-checks fail and the upgrade is rejected. Requesting a version a node already runs is rejected the same way.

## Running on Kubernetes

The repo includes a multi-stage `Dockerfile` and a Helm chart in [`helm/node-upgrade-orchestrator`](helm/node-upgrade-orchestrator). These steps deploy to a local [kind](https://kind.sigs.k8s.io/) cluster on Docker Desktop, with Camunda still running in Docker Compose on the host.

```bash
# 1. Build the image and load it into the kind cluster
docker build -t node-upgrade-orchestrator:0.1.0 .
kind load docker-image node-upgrade-orchestrator:0.1.0 --name dev

# 2. Install the chart
helm install orchestrator ./helm/node-upgrade-orchestrator
kubectl rollout status deployment/orchestrator-node-upgrade-orchestrator

# 3. Reach the API
kubectl port-forward svc/orchestrator-node-upgrade-orchestrator 8081:8081
```

Then use the same API calls as above. Pods reach Camunda on the host through `host.docker.internal`. To use a Camunda instance inside the cluster instead, override `camunda.restAddress` and `camunda.grpcAddress`.

What the chart sets up:
- **Health probes** on Spring Boot's liveness and readiness endpoints, plus a startup probe so slow JVM starts aren't killed
- **A locked-down container:** runs as a non-root user, read-only root filesystem, all Linux capabilities dropped, default seccomp profile
- **Memory-aware JVM:** the heap is sized from the container's memory limit (`MaxRAMPercentage`)
- **Graceful shutdown**, so in-flight requests finish before a pod stops

## Continuous delivery with Jenkins

The [`Jenkinsfile`](Jenkinsfile) is a few lines long, because the pipeline itself lives in a shared library: [jenkins-pipeline-library](https://github.com/CathalDonohoe/jenkins-pipeline-library).

```mermaid
flowchart LR
    A[Build & test<br/><i>unit tests</i>] --> B[Build image<br/><i>tagged with commit</i>]
    B --> C[Load into kind]
    C --> D[Helm deploy<br/><i>waits for rollout</i>]
    D --> E[Smoke test<br/><i>readiness endpoint</i>]
```

Each build's image is tagged with the version and commit (for example `0.1.0-3f9c2ab`), so you can trace exactly which commit is running in the cluster. The library repo includes a local Jenkins that is configured entirely as code, with this job already set up.

The two pipelines split the work:

- **GitHub Actions** runs on every push: the full test suite (including the process tests on a real Camunda engine), the image build and the Helm lint.
- **Jenkins** handles delivery: unit tests, then build, deploy and smoke-test the result in the cluster. It skips the process tests (`-DexcludedGroups=process`), because Testcontainers can't reach the containers it starts from inside the Jenkins container. Those tests are tagged `@Tag("process")` so they can be excluded by name.

## Configuration

| Property | Default | Description |
|---|---|---|
| `orchestrator.simulation.upgrade-failure-rate` | `0.2` | Probability an upgrade fails |
| `orchestrator.simulation.verify-failure-rate` | `0.1` | Probability an upgraded node fails its health check |
| `camunda.client.rest-address` | `http://localhost:8080` | Camunda REST API |
| `camunda.client.grpc-address` | `http://localhost:26500` | Camunda gRPC API |

## Testing

```bash
./mvnw verify
```

Docker must be running, because the process tests start a Camunda engine in a container.

- **Process tests** (`NodeUpgradeProcessTest`) use [Camunda Process Test](https://docs.camunda.io/docs/apis-tools/testing/getting-started/) to run the real BPMN model and real job workers on a Camunda engine. Node operations are mocked, so each test forces one path and asserts the exact route taken:

  | Scenario | Expected route |
  |---|---|
  | Healthy node | pre-check → backup → upgrade → verify → **Node upgraded** |
  | Pre-check fails | pre-check → **Upgrade rejected**, node never touched |
  | Upgrade fails | upgrade → rollback → **Node rolled back** |
  | Verification fails | verify → rollback → **Node rolled back** |

- **Unit tests** cover the simulator and every worker, including the failure paths.
- **`BpmnJobTypesTest`** parses the BPMN model and fails the build if a service task has no worker, or a worker is not used by the model.

## Design decisions

- **Outcomes as variables, not exceptions.** A failed upgrade is an expected business outcome, so workers return `upgradeSucceeded=false` and an exclusive gateway routes to rollback. Exceptions are reserved for technical failures, which Camunda retries and then raises as incidents.
- **Retries per task.** Pre-check, backup and verify are safe to retry (3 attempts). The upgrade itself gets a single attempt, because blindly re-running a software activation is dangerous. Rollback gets 5, because leaving a node half-upgraded is the worst outcome.
- **One place for job types.** `JobTypes` holds every job type constant, and a test checks it against the BPMN, so the model and code can't drift apart.
- **One replica, on purpose.** The node inventory lives in memory, so two replicas would each hold their own copy, and Camunda would hand jobs for the same node to either one. The chart pins `replicaCount: 1` until the inventory moves to a shared database, which is the step that makes horizontal scaling safe.
- **Simulation behind a service.** `NodeOperations` is the only class that touches nodes, so swapping the simulator for a real southbound adapter (NETCONF, a vendor REST API) wouldn't touch the workflow or the workers.

## Roadmap

- [x] Process tests with Camunda Process Test (happy path, both rollback paths, rejection)
- [x] Dockerfile and Helm chart, deployed to a local kind cluster
- [ ] Move the node inventory to PostgreSQL so the service can scale beyond one replica
- [x] Jenkins pipeline via a shared Groovy library: build, test, image, Helm deploy, smoke test
- [ ] SonarQube quality gate in the pipeline
- [ ] Batch upgrades: a parent process that upgrades a whole site with a multi-instance subprocess and a failure threshold
- [ ] Maintenance-window timer: hold upgrades until the node's window opens
- [ ] Micrometer metrics for upgrade success rate and duration

## License

MIT
