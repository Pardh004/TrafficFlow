TrafficFlow - Phase 4 Step 3 queue indicator fix

Apply this replacement at the ROOT of your existing Trafficflow Maven project.
The destination must be:
  src/main/java/com/trafficflow/ui/IntersectionView.java

Do NOT place the src folder inside a new TrafficFlow_Phase4_Step3_Fix folder in your project.
Do NOT replace the whole project. Only replace IntersectionView.java.

This version:
- stores the queueLengths map from each SimulationSnapshot;
- draws four per-approach queue badges (N, S, E, W) after the road and signal rendering;
- keeps the counts snapshot-driven and does not alter simulation logic.
