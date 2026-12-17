package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.core.Option.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Edits belong to the lobby. Presets and base defaults are separate. */
final class Settings {
    private final Path directory;
    private Rules defaults = new Rules();
    private Rules current = defaults.copy();
    private Tuning tuning = new Tuning();
    private static final String PRESET = "[a-z0-9_-]{1,24}";

    Settings(Path dir) {
        directory = dir;
    }

    Rules rules() {
        return current;
    }

    Tuning tuning() {
        return tuning;
    }

    private static YamlConfiguration read(Path path)
            throws IOException, InvalidConfigurationException {
        var y = new YamlConfiguration();
        y.load(path.toFile());
        return y;
    }

    private static Rules readRules(YamlConfiguration y) {
        Rules next = new Rules();
        for (String k : y.getKeys(false)) {
            if (!y.isInt(k)) throw new IllegalArgumentException(k + " 값은 정수여야 합니다.");
            next.set(Option.from(k), y.getInt(k));
        }
        return next;
    }

    private static String rulesFile(Rules r) {
        var y = new YamlConfiguration();
        y.options()
                .setHeader(
                        List.of(
                                "증강 난투전 · 서버 기본 설정",
                                "대기 중 /ab reload 로 적용합니다. 세 등급 확률의 합을 100으로 맞춰 주세요."));
        for (var o : Option.values()) {
            y.set(o.key(), r.get(o));
            String detail = o.min + " ~ " + o.max + o.unit;
            if (o.choices()) {
                var opts = new StringJoiner("  ");
                for (int i = 0; i <= o.max; i++) opts.add(i + "=" + o.display(i));
                detail = opts.toString();
            }
            if (o == TEAMS) detail = "0=개인전  2~16=팀 수";
            if (o == CAP) detail = "0=제한 없음  1~" + o.max + "=보유 상한";
            y.setComments(o.key(), List.of(o.label + " · " + detail));
        }
        return y.saveToString();
    }

    private static String catalogFile() {
        var y = new YamlConfiguration();
        y.options()
                .setHeader(
                        List.of(
                                "증강 난투전 · " + Augment.values().length + "종 수치",
                                "enabled로 후보 제외 가능. 시간은 초, 비율은 백분율, 치명타 배율은 실수입니다."));
        for (Augment a : Augment.values()) writeCard(y, a);
        return y.saveToString();
    }

    private static void writeCard(YamlConfiguration y, Augment a) {
        y.set(a + ".enabled", true);
        a.defaults.forEach((k, v) -> y.set(a + "." + k, v));
        y.setComments(a.name(), List.of(a.grade.label + "  " + a.title + " · " + a.kind.label));
    }

    /** Merge the current schema after a validated read. Retain all compatible host overrides. */
    private static boolean upgradeCatalog(YamlConfiguration y) {
        boolean changed = false;
        for (var a : Augment.values()) {
            String id = a.name();
            if (!y.contains(id)) {
                writeCard(y, a);
                changed = true;
                continue;
            }
            var fields = y.getConfigurationSection(id);
            if (fields == null) throw new IllegalArgumentException(id + " 설정 형식 오류");
            var retired =
                    switch (a) {
                        case S14 -> List.of("speed");
                        case S15 -> List.of("height", "damage");
                        case P10 -> List.of("range");
                        default -> List.<String>of();
                    };
            for (String key : retired)
                if (fields.contains(key)) {
                    fields.set(key, null);
                    changed = true;
                }
            if (a == Augment.S06
                    && !fields.contains("brace")
                    && fields.get("resist") instanceof Number
                    && fields.getDouble("resist") == 30) {
                fields.set("resist", a.defaults.get("resist"));
                changed = true;
            }
            for (var e : a.defaults.entrySet())
                if (!fields.contains(e.getKey())) {
                    fields.set(e.getKey(), e.getValue());
                    changed = true;
                }
            var notes = new ArrayList<>(y.getComments(id));
            for (int i = 0; i < notes.size(); i++) {
                String line = notes.get(i);
                if (line != null && line.startsWith(a.grade.label + "  " + a.title + " · ")) {
                    String current = a.grade.label + "  " + a.title + " · " + a.kind.label;
                    if (!line.equals(current)) {
                        notes.set(i, current);
                        y.setComments(id, notes);
                        changed = true;
                    }
                }
            }
        }
        var header = new ArrayList<>(y.options().getHeader());
        header.replaceAll(
                line ->
                        line != null && line.matches("증강 난투전 · [0-9]+종 수치")
                                ? "증강 난투전 · " + Augment.values().length + "종 수치"
                                : line);
        if (!header.equals(y.options().getHeader())) {
            y.options().setHeader(header);
            changed = true;
        }
        return changed;
    }

