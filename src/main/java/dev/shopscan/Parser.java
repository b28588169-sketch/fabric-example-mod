package dev.shopscan;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns the plugin's price lore ("Buy Price" / "■ $4.99" / "Cannot be sold") into numbers. */
final class Parser {
	record Prices(boolean found, Double buy, Double sell, Double buyBase, Double sellBase, List<String> extras) { }

	private static final Pattern NUM = Pattern.compile("(\\d[\\d.,]*)\\s?([kmbtqKMBTQ](?![A-Za-z]))?");

	private Parser() { }

	static Prices parse(Config c, List<String> lines) {
		boolean found = false;
		Double buy = null, sell = null, buyBase = null, sellBase = null;
		boolean curBuy = false, curSell = false;
		List<String> extras = new ArrayList<>();

		for (String raw : lines) {
			String line = raw.strip();
			if (line.isEmpty()) continue;

			if (c.p(c.buyHeader).matcher(line).find()) { curBuy = true; curSell = false; found = true; continue; }
			if (c.p(c.sellHeader).matcher(line).find()) { curSell = true; curBuy = false; found = true; continue; }

			if (c.p(c.cannot).matcher(line).find()) { found = true; curBuy = curSell = false; continue; }

			if (curBuy || curSell) {
				List<Double> nums = numbers(line, c.abbreviations);
				if (!nums.isEmpty()) {
					Double base = nums.get(0);
					Double eff = nums.get(nums.size() - 1);
					if (curBuy) { buy = eff; buyBase = nums.size() > 1 ? base : null; }
					else { sell = eff; sellBase = nums.size() > 1 ? base : null; }
					curBuy = curSell = false;
					continue;
				}
			}
			if (!c.p(c.decoration).matcher(line).find()) extras.add(line);
		}
		return new Prices(found, buy, sell, buyBase, sellBase, extras);
	}

	static List<Double> numbers(String line, boolean abbreviations) {
		List<Double> out = new ArrayList<>();
		Matcher m = NUM.matcher(line);
		while (m.find()) {
			String t = m.group(1).replaceAll("[.,]+$", "");
			Double v = parseNumber(t);
			if (v == null) continue;
			if (abbreviations && m.group(2) != null) {
				v *= switch (Character.toLowerCase(m.group(2).charAt(0))) {
					case 'k' -> 1e3;
					case 'm' -> 1e6;
					case 'b' -> 1e9;
					case 't' -> 1e12;
					case 'q' -> 1e15;
					default -> 1.0;
				};
			}
			out.add(v);
		}
		return out;
	}

	/** Handles 1,234.56 / 1.234,56 / 1234,5 / 12.5 */
	static Double parseNumber(String s) {
		try {
			int lc = s.lastIndexOf(','), ld = s.lastIndexOf('.');
			String t;
			if (lc >= 0 && ld >= 0) {
				t = lc > ld ? s.replace(".", "").replace(',', '.') : s.replace(",", "");
			} else if (lc >= 0) {
				boolean single = s.indexOf(',') == lc;
				t = (single && s.length() - lc - 1 <= 2) ? s.replace(',', '.') : s.replace(",", "");
			} else if (ld >= 0) {
				boolean single = s.indexOf('.') == ld;
				t = single ? s : s.replace(".", "");
			} else {
				t = s;
			}
			return Double.parseDouble(t);
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
