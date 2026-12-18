package eu.summonerssky.borderfund;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Main entry point for BorderFund.
 *
 * <p>The first development milestone establishes the Paper plugin project.
 * Border animation, contribution handling and event persistence will be added
 * in separate, testable milestones.</p>
 */
public final class BorderFundPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getLogger().info("BorderFund enabled. Project foundation is ready.");
    }

    @Override
    public void onDisable() {
        getLogger().info("BorderFund disabled.");
    }
}
