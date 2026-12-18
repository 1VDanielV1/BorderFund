package eu.summonerssky.borderfund;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import static eu.summonerssky.borderfund.Expansion.format;
import java.util.logging.Level;

public final class BorderEventService {
    private enum Phase { EXPANDING, HOLDING, SHRINKING }

    private final BorderFundPlugin plugin;
    private final File eventFile;
    private BukkitTask transitionTask;
    private World world;
    private double originalSize;
    private double targetSize;
    private long phaseEndsAt;
    private long holdSeconds;
    private Phase phase;

    public BorderEventService(BorderFundPlugin plugin) {
        this.plugin = plugin;
        this.eventFile = new File(plugin.getDataFolder(), "event.yml");
    }

    double rate() {
        double rate = plugin.getConfig().getDouble("border.blocks-per-point", 2);
        return Double.isFinite(rate) && rate > 0 ? rate : 0;
    }

    Expansion preview() {
        World source = configuredWorld();
        if (source == null) return null;
        double base = phase == null ? source.getWorldBorder().getSize() : originalSize;
        return new Expansion(base, plugin.getConfig().getDouble("border.maximum-size", 6000), rate());
    }

    boolean active() { return phase != null; }

    long defaultHoldSeconds() {
        return seconds("border.hold-seconds", 3600);
    }

    public void start(CommandSender sender, long requestedHoldSeconds) {
        if (phase != null) {
            sender.sendMessage("§cWydarzenie BorderFund już trwa.");
            return;
        }
        world = configuredWorld();
        if (world == null) {
            sender.sendMessage("§cNie znaleziono świata skonfigurowanego w border.world.");
            return;
        }
        double points = plugin.getFundService().getTotalPoints();
        if (points <= 0) {
            sender.sendMessage("§cBrak punktów na powiększenie granicy. Same szmaragdy skracają tylko czas.");
            return;
        }

        WorldBorder border = world.getWorldBorder();
        Expansion expansion = preview();
        originalSize = expansion.base();
        targetSize = Expansion.sum(originalSize, expansion.growth(points));
        if (!Double.isFinite(targetSize) || targetSize <= originalSize) {
            sender.sendMessage("§cZebrany fundusz nie pozwala zwiększyć granicy.");
            return;
        }

        FundService fund = plugin.getFundService();
        int duration = fund.boost().duration(fund.emeralds());
        holdSeconds = requestedHoldSeconds;
        phase = Phase.EXPANDING;
        phaseEndsAt = System.currentTimeMillis() + duration * 1000L;
        if (!saveEvent()) {
            phase = null;
            sender.sendMessage("§cNie udało się zapisać wydarzenia. Fundusz nie został zużyty.");
            return;
        }

        if (!plugin.getFundService().clearFund()) {
            phase = null;
            if (eventFile.exists() && !eventFile.delete()) plugin.getLogger().warning("Could not remove unstarted event.yml.");
            sender.sendMessage("§cNie udało się wyzerować funduszu. Wydarzenie nie zostało uruchomione.");
            return;
        }
        border.setSize(targetSize, duration);
        scheduleTransition();
        sender.sendMessage("§aRozpoczęto wydarzenie! Granica będzie płynnie rosnąć z "
                + format(originalSize) + " do " + format(targetSize) + " przez "
                + duration + " s. Wpłacony fundusz: "
                + format(points) + " pkt.");
        Bukkit.broadcastMessage("§8[§bBorderFund§8] §aRozpoczęło się wydarzenie! Granica będzie rosnąć przez " + HoldTime.display(duration)
                + ", a następnie pozostanie powiększona przez " + HoldTime.display(holdSeconds) + ".");
    }

    public void resume() {
        if (!eventFile.exists()) return;
        YamlConfiguration data = YamlConfiguration.loadConfiguration(eventFile);
        try {
            phase = Phase.valueOf(data.getString("phase", ""));
            String worldName = data.getString("world", "");
            world = Bukkit.getWorld(worldName);
            originalSize = data.getDouble("original-size");
            targetSize = data.getDouble("target-size");
            phaseEndsAt = data.getLong("phase-ends-at");
            holdSeconds = data.getLong("hold-seconds", defaultHoldSeconds());
            if (holdSeconds < 1) throw new IllegalStateException("Invalid hold duration");
            if (world == null || !validSize(originalSize) || !validSize(targetSize) || phaseEndsAt <= 0) {
                throw new IllegalStateException("Invalid saved event data");
            }
            recoverElapsedPhases();
            if (phase != null) continueCurrentPhase();
            if (phase != null) plugin.getLogger().info("Resumed BorderFund event (" + phase + ") in " + world.getName() + ".");
        } catch (Exception exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not resume saved BorderFund event. Event data was preserved for inspection.", exception);
            phase = null;
        }
    }

    private void continueCurrentPhase() {
        long remainingMillis = phaseEndsAt - System.currentTimeMillis();
        long remainingSeconds = Math.max(1, (remainingMillis + 999) / 1000);
        WorldBorder border = world.getWorldBorder();
        if (phase == Phase.EXPANDING) border.setSize(targetSize, remainingSeconds);
        else if (phase == Phase.HOLDING) border.setSize(targetSize);
        else border.setSize(originalSize, remainingSeconds);
        scheduleTransition();
    }

