package dev.shopscan;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Handles "/shopscan ..." typed in chat. Returns false from allow() so the server never sees it. */
final class Commands {
	private Commands() { }

	static boolean allow(String command) {
		String[] a = command.trim().split("\\s+");
		if (!a[0].equalsIgnoreCase("shopscan")) return true;
		try {
			run(Minecraft.getInstance(), a);
		} catch (Exception e) {
			Say.say("Error: " + e);
		}
		return false;
	}

	private static void run(Minecraft mc, String[] a) throws Exception {
		Config cfg = ShopScanMod.CFG;
		Crawler cr = ShopScanMod.CRAWLER;
		String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "help";

		switch (sub) {
			case "start" -> {
				if (cr.isRunning()) { Say.say("Already running."); return; }
				if (a.length > 2) { cfg.shopCommand = a[2]; cfg.save(); }
				Say.say("Scanning with /" + cfg.shopCommand + " ... don't touch anything. /shopscan stop to cancel.");
				cr.start(mc);
			}
			case "stop" -> {
				if (cr.isRunning()) cr.stop(mc, "Stopped");
				else Say.say("Not running.");
			}
			case "status" -> Say.say(cr.status());
			case "clear" -> { cr.clear(); Say.say("Cleared stored entries."); }
			case "copy" -> {
				List<ShopEntry> sel = select(a, 2, cr);
				String fmt = formatArg(a, cfg);
				if (sel.isEmpty()) { Say.say("Nothing to copy (run /shopscan start first, or filter matched nothing)."); return; }
				String out = Exporter.render(sel, fmt);
				Say.clipboard(out);
				Say.say("Copied " + sel.size() + " entries as " + fmt + " (" + (out.length() / 1024 + 1) + " KB).");
			}
			case "save" -> {
				List<ShopEntry> sel = select(a, 2, cr);
				String fmt = formatArg(a, cfg);
				Path dir = FabricLoader.getInstance().getGameDir().resolve("shopscan");
				Files.createDirectories(dir);
				Path f = dir.resolve("shop-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "." + fmt);
				Files.writeString(f, Exporter.render(sel, fmt));
				Say.say("Saved " + sel.size() + " entries to " + f);
			}
			case "find" -> {
				if (a.length < 3) { Say.say("Usage: /shopscan find <text>"); return; }
				List<ShopEntry> sel = select(a, 2, cr);
				for (int i = 0; i < Math.min(10, sel.size()); i++) {
					ShopEntry e = sel.get(i);
					Say.say(e.name() + " (" + e.path() + ")  buy=" + Exporter.num(e.buy()) + "  sell=" + Exporter.num(e.sell()));
				}
				if (sel.size() > 10) Say.say("... and " + (sel.size() - 10) + " more. Use /shopscan copy <text> to grab them all.");
				if (sel.isEmpty()) Say.say("No matches.");
			}
			case "format" -> {
				if (a.length < 3 || !Exporter.isFormat(a[2])) { Say.say("Formats: csv, tsv, json, md"); return; }
				cfg.format = a[2].toLowerCase(Locale.ROOT); cfg.save();
				Say.say("Default format: " + cfg.format);
			}
			case "delay" -> {
				if (a.length < 3) { Say.say("Delay is " + cfg.delayTicks + " ticks. Usage: /shopscan delay <ticks>"); return; }
				cfg.delayTicks = Math.max(1, Integer.parseInt(a[2])); cfg.save();
				Say.say("Click delay: " + cfg.delayTicks + " ticks.");
			}
			case "shopcmd" -> {
				if (a.length < 3) { Say.say("Shop command is /" + cfg.shopCommand); return; }
				cfg.shopCommand = a[2].replaceFirst("^/", ""); cfg.save();
				Say.say("Shop command: /" + cfg.shopCommand);
			}
			case "autocopy" -> {
				cfg.autoCopy = a.length < 3 ? !cfg.autoCopy : Boolean.parseBoolean(a[2]); cfg.save();
				Say.say("Auto-copy when finished: " + cfg.autoCopy);
			}
			case "skip" -> {
				if (a.length < 3) { Say.say("Skip regex: " + cfg.skipNames); return; }
				cfg.skipNames = String.join(" ", java.util.Arrays.copyOfRange(a, 2, a.length)); cfg.save();
				Say.say("Icons matching this are never clicked: " + cfg.skipNames);
			}
			default -> {
				Say.say("/shopscan start [shopCommand]  - crawl the whole shop");
				Say.say("/shopscan stop | status | clear");
				Say.say("/shopscan copy [csv|tsv|json|md] [custom] [filter...]  - copy to clipboard");
				Say.say("/shopscan save [format] [custom] [filter...]  - write to .minecraft/shopscan/");
				Say.say("/shopscan find <text>  - search stored prices in chat");
				Say.say("/shopscan format <fmt> | delay <ticks> | shopcmd <cmd> | autocopy [bool] | skip <regex>");
			}
		}
	}

	private static String formatArg(String[] a, Config cfg) {
		for (int i = 2; i < a.length; i++) if (Exporter.isFormat(a[i])) return a[i].toLowerCase(Locale.ROOT);
		return cfg.format;
	}

	/** Words after the subcommand: a format name is ignored here, "custom" = customized items only, the rest = text filter. */
	private static List<ShopEntry> select(String[] a, int from, Crawler cr) {
		boolean customOnly = false;
		List<String> words = new ArrayList<>();
		for (int i = from; i < a.length; i++) {
			if (Exporter.isFormat(a[i])) continue;
			if (a[i].equalsIgnoreCase("custom")) customOnly = true;
			else words.add(a[i].toLowerCase(Locale.ROOT));
		}
		String needle = String.join(" ", words);
		List<ShopEntry> out = new ArrayList<>();
		for (ShopEntry e : cr.results()) {
			if (customOnly && !e.customized()) continue;
			if (!needle.isEmpty()) {
				String hay = (e.name() + " " + e.item() + " " + e.path() + " " + e.lore()).toLowerCase(Locale.ROOT);
				if (!hay.contains(needle)) continue;
			}
			out.add(e);
		}
		return out;
	}
}
