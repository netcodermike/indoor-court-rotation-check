import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class Main {
    private static final int MAX_ROUNDS = 10_000;

    private record Game(int row, String court, String first, String second) {}

    private static int positiveInt(String value, int limit, String label) {
        if (!value.matches("[0-9]+")) {
            throw new IllegalArgumentException(label + " must be a positive integer.");
        }
        int amount;
        try {
            amount = Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException(label + " must be between 1 and " + limit + ".");
        }
        if (amount < 1 || amount > limit) {
            throw new IllegalArgumentException(label + " must be between 1 and " + limit + ".");
        }
        return amount;
    }

    private static Map<Integer, List<Game>> read(Path file) throws IOException {
        var lines = Files.readAllLines(file);
        String header = lines.isEmpty() ? "" : lines.getFirst();
        if (header.startsWith("\uFEFF")) header = header.substring(1);
        if (!header.equals("round\tcourt\tteam_a\tteam_b")) {
            throw new IllegalArgumentException("Use the round, court, team_a, and team_b TSV header.");
        }
        Map<Integer, List<Game>> rounds = new TreeMap<>();
        for (int i = 1; i < lines.size(); i++) {
            String[] row = lines.get(i).split("\t", -1);
            int line = i + 1;
            if (row.length != 4 || row[1].isBlank() || row[2].isBlank() || row[3].isBlank()
                    || row[2].strip().equals(row[3].strip())) {
                throw new IllegalArgumentException("Row " + line + " requires a court and two distinct teams.");
            }
            int round = positiveInt(row[0], MAX_ROUNDS, "Round on row " + line);
            Game game = new Game(line, row[1].strip(), row[2].strip(), row[3].strip());
            rounds.computeIfAbsent(round, ignored -> new ArrayList<>()).add(game);
        }
        return rounds;
    }

    private static void listConflicts(List<String> result, String label, int round, Map<String, List<Integer>> rows) {
        for (var assigned : rows.entrySet()) {
            if (assigned.getValue().size() > 1) {
                String indices = assigned.getValue().stream().map(String::valueOf).collect(Collectors.joining(","));
                result.add("Round " + round + " | " + label + " " + assigned.getKey() + " | rows " + indices);
            }
        }
    }

    private static void audit(Map<Integer, List<Game>> rounds, int duration, Integer scheduledRounds) {
        Map<String, TreeSet<Integer>> played = new TreeMap<>();
        List<String> conflicts = new ArrayList<>();
        int lastRound = rounds.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        if (scheduledRounds != null && scheduledRounds < lastRound) {
            throw new IllegalArgumentException("Total rounds must include the last listed round (" + lastRound + ").");
        }
        int totalRounds = scheduledRounds == null ? lastRound : scheduledRounds;
        for (var entry : rounds.entrySet()) {
            Map<String, List<Integer>> courts = new TreeMap<>();
            Map<String, List<Integer>> teams = new TreeMap<>();
            int round = entry.getKey();
            for (Game game : entry.getValue()) {
                courts.computeIfAbsent(game.court(), ignored -> new ArrayList<>()).add(game.row());
                for (String team : List.of(game.first(), game.second())) {
                    teams.computeIfAbsent(team, ignored -> new ArrayList<>()).add(game.row());
                    played.computeIfAbsent(team, ignored -> new TreeSet<>()).add(round);
                }
            }
            listConflicts(conflicts, "court", round, courts);
            listConflicts(conflicts, "team", round, teams);
        }

        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        output.printf("Rounds: %d | Minutes per round: %d | Conflicts: %d%n", totalRounds, duration, conflicts.size());
        conflicts.forEach(output::println);
        output.println("Team\tListed rounds\tListed minutes\tLongest idle");
        for (var entry : played.entrySet()) {
            int previous = 0;
            int idle = 0;
            for (int round : entry.getValue()) {
                idle = Math.max(idle, round - previous - 1);
                previous = round;
            }
            idle = Math.max(idle, totalRounds - previous);
            int count = entry.getValue().size();
            output.printf("%s\t%d\t%d\t%d%n", entry.getKey(), count, count * duration, idle);
        }
    }

    public static void main(String[] args) {
        try {
            if (args.length != 2 && !(args.length == 4 && args[2].equals("--total-rounds"))) {
                throw new IllegalArgumentException("Usage: java -cp bin Main games.tsv minutes-per-round [--total-rounds N]");
            }
            int duration = positiveInt(args[1], 1440, "Minutes per round");
            Integer scheduledRounds = args.length == 4 ? positiveInt(args[3], MAX_ROUNDS, "Total rounds") : null;
            audit(read(Path.of(args[0])), duration, scheduledRounds);
        } catch (IOException | IllegalArgumentException failure) {
            System.err.println(failure.getMessage());
            System.exit(2);
        }
    }
}
