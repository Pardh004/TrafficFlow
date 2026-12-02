# TrafficFlow — Intelligent Traffic Management System

A JavaFX desktop application that simulates a four-way signalised intersection and compares fixed-time signal control against a demand-responsive adaptive controller.

> **Educational simulation disclaimer**
> TrafficFlow is an educational traffic simulation and visualisation project. It is **not** a validated real-world traffic controller, is not calibrated against field data, and must not be used to make traffic-engineering or road-safety decisions. All performance figures shown by the application are outcomes of this simplified model.

---
Project Report 
[TrafficFlow Project Report.pdf](https://github.com/user-attachments/files/35755179/TrafficFlow.Project.Report.pdf)
Presentation
[TrafficFlow_Presentation.pptx](https://github.com/user-attachments/files/35755184/TrafficFlow_Presentation.pptx)



## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Abstract](#2-abstract)
3. [Key Features](#3-key-features)
4. [Operating Modes](#4-operating-modes)
5. [Adaptive Traffic Signal Management](#5-adaptive-traffic-signal-management)
6. [Emergency Vehicle Priority](#6-emergency-vehicle-priority)
7. [Traffic Simulation and Vehicle Management](#7-traffic-simulation-and-vehicle-management)
8. [Analytics Dashboard](#8-analytics-dashboard)
9. [Fixed-Time vs Adaptive Comparison](#9-fixed-time-vs-adaptive-comparison)
10. [Technology Stack](#10-technology-stack)
11. [Java Concepts Used](#11-java-concepts-used)
12. [Project Architecture](#12-project-architecture)
13. [Project Directory Structure](#13-project-directory-structure)
14. [Prerequisites](#14-prerequisites)
15. [Installation and Setup](#15-installation-and-setup)
16. [How to Run the Application](#16-how-to-run-the-application)
17. [Running Unit Tests](#17-running-unit-tests)
18. [Screenshots](#18-screenshots)
19. [Future Enhancements](#19-future-enhancements)
20. [Limitations](#20-limitations)
21. [Contributors](#21-contributors)
22. [License](#22-license)
23. [Acknowledgements](#23-acknowledgements)

---

## 1. Project Overview

TrafficFlow models a single four-way intersection with North, South, East and West approaches. Vehicles arrive stochastically, queue at the stop line, and are released by whichever signal-control strategy is active. The application renders the intersection and its vehicles in real time, exposes operator controls, and reports live traffic metrics.

The project demonstrates the separation of a deterministic simulation engine from its presentation layer: the engine has no JavaFX dependency, and the UI renders only immutable snapshots produced by the engine.

**Core capabilities at a glance**

- Deterministic, fixed-step simulation with reproducible vehicle arrivals (seeded RNG).
- Two interchangeable signal strategies behind one `SignalController` interface.
- Safe phase transitions enforced by a dedicated state machine.
- Operator-driven manual control and emergency-vehicle priority.
- Live analytics dashboard and a headless fixed-time vs adaptive comparison.

---

## 2. Abstract

Traffic congestion at signalised intersections is strongly influenced by how green time is allocated between competing approaches. Fixed-time controllers apply a repeating schedule regardless of demand, whereas adaptive controllers adjust green duration and switching decisions to observed queues, approaching vehicles and waiting times.

TrafficFlow implements both strategies over a shared intersection model and simulation engine. The adaptive controller maps a weighted demand load onto a configurable `[minGreen, maxGreen]` window and applies fairness, gap-out and hysteresis rules; the fixed-time controller cycles through a fixed plan. Both strategies route every phase change through a mandatory `GREEN → YELLOW → ALL_RED → GREEN` safety sequence. Because both strategies run against the same configuration, seed, duration and timing profile, the built-in comparison panel measures their outcomes under identical conditions.

The result is a self-contained educational tool for exploring signal-control behaviour, queue dynamics and the trade-offs between responsive and fixed control strategies.

---

## 3. Key Features

| Feature | Description |
|---|---|
| Four-way intersection model | Four independent approach lanes (N/S/E/W), a stop line, queue tracking and vehicle clearance. |
| Deterministic engine | Fixed 0.1 s simulation step with an accumulator; identical seeds produce identical runs. |
| Adaptive control | Demand-weighted green allocation with minimum/maximum green, fairness, gap-out and hysteresis rules. |
| Fixed-time control | Repeating 30 s NS / 30 s EW green plan with yellow and all-red clearance. |
| Safe transitions | Dedicated transition state machine prevents conflicting greens. |
| Three operating modes | Adaptive, Fixed-Time and Manual. |
| Manual overrides | Queued green requests for a chosen approach, clamped to safe duration limits, with an audit history. |
| Emergency priority | Automatic detection and operator activation, with pre-emption, timeout and safe transitions. |
| Scenario presets | Nine built-in demand profiles plus a custom per-approach distribution dialog. |
| Emergency scenario | Scheduled ambulance, fire-truck and police injections from multiple approaches. |
| Live analytics | Global KPIs, per-direction metrics, queue comparison bars and throughput history. |
| Comparison panel | Headless fixed-time vs adaptive run using identical scenario, seed and timing. |
| Real-time rendering | JavaFX Canvas visualisation with vehicles, signal heads, countdowns and queue badges. |
| Simulation speed control | 0.5×, 1×, 2× and 4× speed multipliers. |
| Automated tests | 176 JUnit 5 tests covering models, engine, controllers, services, analytics and UI geometry. |

---

## 4. Operating Modes

`OperatingMode` defines three selectable modes:

| Mode | Behaviour |
|---|---|
| **ADAPTIVE** | The adaptive controller advances phases automatically based on observed demand, fairness and configured timing limits. |
| **FIXED_TIME** | The fixed-time controller follows a repeating cyclic plan. Selecting this mode switches the underlying algorithm. |
| **MANUAL** | Automatic phase advancement is suspended. An operator queues green requests for a direction; every change still passes through the safe transition state machine. |

Switching between controller algorithms rebuilds the simulation, because the two algorithms keep independent internal state. Scenario and mode controls are available in the bottom control bar, while manual and emergency controls live in the Operator tab.

---

## 5. Adaptive Traffic Signal Management

The adaptive controller (`AdaptiveController`) recalculates a green allocation whenever a new green phase begins and re-evaluates switching decisions on every simulation tick.

**Demand score**

```
score = queueWeight × queuedVehicles
      + approachingWeight × approachingVehicles
      + waitWeight × maxWaitSeconds
```

With the defaults used by the application: `queueWeight = 1.0`, `approachingWeight = 0.5`, `waitWeight = 0.5` and `hysteresis = 5.0`.

**Green allocation**

The combined corridor load is normalised against a saturation load of 20 and mapped onto the configured green window:

```
green = minGreen + (maxGreen − minGreen) × min(1, load / 20)
```

Low demand therefore produces short greens; heavy demand produces greens up to the maximum.

**Default timing profile** (`SignalTimingConfig.defaults()`)

| Parameter | Value |
|---|---|
| Minimum green | 10 s |
| Maximum green | 45 s |
| Yellow clearance | 3 s |
| All-red clearance | 1 s |
| Green extension interval | 2 s |
| Fairness threshold | 30 s |

**Decision rules, evaluated in order**

1. Hold until the minimum green time is reached.
2. Extend while the opposing corridor has no demand.
3. Switch when the maximum green time is reached and opposing traffic is waiting.
4. Switch when the opposing corridor's maximum wait reaches the fairness threshold (anti-starvation).
5. Switch when the active corridor is fully cleared and opposing demand is waiting (gap-out).
6. Switch when the opposing weighted score exceeds the active score by the hysteresis buffer.
7. At the allocated green boundary, switch when demand is comparable; otherwise extend by one interval, bounded by maximum green.

Every switch is initiated through `PhaseTransitionState`, so no conflicting green can occur. The controller also exposes remaining-green, remaining-yellow and predicted-time-to-green values used by the UI countdowns.

---

## 6. Emergency Vehicle Priority

The service layer (`TrafficManagementService`) adds emergency priority on top of either controller.

- **Automatic detection** — when the nearest upstream emergency vehicle appears on an approach, priority is requested for that corridor.
- **Operator activation** — the Operator tab can grant priority to a selected direction.
- **Pre-emption** — emergency priority takes precedence over queued manual requests.
- **Safe routing** — priority is delivered through the same `GREEN → YELLOW → ALL_RED → GREEN` transition logic; signal safety is never bypassed.
- **Automatic release** — priority ends when the vehicle has cleared the intersection, or after a 120 s maximum duration.
- **Re-arming** — if the override expires while the vehicle still needs the corridor, it is re-requested.

Supported emergency vehicle types are `AMBULANCE` (5.6 m), `FIRE_TRUCK` (8.5 m) and `POLICE` (5.0 m). Each has a distinct visual palette in the renderer. The emergency scenario schedules four deterministic injections at 15 s, 40 s, 65 s and 90 s from four different approaches.

---

## 7. Traffic Simulation and Vehicle Management

**Engine model**

- A single four-way intersection with one lane per approach.
- Default lane length 200 m; stop line at 150 m.
- Default cruising speed 10 m/s (36 km/h); default vehicle length 4.5 m.
- Fixed internal time step of 0.1 s and a default simulation duration of 300 s.
- A real-time accumulator converts frame deltas into whole physics steps, capped at 100 steps per update to avoid catch-up spikes.

**Arrivals**

`VehicleSpawner` generates arrivals independently per approach using the Poisson probability of at least one arrival in a tick:

```
P(N ≥ 1) = 1 − exp(−(ratePerMinute / 60) × dt)
```

Iteration order is fixed (N, S, E, W), the RNG is seeded from `SimulationConfig`, and at most one vehicle can spawn per approach per tick. Resetting the engine restores the seed, so runs are reproducible.

**Car following and queues**

Each tick, `ApproachLane` advances vehicles from front to back. The lead vehicle stops at the stop line on red or yellow; trailing vehicles are constrained by the rear bumper of the vehicle ahead plus a desired following gap:

```
desiredGap = clamp(speed × timeHeadway, minimumGap, maximumSpacing)
```

Defaults are a 3 m minimum gap, 0.8 s headway and 10 m maximum spacing. Stopped vehicles accumulate waiting time, which feeds queue length, maximum wait, average wait and the adaptive demand calculation. A vehicle is counted as cleared once its rear bumper passes the end of the lane.

**Scenarios**

| Preset | Demand profile (veh/min N/S/E/W) |
|---|---|
| Normal Traffic | 12 / 12 / 12 / 12 |
| Balanced Traffic | 15 / 15 / 15 / 15 |
| North-South Heavy | 30 / 30 / 6 / 6 |
| East-West Heavy | 6 / 6 / 30 / 30 |
| Rush Hour Congestion | 36 / 30 / 18 / 15 |
| Random Asymmetric Traffic | 22 / 10 / 18 / 8 |
| Uneven Traffic Distribution | 28 / 6 / 18 / 4 |
| Emergency Vehicle Scenario | 18 / 16 / 14 / 12 |
| Custom | Operator-defined per-approach rates (0–60 veh/min) |

Changing the scenario during a run updates arrival rates immediately without moving existing vehicles. Emergency-event offsets restart from the moment the scenario is applied.

---

## 8. Analytics Dashboard

All analytics values are derived from live simulation state; none are hard-coded. Global metrics and throughput history are sampled at a fixed simulation interval (0.5 s) rather than every render frame, keeping the JavaFX loop inexpensive. Per-direction metrics are read live.

**Global metrics**

- Vehicles generated, active, processed and waiting.
- Average and maximum waiting time of processed vehicles.
- Time-averaged total queue length.
- Recent throughput in vehicles per minute.
- Simulation elapsed time.

**Per-direction metrics**

- Queue length and approaching-vehicle count.
- Average and maximum wait.
- Vehicles processed.
- Active signal colour.
- Demand classification: `LOW`, `MODERATE`, `HIGH`, `VERY_HIGH`, computed from a weighted load of queued vehicles, approaching vehicles and maximum wait.

**Charts**

- A queue/approaching bar chart for the four approaches (throttled to 0.5 s).
- A rolling throughput line chart showing up to the latest 60 samples from a capped history of 240 samples.

**UI layout** — a header with branding, operating mode, run status, phase and emergency state; a central intersection canvas; a right-hand tab pane for Analytics, Operator and Comparison; and a bottom control bar.

---

## 9. Fixed-Time vs Adaptive Comparison

`PerformanceComparison` runs both controllers headlessly to completion under identical conditions: the same scenario arrival rates, random seed, simulation duration, time step, physical parameters and signal timing. The only difference is the signal strategy. Fixed-time uses 30 s green per corridor plus the configured yellow and all-red durations; adaptive uses the demand-based allocator.

The report contains, for each controller:

| Metric | Description |
|---|---|
| Average waiting time | Mean wait of processed vehicles (s) |
| Maximum waiting time | Longest wait observed (s) |
| Average queue length | Time-averaged queue across approaches |
| Vehicles processed | Total vehicles cleared |
| Throughput | Vehicles per minute over the run |
| Simulation duration | Measured run length (s) |

The Comparison tab runs this report on demand and highlights the better value per metric (lower is better for waits and queues; higher is better for processed count and throughput). These are simulation measurements only, not real-world traffic data.

---

## 10. Technology Stack

| Category | Technology | Version | Role |
|---|---|---|---|
| Language | Java | 26 (`maven.compiler.release = 26`) | Application and tests |
| UI toolkit | JavaFX Controls / Graphics / Base | 26.0.2 | Desktop UI, Canvas rendering, charts |
| Build tool | Apache Maven | 3.10.0 used in development | Compilation, testing, execution |
| Compiler plugin | `maven-compiler-plugin` | 3.13.0 | Java 26 compilation |
| Test runner | `maven-surefire-plugin` | 3.2.5 | JUnit Platform execution |
| Test framework | JUnit Jupiter (JUnit 5) | 5.10.2 | Unit and invariant tests |
| JavaFX runner | `javafx-maven-plugin` | 0.0.8 | `mvn javafx:run` |
| Rendering | JavaFX Canvas 2D | Bundled with JavaFX | Roads, vehicles, signal heads, countdowns, queue badges |
| Version control | Git | — | Repository history |

JavaFX dependencies are declared in `pom.xml` and resolved by Maven; no separate JavaFX SDK installation is required.

---

## 11. Java Concepts Used

| Java concept | Where it is applied |
|---|---|
| **Interfaces and polymorphism** | `SignalController` defines a common contract; `FixedTimeController`, `AdaptiveController` and `TrafficManagementService` are interchangeable implementations. |
| **Strategy pattern** | The engine holds a `SignalController` and can switch between fixed-time and adaptive algorithms at runtime. |
| **Delegation / composition** | `TrafficManagementService` implements `SignalController` and delegates simulation ticks, timing queries and priority requests to the wrapped controller. |
| **Enums with behaviour** | `Direction`, `TrafficPhase`, `SignalColor`, `OperatingMode`, `ScenarioPreset`, `EmergencyVehicleType` and `DemandLevel` carry fields and methods, not just constants. |
| **Records (immutable data carriers)** | `TrafficSnapshot`, `SimulationSnapshot`, `VehicleSnapshot`, `SignalStatus`, `GlobalMetrics`, `DirectionMetrics`, `ThroughputSample`, `ManualRequest`, `EmergencyEvent`, `EmergencyStatus`, and the comparison `Result`/`Report` records. |
| **Builder pattern** | `SimulationConfig.Builder`, `SignalTimingConfig.Builder` and `TrafficSnapshot.Builder` assemble validated, immutable objects step by step. |
| **Encapsulation and validation** | Constructors validate numeric ranges, non-null arguments and required map entries; invalid configurations fail fast with `IllegalArgumentException`. |
| **Defensive copying and unmodifiable collections** | Snapshots copy maps and lists, wrap them with `Collections.unmodifiableMap`/`List.copyOf`, and use `EnumMap` for direction-keyed data. |
| **Immutable snapshots** | The engine produces point-in-time immutable snapshots; the UI never reads or mutates live simulation internals. |
| **State machines** | `PhaseTransitionState` enforces `GREEN → YELLOW → ALL_RED → GREEN`; `SimulationEngine.SimulationState` models `READY / RUNNING / PAUSED / COMPLETED`. |
| **Switch expressions** | Used for phase-to-signal mapping, direction-to-corridor mapping and UI colour selection. |
| **Pattern matching for `instanceof`** | Used in `SignalTimingConfig.equals` (`o instanceof SignalTimingConfig other`). |
| **Generics and collections** | `EnumMap`, `List`, `Deque`, `Set`, `Optional` and generic `ComboBox<T>`/`StringConverter<T>` in the UI. |
| **Functional interfaces and lambdas** | `DoubleFunction<String>` formatters in the comparison panel, JavaFX event handlers and change listeners. |
| **`var` local type inference** | Used where the declared type is obvious from the right-hand side. |
| **Exceptions** | `NullPointerException` via `Objects.requireNonNull`, `IllegalArgumentException` for invalid parameters, and `IllegalStateException` when replacing a controller outside the READY state. |
| **Seeded determinism** | `java.util.Random` with a configured seed and reset support produces repeatable arrival streams. |
| **JUnit 5 testing** | Constructor validation, model invariants, engine lifecycle, controller decisions, service workflows, analytics and UI geometry are tested across 26 test classes. |
| **Streams** | Used in scenario tests to assert arrival-rate and emergency-event properties. |
| **JavaFX animation and Canvas** | `AnimationTimer` drives frame updates; two `Canvas` layers render a cached road layer and a live vehicle/signal overlay. |

---

## 12. Project Architecture

TrafficFlow follows a layered architecture with a strict dependency direction: the simulation core knows nothing about JavaFX, and the UI renders immutable snapshots only.

```mermaid
flowchart TB
    subgraph Presentation["Presentation Layer (JavaFX)"]
        APP["TrafficFlowApplication"]
        MAIN["MainView"]
        IV["IntersectionView"]
        AP["AnalyticsPanel"]
        OP["OperatorPanel"]
        CP["ComparisonPanel"]
        CTRL["ControlPanel"]
    end

    subgraph AppLayer["Application Layer"]
        TSC["TrafficSystemController"]
    end

    subgraph ServiceLayer["Service Layer"]
        TMS["TrafficManagementService"]
        SM["ScenarioManager"]
    end

    subgraph EngineLayer["Engine Layer"]
        SE["SimulationEngine"]
        VS["VehicleSpawner"]
    end

    subgraph ControlLayer["Control Layer"]
        SCI["SignalController"]
        FTC["FixedTimeController"]
        ADC["AdaptiveController"]
        PTS["PhaseTransitionState"]
        SO["SignalOverride"]
    end

    subgraph Domain["Domain Model"]
        INT["Intersection"]
        AL["ApproachLane"]
        VEH["Vehicle"]
        PH["TrafficPhase"]
        SNAP["TrafficSnapshot / SimulationSnapshot"]
    end

    subgraph AnalyticsLayer["Analytics Layer"]
        TA["TrafficAnalytics"]
        PC["PerformanceComparison"]
    end

    subgraph ConfigLayer["Configuration"]
        SC["SimulationConfig"]
        STC["SignalTimingConfig"]
        SCE["TrafficScenario / ScenarioPreset"]
    end

    APP --> MAIN
    MAIN --> IV
    MAIN --> AP
    MAIN --> OP
    MAIN --> CP
    MAIN --> CTRL
    MAIN --> TSC

    TSC --> SE
    TSC --> TMS
    TSC --> SM
    TSC --> PC

    SE --> VS
    SE --> INT
    SE --> TA
    SE --> SCI
    TMS --> SCI
    SCI -. implements .-> FTC
    SCI -. implements .-> ADC
    FTC --> PTS
    ADC --> PTS
    ADC --> SO

    INT --> AL
    AL --> VEH
    INT --> PH
    SE --> SNAP
    SNAP --> MAIN

    SC --> SE
    STC --> ADC
    STC --> FTC
    SCE --> SM
```

**Simulation tick and snapshot flow**

```mermaid
sequenceDiagram
    participant Timer as JavaFX AnimationTimer
    participant View as MainView
    participant App as TrafficSystemController
    participant Engine as SimulationEngine
    participant Spawner as VehicleSpawner
    participant Signal as SignalController
    participant Road as Intersection
    participant Snap as Immutable Snapshots

    Timer->>App: update(realDelta)
    App->>Engine: update(realDelta)
    Engine->>Engine: accumulate fixed 0.1 s steps
    loop each fixed step
        Engine->>Spawner: step(dt)
        Spawner->>Road: add vehicles
        Engine->>Signal: update(dt, intersection)
        Signal->>Road: set phase
        Engine->>Road: update(dt, simTime)
        Engine->>Engine: advance clock / check completion
    end
    App->>Engine: createTrafficSnapshot(mode, emergency)
    Engine->>Snap: build immutable snapshot
    Snap-->>App: TrafficSnapshot
    App-->>View: snapshot
    View->>View: render canvas, KPIs, charts
```

---

## 13. Project Directory Structure

```
Trafficflow/
├── pom.xml
├── run.bat
├── run.ps1
├── .gitignore
├── src/
│   ├── main/java/com/trafficflow/
│   │   ├── TrafficFlowApp.java              # Non-Application launcher wrapper
│   │   ├── app/
│   │   │   └── TrafficSystemController.java # Application facade: engine + service + scenarios
│   │   ├── analytics/
│   │   │   ├── AnalyticsSnapshot.java
│   │   │   ├── DirectionMetrics.java
│   │   │   ├── GlobalMetrics.java
│   │   │   ├── PerformanceComparison.java   # Headless fixed-time vs adaptive comparison
│   │   │   ├── ThroughputSample.java
│   │   │   └── TrafficAnalytics.java
│   │   ├── config/
│   │   │   ├── EmergencyEvent.java
│   │   │   ├── ScenarioPreset.java
│   │   │   ├── SignalTimingConfig.java
│   │   │   ├── SimulationConfig.java
│   │   │   └── TrafficScenario.java
│   │   ├── controller/
│   │   │   ├── AdaptiveController.java
│   │   │   ├── FixedTimeController.java
│   │   │   ├── PhaseTransitionState.java
│   │   │   ├── SignalController.java
│   │   │   └── SignalOverride.java
│   │   ├── engine/
│   │   │   ├── SimulationEngine.java
│   │   │   └── VehicleSpawner.java
│   │   ├── model/
│   │   │   ├── ApproachLane.java
│   │   │   ├── DemandLevel.java
│   │   │   ├── Direction.java
│   │   │   ├── EmergencyStatus.java
│   │   │   ├── EmergencyVehicleType.java
│   │   │   ├── Intersection.java
│   │   │   ├── SignalColor.java
│   │   │   ├── SignalStatus.java
│   │   │   ├── SimulationSnapshot.java
│   │   │   ├── TrafficPhase.java
│   │   │   ├── TrafficSnapshot.java
│   │   │   ├── Vehicle.java
│   │   │   └── VehicleSnapshot.java
│   │   ├── service/
│   │   │   ├── ManualRequest.java
│   │   │   ├── OperatingMode.java
│   │   │   ├── ScenarioManager.java
│   │   │   └── TrafficManagementService.java
│   │   └── ui/
│   │       ├── AnalyticsPanel.java
│   │       ├── ComparisonPanel.java
│   │       ├── ControlPanel.java
│   │       ├── CountdownLayout.java
│   │       ├── IntersectionGeometry.java
│   │       ├── IntersectionView.java
│   │       ├── MainView.java
│   │       ├── OperatorPanel.java
│   │       ├── RoadRenderer.java
│   │       ├── SignalView.java
│   │       ├── TrafficFlowApplication.java
│   │       ├── UiTheme.java
│   │       ├── VehiclePlacement.java
│   │       ├── VehicleRenderer.java
│   │       ├── VehicleVisualSizing.java
│   │       └── VehicleVisualType.java
│   └── test/java/com/trafficflow/
│       ├── analytics/     # Performance comparison and analytics tests
│       ├── app/           # Application-controller tests
│       ├── config/        # Configuration validation tests
│       ├── controller/    # Fixed-time, adaptive, transition and countdown tests
│       ├── engine/        # Engine lifecycle and spawner tests
│       ├── model/         # Vehicle, lane, intersection, phase and snapshot tests
│       ├── service/       # Manual control, emergency and scenario tests
│       └── ui/            # Geometry, placement, sizing and layout tests
└── target/                # Maven build output (git-ignored)
```

The repository currently contains 53 main source files and 26 test source files.

---

## 14. Prerequisites

- **JDK 26** — required because `pom.xml` sets `maven.compiler.release` to `26`.
- **Apache Maven 3.9+** — tested with Maven 3.10.0.
- A desktop environment capable of running JavaFX (Windows, macOS or Linux with a graphical session).
- An internet connection on the first build so Maven can download JavaFX and JUnit dependencies.

Verify the toolchain:

```bash
java -version
mvn -v
```

JavaFX does **not** need to be installed separately; it is declared as a Maven dependency.

---

## 15. Installation and Setup

```bash
git clone https://github.com/Pardh004/TrafficFlow.git
cd TrafficFlow
mvn clean compile
```

If your system has multiple JDKs, confirm that `JAVA_HOME` points to JDK 26 before building.

---

## 16. How to Run the Application

Run the JavaFX application through the configured `javafx-maven-plugin`:

```bash
mvn javafx:run
```

The plugin launches `com.trafficflow.ui.TrafficFlowApplication`. On Windows you can also use the provided scripts:

```bat
run.bat
```

```powershell
.\run.ps1
```

Both scripts simply execute `mvn javafx:run`.

**Using the application**

1. Press **Start** in the bottom control bar.
2. Select a scenario, controller and operating mode as needed.
3. Use **Pause**, **Resume** and **Reset** to control the run.
4. Choose a speed multiplier (0.5×, 1×, 2×, 4×).
5. Open the **Analytics** tab for live metrics and charts.
6. Open the **Operator** tab for manual green requests or emergency priority.
7. Open the **Comparison** tab and press **Run Comparison** for a headless fixed-time vs adaptive report.

Changing the controller algorithm resets the simulation, because each algorithm maintains independent state. The manual mode and fixed-time mode prompts make this explicit before applying the change.

---

## 17. Running Unit Tests

Run the complete suite:

```bash
mvn clean test
```

Or run tests without cleaning:

```bash
mvn test
```

The suite uses JUnit 5 and Maven Surefire. The current project state reports:

```
Tests run: 176, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Test coverage includes configuration validation, vehicle and lane invariants, phase-transition safety, fixed-time and adaptive controller behaviour, simulation lifecycle and determinism, spawner probabilities, manual-control workflows, emergency priority, scenario management, analytics, performance comparison, and UI geometry/placement helpers.

---

## 18. Screenshots

<img width="870" height="524" alt="image" src="https://github.com/user-attachments/assets/0572f610-626c-4730-986d-5d3b629042fc" />
<img width="870" height="518" alt="image" src="https://github.com/user-attachments/assets/4632e285-762c-473f-8acb-e5e04d218991" />


## 19. Future Enhancements

- Multi-intersection corridors with coordinated green waves.
- Turning movements (left/right turns) and protected turn phases.
- Multi-lane approaches with lane-changing behaviour.
- Pedestrian crossing phases and push-button requests.
- Configurable signal timing through the UI (currently fixed defaults are used by the app).
- Scenario and run persistence, including export/import of results.
- CSV/JSON export of analytics and comparison reports.
- Headless batch benchmarking across all presets and seeds with statistical summaries.
- Configurable arrival distributions beyond independent per-approach Poisson processes.
- Additional controller strategies (e.g. max-pressure) behind the existing `SignalController` interface.

---

## 20. Limitations

- **Not a validated controller.** The signal logic is educational and has not been calibrated, verified or validated against real traffic data or traffic-engineering standards.
- **Single intersection.** There is no network of intersections, no coordination and no route choice.
- **Single lane per approach.** No lane changing, overtaking or turning movements; all vehicles travel straight through.
- **Simplified kinematics.** Vehicles move at a constant cruising speed or stop; there is no acceleration, deceleration, reaction-time distribution or detailed car-following model.
- **Simplified arrivals.** Arrivals are independent per-approach Poisson processes; there is no platoon arrival or origin–destination demand modelling.
- **Deterministic run length.** The default run ends at 300 simulation seconds; the engine does not model post-run conditions.
- **Emergency logic is heuristic.** Priority uses the nearest upstream emergency vehicle and a 120 s cap, not real pre-emption hardware or standards.
- **Desktop-only UI.** The JavaFX interface requires a graphical desktop session; there is no web or headless dashboard.
- **No persistence.** Simulation state, analytics and comparison results are held in memory only.
- **Fixed application defaults.** The running application uses the default timing profile; timing values are configurable in code and tests, but not yet editable in the UI.

---

## 21. Contributors

| Contributor | Role |
|---|---|
| Pardh004 | Project author and developer |

---

## 22. License

No license file is currently included in this repository, so no open-source license is declared. Until a license is added, the default copyright applies. If you intend to reuse or redistribute this project, contact the repository owner for permission.

---

## 23. Acknowledgements

- JavaFX and OpenJFX for the desktop UI toolkit and Maven integration.
- JUnit 5 for the testing framework.
- Apache Maven for build and dependency management.

---

<p align="center">
  <strong>TrafficFlow</strong> — an educational traffic simulation, not a real-world traffic controller.
</p>
