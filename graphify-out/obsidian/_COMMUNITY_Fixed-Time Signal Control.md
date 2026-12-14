---
type: community
cohesion: 0.07
members: 53
---

# Fixed-Time Signal Control

**Cohesion:** 0.07 - loosely connected
**Members:** 53 nodes

## Members
- [[dot-FixedTimeController()]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-PhaseTransitionState()]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-TrafficPhase()]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[dot-getAllRedDuration()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getAllRedDuration()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getAllRedDuration()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-getCurrentPhase()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-getDescription()_1]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[dot-getEwGreenDuration()]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getName()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getNsGreenDuration()]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getSignal()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getSignal()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-getTargetGreenPhase()]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-getTimeInCurrentPhase()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getTimeInCurrentPhase()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-getTransitionStep()]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-getYellowDuration()]] - code - src/main/java/com/trafficflow/controller/AdaptiveController.java
- [[dot-getYellowDuration()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-getYellowDuration()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-initiateTransition()]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-isAllRed()]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[dot-isGreen()]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[dot-isInTransition()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-isYellow()]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[dot-reset()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-reset()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-setUp()_2]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-testAllRedClearance()_1]] - code - src/test/java/com/trafficflow/model/TrafficPhaseTest.java
- [[dot-testCannotInterruptActiveTransition()]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-testInitialState()_1]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-testSafeTransitionSequence()]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-testSignalColorsDuringTransition()]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-testTimeCarryover()]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-testTransitionValidation()]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[dot-update()_1]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[dot-update()_2]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[dot-updateSnapshot()_2]] - code - src/main/java/com/trafficflow/ui/MainView.java
- [[ALL_RED]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[ALL_RED_1]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[EW_GREEN]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[EW_YELLOW]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[FixedTimeController]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[FixedTimeController.java]] - code - src/main/java/com/trafficflow/controller/FixedTimeController.java
- [[NONE]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[NS_GREEN]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[NS_YELLOW]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[Override_1]] - code
- [[PhaseTransitionState]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[PhaseTransitionStateTest]] - code - src/test/java/com/trafficflow/controller/PhaseTransitionStateTest.java
- [[Step]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java
- [[TrafficPhase]] - code - src/main/java/com/trafficflow/model/TrafficPhase.java
- [[YELLOW]] - code - src/main/java/com/trafficflow/controller/PhaseTransitionState.java

## Live Query (requires Dataview plugin)

```dataview
TABLE source_file, type FROM #community/Fixed-Time_Signal_Control
SORT file.name ASC
```

## Connections to other communities
- 39 edges to [[_COMMUNITY_Traffic Model & Signal Controllers]]
- 26 edges to [[_COMMUNITY_Unit Test Suite]]
- 17 edges to [[_COMMUNITY_JavaFX Rendering Layer]]
- 8 edges to [[_COMMUNITY_Adaptive Signal Control]]
- 7 edges to [[_COMMUNITY_Simulation Configuration]]
- 6 edges to [[_COMMUNITY_App Bootstrap & Scenario Presets]]

## Top bridge nodes
- [[TrafficPhase]] - degree 41, connects to 6 communities
- [[dot-getSignal()_2]] - degree 7, connects to 4 communities
- [[FixedTimeController]] - degree 19, connects to 3 communities
- [[dot-update()_1]] - degree 12, connects to 3 communities
- [[FixedTimeController.java]] - degree 6, connects to 3 communities