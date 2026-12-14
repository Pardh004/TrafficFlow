---
type: community
cohesion: 0.11
members: 35
---

# Adaptive Signal Control

**Cohesion:** 0.11 - loosely connected
**Members:** 35 nodes

## Members
- [[dot-AdaptiveController()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-calculateScore()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-createSnapshot()]] - code - src/main/java/com/trafficflow/engine/SimulationEngine.java
- [[dot-getAllClearedVehicles()]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getApproach()]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getAverageWaitTimeProcessed()]] - code - src/main/java/com/trafficflow/engine/SimulationEngine.java
- [[dot-getCurrentPhase()_4]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getEastWestDemand()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getEwMaxWait()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getEwQueue()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getFairnessThreshold()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getHysteresis()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getLastDecisionReason()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getMaxGreenDuration()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getMaxWaitTime()_1]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getMaxWaitTimeProcessed()]] - code - src/main/java/com/trafficflow/engine/SimulationEngine.java
- [[dot-getMinGreenDuration()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getName()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getNorthSouthDemand()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getNsMaxWait()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getNsQueue()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getQueueLength()_1]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getQueueWeight()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getSignal()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getSignal()_4]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getTotalActiveVehicles()]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getTotalClearedVehicles()]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getTotalQueueLength()]] - code - src/main/java/com/trafficflow/model/Intersection.java
- [[dot-getWaitWeight()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-setUp()]] - code - src/test/java/com/trafficflow/controller/AdaptiveControllerTest.java
- [[dot-setUp()_1]] - code - src/test/java/com/trafficflow/controller/FixedTimeControllerTest.java
- [[dot-testIntersectionAggregate()]] - code - src/test/java/com/trafficflow/model/ModelVerificationRunner.java
- [[dot-testIntersectionInitialization()]] - code - src/test/java/com/trafficflow/model/IntersectionTest.java
- [[AdaptiveController]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[Intersection]] - code - src/main/java/com/trafficflow/model/Intersection.java

## Live Query (requires Dataview plugin)

```dataview
TABLE source_file, type FROM #community/Adaptive_Signal_Control
SORT file.name ASC
```

## Connections to other communities
- 41 edges to [[_COMMUNITY_Traffic Model & Signal Controllers]]
- 32 edges to [[_COMMUNITY_Simulation Configuration]]
- 15 edges to [[_COMMUNITY_App Bootstrap & Scenario Presets]]
- 13 edges to [[_COMMUNITY_Unit Test Suite]]
- 8 edges to [[_COMMUNITY_Fixed-Time Signal Control]]
- 3 edges to [[_COMMUNITY_JavaFX Rendering Layer]]

## Top bridge nodes
- [[Intersection]] - degree 47, connects to 5 communities
- [[AdaptiveController]] - degree 33, connects to 5 communities
- [[dot-getSignal()_4]] - degree 10, connects to 5 communities
- [[dot-createSnapshot()]] - degree 17, connects to 4 communities
- [[dot-getApproach()]] - degree 15, connects to 4 communities