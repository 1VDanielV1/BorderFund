package eu.summonerssky.borderfund;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class BorderFundPlugin extends JavaPlugin {
    private FundService fundService;
    private BorderEventService borderEventService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        fundService = new FundService(this);
        borderEventService = new BorderEventService(this);

        PluginCommand command = getCommand("borderfund");
        if (command == null) {
            getLogger().severe("Command 'borderfund' is missing from plugin.yml. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        command.setExecutor(new BorderFundCommand(this));

        getServer().getScheduler().runTask(this, () -> borderEventService.resume());
        getLogger().info("BorderFund enabled.");
    }

    @Override
    public void onDisable() {
        getLogger().info("BorderFund disabled. Any active event is saved for recovery.");
    }

    public FundService getFundService() {
        return fundService;
    }

    public BorderEventService getBorderEventService() {
        return borderEventService;
    }
}
