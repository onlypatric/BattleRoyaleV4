package dev.patric.battleroyale.core;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

public class GameFlow {
    public static class Step {
        public double radius;      // border radius at step start/end
        public int waitSeconds;    // wait before shrinking to next
        public int shrinkSeconds;  // duration of shrink to next radius
        public boolean isFinal;
        public Integer graceSeconds; // optional grace override when this step begins

        public Step(double radius, int waitSeconds, int shrinkSeconds, boolean isFinal) {
            this.radius = radius;
            this.waitSeconds = waitSeconds;
            this.shrinkSeconds = shrinkSeconds;
            this.isFinal = isFinal;
            this.graceSeconds = null;
        }
    }

    private Location center; // selected center used at runtime
    private final List<Location> centers = new ArrayList<>(); // candidate centers
    private boolean centerRandomize = false;
    private final List<Step> steps = new ArrayList<>();

    public Location getCenter() { return center; }
    public void setCenter(Location center) { this.center = center; }
    public List<Location> getCenters() { return centers; }
    public boolean isCenterRandomize() { return centerRandomize; }
    public void setCenterRandomize(boolean centerRandomize) { this.centerRandomize = centerRandomize; }
    public List<Step> getSteps() { return steps; }

    public boolean isConfigured() {
        return center != null && !steps.isEmpty();
    }
}
