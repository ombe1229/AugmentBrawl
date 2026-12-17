package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

/** State machine. No scheduler or server global is consulted by the game rules. */
public final class Game {
    public enum Phase {
        COUNTDOWN,
        PICK,
        FIGHT,
        ROUND_END,
        OVERTIME,
        RESULT,
        CLOSED
    }

    public record Seat(UUID id, String name, int team) {}

    private final Map<UUID, Fighter> roster = new LinkedHashMap<>();
    private final Map<UUID, Draft> drafts = new LinkedHashMap<>();
    private final Rules rules;
    private final Tuning tuning;
    private final Arena arena;
    private final Random random;
    private final Set<UUID> lastAlive = new LinkedHashSet<>();
    private final Set<Integer> winners = new LinkedHashSet<>();
    private final boolean practice;
    private Phase phase = Phase.COUNTDOWN;
    private int now, deadline, round, slot, epoch;
    private Battle battle;
    private Augment.Grade grade;

    public Game(
            Rules options,
            Tuning tuning,
            List<Seat> seats,
            Arena arena,
            long seed,
            boolean practice) {
        this.rules = options.copy();
        this.tuning = tuning.copy();
        this.arena = arena;
        this.practice = practice;
        rules.check(this.tuning);
        random = new Random(seed);
        for (Seat seat : seats) {
            if (roster.putIfAbsent(
                            seat.id, new Fighter(seat.id, seat.name, seat.team, rules, this.tuning))
                    != null) throw new IllegalArgumentException("중복 참가자");
        }
        if (roster.size() < 2
                || roster.size() > rules.get(MAX_PLAYERS)
                || seats.stream().map(Seat::team).distinct().count() < 2)
            throw new IllegalArgumentException("두 팀 이상의 참가자가 필요합니다.");
        deadline = rules.seconds(COUNTDOWN);
    }

    public Collection<Fighter> players() {
        return Collections.unmodifiableCollection(roster.values());
    }

    public Fighter player(UUID id) {
        return roster.get(id);
    }

    public Rules rules() {
        return rules;
    }

    public Tuning tuning() {
        return tuning;
    }

    public int epoch() {
        return epoch;
    }

    public int round() {
        return round;
    }

    public int slot() {
        return slot;
    }

    public int now() {
        return now;
    }

    public int remaining() {
        return Math.max(0, deadline - now);
    }

    public Phase phase() {
        return phase;
    }

    public boolean practice() {
        return practice;
    }

    public boolean fighting() {
        return phase == Phase.FIGHT || phase == Phase.OVERTIME;
    }

    public Battle battle() {
        return battle;
    }

    public Set<Integer> winners() {
        return Set.copyOf(winners);
    }

    public Draft draft(UUID player) {
        return drafts.get(player);
    }

    public Augment.Grade grade() {
        return grade;
    }

    public Map<Integer, Integer> scores() {
        Map<Integer, Integer> scores = new TreeMap<>();
        for (Fighter f : players()) scores.merge(f.team(), f.score(), Integer::sum);
        return scores;
    }

    private Set<Integer> teamsLeft() {
        Set<Integer> teams = new LinkedHashSet<>();
        for (Fighter f : players()) if (f.present()) teams.add(f.team());
        return teams;
    }

    public void leave(UUID id) {
        Fighter f = roster.get(id);
        if (f != null) {
            if (f.l.fairy != null) {
                arena.hide(f.l.fairyKey);
                f.l.fairy = null;
            }
            f.present = false;
            drafts.remove(id);
            lastAlive.remove(id);
        }
    }

    private void state(Phase change, int ticks) {
        phase = change;
        epoch++;
        deadline = now + ticks;
    }

    public void tick() {
        if (phase == Phase.CLOSED) return;
        now++;
        if (phase != Phase.RESULT && teamsLeft().size() < 2) {
            finish(teamsLeft());
            return;
        }
        switch (phase) {
            case COUNTDOWN -> {
                if (now >= deadline) newRound();
            }
            case PICK -> {
                if (now >= deadline)
                    drafts.forEach(
                            (id, d) -> {
                                if (!d.done()) {
                                    d.timeout(rules, random);
                                    arena.automaticPick(player(id), d.chosen());
                                }
                            });
                if (drafts.values().stream().allMatch(Draft::done)) nextChoice();
            }
            case FIGHT -> {
                battle.tick();
                if (now >= deadline) {
                    closeBattle();
                    state(Phase.ROUND_END, 60);
                }
            }
            case ROUND_END -> {
                if (now >= deadline) {
                    if (round < rules.get(ROUNDS)) newRound();
                    else conclude();
                }
            }
            case OVERTIME -> {
                battle.tick();
                checkSurvivors();
            }
            case RESULT -> {
                if (now >= deadline) close();
            }
            default -> {}
        }
    }

