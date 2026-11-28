package dev.shopscan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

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

	// ---- current screen: Minecraft.screen is no longer public in 26.2, so locate it by type ----

	private interface Fn { Object get(Minecraft mc) throws Exception; }

	private static Fn screenFn;

	static Screen screen(Minecraft mc) {
		try {
			if (screenFn == null) screenFn = findScreenFn(mc);
			return (Screen) screenFn.get(mc);
		} catch (Exception e) {
			throw new IllegalStateException("Cannot read current screen: " + e, e);
		}
	}

	private static Fn findScreenFn(Minecraft mc) throws Exception {
		Fn direct = from(Minecraft.class, null);
		if (direct != null) return direct;

		// Newer versions may keep the screen on the Gui object instead
		for (Field gf : Minecraft.class.getDeclaredFields()) {
			if (!gf.getType().getSimpleName().equals("Gui")) continue;
			gf.setAccessible(true);
			Fn inner = from(gf.getType(), gf);
			if (inner != null) return inner;
		}
		throw new IllegalStateException("no Screen getter found on Minecraft or Gui");
	}

	/** Builds an accessor for a Screen on class c; if holder != null, c is the type of mc.<holder>. */
	private static Fn from(Class<?> c, Field holder) {
		Method best = null;
		for (Method m : c.getDeclaredMethods()) {
			if (m.getParameterCount() != 0 || !Screen.class.isAssignableFrom(m.getReturnType())) continue;
			if (best == null || m.getName().equals("screen") || m.getName().equals("getScreen")) best = m;
		}
		if (best != null) {
			best.setAccessible(true);
			final Method fm = best;
			return mc -> fm.invoke(holder == null ? mc : holder.get(mc));
		}
		for (Field f : c.getDeclaredFields()) {
			if (!Screen.class.isAssignableFrom(f.getType())) continue;
			f.setAccessible(true);
			return mc -> f.get(holder == null ? mc : holder.get(mc));
		}
		return null;
	}
}