    private static boolean migrateG10(YamlConfiguration y) {
        // The old wall sprint's distance, duration and cooldown do not map to time without damage.
        var section = y.getConfigurationSection("G10");
        if (section == null) return false;
        boolean changed = false;
        for (String key : List.of("sprint", "time", "cd")) {
            if (section.contains(key)) {
                section.set(key, null);
                changed = true;
            }
        }
        if (!changed) return false;
        if (!section.contains("wait")) section.set("wait", Augment.G10.defaults.get("wait"));
        var comments = new ArrayList<>(y.getComments("G10"));
        comments.replaceAll(line -> "골드  모퉁이 달리기 · 기본 행동".equals(line) ? "골드  민병대 · 자동 발동" : line);
        y.setComments("G10", comments);
        return true;
    }

    private static Tuning readTuning(YamlConfiguration y) {
        var t = new Tuning();
        for (String id : y.getKeys(false)) {
            Augment a = Augment.valueOf(id);
            var s = y.getConfigurationSection(id);
            if (s == null) throw new IllegalArgumentException(id + " 설정 형식 오류");
            for (String k : s.getKeys(false)) {
                if (k.equals("enabled")) {
                    if (!s.isBoolean(k))
                        throw new IllegalArgumentException(id + ".enabled 값은 true 또는 false입니다.");
                    t.enable(a, s.getBoolean(k));
                } else if (s.get(k) instanceof Number v) t.set(a, k, v.doubleValue());
                else throw new IllegalArgumentException(id + "." + k + " 숫자가 필요합니다.");
            }
        }
        return t;
    }

    void reload() throws IOException, InvalidConfigurationException {
        Path base = directory.resolve("config.yml"), cards = directory.resolve("augments.yml");
        if (Files.notExists(base)) LocalFiles.write(base, rulesFile(new Rules()));
        if (Files.notExists(cards)) LocalFiles.write(cards, catalogFile());
        Rules r = readRules(read(base));
        var catalog = read(cards);
        boolean migrated = migrateG10(catalog);
        migrated |= upgradeCatalog(catalog);
        Tuning t = readTuning(catalog);
        r.check(t);
        if (migrated) {
            Path backup = directory.resolve("augments-before-2.0.yml");
            if (Files.notExists(backup)) Files.copy(cards, backup);
            LocalFiles.write(cards, catalog.saveToString());
        }
        defaults = r;
        current = r.copy();
        tuning = t;
    }

    void set(Option o, int value) {
        current.set(o, value);
    }

    void odds(int silver, int gold, int prism) {
        Rules r = current.copy().set(SILVER, silver).set(GOLD, gold).set(PRISM, prism);
        r.check(tuning);
        current = r;
    }

    private Path preset(String key) {
        if (!key.matches(PRESET))
            throw new IllegalArgumentException("프리셋 이름은 영문 소문자, 숫자, - 또는 _ 로 1~24자입니다.");
        return directory.resolve("presets").resolve(key + ".yml");
    }

    private static final List<String> BUILTINS = List.of("default", "fast", "prism", "growth");

    List<String> presets() {
        var result = new ArrayList<>(BUILTINS);
        var folder = directory.resolve("presets");
        if (Files.isDirectory(folder))
            try (var stream = Files.list(folder)) {
                stream.map(p -> p.getFileName().toString())
                        .filter(s -> s.endsWith(".yml"))
                        .map(s -> s.substring(0, s.length() - 4))
                        .filter(s -> s.matches(PRESET))
                        .sorted()
                        .forEach(result::add);
            } catch (IOException ignored) {
                /* Keep the built-in entries usable. */
            }
        return result;
    }

    void save(String key) throws IOException {
        if (BUILTINS.contains(key)) throw new IllegalArgumentException("기본 프리셋은 덮어쓸 수 없습니다.");
        current.check(tuning);
        LocalFiles.write(preset(key), rulesFile(current));
    }

    void load(String key) throws IOException, InvalidConfigurationException {
        Rules r = defaults.copy();
        switch (key) {
            case "default" -> {}
            case "fast" -> r.set(ROUNDS, 3).set(ROUND_SECONDS, 45).set(PICK_SECONDS, 10);
            case "growth" -> r.set(ROUNDS, 10).set(FIRST_PICKS, 3).set(NEXT_PICKS, 2).set(CAP, 0);
            case "prism" -> r.set(SILVER, 0).set(GOLD, 0).set(PRISM, 100);
            default -> r = readRules(read(preset(key)));
        }
        r.check(tuning);
        current = r;
    }
}
