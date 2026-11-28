package dev.shopscan;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.math.BigDecimal;
import java.util.Collection;

final class Exporter {
	static final String[] FORMATS = {"csv", "tsv", "json", "md"};
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final String[] HEAD = {"category", "name", "item", "buy", "sell", "customized", "lore", "count", "page", "slot"};

	private Exporter() { }

	static boolean isFormat(String s) {
		for (String f : FORMATS) if (f.equalsIgnoreCase(s)) return true;
		return false;
	}

	static String render(Collection<ShopEntry> list, String format) {
		return switch (format.toLowerCase()) {
			case "json" -> GSON.toJson(list);
			case "tsv" -> table(list, "\t", false);
			case "md" -> markdown(list);
			default -> table(list, ",", true);
		};
	}

	private static String[] row(ShopEntry e) {
		return new String[]{e.path(), e.name(), e.item(), num(e.buy()), num(e.sell()), String.valueOf(e.customized()),
				e.lore(), String.valueOf(e.count()), String.valueOf(e.page()), String.valueOf(e.slot())};
	}

	private static String table(Collection<ShopEntry> list, String sep, boolean quote) {
		StringBuilder sb = new StringBuilder(String.join(sep, HEAD)).append('\n');
		for (ShopEntry e : list) {
			String[] r = row(e);
			for (int i = 0; i < r.length; i++) {
				if (i > 0) sb.append(sep);
				sb.append(quote ? csv(r[i]) : r[i].replace('\t', ' ').replace('\n', ' '));
			}
			sb.append('\n');
		}
		return sb.toString();
	}

	private static String markdown(Collection<ShopEntry> list) {
		StringBuilder sb = new StringBuilder("| " + String.join(" | ", HEAD) + " |\n|" + "---|".repeat(HEAD.length) + "\n");
		for (ShopEntry e : list) {
			String[] r = row(e);
			for (int i = 0; i < r.length; i++) r[i] = r[i].replace("|", "\\|");
			sb.append("| ").append(String.join(" | ", r)).append(" |\n");
		}
		return sb.toString();
	}

	private static String csv(String s) {
		return (s.contains(",") || s.contains("\"") || s.contains("\n")) ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
	}

	static String num(Double d) {
		return d == null ? "" : BigDecimal.valueOf(d).stripTrailingZeros().toPlainString();
	}
}
