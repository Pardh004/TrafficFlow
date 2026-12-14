---
type: community
cohesion: 0.12
members: 45
---

# Unit Test Suite

**Cohesion:** 0.12 - loosely connected
**Members:** 45 nodes

## Members
- [[dot-calculateArrivalProbability()]] - code - src/main/java/com/trafficflow/engine/VehicleSpawner.java
- [[dot-getSignal()_5]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[dot-setUp()_4]] - code - src/test/java/com/trafficflow/model/ApproachLaneTest.java
- [[dot-setUp()_5]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testActiveVehiclesListImmutability()]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testActiveVehiclesMapImmutability()]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testArrivalProbabilityBounds()]] - code - src/test/java/com/trafficflow/engine/VehicleSpawnerTest.java
- [[dot-testArrivalProbabilityHighRate()]] - code - src/test/java/com/trafficflow/engine/VehicleSpawnerTest.java
- [[dot-testArrivalProbabilityLargerStep()]] - code - src/test/java/com/trafficflow/engine/VehicleSpawnerTest.java
- [[dot-testArrivalProbabilityNormalRateSmallStep()]] - code - src/test/java/com/trafficflow/engine/VehicleSpawnerTest.java
- [[dot-testArrivalProbabilityZeroAndInvalidInputs()]] - code - src/test/java/com/trafficflow/engine/VehicleSpawnerTest.java
- [[dot-testConstructorValidation()]] - code - src/test/java/com/trafficflow/controller/FixedTimeControllerTest.java
- [[dot-testDefensiveCopyIntegrity()]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testEastWestGreenSafetyInvariant()]] - code - src/test/java/com/trafficflow/model/TrafficPhaseTest.java
- [[dot-testGlobalConflictAvoidanceInvariant()]] - code - src/test/java/com/trafficflow/model/TrafficPhaseTest.java
- [[dot-testInvalidSpeedMultipliersThrowException()]] - code - src/test/java/com/trafficflow/engine/SimulationEngineTest.java
- [[dot-testInvalidVehicleArguments()]] - code - src/test/java/com/trafficflow/model/VehicleTest.java
- [[dot-testMaxWaitTimesMapImmutability()]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testNorthSouthGreenSafetyInvariant()]] - code - src/test/java/com/trafficflow/model/TrafficPhaseTest.java
- [[dot-testPhaseTransitionReflectedInSignals()]] - code - src/test/java/com/trafficflow/model/IntersectionTest.java
- [[dot-testQueueLengthsMapImmutability()]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testScenarioPresets()]] - code - src/test/java/com/trafficflow/config/SimulationConfigTest.java
- [[dot-testSignalsMapImmutability()]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[dot-testTotalQueueAggregation()]] - code - src/test/java/com/trafficflow/model/IntersectionTest.java
- [[AdaptiveControllerTest.java]] - code - src/test/java/com/trafficflow/controller/AdaptiveControllerTest.java
- [[ApproachLaneTest.java]] - code - src/test/java/com/trafficflow/model/ApproachLaneTest.java
- [[Direction.java]] - code - src/main/java/com/trafficflow/model/Direction.java
- [[FixedTimeControllerTest.java]] - code - src/test/java/com/trafficflow/controller/FixedTimeControllerTest.java
- [[IntersectionTest]] - code - src/test/java/com/trafficflow/model/IntersectionTest.java
- [[IntersectionTest.java]] - code - src/test/java/com/trafficflow/model/IntersectionTest.java
- [[PhaseTransitionStateTest.java]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[SignalColor.java]] - code - src/main/java/com/trafficflow/model/SignalColor.java
- [[SimulationConfigTest.java]] - code - src/test/java/com/trafficflow/config/SimulationConfigTest.java
- [[SimulationEngineTest.java]] - code - src/test/java/com/trafficflow/engine/SimulationEngineTest.java
- [[SimulationSnapshotTest]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[SimulationSnapshotTest.java]] - code - src/test/java/com/trafficflow/model/SimulationSnapshotTest.java
- [[TrafficPhase.java]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[TrafficPhaseTest]] - code - src/test/java/com/trafficflow/model/TrafficPhaseTest.java
- [[TrafficPhaseTest.java]] - code - src/test/java/com/trafficflow/model/TrafficPhaseTest.java
- [[VehicleSpawnerTest]] - code - src/test/java/com/trafficflow/engine/VehicleSpawnerTest.java
- [[VehicleTest.java]] - code - src/test/java/com/trafficflow/model/VehicleTest.java
- [[assertions]] - concept
- [[org.junit.jupiter.api.BeforeEach]] - code
- [[org.junit.jupiter.api.DisplayName]] - code
- [[org.junit.jupiter.api.Test]] - code

## Live Query (requires Dataview plugin)

```dataview
TABLE source_file, type FROM #community/Unit_Test_Suite
SORT file.name ASC
```

## Connections to other communities
- 72 edges to [[_COMMUNITY_Traffic Model & Signal Controllers]]
- 59 edges to [[_COMMUNITY_Simulation Configuration]]
- 27 edges to [[_COMMUNITY_App Bootstrap & Scenario Presets]]
- 26 edges to [[_COMMUNITY_Fixed-Time Signal Control]]
- 13 edges to [[_COMMUNITY_Adaptive Signal Control]]
- 13 edges to [[_COMMUNITY_JavaFX Rendering Layer]]

## Top bridge nodes
- [[SimulationEngineTest.java]] - degree 20, connects to 6 communities
- [[org.junit.jupiter.api.DisplayName]] - degree 82, connects to 5 communities
- [[org.junit.jupiter.api.Test]] - degree 82, connects to 5 communities
- [[AdaptiveControllerTest.java]] - degree 13, connects to 5 communities
- [[FixedTimeControllerTest.java]] - degree 12, connects to 5 communities