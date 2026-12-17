import moe.vespera.augmentbrawl.core.Augment;
import moe.vespera.augmentbrawl.core.Option;
import moe.vespera.augmentbrawl.core.Tuning;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/** Renders the same descriptions, option names and numbers the plugin presents to the host. */
public final class Reference {
    public static void main(String[] args) throws IOException {
        check(args[0], Path.of("docs/reference.md"), english(args[1]));
        check(args[0], Path.of("docs/ko/reference.md"), korean(args[1]));
    }

    private static void check(String task, Path file, String content) throws IOException {
        if (task.equals("writeReference")) {
            Files.createDirectories(file.getParent());
            Files.writeString(file, content);
        } else if (!Files.exists(file) || !Files.readString(file).equals(content)) {
            throw new IllegalStateException("Run ./gradlew writeReference and commit " + file);
        }
    }

    private static String[] take(Map<String, String[]> entries, String id, int columns) {
        String[] entry = entries.remove(id);
        if (entry == null || entry.length != columns || Arrays.stream(entry).anyMatch(String::isBlank))
            throw new IllegalArgumentException("Missing or invalid English entry for " + id);
        return entry;
    }

    private static String label(Enum<?> value) {
        String name = value.name();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    private static String english(String version) throws IOException {
        Map<String, String[]> entries = new HashMap<>();
        for (String line : Files.readAllLines(Path.of("tools/reference-en.txt"))) {
            if (line.isBlank()) continue;
            String[] fields = line.split("\\|", -1);
            if (entries.put(fields[0], fields) != null)
                throw new IllegalArgumentException("Repeated English entry for " + fields[0]);
        }
        StringBuilder out = new StringBuilder("# ").append(version).append(" defaults\n\n")
                .append("**English** · [한국어](ko/reference.md)\n\n")
                .append("[Guides](README.md) · [Balance](balance.md) · [Patch history](patches.md)\n\n")
                .append("A fresh server starts with ").append(Augment.values().length)
                .append(" augments and ").append(Option.values().length)
                .append(" settings. Saved YAML values take precedence. Use IDs in commands. ")
                .append("English names describe the Korean cards in the game.\n\n")
                .append("[Silver](#silver) · [Gold](#gold) · [Prism](#prism) · [Match settings](#match-settings)\n\n")
                .append("## Augment settings\n\n")
                .append("Each ID in `augments.yml` starts with `enabled: true`. Times are in seconds. ")
                .append("Write `key=value` entries as `key: value` in YAML. ")
                .append("Run `./gradlew writeReference` to update both languages.\n");
        for (Augment.Grade grade : Augment.Grade.values()) {
            var cards = Arrays.stream(Augment.values()).filter(a -> a.grade == grade).toList();
            out.append("\n## ").append(label(grade)).append("\n\n").append(cards.size())
                    .append(" augments\n\n| ID | Augment | Type | Effect | Defaults |\n")
                    .append("| --- | --- | --- | --- | --- |\n");
            for (Augment card : cards) {
                String[] entry = take(entries, card.name(), 3);
                String effect = entry[2].replace("{lock}", Integer.toString(Option.REWIND_LOCK.initial));
                StringJoiner defaults = new StringJoiner(" ");
                for (var field : card.defaults.entrySet()) {
                    String value = number(field.getValue());
                    defaults.add(tick(field.getKey() + "=" + value));
                    effect = effect.replace("{" + field.getKey() + "}", value);
                }
                if (effect.contains("{") || effect.contains("}"))
                    throw new IllegalArgumentException("Unknown English placeholder for " + card);
                row(out, tick(card.name()), entry[1], label(card.kind), effect, defaults.toString());
            }
        }
        out.append("\n## Match settings\n\nUse integers in `config.yml`. ")
                .append("Grade probabilities must sum to 100.\n\n")
                .append("| Key | Setting | Default | Range or choices |\n| --- | --- | --- | --- |\n");
        for (Option opt : Option.values()) {
            String[] entry = take(entries, opt.name(), opt.choices() ? opt.max + 3 : 2);
            String initial = tick(Integer.toString(opt.initial));
            String range = opt.min + "–" + opt.max;
            if (opt == Option.TEAMS) range = "0 free-for-all, 2–" + opt.max + " teams";
            if (opt == Option.CAP) range = "0 unlimited, 1–" + opt.max;
            if (opt.choices()) {
                initial += " (" + entry[opt.initial + 2] + ")";
                StringJoiner choices = new StringJoiner(" / ");
                for (int i = opt.min; i <= opt.max; i++) choices.add(i + " " + entry[i + 2]);
                range = choices.toString();
            }
            row(out, tick(opt.key()), entry[1], initial, range);
        }
        if (!entries.isEmpty()) throw new IllegalArgumentException("Unused entries " + entries.keySet());
        return out.toString();
    }

    private static String korean(String version) {
        StringBuilder out = new StringBuilder();
        Tuning tuning = new Tuning();
        out.append("# ")
                .append(version)
                .append(" 기본 수치표\n\n")
                .append("[English](../reference.md) · **한국어**\n\n")
                .append("[문서 목차](README.md) · [계산 예시와 수치 변경](balance.md) · [패치 이력](patches.md)\n\n")
                .append("새 서버에서 생성되는 증강 ")
                .append(Augment.values().length)
                .append("종과 경기 설정 ")
                .append(Option.values().length)
                .append("개의 기본값이다. 기존 서버는 저장된 설정이 우선한다. ")
                .append("표를 갱신하려면 코드 수정 후 `./gradlew writeReference`를 실행한다.\n\n")
                .append("[실버](#실버) · [골드](#골드) · [프리즘](#프리즘) · [경기 설정](#경기-설정)\n\n")
                .append("## 증강 설정\n\n")
                .append("`augments.yml`의 첫 단계 키는 ID다. 각 항목에는 아래 숫자 외에 `enabled: true`가 있다. ")
                .append(
                        "시간은 초 단위다. 표의 `key=value`는 키와 값을 함께 읽기 위한 표기다. 실제 YAML에서는 `key: value`로 작성한다.\n");
        for (Augment.Grade grade : Augment.Grade.values()) {
            var cards = Arrays.stream(Augment.values()).filter(a -> a.grade == grade).toList();
            out.append("\n## ")
                    .append(grade.label)
                    .append("\n\n")
                    .append(cards.size())
                    .append("종\n\n")
                    .append(
                            "| ID | 증강 | 유형 | 기본 효과 | 조절 키와 기본값 |\n| --- | --- | --- | --- | --- |\n");
            for (Augment card : cards) {
                StringJoiner values = new StringJoiner(" ");
                card.defaults.forEach((key, value) -> values.add(tick(key + "=" + number(value))));
                row(
                        out,
                        tick(card.name()),
                        card.title,
                        card.kind.label,
                        tuning.description(card),
                        values.toString());
            }
        }
        out.append("\n## 경기 설정\n\n")
                .append("`config.yml`에는 정수를 쓴다. 선택형 항목은 값 옆에 표시되는 번호를 사용한다. ")
                .append("등급 확률 세 값의 합은 100이어야 한다.\n\n")
                .append("| 키 | 항목 | 기본값 | 허용 범위 또는 선택지 |\n| --- | --- | --- | --- |\n");
        for (Option opt : Option.values()) {
            String initial = tick(Integer.toString(opt.initial));
            String display = opt.display(opt.initial);
            if (!display.equals(Integer.toString(opt.initial))) initial += " (" + display + ")";
            row(out, tick(opt.key()), opt.label, initial, values(opt));
        }
        return out.toString();
    }

    private static String values(Option opt) {
        if (opt == Option.TEAMS) return "0 개인전, 2–" + opt.max + "팀";
        if (opt == Option.CAP) return "0 제한 없음, 1–" + opt.max + "개";
        if (!opt.choices()) return opt.min + "–" + opt.max + opt.unit;
        var choices = new StringJoiner(" / ");
        for (int i = opt.min; i <= opt.max; i++) choices.add(i + " " + opt.display(i));
        return choices.toString();
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private static String tick(String value) {
        return "`" + value + "`";
    }

    private static void row(StringBuilder out, String... columns) {
        out.append("|");
        for (String value : columns) out.append(" ").append(value.replace("|", "\\|")).append(" |");
        out.append("\n");
    }
}
