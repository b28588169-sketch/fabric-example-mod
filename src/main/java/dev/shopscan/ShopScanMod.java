package dev.shopscan;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

public final class ShopScanMod implements ClientModInitializer {
	public static final Config CFG = Config.load();
	public static final Crawler CRAWLER = new Crawler(CFG);

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(CRAWLER::tick);
		// Intercepts "/shopscan ..." before it is sent to the server.
		ClientSendMessageEvents.ALLOW_COMMAND.register(Commands::allow);
	}
}
