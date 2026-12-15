package ph.edu.itmsd.mobile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** All amounts are integer centavos. The model never calculates the balance. */
final class Ledger {
    static final String[] CATEGORIES = {"Food", "Transport", "School", "Load", "Leisure", "Other"};
    static final int LIMIT = 80;
    static LocalDate monday(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
    static long amount(String raw) {
        String s = raw.trim().replace(',', '.');
        if (!s.matches("[0-9]{1,6}([.][0-9]{1,2})?")) throw new IllegalArgumentException();
        long cents = new BigDecimal(s).movePointRight(2).longValueExact();
        if (cents < 1) throw new IllegalArgumentException();
        return cents;
    }
    static String money(long cents) {
        return (cents < 0 ? "−" : "") + "₱" + String.format(Locale.US,
                cents % 100 == 0 ? "%,.0f" : "%,.2f", BigDecimal.valueOf(Math.abs(cents), 2));
    }
    static String guess(String label) {
        String name = " " + label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ") + " ";
        String[] terms = {"meal lunch breakfast dinner rice food snacks snack canteen kape coffee water milk tea bread sandwich burger merienda juice tubig siomai pandesal almusal tanghalian hapunan meryenda sudan ulam kanin pagkaon silog lugaw pancit banana turon pares fishball",
                "jeep jeepney fare tricycle bus taxi gas pamasahe plete ride habal pedicab multicab sikad trike",
                "print printing copies photocopy notebook ballpen paper book project supplies tuition school xerox",
                "load data internet wifi prepaid", "games game movie cinema streaming karaoke"};
        for (int i=0; i<terms.length; i++)
            for (String t : terms[i].split(" ")) if (name.contains(" " + t + " ")) return CATEGORIES[i];
        return "Other";
    }
    static final class Entry {
        final String label;
        final long cost;
        final LocalDate date;
        final String category;
        Entry(String label, long cost, LocalDate date, String category) {
            this.label = label;
            this.cost = cost;
            this.date = date;
            this.category = category;
        }
    }
    final List<Entry> items = new ArrayList<>();
    long budget;
    long spent() {
        long n=0;
        for (Entry e : items) n+=e.cost;
        return n;
    }
    long daily(LocalDate day) {
        return Math.max(0, budget-spent()) / (8-day.getDayOfWeek().getValue());
    }
    Map<String,Long> totals() {
        Map<String,Long> map = new LinkedHashMap<>();
        for (Entry e : items) map.put(e.category, map.getOrDefault(e.category,0L)+e.cost);
        List<String> keys = new ArrayList<>(map.keySet());
        keys.sort((a,b) -> Long.compare(map.get(b),map.get(a)));
        Map<String,Long> sorted = new LinkedHashMap<>();
        for (String key : keys) sorted.put(key,map.get(key));
        return sorted;
    }
}

