package eu.summonerssky.borderfund;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class BorderFundPlugin extends JavaPlugin {
    private FundService fundService;
    private BorderEventService borderEventService;
    private ContributionGuideMenu contributionGuideMenu;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        PricingMigration.apply(this);
        fundService = new FundService(this);
        borderEventService = new BorderEventService(this);
        contributionGuideMenu = new ContributionGuideMenu(this);
        getServer().getPluginManager().registerEvents(contributionGuideMenu, this);

        PluginCommand command = getCommand("borderfund");
        if (command == null) {
            getLogger().severe("Command 'borderfund' is missing from plugin.yml. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        BorderFundCommand handler = new BorderFundCommand(this);
        command.setExecutor(handler);
        command.setTabCompleter(handler);

        getServer().getScheduler().runTask(this, () -> borderEventService.resume());
        getLogger().info("BorderFund enabled.");
    }

    @Override
    public void onDisable() {
        if (contributionGuideMenu != null) contributionGuideMenu.closeAll();
        getLogger().info("BorderFund disabled. Any active event is saved for recovery.");
    }

    public FundService getFundService() { return fundService; }
    public BorderEventService getBorderEventService() { return borderEventService; }
    public ContributionGuideMenu getContributionGuideMenu() { return contributionGuideMenu; }
}
