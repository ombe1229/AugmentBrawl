package moe.vespera.augmentbrawl;

import com.google.gson.*;

import moe.vespera.augmentbrawl.core.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.*;

/** Serializes only captured immutable values. Background work never calls Bukkit. */
final class Reports implements AutoCloseable {
    private static final Gson GSON =
            new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
    private final Path folder;
    private final Logger log;
    private final ExecutorService io =
            Executors.newSingleThreadExecutor(
                    Thread.ofPlatform().name("brawl-results").daemon().factory());

    private record Stats(
            String player,
            String uuid,
            int team,
            boolean present,
            boolean won,
            int score,
            int kills,
            int assists,
            int deaths,
            double dealt,
            double received,
            double healed,
            int ore,
            int trees,
            List<Augment> picks,
            Map<Augment, Double> effects) {}

    private record Result(
            int format,
            String finished,
            int rounds,
            int ticks,
            Map<String, Integer> rules,
            Map<Integer, Integer> scores,
            Set<Integer> winners,
            List<Stats> players) {}

    private static final class Total {
        int picks, wins;
        double damage, winRate, pickRate;
    }

    private static final class Totals {
        long games, participants;
        final Map<Augment, Total> cards = new EnumMap<>(Augment.class);

        void count(Result data) {
            games++;
            for (Stats p : data.players) {
                participants++;
                for (Augment a : p.picks) {
                    Total t = cards.computeIfAbsent(a, k -> new Total());
                    t.picks++;
                    if (p.won) t.wins++;
                    t.damage += p.effects.getOrDefault(a, 0.0);
                }
            }
        }

        void rates() {
            for (var a : Augment.values()) {
                Total t = cards.computeIfAbsent(a, k -> new Total());
                t.winRate = t.picks == 0 ? 0 : (double) t.wins / t.picks;
                t.pickRate = participants == 0 ? 0 : (double) t.picks / participants;
            }
        }
    }

    private Totals totals;

    Reports(Path folder, Logger log) {
        this.folder = folder;
        this.log = log;
    }

    void record(Game game, List<Map<String, Object>> trace) {
        if (game.practice() || game.phase() != Game.Phase.RESULT) return;
        List<Stats> players = new ArrayList<>();
        for (Fighter f : game.players()) {
            boolean won = f.present() && game.winners().contains(f.team());
            players.add(
                    new Stats(
                            f.name(),
                            f.id().toString(),
                            f.team(),
                            f.present(),
                            won,
                            f.score(),
                            f.kills(),
                            f.assists(),
                            f.deaths(),
                            f.dealt(),
                            f.received(),
                            f.healed(),
                            f.growth(),
                            f.trees(),
                            f.loadout.list(),
                            f.skillDamage()));
        }
        Map<String, Integer> options = new LinkedHashMap<>();
        for (Option o : Option.values()) options.put(o.key(), game.rules().get(o));
        Result result =
                new Result(
                        1,
                        Instant.now().toString(),
                        game.round(),
                        game.now(),
                        options,
                        game.scores(),
                        game.winners(),
                        List.copyOf(players));
        String key = System.currentTimeMillis() + "-" + UUID.randomUUID();
        var events = List.copyOf(trace);
        io.execute(
                () -> {
                    try {
                        Path matches = folder.resolve("matches");
                        LocalFiles.write(matches.resolve(key + ".json"), GSON.toJson(result));
                        if (totals == null) totals = rebuild(matches);
                        else totals.count(result);
                        totals.rates();
                        LocalFiles.write(folder.resolve("summary.json"), GSON.toJson(totals));
                        if (!events.isEmpty())
                            LocalFiles.write(
                                    folder.resolve("combat").resolve(key + ".json"),
                                    GSON.toJson(events));
                    } catch (Exception ex) {
                        totals = null;
                        log.log(Level.SEVERE, "경기 결과 저장 오류 " + key, ex);
                    }
                });
    }

    private Totals rebuild(Path matches) throws IOException {
        Totals out = new Totals();
        try (var paths = Files.list(matches)) {
            for (Path path :
                    paths.filter(p -> p.getFileName().toString().endsWith(".json")).toList()) {
                try {
                    Result result = GSON.fromJson(Files.readString(path), Result.class);
                    if (result != null && result.format == 1) out.count(result);
                } catch (JsonParseException ex) {
                    log.warning("손상된 기록은 집계에서 제외합니다. " + path.getFileName());
                }
            }
        }
        return out;
    }

    @Override
    public void close() {
        io.shutdown();
        try {
            if (!io.awaitTermination(5, TimeUnit.SECONDS)) log.warning("경기 기록 저장이 지연되고 있습니다.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
