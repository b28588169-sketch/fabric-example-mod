package dev.shopscan;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Saved to config/shopscan.json. All regexes match the plugin's English language file; edit for other languages. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("shopscan.json");

	public String shopCommand = "shop";
	public String format = "csv";
	public int delayTicks = 6;       // pause between clicks (20 ticks = 1 s)
	public int timeoutTicks = 80;    // how long to wait for a menu to change
	public int maxDepth = 6;
	public boolean autoCopy = true;
	public boolean abbreviations = false; // set true if the plugin's "abbreviations.enabled" is true (5.4k)

	public String buyHeader = "(?i)buy\\s*price";
	public String sellHeader = "(?i)sell\\s*price";
	public String cannot = "(?i)cannot\\s+be\\s+(bought|sold)";
	public String nextPage = "(?i)next\\s*page";
	public String backButton = "(?i)^\\s*back\\s*$";
	public String navIgnore = "(?i)previous\\s*page|page\\s*:?\\s*\\d+";
	/** Menu icons whose names match are never clicked. */
	public String skipNames = "(?i)sell\\s*gui|sell\\s*all|close|exit";
	/** Safety: aborts if a buy/sell transaction screen ever opens. */
	public String blockedTitles = "(?i)^\\s*(buying|selling)\\b";
	/** Safety: icons whose lore matches this are never clicked (they might be shop items). */
	public String riskyLore = "(?i)price|\\bbuy\\b|\\bsell\\b|purchase|cost|\\$|■";
	/** Lore lines matching this are plugin decoration, not custom owner lore. */
	public String decoration = "(?i)usage|click|╚|»|seasonal|discount|requires|only be purchased";

	private final transient Map<String, Pattern> cache = new HashMap<>();

	public Pattern p(String regex) {
		return cache.computeIfAbsent(regex, r -> {
			try { return Pattern.compile(r); } catch (Exception e) { return Pattern.compile(Pattern.quote(r)); }
		});
	}

	public static Config load() {
		try {
			if (Files.exists(FILE)) {
				Config c = GSON.fromJson(Files.readString(FILE), Config.class);
				if (c != null) { c.save(); return c; } // re-save to add new fields
			}
		} catch (Exception e) {
			System.err.println("[ShopScan] Could not read config, using defaults: " + e);
		}
		Config c = new Config();
		c.save();
		return c;
	}

	public void save() {
		try { Files.writeString(FILE, GSON.toJson(this)); } catch (Exception ignored) { }
	}
}
