package dev.shopscan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Tick-driven depth-first crawl of the shop GUI:
 *   /shop -> category -> sub-category -> item pages (follows "Next Page"), then "Back" out again.
 * It only ever clicks: icons that have no price lore, "Next Page" and "Back". It never clicks a priced item.
 */
final class Crawler {
	private enum Pending { NONE, OPEN, CHILD, NEXT, BACK }

	private static final class Frame {
		final String name;
		final Set<String> visited = new HashSet<>();
		boolean pagingDone;
		int page = 1;
		Frame(String name) { this.name = name; }
	}

	private record Classified(List<Menu.SlotView> items, List<Menu.SlotView> children, Menu.SlotView next, Menu.SlotView back) { }

	private final Config cfg;
	private final Map<String, ShopEntry> results = new LinkedHashMap<>();
	private final Deque<Frame> stack = new ArrayDeque<>();
	private boolean running;
	private Pending pending = Pending.NONE;
	private String prevSig = "", actedSig = "", childName = "";
	private int stable, wait, cooldown, menus;

	Crawler(Config cfg) { this.cfg = cfg; }

	boolean isRunning() { return running; }
	Collection<ShopEntry> results() { return results.values(); }
	void clear() { results.clear(); }

	String status() {
		if (!running) return "idle, " + results.size() + " entries stored.";
		return "running at \"" + path() + "\", " + results.size() + " entries so far, " + menus + " menus visited.";
	}

	void start(Minecraft mc) {
		results.clear();
		stack.clear();
		pending = Pending.OPEN;
		prevSig = actedSig = "";
		stable = wait = cooldown = menus = 0;
		running = true;
		String cmd = cfg.shopCommand.startsWith("/") ? cfg.shopCommand.substring(1) : cfg.shopCommand;
		mc.player.connection.sendCommand(cmd);
	}

