package dev.shopscan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;

/**
 * Performs a normal left click on a container slot.
 * The method on MultiPlayerGameMode is (int containerId, int slot, int button, <enum click type>, Player).
 * Its name/enum changed between versions (handleInventoryMouseClick / ClickType vs. newer names), so it is
 * located by signature instead of by name.
 */
final class Clicker {
	private static Method method;
	private static Object pickup;

	private Clicker() { }

	static void click(Minecraft mc, int containerId, int slot) {
		try {
			if (method == null) init();
			method.invoke(mc.gameMode, containerId, slot, 0, pickup, mc.player);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Could not click slot: " + e, e);
		}
	}

	private static void init() {
		for (Method m : MultiPlayerGameMode.class.getMethods()) {
			Class<?>[] p = m.getParameterTypes();
			if (p.length == 5 && p[0] == int.class && p[1] == int.class && p[2] == int.class
					&& p[3].isEnum() && Player.class.isAssignableFrom(p[4])) {
				for (Object c : p[3].getEnumConstants()) {
					if (((Enum<?>) c).name().equals("PICKUP")) {
						method = m;
						pickup = c;
						return;
					}
				}
			}
		}
		throw new IllegalStateException("No (int,int,int,enum,Player) click method found on MultiPlayerGameMode");
	}
}
