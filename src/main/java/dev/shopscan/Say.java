package dev.shopscan;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** All Minecraft-facing helpers that are most likely to need a rename on a new MC version live here. */
final class Say {
	private Say() { }

	static void say(String msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[ShopScan] " + msg));
	}

	static void clipboard(String text) {
		Minecraft.getInstance().keyboardHandler.setClipboard(text);
	}
}
