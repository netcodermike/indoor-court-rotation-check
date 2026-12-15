# Indoor Court Rotation Check

Audit a synthetic round log for double bookings, idle runs, and each team’s time on court.

![Output from the bundled sample run](docs/demo.webp)

## Run

Use Java 21 JDK or newer.

```sh
javac -d bin Main.java
java -cp bin Main sample.tsv 12
java -cp bin Main sample.tsv 12 --total-rounds 8
```

Keep the tab-separated round, court, team_a, and team_b columns. Round numbers start at one. The last argument gives the common duration of a round in minutes. The report flags a court used for multiple games and a team listed more than once in a round. Listed minutes count a team once per round even when the schedule has a conflict. Idle runs include unlisted rounds through the highest round number.

Use `--total-rounds N` when the schedule extends beyond its last recorded game. The total must be at least the highest recorded round. UTF-8 TSV files with a spreadsheet-export byte order mark are accepted.

Run `python check.py` with Python 3.11 or newer to verify the sample and validation behavior.