    private void newRound() {
        round++;
        slot = 0;
        for (Fighter f : players()) f.newRound(false, true);
        nextChoice();
    }

    private void nextChoice() {
        drafts.clear();
        while (slot < rules.picks(round)) {
            slot++;
            grade = Draft.draw(rules, random);
            for (Fighter f : players())
                if (f.present() && arena.selectsCards(f))
                    drafts.put(f.id(), new Draft(grade, f.loadout, tuning, rules, random));
            if (drafts.values().stream().anyMatch(d -> !d.done())) {
                state(Phase.PICK, rules.seconds(PICK_SECONDS));
                return;
            }
        }
        drafts.clear();
        startBattle(roster.keySet(), false, false);
    }

    private void startBattle(Set<UUID> entrants, boolean overtime, boolean rematch) {
        closeBattle();
        battle =
                new Battle(
                        rules,
                        tuning,
                        new ArrayList<>(players()),
                        entrants,
                        arena,
                        random,
                        overtime,
                        rematch,
                        now);
        state(
                overtime ? Phase.OVERTIME : Phase.FIGHT,
                rules.seconds(overtime ? SHRINK : ROUND_SECONDS));
        lastAlive.clear();
        for (Fighter f : players()) if (f.alive()) lastAlive.add(f.id());
    }

    private void conclude() {
        Map<Integer, Integer> totals = scores();
        Set<Integer> teams = teamsLeft();
        int best = teams.stream().mapToInt(totals::get).max().orElse(0);
        teams.removeIf(q -> totals.get(q) != best);
        if (teams.size() <= 1) {
            finish(teams);
            return;
        }
        Set<UUID> entrants = new LinkedHashSet<>();
        for (Fighter f : players())
            if (f.present() && teams.contains(f.team())) entrants.add(f.id());
        startBattle(entrants, true, false);
    }

    private void checkSurvivors() {
        Set<Integer> alive = new LinkedHashSet<>();
        Set<UUID> living = new LinkedHashSet<>();
        for (Fighter f : players())
            if (f.alive()) {
                living.add(f.id());
                alive.add(f.team());
            }
        if (alive.size() == 1) {
            finish(alive);
            return;
        }
        if (alive.isEmpty()) {
            Set<Integer> tied = new LinkedHashSet<>();
            for (UUID id : lastAlive) tied.add(player(id).team());
            if (rules.get(TIE) == 2 && !tied.isEmpty()) {
                Map<Integer, Integer> kills = new HashMap<>();
                for (Fighter f : players()) kills.merge(f.team(), f.kills, Integer::sum);
                int best = tied.stream().mapToInt(kills::get).max().orElse(0);
                tied.removeIf(team -> kills.get(team) != best);
            }
            if (rules.get(TIE) == 0 && tied.size() > 1) {
                arena.message("동시 탈락 · 마지막 생존자끼리 재대결합니다.");
                startBattle(Set.copyOf(lastAlive), true, true);
            } else finish(tied);
            return;
        }
        lastAlive.clear();
        lastAlive.addAll(living);
    }

    private void finish(Collection<Integer> teams) {
        winners.addAll(teams);
        closeBattle();
        state(Phase.RESULT, 140);
    }

    private void closeBattle() {
        if (battle != null) {
            battle.close();
            battle = null;
        }
    }

    public void close() {
        closeBattle();
        drafts.clear();
        state(Phase.CLOSED, 0);
    }

    /** Debug grants never change a production match. */
    public boolean grant(UUID id, Augment a) {
        Fighter f = player(id);
        if (!practice
                || f == null
                || !f.present()
                || phase == Phase.PICK
                || phase == Phase.RESULT
                || phase == Phase.CLOSED) return false;
        double prev = f.maxHealth();
        if (!f.loadout.add(a)) return false;
        if (f.alive()) {
            f.l.hp += f.maxHealth() - prev;
            if (a == Augment.S01) f.feedback().highlight(now, f.maxHealth() - prev);
            f.l.jumps = f.maxJumps();
            if (a == Augment.S26) {
                f.l.snow = f.snowCap();
                f.l.snowAt = 0;
            }
        }
        return true;
    }
}
