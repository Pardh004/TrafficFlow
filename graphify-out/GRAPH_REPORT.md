# Graph Report - Trafficflow  (2026-11-09)

## Corpus Check
- Corpus is ~21,068 words - fits in a single context window. You may not need a graph.

## Summary
- 455 nodes · 1625 edges · 10 communities (7 shown, 3 thin omitted)
- Extraction: 67% EXTRACTED · 33% INFERRED · 0% AMBIGUOUS · INFERRED: 543 edges (avg confidence: 0.85)
- Token cost: 20,698 input · 0 output

## Community Hubs (Navigation)
- Traffic Model & Signal Controllers
- Simulation Configuration
- JavaFX Rendering Layer
- App Bootstrap & Scenario Presets
- Fixed-Time Signal Control
- Unit Test Suite
- Adaptive Signal Control
- Queue Indicator Fix Docs
- Maven Build Artifact

## God Nodes (most connected - your core abstractions)
1. `Direction` - 68 edges
2. `Intersection` - 47 edges
3. `TrafficPhase` - 41 edges
4. `SignalColor` - 40 edges
5. `Vehicle` - 36 edges
6. `AdaptiveController` - 33 edges
7. `SimulationEngine` - 31 edges
8. `IntersectionView` - 26 edges
9. `SimulationConfig` - 25 edges
10. `IntersectionView` - 24 edges

## Surprising Connections (you probably didn't know these)
- `User Taste / Coding Preferences File` --conceptually_related_to--> `TrafficFlow Maven Project`  [AMBIGUOUS]
  .commandcode/taste/taste.md → README.txt
- `IntersectionView` --references--> `Direction`  [EXTRACTED]
  TrafficFlow_Phase4_Step3/src/main/java/com/trafficflow/ui/IntersectionView.java → src/main/java/com/trafficflow/model/Direction.java
- `IntersectionView` --references--> `TrafficPhase`  [EXTRACTED]
  TrafficFlow_Phase4_Step3/src/main/java/com/trafficflow/ui/IntersectionView.java → src/main/java/com/trafficflow/model/TrafficPhase.java
- `MainView` --references--> `IntersectionView`  [EXTRACTED]
  src/main/java/com/trafficflow/ui/MainView.java → TrafficFlow_Phase4_Step3/src/main/java/com/trafficflow/ui/IntersectionView.java
- `IntersectionView` --references--> `SignalColor`  [EXTRACTED]
  TrafficFlow_Phase4_Step3/src/main/java/com/trafficflow/ui/IntersectionView.java → src/main/java/com/trafficflow/model/SignalColor.java

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Snapshot-Driven Queue Indicator Render Pipeline** — readme_intersection_view, readme_queue_lengths_map, readme_simulation_snapshot, readme_queue_badges, readme_road_and_signal_rendering [EXTRACTED 0.90]
- **Phase 4 Step 3 Minimal Drop-In Patch** — readme_phase4_step3_fix, readme_trafficflow_project, readme_intersection_view, readme_simulation_logic [INFERRED 0.80]

## Communities (10 total, 3 thin omitted)

### Community 0 - "Traffic Model & Signal Controllers"
Cohesion: 0.07
Nodes (7): ApproachLane, Vehicle, AdaptiveControllerTest, FixedTimeControllerTest, ApproachLaneTest, ModelVerificationRunner, VehicleTest

### Community 1 - "Simulation Configuration"
Cohesion: 0.07
Nodes (11): Builder, SimulationConfig, SignalController, SimulationEngine, SimulationState, COMPLETED, PAUSED, READY (+3 more)

### Community 2 - "JavaFX Rendering Layer"
Cohesion: 0.06
Nodes (10): SignalColor, GREEN, RED, YELLOW, SimulationSnapshot, VehicleSnapshot, IntersectionView, MainView (+2 more)

### Community 3 - "App Bootstrap & Scenario Presets"
Cohesion: 0.06
Nodes (15): ScenarioPreset, BALANCED_TRAFFIC, EAST_WEST_HEAVY, NORTH_SOUTH_HEAVY, RANDOM_TRAFFIC, RUSH_HOUR, VehicleSpawner, Direction (+7 more)

### Community 4 - "Fixed-Time Signal Control"
Cohesion: 0.07
Nodes (13): FixedTimeController, PhaseTransitionState, Step, ALL_RED, NONE, YELLOW, TrafficPhase, ALL_RED (+5 more)

### Community 5 - "Unit Test Suite"
Cohesion: 0.12
Nodes (4): VehicleSpawnerTest, IntersectionTest, SimulationSnapshotTest, TrafficPhaseTest

### Community 7 - "Queue Indicator Fix Docs"
Cohesion: 0.33
Nodes (9): User Taste / Coding Preferences File, IntersectionView.java, Phase 4 Step 3 Queue Indicator Fix, Per-Approach Queue Badges (N, S, E, W), queueLengths Map, Road and Signal Rendering, Simulation Logic, SimulationSnapshot (+1 more)

## Ambiguous Edges - Review These
- `TrafficFlow Maven Project` → `User Taste / Coding Preferences File`  [AMBIGUOUS]
  .commandcode/taste/taste.md · relation: conceptually_related_to

## Knowledge Gaps
- **26 isolated node(s):** `com.trafficflow:trafficflow`, `BALANCED_TRAFFIC`, `NORTH_SOUTH_HEAVY`, `EAST_WEST_HEAVY`, `RUSH_HOUR` (+21 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 63 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **3 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Direction` connect `App Bootstrap & Scenario Presets` to `Traffic Model & Signal Controllers`, `Simulation Configuration`, `JavaFX Rendering Layer`, `Fixed-Time Signal Control`, `Unit Test Suite`, `Adaptive Signal Control`?**
  _High betweenness centrality (0.216) - this node is a cross-community bridge._
- **What connects `com.trafficflow:trafficflow`, `BALANCED_TRAFFIC`, `NORTH_SOUTH_HEAVY` to the rest of the system?**
  _26 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Traffic Model & Signal Controllers` be split into smaller, more focused modules?**
  _Cohesion score 0.07415730337078652 - nodes in this community are weakly interconnected._
- **Why does `TrafficPhase` connect `Fixed-Time Signal Control` to `Traffic Model & Signal Controllers`, `Simulation Configuration`, `JavaFX Rendering Layer`, `App Bootstrap & Scenario Presets`, `Unit Test Suite`, `Adaptive Signal Control`?**
  _High betweenness centrality (0.105) - this node is a cross-community bridge._
- **Should `Simulation Configuration` be split into smaller, more focused modules?**
  _Cohesion score 0.06862745098039216 - nodes in this community are weakly interconnected._
- **Why does `Intersection` connect `Adaptive Signal Control` to `Traffic Model & Signal Controllers`, `Simulation Configuration`, `App Bootstrap & Scenario Presets`, `Fixed-Time Signal Control`, `Unit Test Suite`?**
  _High betweenness centrality (0.086) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `TrafficFlow Maven Project` and `User Taste / Coding Preferences File`?**
  _Edge tagged AMBIGUOUS (relation: conceptually_related_to) - confidence is low._