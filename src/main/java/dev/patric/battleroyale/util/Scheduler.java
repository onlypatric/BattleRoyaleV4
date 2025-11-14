package dev.patric.battleroyale.util;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public class Scheduler {
    private final Plugin plugin;
    private final Object globalRegionScheduler; // Folia GRS instance, if present
    private final java.lang.invoke.MethodHandle grsRunAtFixedRate; // (Plugin, Consumer<ScheduledTask>, long, long) -> void

    public Scheduler(Plugin plugin) {
        this.plugin = plugin;
        Object grs = null; java.lang.invoke.MethodHandle mh = null;
        try {
            Server server = Bukkit.getServer();
            var lookup = MethodHandles.lookup();
            var serverCls = server.getClass();
            var getGrs = serverCls.getMethod("getGlobalRegionScheduler");
            grs = getGrs.invoke(server);
            // io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler
            Class<?> grsCls = Class.forName("io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler");
            // runAtFixedRate(Plugin, Consumer<ScheduledTask>, long initialDelay, long period)
            mh = lookup.findVirtual(grsCls, "runAtFixedRate",
                    MethodType.methodType(void.class, Plugin.class, java.util.function.Consumer.class, long.class, long.class));
        } catch (Throwable ignored) {}
        this.globalRegionScheduler = grs;
        this.grsRunAtFixedRate = mh;
    }

    public int runSync(Runnable r) { return Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, r); }
    public int runAsync(Runnable r) { return Bukkit.getScheduler().runTaskAsynchronously(plugin, r).getTaskId(); }
    public int runTimer(Runnable r, long delayTicks, long periodTicks) { return Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, r, delayTicks, periodTicks); }
    public int runTimerAsync(Runnable r, long delayTicks, long periodTicks) { return Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, r, delayTicks, periodTicks).getTaskId(); }

    public boolean hasGlobalScheduler() { return globalRegionScheduler != null && grsRunAtFixedRate != null; }

    public void runGlobalTimer(Runnable r, long delayTicks, long periodTicks) {
        if (!hasGlobalScheduler()) { runTimer(r, delayTicks, periodTicks); return; }
        try {
            java.util.concurrent.atomic.AtomicInteger id = new java.util.concurrent.atomic.AtomicInteger(-1);
            java.util.function.Consumer<Object> c = task -> r.run();
            grsRunAtFixedRate.invoke(globalRegionScheduler, plugin, c, delayTicks, periodTicks);
        } catch (Throwable ignored) {
            runTimer(r, delayTicks, periodTicks);
        }
    }

    public void cancel(int taskId) { Bukkit.getScheduler().cancelTask(taskId); }
}
