package dev.shopscan;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

/** A snapshot of the currently open chest-style GUI (only the top container, not the player inventory). */
final class Menu {
	record SlotView(int index, ItemStack stack, String id, String name, List<String> lore) { }

	final int containerId;
	final String title;
	final int rows;
	final List<SlotView> slots = new ArrayList<>();
	final String sig;

	private Menu(int containerId, String title, int rows, String sig) {
		this.containerId = containerId;
		this.title = title;
		this.rows = rows;
		this.sig = sig;
	}

	boolean isEmpty() { return slots.isEmpty(); }

	static Menu read(AbstractContainerScreen<?> cs) {
		AbstractContainerMenu menu = cs.getMenu();
		int n = menu.slots.size() - 36; // last 36 slots are always the player's inventory
		if (n <= 0) n = menu.slots.size();
		String title = cs.getTitle().getString();

		List<SlotView> views = new ArrayList<>();
		StringBuilder sig = new StringBuilder(title).append('#').append(menu.containerId).append('|');
		for (int i = 0; i < n; i++) {
			ItemStack st = menu.slots.get(i).getItem();
			if (st.isEmpty()) continue;
			String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
			String name = st.getHoverName().getString();
			List<String> lore = new ArrayList<>();
			ItemLore l = st.get(DataComponents.LORE);
			if (l != null) for (Component line : l.lines()) lore.add(line.getString());
			views.add(new SlotView(i, st, id, name, lore));
			sig.append(i).append(':').append(id).append(':').append(name).append(':').append(String.join("\n", lore)).append('|');
		}
		Menu m = new Menu(menu.containerId, title, Math.max(1, n / 9), sig.toString());
		m.slots.addAll(views);
		return m;
	}
}
