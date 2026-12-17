import moe.vespera.augmentbrawl.core.Augment;
import moe.vespera.augmentbrawl.core.Option;
import moe.vespera.augmentbrawl.core.Tuning;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.StringJoiner;

/** Renders the same descriptions, option names and numbers the plugin presents to the host. */
public final class Reference {
    private static final Path FILE = Path.of("docs/reference.md");

    public static void main(String[] args) throws IOException {
        String content = render(args[1]);
        if (args[0].equals("writeReference")) {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, content);
        } else if (!Files.exists(FILE) || !Files.readString(FILE).equals(content)) {
            throw new IllegalStateException("Run ./gradlew writeReference and commit " + FILE);
        }
    }

    private static String render(String version) {
        StringBuilder out = new StringBuilder();
        Tuning tuning = new Tuning();
        out.append("# ")
                .append(version)
                .append(" 기본 수치표\n\n")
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