	void stop(Minecraft mc, String why) {
		running = false;
		pending = Pending.NONE;
		if (mc.player != null && Say.screen(mc) instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
		Say.say(why + " (" + results.size() + " entries kept - use /shopscan copy)");
	}

	// ------------------------------------------------------------------ tick

	void tick(Minecraft mc) {
		if (!running) return;
		try {
			step(mc);
		} catch (Exception e) {
			stop(mc, "Error: " + e);
		}
	}

	private void step(Minecraft mc) {
		if (mc.player == null || mc.gameMode == null) { running = false; return; }
		if (cooldown > 0) { cooldown--; return; }

		if (!(Say.screen(mc) instanceof AbstractContainerScreen<?> cs)) {
			if (++wait > cfg.timeoutTicks) {
				stop(mc, pending == Pending.OPEN ? "No shop menu opened by /" + cfg.shopCommand : "The menu closed unexpectedly");
			}
			return;
		}

		Menu m = Menu.read(cs);
		if (cfg.p(cfg.blockedTitles).matcher(m.title).find()) {
			stop(mc, "Stopped: a buy/sell screen (\"" + m.title + "\") opened, nothing was purchased");
			return;
		}

		if (!m.sig.equals(prevSig)) { prevSig = m.sig; stable = 0; waitTick(mc, m); return; }
		if (++stable < 2 || m.isEmpty()) { waitTick(mc, m); return; }
		if (pending != Pending.OPEN && m.sig.equals(actedSig)) { waitTick(mc, m); return; }

		wait = 0;
		onArrive(mc, m);
	}

	private void waitTick(Minecraft mc, Menu m) {
		if (++wait <= cfg.timeoutTicks) return;
		wait = 0;
		Frame top = stack.peek();
		switch (pending) {
			case NEXT -> { if (top != null) top.pagingDone = true; pending = Pending.NONE; decide(mc, m); }
			case CHILD -> { pending = Pending.NONE; decide(mc, m); }
			case OPEN -> stop(mc, "Shop menu never finished loading");
			default -> stop(mc, "Menu stopped responding");
		}
	}

	private void onArrive(Minecraft mc, Menu m) {
		switch (pending) {
			case OPEN -> stack.push(new Frame(""));
			case CHILD -> stack.push(new Frame(childName));
			case NEXT -> { if (!stack.isEmpty()) stack.peek().page++; }
			case BACK -> {
				stack.pop();
				if (stack.isEmpty()) { finish(mc); return; }
				stack.peek().page = 1;
				stack.peek().pagingDone = false;
			}
			default -> { }
		}
		menus++;
		decide(mc, m);
	}

	// ------------------------------------------------------------------ decisions

	private void decide(Minecraft mc, Menu m) {
		Frame f = stack.peek();
		if (f == null) { finish(mc); return; }
		Classified c = classify(m);
		for (Menu.SlotView sv : c.items) record(f, sv);

		for (Menu.SlotView sv : c.children) {
			if (stack.size() >= cfg.maxDepth) break;
			if (f.visited.add(sv.index() + "|" + sv.name())) {
				childName = sv.name().strip();
				act(mc, m, sv, Pending.CHILD);
				return;
			}
		}
		if (c.next != null && !f.pagingDone) { act(mc, m, c.next, Pending.NEXT); return; }
		if (stack.size() > 1) {
			if (c.back != null) { act(mc, m, c.back, Pending.BACK); return; }
			stop(mc, "No Back button found in \"" + m.title + "\"; scan is incomplete");
			return;
		}
		finish(mc);
	}

	private void act(Minecraft mc, Menu m, Menu.SlotView sv, Pending p) {
		actedSig = m.sig;
		pending = p;
		wait = 0;
		cooldown = cfg.delayTicks;
		Clicker.click(mc, m.containerId, sv.index());
	}

	private Classified classify(Menu m) {
		List<Menu.SlotView> items = new ArrayList<>(), children = new ArrayList<>();
		Menu.SlotView next = null, back = null;
		boolean nav = false;
		for (Menu.SlotView sv : m.slots) {
			String name = sv.name().strip();
			if (name.isEmpty()) continue;
			if (cfg.p(cfg.nextPage).matcher(name).find()) { if (next == null) next = sv; nav = true; continue; }
			if (cfg.p(cfg.backButton).matcher(name).find()) { if (back == null) back = sv; nav = true; continue; }
			if (cfg.p(cfg.navIgnore).matcher(name).find()) { nav = true; continue; }

			Parser.Prices p = Parser.parse(cfg, sv.lore());
			if (p.found()) { items.add(sv); continue; }
			if (cfg.p(cfg.skipNames).matcher(name).find()) continue;
			if (cfg.p(cfg.riskyLore).matcher(String.join(" ", sv.lore())).find()) continue;
			children.add(sv);
		}
		if (nav && m.rows > 1) {
			int firstNavSlot = (m.rows - 1) * 9;
			children.removeIf(sv -> sv.index() >= firstNavSlot);
		}
		return new Classified(items, children, next, back);
	}

	private void record(Frame f, Menu.SlotView sv) {
		Parser.Prices p = Parser.parse(cfg, sv.lore());
		ItemStack st = sv.stack();
		String vanilla = st.getItem().getDefaultInstance().getHoverName().getString();
		boolean customized = !sv.name().equals(vanilla) || !p.extras().isEmpty();
		String lore = String.join(" | ", p.extras());
		String detail = customized ? st.getComponentsPatch().toString() : "";
		String path = path();
		String key = path + "|" + sv.id() + "|" + sv.name() + "|" + p.buy() + "|" + p.sell() + "|" + lore;
		results.putIfAbsent(key, new ShopEntry(path, f.page, sv.index(), sv.id(), sv.name(),
				p.buy(), p.sell(), p.buyBase(), p.sellBase(), st.getCount(), customized, lore, detail));
	}

	private String path() {
		List<String> names = new ArrayList<>();
		Iterator<Frame> it = stack.descendingIterator(); // root first
		while (it.hasNext()) { String n = it.next().name; if (!n.isEmpty()) names.add(n); }
		return names.isEmpty() ? "Shop" : String.join(" > ", names);
	}

	private void finish(Minecraft mc) {
		running = false;
		pending = Pending.NONE;
		if (Say.screen(mc) instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
		Say.say("Scan complete: " + results.size() + " items from " + menus + " menus.");
		if (cfg.autoCopy && !results.isEmpty()) {
			String out = Exporter.render(results.values(), cfg.format);
			Say.clipboard(out);
			Say.say("Copied to clipboard as " + cfg.format + ".");
		}
	}
}