    private void recoverElapsedPhases() {
        long now = System.currentTimeMillis();
        while (phase != null && phaseEndsAt <= now) {
            if (phase == Phase.EXPANDING) {
                world.getWorldBorder().setSize(targetSize);
                phase = Phase.HOLDING;
                phaseEndsAt += holdSeconds * 1000L;
                if (!saveEvent()) throw new IllegalStateException("Could not save recovered hold phase");
            } else if (phase == Phase.HOLDING) {
                phase = Phase.SHRINKING;
                long duration = seconds("border.contraction-seconds", 900);
                phaseEndsAt += duration * 1000L;
                world.getWorldBorder().setSize(originalSize, duration);
                if (!saveEvent()) throw new IllegalStateException("Could not save recovered shrink phase");
            } else {
                world.getWorldBorder().setSize(originalSize);
                finishEvent();
            }
        }
    }

    private void advancePhase() {
        if (phase == Phase.EXPANDING) {
            world.getWorldBorder().setSize(targetSize);
            phase = Phase.HOLDING;
            phaseEndsAt = System.currentTimeMillis() + holdSeconds * 1000L;
            if (!saveEvent()) plugin.getLogger().severe("Could not save BorderFund hold phase.");
            scheduleTransition();
        } else if (phase == Phase.HOLDING) {
            beginShrinking();
        } else if (phase == Phase.SHRINKING) {
            world.getWorldBorder().setSize(originalSize);
            finishEvent();
        }
    }

    private void beginShrinking() {
        phase = Phase.SHRINKING;
        long duration = seconds("border.contraction-seconds", 900);
        phaseEndsAt = System.currentTimeMillis() + duration * 1000L;
        if (!saveEvent()) plugin.getLogger().severe("Could not save BorderFund shrink phase.");
        world.getWorldBorder().setSize(originalSize, duration);
        scheduleTransition();
        Bukkit.broadcastMessage("§8[§bBorderFund§8] §eWydarzenie zakończone. Granica świata stopniowo wraca do poprzedniego rozmiaru.");
    }

    private void scheduleTransition() {
        if (transitionTask != null) transitionTask.cancel();
        long delay = Math.max(1, (phaseEndsAt - System.currentTimeMillis() + 49) / 50);
        // Recheck long holds against wall time so low TPS does not stretch a 24h event.
        if (phase == Phase.HOLDING && delay > 600) {
            transitionTask = Bukkit.getScheduler().runTaskLater(plugin, this::scheduleTransition, 600);
        } else {
            transitionTask = Bukkit.getScheduler().runTaskLater(plugin, this::advancePhase, delay);
        }
    }

    public void cancel(CommandSender sender) {
        if (phase == null) {
            sender.sendMessage(plugin.getFundService().clearFund()
                    ? "§eZbiórka anulowana. Fundusz wyzerowano."
                    : "§cNie udało się wyzerować funduszu.");
            return;
        }
        if (world == null) world = configuredWorld();
        if (world == null) {
            sender.sendMessage("§cNie można znaleźć świata wydarzenia.");
            return;
        }
        // A cancelled event must never carry contributions into the next round.
        // Clear and persist the fund before changing the event phase.
        if (!plugin.getFundService().clearFund()) {
            sender.sendMessage("§cNie udało się wyzerować funduszu. Anulowanie przerwano — spróbuj ponownie.");
            return;
        }
        if (phase != Phase.SHRINKING) beginShrinking();
        sender.sendMessage("§eAnulowano wydarzenie. Fundusz został wyzerowany, a granica płynnie wraca do rozmiaru początkowego.");
    }

    public void sendStatus(CommandSender sender) {
        if (phase == null) {
            sender.sendMessage("§7Aktualnie nie trwa żadne wydarzenie BorderFund.");
            return;
        }
        long secondsLeft = Math.max(0, (phaseEndsAt - System.currentTimeMillis() + 999) / 1000);
        sender.sendMessage("§bBorderFund §7| Etap: §f" + phase
                + " §7| Pozostały czas etapu: §f" + HoldTime.display(secondsLeft)
                + " §7| Utrzymanie: §f" + HoldTime.display(holdSeconds)
                + " §7| Cel: §f" + format(targetSize));
    }

    private void finishEvent() {
        if (transitionTask != null) transitionTask.cancel();
        phase = null;
        world = null;
        if (eventFile.exists() && !eventFile.delete()) {
            plugin.getLogger().warning("Could not delete completed event.yml.");
        }
        Bukkit.broadcastMessage("§8[§bBorderFund§8] §aGranica wróciła do pierwotnego rozmiaru. Dziękujemy za udział!");
    }

    private boolean saveEvent() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("phase", phase.name());
        data.set("world", world.getName());
        data.set("original-size", originalSize);
        data.set("target-size", targetSize);
        data.set("phase-ends-at", phaseEndsAt);
        data.set("hold-seconds", holdSeconds);
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                throw new IOException("Could not create plugin data directory");
            }
            File temporary = new File(plugin.getDataFolder(), "event.yml.tmp");
            data.save(temporary);
            try {
                Files.move(temporary.toPath(), eventFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupported) {
                Files.move(temporary.toPath(), eventFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not persist BorderFund event.", exception);
            return false;
        }
    }

    private World configuredWorld() {
        String name = plugin.getConfig().getString("border.world", "world");
        return Bukkit.getWorld(name);
    }

    private long seconds(String path, long fallback) {
        return Math.max(1, plugin.getConfig().getLong(path, fallback));
    }

    private static boolean validSize(double size) {
        return Double.isFinite(size) && size > 0;
    }

}
