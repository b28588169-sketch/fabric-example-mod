package dev.shopscan;

public record ShopEntry(
		String path, int page, int slot, String item, String name,
		Double buy, Double sell, Double buyBase, Double sellBase,
		int count, boolean customized, String lore, String detail) {
}
