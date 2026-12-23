package gtnhqol.chromatictooltips.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * The "filter" of a style (util/ItemStackFilterParser):
 *
 * <pre>
 * modname:itemid   part of the registry name    $orename  part of an ore dictionary (tag) name
 * tag.a.b=value    data value                   rarity:x  rarity        0 or 0-12  damage
 * !  not    r/.../  regex    ,  or inside a token    space  and    |  or between rules
 * </pre>
 */
public final class ItemStackFilterParser {

    private static final Map<String, Function<String, Predicate<TooltipTarget>>> customFilters = new HashMap<>();

    private ItemStackFilterParser() {}

    /** Null when the text filters nothing. */
    public static Predicate<TooltipTarget> parse(String filterText) {
        Predicate<TooltipTarget> filter = target -> false;
        boolean hasFilters = false;
        filterText = filterText.trim();

        if (!filterText.isEmpty()) {
            for (String part : filterText.split("\\s*\\|\\s*")) {
                final Predicate<TooltipTarget> ruleFilter = parsePart(part);
                if (ruleFilter != null) {
                    filter = filter.or(ruleFilter);
                    hasFilters = true;
                }
            }
        }

        return hasFilters ? filter : null;
    }

    public static void registerCustomFilter(String name, Function<String, Predicate<TooltipTarget>> filterFunction) {
        customFilters.put(name, filterFunction);
    }

    private static Predicate<TooltipTarget> parsePart(String part) {
        Predicate<TooltipTarget> partFilter = target -> true;
        boolean hasFilters = false;

        for (String token : part.split("\\s+")) {
            final Predicate<TooltipTarget> ruleFilter = parseRules(token);
            if (ruleFilter != null) {
                partFilter = partFilter.and(ruleFilter);
                hasFilters = true;
            }
        }

        if (!hasFilters) return null;

        final Predicate<TooltipTarget> result = partFilter;
        return target -> {
            try {
                return result.test(target);
            } catch (Throwable e) {
                return false;
            }
        };
    }

    private static Predicate<TooltipTarget> parseRules(String token) {
        Predicate<TooltipTarget> orFilter = target -> false;
        Predicate<TooltipTarget> orNotFilter = target -> false;
        Predicate<TooltipTarget> ruleFilter = target -> true;
        boolean hasFilters = false;
        boolean hasNotFilters = false;

        for (String rule : token.split(",")) {
            final boolean ignore = rule.startsWith("!");
            Predicate<TooltipTarget> filter = null;

            if (ignore) {
                rule = rule.substring(1);
            }

            if (rule.startsWith("$")) {
                filter = getOreDictFilter(rule.substring(1));
            } else if (rule.startsWith("tag.")) {
                filter = getTagFilter(rule.substring(4));
            } else if (rule.startsWith("rarity:")) {
                filter = getRarityFilter(rule.substring(7));
            } else if (Pattern.matches("^\\d+(-\\d+)?$", rule)) {
                filter = getDamageFilter(rule);
            } else {
                if (rule.contains(":")) {
                    final String[] parts = rule.split(":", 2);
                    final Function<String, Predicate<TooltipTarget>> customFilter = customFilters.get(parts[0]);
                    if (customFilter != null) {
                        filter = customFilter.apply(parts[1]);
                    }
                }

                if (filter == null) {
                    filter = getStringIdentifierFilter(rule);
                }
            }

            if (filter == null) {
                continue;
            }

            if (ignore) {
                orNotFilter = orNotFilter.or(filter);
                hasNotFilters = true;
            } else {
                orFilter = orFilter.or(filter);
                hasFilters = true;
            }
        }

        if (hasFilters) {
            ruleFilter = ruleFilter.and(orFilter);
        }

        if (hasNotFilters) {
            ruleFilter = ruleFilter.and(orNotFilter.negate());
        }

        return hasFilters || hasNotFilters ? ruleFilter : null;
    }

    private static Predicate<String> getMatcher(String searchText) {
        if (searchText.length() >= 3 && searchText.startsWith("r/") && searchText.endsWith("/")) {
            try {
                final Pattern pattern = Pattern.compile(
                    searchText.substring(2, searchText.length() - 1),
                    Pattern.MULTILINE | Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                return value -> pattern.matcher(value).find();
            } catch (PatternSyntaxException ignored) {}
        } else if (!searchText.isEmpty()) {
            final String lowerCase = searchText.toLowerCase();
            return value -> value.toLowerCase().contains(lowerCase);
        }
        return null;
    }

    private static Predicate<TooltipTarget> getOreDictFilter(String rule) {
        final Predicate<String> matcher = getMatcher(rule);
        if (matcher == null) return null;
        return target -> target.isItem() && target.oreNames().stream().anyMatch(matcher);
    }

    private static Predicate<TooltipTarget> getTagFilter(String rule) {
        final String[] parts = rule.split("=", 2);
        final String[] path = parts[0].split("\\.");
        final Predicate<String> value = getMatcher(parts[1]);

        return target -> {
            if (!target.isItem()) return false;
            final String tag = target.tagValue(path);
            return tag == null ? value == null : value != null && value.test(tag);
        };
    }

    private static Predicate<TooltipTarget> getRarityFilter(String rule) {
        final Predicate<String> matcher = getMatcher(rule);
        if (matcher == null) return null;
        return target -> target.isItem() && matcher.test(target.rarityName());
    }

    private static Predicate<TooltipTarget> getDamageFilter(String rule) {
        final String[] range = rule.split("-");
        final IntPredicate matcher;

        if (range.length == 1) {
            final int damage = Integer.parseInt(range[0]);
            matcher = dmg -> dmg == damage;
        } else {
            final int damageStart = Integer.parseInt(range[0]);
            final int damageEnd = Integer.parseInt(range[1]);
            matcher = dmg -> dmg >= damageStart && dmg <= damageEnd;
        }

        return target -> target.isItem() && matcher.test(target.damage());
    }

    private static Predicate<TooltipTarget> getStringIdentifierFilter(String rule) {
        final Predicate<String> matcher = getMatcher(rule);
        if (matcher == null) return null;

        return target -> {
            if (!target.isItem() && !target.isFluid()) return false;
            final String name = target.registryName();
            return name != null && !name.isEmpty() && matcher.test(name);
        };
    }
}
